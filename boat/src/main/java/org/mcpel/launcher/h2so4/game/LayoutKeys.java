package org.mcpel.launcher.h2so4.game;

import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

/** A button ID identifies a position and style. Its action is resolved separately at input time. */
final class LayoutKeys {
    static final String MOVE="move", SIDE="side", GRID="move.grid", STICK="move.stick";
    // Old presets inherit the user's pre-upgrade preference until explicitly changed.
    private Boolean grid;
    boolean grid(boolean fallback){return grid==null?fallback:grid;}
    void movement(boolean useGrid){grid=useGrid;removed.remove(MOVE);}
    static final int INK=0x0e1922;
    enum Hand {
        GAME("layout_follow_game"),LEFT("layout_left"),RIGHT("layout_right");
        final String label;
        Hand(String label){this.label=label;}
        boolean left(boolean gameLeft){return this==GAME?gameLeft:this==LEFT;}
    }
    Hand hand=Hand.GAME;
    // 工具栏跟随当前方案保存。坐标表示在可移动范围内的比例，换屏或调整宽度后把手仍然可见。
    final Bar bar=new Bar();
    static final class Bar {
        static final int MIN_WIDTH=40,MIN_SCALE=70,MAX_SCALE=120;
        private static final float START_Y=.31f;
        int width,scale;
        float x,y;
        Bar(){reset();}
        void reset(){width=100;scale=0;x=.5f;y=START_Y;}
        int scalePercent(boolean tablet){return scale==0?(tablet?95:85):scale;}
        JSONArray encode()throws JSONException{
            if(width==100&&x==.5f&&y==START_Y&&scale==0)return null;
            // 用定点数避免 Android 与桌面 JSON 库对小数的表示差异导致导入校验失败。
            JSONArray data=new JSONArray().put(width).put(Math.round(x*1000000)).put(Math.round(y*1000000));
            if(scale!=0)data.put(scale);
            return data;
        }
        void restore(JSONArray a)throws JSONException{
            reset();
            if(a==null)return;
            width=a.getInt(0);
            x=a.getInt(1)/1000000f;y=a.getInt(2)/1000000f;
            if(a.length()==4)scale=a.getInt(3);
            if(a.length()>4||scale!=0&&(scale<MIN_SCALE||scale>MAX_SCALE)||width<MIN_WIDTH||width>100||
                    !(x>=0&&x<=1&&y>=0&&y<=1))throw new JSONException("Invalid editor toolbar");
        }
    }
    static final class Style {
        static final int MAX_SIZE=300;
        final int size,opacity,round,rgb;
        final int w10,h10,font;
        // 整体缩放按最近档位联动字号，单独调整宽高只改变容纳文字的空间。
        static int autoFont(int size){return Math.max(50,Math.min(150,25*Math.round(size/25f)));}
        Style(int size,int opacity,int round,int rgb){
            this(size,opacity,round,rgb,size*10,size*10);
        }
        // 以默认宽高的千分比存储，旧方案仍用四项数组，新方案可精确到 0.1%。
        Style(int size,int opacity,int round,int rgb,int w10,int h10){
            this(size,opacity,round,rgb,w10,h10,autoFont(size));
        }
        Style(int size,int opacity,int round,int rgb,int w10,int h10,int font){
            this.w10=Math.max(400,Math.min(MAX_SIZE*10,w10));
            this.h10=Math.max(400,Math.min(MAX_SIZE*10,h10));
            this.size=Math.min(MAX_SIZE,Math.max(40,size));
            this.font=autoFont(font);
            this.opacity=Math.min(100,Math.max(0,opacity));
            this.round=Math.min(100,Math.max(0,round));
            this.rgb=rgb&0xffffff;
        }
        float scale(){return size/100f;}
        float sx(){return w10/1000f;}
        float sy(){return h10/1000f;}
        JSONArray encode(){
            JSONArray a=new JSONArray().put(size).put(opacity).put(round).put(rgb);
            // 仅在手动字号偏离自动档时写入第七项，兼容原有四项、六项方案。
            if(w10!=size*10||h10!=size*10||font!=autoFont(size))a.put(w10).put(h10);
            if(font!=autoFont(size))a.put(font);
            return a;
        }
    }
    static final Style ROUND=new Style(100,100,100,INK),SQUARE=new Style(100,100,34,INK);
    static Style defaults(String action){return square(action)?SQUARE:ROUND;}
    static String sideAction(boolean grid,boolean swap){return grid&&swap?"sneak":"jump";}
    static List<String> palette(boolean game){
        List<String> list=new ArrayList<>(Arrays.asList(LEFT_ROW));
        if(game){
            list.addAll(Arrays.asList(RIGHT_ROW));
            list.addAll(Arrays.asList(DIRECTIONS));
            Collections.addAll(list,MOVE,"jump","sneak","attack","use","inventory","drop","chat","command");
            list.addAll(Arrays.asList(SLOTS));
        }
        Collections.addAll(list,"lmb","rmb");
        return list;
    }
    final Set<String> removed=new LinkedHashSet<>();
    final Map<String,String> added=new LinkedHashMap<>();
    final Map<String,CustomKey> custom=new LinkedHashMap<>();
    final Set<String> cross=new LinkedHashSet<>();
    // 复制默认键只复制动作标识，实际键值始终由目标实例的 options.txt 决定。
    String duplicate(LayoutKeys source,String old,String action,boolean game){
        if(added.size()>=100||MOVE.equals(action))return null;
        CustomKey key=source.custom.get(old);
        String id="+"+UUID.randomUUID();
        if(key==null){
            if(!palette(true).contains(action))return null;
            added.put(id,action);
            if(!palette(game).contains(action))cross.add(id);
        }else{
            added.put(id,id);
            custom.put(id,game||!key.repeat?key:key.withoutRepeat());
        }
        style(id,source.get(old,action));
        follow(id,action,source.follow(old,action));
        return id;
    }
    private final Map<String,Boolean> camera=new LinkedHashMap<>();
    boolean canFollow(String id,String action){
        return custom.containsKey(id)||follows(action)||"sneak".equals(action);
    }
    boolean follow(String id,String action){
        return canFollow(id,action)&&camera.getOrDefault(id,follows(action));
    }
    void follow(String id,String action,boolean value){
        if(canFollow(id,action))camera.put(id,value);
    }
    String addCustom(CustomKey key){
        if(added.size()>=100)return null;
        String id="+"+UUID.randomUUID();
        custom.put(id,key);added.put(id,id);return id;
    }
    private final Map<String,Style> styles=new LinkedHashMap<>();
    boolean visible(String key){return !removed.contains(key);}
    Style get(String key,String action){return styles.getOrDefault(key,defaults(action));}
    void style(String key,Style value){
        if(value==null){styles.remove(key);return;}
        // 十字键与摇杆共用移动区域，始终等比缩放，旧草稿的独立宽高不能改变方向判定。
        if(MOVE.equals(key))value=new Style(value.size,value.opacity,value.round,value.rgb);
        styles.put(key,value);
    }
    void remove(String key){
        if(added.remove(key)==null)removed.add(key);
        styles.remove(key);custom.remove(key);camera.remove(key);cross.remove(key);
    }
    String add(String action,boolean game,boolean grid,boolean swap){
        // 十字键和摇杆共用一个移动控件 ID。切换时只改模式，保留整体位置和大小，避免出现两个移动区。
        if(game&&(GRID.equals(action)||STICK.equals(action))){
            movement(GRID.equals(action));return MOVE;
        }
        if(!palette(game).contains(action))throw new IllegalArgumentException("Unsupported action");
        if(MOVE.equals(action)){removed.remove(MOVE);return MOVE;}
        // 右侧按键的样式跟随位置 ID。交换跳跃和潜行只改变触发动作，不能把右侧样式带进十字键。
        String original=action.equals(sideAction(grid,swap))?SIDE:action;
        boolean automatic=action.startsWith("hotbar.")||grid&&action.equals("sneak")&&!swap;
        if(!automatic&&removed.remove(original))return original;
        if(added.size()>=100)return null;
        String id="+"+UUID.randomUUID();
        added.put(id,action);
        return id;
    }
    void clear(){hand=Hand.GAME;grid=null;removed.clear();added.clear();styles.clear();custom.clear();camera.clear();cross.clear();}
    JSONObject encode()throws JSONException{
        JSONObject props=new JSONObject(),copies=new JSONObject();
        for(Map.Entry<String,Style> e:styles.entrySet())props.put(e.getKey(),e.getValue().encode());
        JSONObject user=new JSONObject();
        for(Map.Entry<String,String> e:added.entrySet()){
            CustomKey key=custom.get(e.getKey());
            if(key==null)copies.put(e.getKey(),e.getValue());else user.put(e.getKey(),key.encode());
        }
        return new JSONObject().put("cross",cross.isEmpty()?null:new JSONArray(cross)).put("hand",hand.name()).put("grid",grid).put("bar",bar.encode()).put("removed",new JSONArray(removed)).put("added",copies)
                .put("styles",props).put("custom",user).put("camera",new JSONObject(camera));
    }
    void restore(JSONObject data)throws JSONException{
        clear();
        bar.restore(data.optJSONArray("bar"));
        if(data.has("grid"))grid=data.getBoolean("grid");
        for(Hand mode:Hand.values())if(mode.name().equals(data.optString("hand")))hand=mode;
        JSONArray missing=data.getJSONArray("removed");
        for(int i=0;i<missing.length();i++)removed.add(missing.getString(i));
        JSONObject copies=data.getJSONObject("added"),props=data.getJSONObject("styles");
        List<String> allowed=palette(true);
        for(Iterator<String> it=copies.keys();it.hasNext();){
            String key=it.next(),action=copies.getString(key);
            if(key.startsWith("+")&&!MOVE.equals(action)&&allowed.contains(action))added.put(key,action);
        }
        JSONObject user=data.optJSONObject("custom"),follow=data.optJSONObject("camera");
        JSONArray mirrored=data.optJSONArray("cross");
        if(mirrored!=null)for(int i=0;i<mirrored.length();i++){
            String id=mirrored.getString(i);
            if(!added.containsKey(id))throw new JSONException("Invalid copied control");
            cross.add(id);
        }
        if(user!=null)for(Iterator<String> it=user.keys();it.hasNext();){
            String id=it.next();
            if(!id.startsWith("+")||added.containsKey(id)||added.size()>=100)throw new JSONException("Invalid custom ID");
            custom.put(id,CustomKey.decode(user.getJSONObject(id)));added.put(id,id);
        }
        if(follow!=null)for(Iterator<String> it=follow.keys();it.hasNext();){
            String id=it.next();camera.put(id,follow.getBoolean(id));
        }
        for(Iterator<String> it=props.keys();it.hasNext();){
            String key=it.next();JSONArray row=props.getJSONArray(key);
            int size=row.getInt(0);
            style(key,new Style(size,row.getInt(1),row.getInt(2),row.getInt(3),row.optInt(4,size*10),row.optInt(5,size*10),
                row.optInt(6,Style.autoFont(size))));
        }
    }
}
