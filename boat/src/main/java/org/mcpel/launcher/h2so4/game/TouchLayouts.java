package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.download.GameStore;

/** One private catalog per immutable instance ID. Only moved controls have coordinates.
 * The two processes reread the file instead of sharing cached Android preferences. */
public final class TouchLayouts {
    private final File file,root,known,shortcut;
    final String key;
    final Plan handle=new Plan(0);
    private boolean damaged;
    // 每个实例独立保存游戏内和菜单两组方案。两组的编号、当前选择和数量上限互不影响。
    final Group game=new Group(),menu=new Group();

    static final int DEFAULT=1,MAX_PLANS=100;
    static final class Plan {
        final int id;
        final String nameSuffix;
        String customName="";
        String description="";
        final LayoutKeys keys=new LayoutKeys();
        private final Map<String,float[]> points=new LinkedHashMap<>();
        Plan(int id){this(id,"");}
        Plan(int id,String nameSuffix){this.id=id;this.nameSuffix=nameSuffix;}
        // Ratios of available travel keep the entire key on screen after a resize.
        static float fraction(float n,float size,float edge){
            return size<=2*edge?.5f:Math.max(0,Math.min(1,(n-edge)/(size-2*edge)));
        }
        void reset(){if(id!=DEFAULT){points.clear();keys.clear();}}
        void remove(String key){
            if(id==DEFAULT||"settings".equals(key))return;
            keys.remove(key);points.remove(key);
        }
        boolean moved(String key){return points.containsKey(key);}
        float[] position(String key){return points.get(key);}
        void position(String key,float[] point){
            if(id==DEFAULT)return;
            if(point==null)points.remove(key);else points.put(key,point);
        }
        static float flip(float x,float width,boolean mirror){return mirror?width-x:x;}
        float x(String key,float base,float width,float edge,boolean mirror){
            return flip(axis(key,0,base,width,edge),width,mirror);
        }
        void move(String key,float x,float y,float width,float edge){
            if(id==DEFAULT)return;
            points.put(key,new float[]{fraction(x,width,edge),fraction(y,600,edge)});
        }
        // Manual coordinates describe the centre in screen space. Older drag
        // coordinates remain fractions of the available travel, not screen size.
        static String percent(float position,float size){
            return String.format(Locale.ROOT,"%.3f",100.0*position/size);
        }
        static float parsePercent(String text){
            String value=text.trim().replace(',','.').replace('٫','.');
            if(!value.matches("(?:[0-9]{1,3}(?:[.][0-9]{0,3})?|[.][0-9]{1,3})"))return Float.NaN;
            float n=Float.parseFloat(value);
            return n>100?Float.NaN:n;
        }
        void center(String key,float xPercent,float yPercent,boolean mirror){
            if(id==DEFAULT)return;
            if(!(xPercent>=0&&xPercent<=100&&yPercent>=0&&yPercent<=100))
                throw new IllegalArgumentException("Invalid button centre");
            points.put(key,new float[]{flip(xPercent,100,mirror)/100f,yPercent/100f,1f});
        }
        float axis(String key,int axis,float fallback,float size,float edge){
            float[] point=points.get(key);
            if(point==null)return fallback;
            if(size<=2*edge)return size/2;
            // 手动输入的坐标表示按键中心占全屏的比例，旧拖动坐标表示扣除按键边距后的比例。读取时保留两种语义。
            if(point.length==3)return Math.max(edge,Math.min(size-edge,point[axis]*size));
            return edge+point[axis]*(size-2*edge);
        }
        JSONObject encode()throws JSONException{
            JSONObject obj=new JSONObject().put("@controls",keys.encode());
            for(Map.Entry<String,float[]> entry:points.entrySet()){
                float[] p=entry.getValue();
                JSONArray xy=new JSONArray().put(p[0]).put(p[1]);
                if(p.length==3)xy.put("center");
                obj.put(entry.getKey(),xy);
            }
            return obj;
        }
        void restore(JSONObject obj)throws JSONException{
            if(id==DEFAULT)return;
            reset();
            for(Iterator<String> it=obj.keys();it.hasNext();){
                String key=it.next();
                if(key.equals("@controls")){keys.restore(obj.getJSONObject(key));continue;}
                JSONArray xy=obj.getJSONArray(key);
                float x=(float)xy.getDouble(0),y=(float)xy.getDouble(1);
                if(!(x>=0&&x<=1&&y>=0&&y<=1))throw new JSONException("Invalid control position");
                points.put(key,xy.length()>2&&"center".equals(xy.getString(2))?new float[]{x,y,1f}:new float[]{x,y});
            }
        }
    }
    static final class Group {
        final Map<Integer,Plan> plans=new LinkedHashMap<>();
        // The floating shortcut is UI chrome, independent from the locked template.
        final Plan floating=new Plan(0);
        int active,next=2;
        Boolean defaultGrid;
        boolean grid(Plan plan,boolean fallback){
            if(plan==null)return fallback;
            return plan.id==DEFAULT&&defaultGrid!=null?defaultGrid:plan.keys.grid(fallback);
        }
        Group(){plans.put(DEFAULT,new Plan(DEFAULT));}
        Plan handle(Plan plan){return plan.id==DEFAULT?floating:plan;}
        Plan current(){return plans.get(active);}
        boolean emptyControls(boolean playing){
            Plan p=current();
            if(p==null||!p.keys.added.isEmpty())return false;
            for(String id:TouchControls.LEFT_ROW)if(p.keys.visible(id))return false;
            if(!playing)return !p.keys.visible("lmb")&&!p.keys.visible("rmb");
            for(String id:TouchControls.RIGHT_ROW)if(p.keys.visible(id))return false;
            for(String id:new String[]{LayoutKeys.MOVE,LayoutKeys.SIDE,"chat","command","inventory","drop","attack","use"})
                if(p.keys.visible(id))return false;
            return true;
        }
        // Only use the list size at creation. The stored suffix survives deletion, reset and translation.
        // 每组首项是只读默认模板，不占 100 个自定义方案名额。删除方案后只更新数量，不重排其他方案。
        int customCount(){return plans.size()-1;}
        // The same automatic name may be shown by either locale. Accept both spacing
        // conventions and both forms of the numeric copy suffix when checking a collision.
        private static final java.util.regex.Pattern AUTO_NAME=java.util.regex.Pattern.compile("[0-9]+(?: *\\([0-9]+\\))?");
        private static String nameKey(String name){
            String text=name.trim().replace('（','(').replace('）',')');
            if(text.equals("默认方案")||text.equals("Default layout"))return "default";
            if(text.startsWith("方案")||text.startsWith("Layout")){
                String tail=text.substring(text.startsWith("方案")?2:6).trim();
                if(AUTO_NAME.matcher(tail).matches())return "auto:"+tail.replace(" ","");
            }
            return "user:"+text;
        }
        private static String nameKey(Plan p){
            return nameKey(p.customName.isEmpty()?"方案"+p.nameSuffix:p.customName);
        }
        private Set<String> namesExcept(int id){
            Set<String> used=new HashSet<>();
            used.add("default");
            for(Plan plan:plans.values())if(plan.id!=DEFAULT&&plan.id!=id)
                used.add(nameKey(plan));
            return used;
        }
        private static String unique(Set<String> used,String prefix,String base){
            String candidate=base;
            for(int n=1;used.contains(nameKey(prefix+candidate));n++)candidate=base+"（"+n+"）";
            return candidate;
        }
        private String newSuffix(Set<String> used){
            // 新名称按现存数量加一生成，遇到同名再追加括号序号。内部 ID 独立递增，不能拿它当显示编号。
            return unique(used,"方案",Integer.toString(customCount()+1));
        }
        String rename(int id,String requested){
            Plan plan=plans.get(id);
            if(plan==null||id==DEFAULT||requested.trim().isEmpty())return "";
            plan.customName=unique(namesExcept(id),"",requested.trim());
            return plan.customName;
        }
        boolean full(){return customCount()>=MAX_PLANS;}
        Plan create(){
            if(full())return null;
            Plan p=new Plan(next++,newSuffix(namesExcept(0)));
            if(defaultGrid!=null)p.keys.movement(defaultGrid);
            plans.put(p.id,p);
            if(current()==null)active=p.id;
            return p;
        }
        private Plan copyFrom(Group origin,int sourceId,String defaultName)throws IOException{
            if(full())return null;
            Plan source=origin.plans.get(sourceId);
            if(source==null)throw new IOException("Missing source layout");
            Set<String> used=namesExcept(0);
            boolean automatic=sourceId!=DEFAULT&&source.customName.isEmpty();
            String suffix=automatic?unique(used,"方案",source.nameSuffix):newSuffix(used);
            Plan copy=new Plan(next,suffix);
            copy.description=source.description;
            if(!automatic)copy.customName=unique(used,"",sourceId==DEFAULT?defaultName:source.customName);
            // Rebuild the mutable control state without sharing any objects with the source.
            try{copy.restore(source.encode());}
            catch(JSONException e){throw new IOException(e);}
            if(sourceId==DEFAULT&&origin.defaultGrid!=null)copy.keys.movement(origin.defaultGrid);
            plans.put(copy.id,copy);next++;
            return copy;
        }
        void select(int id){if(plans.containsKey(id))active=id;}
        void remove(int id){
            if(id==DEFAULT)return;
            plans.remove(id);
            if(active==id)active=0;
        }
        JSONObject encode()throws JSONException{
            JSONArray rows=new JSONArray();
            for(Plan p:plans.values()){
                JSONObject row=new JSONObject().put("id",p.id).put("keys",p.encode());
                if(p.id!=DEFAULT)row.put("nameSuffix",p.nameSuffix);
                if(!p.customName.isEmpty())row.put("customName",p.customName);
                if(!p.description.isEmpty())row.put("description",p.description);
                rows.put(row);
            }
            return new JSONObject().put("defaultGrid",defaultGrid).put("floating",floating.encode()).put("active",active).put("next",next).put("plans",rows);
        }
        boolean broken;
        void read(JSONObject obj){
            try{load(obj);}catch(JSONException|IllegalArgumentException e){broken=true;}
        }
        private void load(JSONObject obj)throws JSONException{
            JSONArray rows=obj.getJSONArray("plans");
            if(obj.has("defaultGrid"))defaultGrid=obj.getBoolean("defaultGrid");
            if(obj.has("floating"))floating.restore(obj.getJSONObject("floating"));
            next=Math.max(2,obj.getInt("next"));
            boolean template=false;
            Set<String> used=namesExcept(0);
            for(int i=0;i<rows.length();i++)try{
                JSONObject row=rows.getJSONObject(i);
                int id=row.getInt("id");
                if(id==DEFAULT){template=true;continue;}
                if(id<1||id>=next||plans.containsKey(id))throw new JSONException("Invalid plan");
                // Older catalogs displayed creation order. Freeze these names before any edits.
                String suffix=row.optString("nameSuffix","");
                String custom=row.optString("customName","").trim();
                if(suffix.isEmpty()||custom.isEmpty()&&used.contains(nameKey("方案"+suffix)))suffix=newSuffix(used);
                Plan p=new Plan(id,suffix);
                // 老方案没有简介，单条简介损坏也不影响按键及当前方案的恢复。
                Object raw=row.opt("description");
                if(raw instanceof String&&PlanDescription.count((String)raw)<=PlanDescription.LIMIT)
                    p.description=PlanDescription.clean((String)raw);
                p.restore(row.getJSONObject("keys"));
                if(!custom.isEmpty())p.customName=unique(used,"",custom);
                used.add(nameKey(p));
                plans.put(p.id,p);
            }catch(JSONException|IllegalArgumentException e){broken=true;}
            int requested=obj.getInt("active");
            select(requested);
            if(!template||requested!=0&&current()==null)broken=true;
        }
    }

    private static File path(File root,String key)throws IOException{
        return new File(root,"catalog/touch/"+GameStore.safe(key)+".json");
    }
    public static void forget(File root,String key)throws IOException{
        java.nio.file.Files.deleteIfExists(path(root,key).toPath());
        java.nio.file.Files.deleteIfExists(marker(root,key).toPath());
    }
    private static File marker(File root,String key)throws IOException{
        return new File(root,"catalog/layout-initialized/"+GameStore.safe(key));
    }
    TouchLayouts(File root,String key)throws IOException{
        this.root=root;this.key=key;file=path(root,key);
        known=marker(root,key);
        shortcut=new File(root,"catalog/floating-button.json");
        if(shortcut.isFile())try{
            handle.restore(new JSONObject(GameStore.read(shortcut)));
        }catch(IOException|JSONException|IllegalArgumentException ignored){handle.reset();}
        if(!file.exists()){
            // 初始化标记用于区分首次使用与布局文件丢失。后者要提示恢复，不能当作新实例静默覆盖。
            if(known.exists())damaged=game.broken=menu.broken=true;
            else{game.select(DEFAULT);menu.select(DEFAULT);}
            return;
        }
        JSONObject obj=null;
        try{obj=new JSONObject(GameStore.read(file));}catch(JSONException ignored){}
        if(obj==null)game.broken=menu.broken=true;
        else{
            if(obj.optJSONObject("game")==null)game.broken=true;else game.read(obj.optJSONObject("game"));
            if(obj.optJSONObject("menu")==null)menu.broken=true;else menu.read(obj.optJSONObject("menu"));
        }
        damaged=game.broken||menu.broken;
        // Migrate a previously dragged shortcut once, independently of plan changes.
        if(!handle.moved("settings"))for(Group g:new Group[]{menu,game}){
            Plan previous=g.current()==null?g.floating:g.handle(g.current());
            if(previous.moved("settings")){
                handle.position("settings",previous.position("settings").clone());
                saveHandle();break;
            }
        }
    }
    TouchLayouts reread()throws IOException{return new TouchLayouts(root,key);}
    Group group(boolean playing){return playing?game:menu;}
    Plan copyAndSave(boolean playing,int sourceId,String defaultName)throws IOException{
        return copyFromAndSave(this,playing,sourceId,defaultName);
    }
    // Only the launcher picks another catalog. A single scene selects both groups.
    Plan copyFromAndSave(TouchLayouts origin,boolean playing,int sourceId,String defaultName)throws IOException{
        if(damaged||origin.damaged)throw new IOException("Layout recovery required");
        // 源和目标使用同一个场景，避免两个列表恰好有相同 ID 时跨类型复制。
        Plan copy=group(playing).copyFrom(origin.group(playing),sourceId,defaultName);
        if(copy!=null)save();
        return copy;
    }
    boolean needsRecovery(){return damaged;}
    Plan importAndSave(boolean playing,LayoutFile incoming)throws IOException{
        if(damaged||incoming.game!=playing)throw new IOException("Invalid layout destination");
        // 导入复用复制逻辑，由目标列表分配新 ID、检查重名和上限。导入成功也不改变当前选择。
        Group temporary=new Group();
        temporary.plans.put(incoming.plan.id,incoming.plan);
        Plan imported=group(playing).copyFrom(temporary,incoming.plan.id,"");
        if(imported!=null)save();
        return imported;
    }
    public static void initializeDefaults(File root,String key)throws IOException{
        TouchLayouts layouts=new TouchLayouts(root,key);
        if(layouts.damaged)throw new IOException("Layout recovery required");
        layouts.initialize();
    }
    boolean needsLaunchRecovery(){return damaged||game.emptyControls(true)||menu.emptyControls(false);}
    boolean ready(){return !damaged&&game.current()!=null&&menu.current()!=null;}
    void initialize()throws IOException{
        if(!file.exists()&&!damaged)save();
        else if(!known.exists())GameStore.save(known,"1");
    }
    void recover()throws IOException{
        if(!needsLaunchRecovery())return;
        boolean invalid=damaged;
        if(damaged&&file.isFile())java.nio.file.Files.copy(file.toPath(),
            new File(file.getParentFile(),key+"."+System.currentTimeMillis()+".bak").toPath());
        for(Group g:new Group[]{game,menu})if(g.broken||g.emptyControls(g==game))g.select(DEFAULT);
        damaged=false;
        try{save();}catch(IOException e){damaged=invalid;throw e;}
    }
    void save()throws IOException{
        if(damaged)throw new IOException("Layout recovery required");
        try{
            GameStore.save(file,new JSONObject().put("game",game.encode()).put("menu",menu.encode()).toString());
            if(!known.exists())GameStore.save(known,"1");
        }catch(JSONException e){throw new IOException(e);}
    }
    static float dock(float p,float span){
        return p<=42?30:p>=span-42?span-30:p;
    }
    void moveHandle(float x,float y,float width){
        handle.move("settings",dock(x,width),dock(y,600),width,30);
    }
    void saveHandle()throws IOException{
        try{GameStore.save(shortcut,handle.encode().toString());}
        catch(JSONException e){throw new IOException(e);}
    }
}
