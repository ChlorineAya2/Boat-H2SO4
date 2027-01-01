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
    static final class Style {
        final int size,opacity,round,rgb;
        Style(int size,int opacity,int round,int rgb){
            this.size=Math.min(200,Math.max(40,size));
            this.opacity=Math.min(100,Math.max(0,opacity));
            this.round=Math.min(100,Math.max(0,round));
            this.rgb=rgb&0xffffff;
        }
        float scale(){return size/100f;}
        JSONArray encode(){return new JSONArray().put(size).put(opacity).put(round).put(rgb);}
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
    void style(String key,Style value){if(value==null)styles.remove(key);else styles.put(key,value);}
    void remove(String key){
        if(added.remove(key)==null)removed.add(key);
        styles.remove(key);custom.remove(key);camera.remove(key);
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
    void clear(){hand=Hand.GAME;grid=null;removed.clear();added.clear();styles.clear();custom.clear();camera.clear();}
    JSONObject encode()throws JSONException{
        JSONObject props=new JSONObject(),copies=new JSONObject();
        for(Map.Entry<String,Style> e:styles.entrySet())props.put(e.getKey(),e.getValue().encode());
        JSONObject user=new JSONObject();
        for(Map.Entry<String,String> e:added.entrySet()){
            CustomKey key=custom.get(e.getKey());
            if(key==null)copies.put(e.getKey(),e.getValue());else user.put(e.getKey(),key.encode());
        }
        return new JSONObject().put("hand",hand.name()).put("grid",grid).put("removed",new JSONArray(removed)).put("added",copies)
                .put("styles",props).put("custom",user).put("camera",new JSONObject(camera));
    }
    void restore(JSONObject data)throws JSONException{
        clear();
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
            style(key,new Style(row.getInt(0),row.getInt(1),row.getInt(2),row.getInt(3)));
        }
    }
}
