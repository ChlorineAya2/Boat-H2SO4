package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.files.ExternalJson;

/** Portable, single-scene snapshot. Never import a catalog, selected ID or floating shortcut. */
final class LayoutFile {
    static final String FORMAT="Boat_H2SO4.touch-layout";
    static final int MAX_BYTES=256*1024;
    static final class WrongScene extends IOException {}
    final boolean game;
    final TouchLayouts.Plan plan;
    private LayoutFile(boolean game,TouchLayouts.Plan plan){this.game=game;this.plan=plan;}
    static String scene(boolean game){return game?"game":"menu";}

    static byte[] export(TouchLayouts data,boolean game,int id,String defaultName,boolean grid)throws IOException{
        TouchLayouts.Group group=data.group(game);
        TouchLayouts.Plan p=group.plans.get(id);
        if(data.needsRecovery()||p==null)throw new IOException();
        try{
            JSONObject keys=p.encode();
            // 分享文件只包含单个方案。排除全局悬浮窗位置，显式保存当前移动方式，避免接收方的偏好改变布局。
            keys.remove("settings");
            if(game)keys.getJSONObject("@controls").put("grid",group.grid(p,grid));
            JSONObject out=new JSONObject().put("format",FORMAT).put("version",1).put("type",scene(game))
                .put("keys",keys);
            if(id!=TouchLayouts.DEFAULT&&p.customName.isEmpty())out.put("suffix",p.nameSuffix);
            else out.put("name",id==TouchLayouts.DEFAULT?defaultName:p.customName);
            if(!p.description.isEmpty())out.put("description",p.description);
            byte[] bytes=out.toString().getBytes(StandardCharsets.UTF_8);
            read(new ByteArrayInputStream(bytes),game);
            return bytes;
        }catch(JSONException e){throw new IOException(e);}
    }
    static LayoutFile read(InputStream input,boolean game)throws IOException{
        ByteArrayOutputStream buffer=new ByteArrayOutputStream();
        byte[] block=new byte[8192];
        for(int n;(n=input.read(block))!=-1;){
            check(n>0&&buffer.size()+n<=MAX_BYTES);
            buffer.write(block,0,n);
        }
        String text=StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(buffer.toByteArray())).toString();
        try{
            JSONObject obj=ExternalJson.parse(text);
            check(obj.length()==(obj.has("description")?6:5)&&FORMAT.equals(obj.get("format"))&&Integer.valueOf(1).equals(obj.get("version")));
            // 先核对文件声明的场景，再按该场景的允许列表检查动作。只改文件名或类型字段无法让游戏专用动作进入菜单。
            if(scene(!game).equals(obj.get("type")))throw new WrongScene();
            check(scene(game).equals(obj.get("type")));
            boolean auto=obj.has("suffix");
            Object value=obj.get(auto?"suffix":"name");
            check(value instanceof String);
            String label=((String)value).trim();
            check(!label.isEmpty()&&label.length()<=256&&label.codePoints().noneMatch(Character::isISOControl));
            if(auto)check(label.matches("[0-9]+(?:（[0-9]+）)*"));
            TouchLayouts.Plan plan=new TouchLayouts.Plan(2,auto?label:"");
            if(!auto)plan.customName=label;
            if(obj.has("description")){
                Object raw=obj.get("description");
                check(raw instanceof String&&PlanDescription.count((String)raw)<=PlanDescription.LIMIT);
                plan.description=PlanDescription.clean((String)raw);
            }
            JSONObject keys=obj.getJSONObject("keys"),controls=keys.getJSONObject("@controls");
            check(controls.getJSONObject("added").length()+controls.getJSONObject("custom").length()<=100);
            check(game||!controls.has("grid"));
            plan.restore(keys);
            // 兼容早期测试版分享文件。只忽略移动控件多出的两个轴，其余项目照常做严格校验。
            JSONObject props=controls.getJSONObject("styles");
            JSONArray move=props.optJSONArray(LayoutKeys.MOVE);
            if(move!=null&&move.length()==6){
                for(int i=4;i<6;i++)check(move.get(i) instanceof Number&&move.getInt(i)>=400&&move.getInt(i)<=LayoutKeys.Style.MAX_SIZE*10);
                move.remove(5);move.remove(4);
            }
            for(Map.Entry<String,CustomKey> entry:plan.keys.custom.entrySet()){
                check(game||!entry.getValue().repeat);
                JSONObject raw=controls.getJSONObject("custom").getJSONObject(entry.getKey());
                if("REPEAT".equals(raw.getString("mode"))&&!raw.has("repeat"))
                    raw.put("mode","HOLD").put("repeat",true);
            }
            // Local migration tolerates obsolete actions and clamps values. Shared files must be lossless.
            // 本地旧布局允许兼容性修正。外部文件还要比对重新编码的结果，防止非法参数被静默截断或忽略。
            equal(controls,plan.keys.encode());
            Set<String> allowed=new HashSet<>(LayoutKeys.palette(game));
            if(game)allowed.add(LayoutKeys.SIDE);
            check(allowed.containsAll(plan.keys.removed));
            for(Map.Entry<String,String> entry:plan.keys.added.entrySet()){
                String id=entry.getKey();
                check(id.matches("[+][a-zA-Z0-9_.-]{1,64}"));
                if(!plan.keys.custom.containsKey(id)){
                    boolean copied=plan.keys.cross.contains(id)&&!game&&LayoutKeys.palette(true).contains(entry.getValue());
                    check((allowed.contains(entry.getValue())||copied)&&!LayoutKeys.SIDE.equals(entry.getValue()));
                }
            }
            allowed.addAll(plan.keys.added.keySet());
            for(String field:new String[]{"styles","camera"})
                for(Iterator<String> it=controls.getJSONObject(field).keys();it.hasNext();)check(allowed.contains(it.next()));
            for(Iterator<String> it=keys.keys();it.hasNext();){
                String id=it.next();
                if(id.equals("@controls"))continue;
                check(allowed.contains(id));
                JSONArray point=keys.getJSONArray(id);
                check(point.length()==2||point.length()==3&&"center".equals(point.get(2)));
                for(int i=0;i<2;i++)check(point.get(i) instanceof Number&&point.getDouble(i)>=0&&point.getDouble(i)<=1);
            }
            return new LayoutFile(game,plan);
        }catch(JSONException e){throw new IOException(e);}
        catch(RuntimeException e){throw new IOException(e);}
    }
    private static void check(boolean ok)throws IOException{if(!ok)throw new IOException("Invalid layout");}
    private static void equal(Object a,Object b)throws JSONException,IOException{
        if(a instanceof JSONObject&&b instanceof JSONObject){
            JSONObject left=(JSONObject)a,right=(JSONObject)b;
            check(left.length()==right.length());
            for(Iterator<String> it=left.keys();it.hasNext();){
                String key=it.next();equal(left.get(key),right.get(key));
            }
        }else if(a instanceof JSONArray&&b instanceof JSONArray){
            JSONArray left=(JSONArray)a,right=(JSONArray)b;
            check(left.length()==right.length());
            for(int i=0;i<left.length();i++)equal(left.get(i),right.get(i));
        }else check(a.equals(b));
    }
}
