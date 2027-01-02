package org.mcpel.launcher.h2so4.game;

import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

// 方案只保存命令 ID，不将玩家的私人命令内容写入分享文件。内置命令按运行实例重新生成。
final class CommandBook {
    static final int MAX=200;
    static boolean visible(int status,long age,boolean playing,boolean grabbed,boolean field){
        return (status&5)==4&&age>=0&&age<=650&&playing==grabbed&&(playing||field);
    }
    static final class Entry {
        final String id,name,command;
        final boolean preset;
        Entry(String id,String name,String command,boolean preset){
            this.id=id;this.name=name;this.command=command;this.preset=preset;
        }
        boolean needsInput(){return preset&&(id.equals("structure")||id.equals("biome")||id.equals("tp"));}
    }
    final Map<String,Entry> entries=new LinkedHashMap<>();
    int minor=19,patch=0;
    private void preset(String id,String command){entries.put(id,new Entry(id,get("cmd_"+id),command,true));}
    CommandBook(String version,String saved){
        java.util.regex.Matcher match=java.util.regex.Pattern.compile("^1[.](\\d{1,2})(?:[.](\\d{1,2}))?.*").matcher(version);
        if(match.matches()){
            minor=Integer.parseInt(match.group(1));patch=match.group(2)==null?0:Integer.parseInt(match.group(2));
        }else if(version.matches("^(?:[abc]|inf|rd-).*"))minor=0;
        else if(version.matches("\\d\\dw\\d\\d[a-z]")){
            int stamp=Integer.parseInt(version.substring(0,2)+version.substring(3,5));
            minor=stamp>=2219?19:stamp>=2006?16:stamp>=1745?13:stamp>=1639?11:8;
        }
        preset("day","/time set 1000");preset("noon","/time set 6000");preset("night","/time set 13000");
        if(minor>=4){
            preset("clear","/weather clear");preset("rain","/weather rain");preset("thunder","/weather thunder");
        }
        String[] modes={"survival","creative","adventure","spectator"};
        for(int n=0;n<modes.length;n++)if(minor>=(n==3?8:n==2?3:0))
            preset(modes[n],"/gamemode "+(minor<13?String.valueOf(n):modes[n]));
        if(minor>=11)preset("structure",minor>=19?"/locate structure":"/locate");
        if(minor>=16)preset("biome",minor>=19?"/locate biome":"/locatebiome");
        preset("tp","/tp");
        try{
            JSONArray list=new JSONArray(saved);
            for(int i=0;i<list.length()&&i<MAX-13;i++){
                JSONObject item=list.getJSONObject(i);
                String id=item.getString("id");
                if(id.matches("user-[0-9a-f-]{36}"))put(id,item.getString("name"),item.getString("command"));
            }
        }catch(JSONException ignored){}
    }
    String example(String id){
        if(id.equals("biome"))return "minecraft:plains";
        if(minor<13)return "Village";
        if(minor>=19||minor==18&&patch>=2)return "minecraft:village_plains";
        return "village";
    }
    boolean full(){return entries.values().stream().filter(e->!e.preset).count()>=MAX-13;}
    static boolean valid(String s){return !s.trim().isEmpty()&&s.length()<=256&&s.codePoints().noneMatch(Character::isISOControl);}
    boolean put(String id,String name,String command){
        name=name.trim();command=command.trim();
        if(!command.startsWith("/"))command="/"+command;
        if(!valid(name)||name.length()>40||!valid(command)||command.length()<2)return false;
        if(id==null)id="user-"+UUID.randomUUID();
        if(entries.containsKey(id)?entries.get(id).preset:full())return false;
        entries.put(id,new Entry(id,name,command,false));return true;
    }
    String save()throws JSONException{
        JSONArray out=new JSONArray();
        for(Entry e:entries.values())if(!e.preset)
            out.put(new JSONObject().put("id",e.id).put("name",e.name).put("command",e.command));
        return out.toString();
    }
    // 0 自己去目标，1 将目标传来，2 指定双方，3 传送到坐标。
    String teleport(int mode,String who,String to,String self){
        who=who.trim();to=to.trim();
        if(mode!=3&&(who.isEmpty()||who.matches(".*\\s.*")))return "";
        if(mode==3&&to.split("\\s+").length!=3||mode==2&&to.isEmpty())return "";
        if(mode==1){to=minor>=12?"@s":self;if(to==null||to.isEmpty())return "";}
        return "/tp "+(mode==3?"":who)+(mode==0?"":mode==3?to:" "+to);
    }
}
