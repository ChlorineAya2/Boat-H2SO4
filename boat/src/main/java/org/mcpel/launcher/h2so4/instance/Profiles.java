package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.content.LocalContent;
import org.mcpel.launcher.h2so4.content.ModCheck;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;

import java.util.*;
import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.text.Normalizer;
import org.json.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;

public final class Profiles {
    public final GameStore store;
    final File dir;
    public final Map<String,Profile> all=new LinkedHashMap<>();
    public static final class Profile {
        // key 是稳定的实例 ID，folder 是可改名的目录，base 指向游戏版本，pack 指向加载器配置。改目录名时要保留 key 和关联的按键方案。
        public final String key,folder,base,pack;
        public final List<Loaders.Choice> parts;
        public final String initialLanguage;
        public final LaunchExtras extras;
        public Profile(String key,String folder,String base,String pack,List<Loaders.Choice> parts)throws Exception{
            this(key,folder,base,pack,parts,"",LaunchExtras.EMPTY);
        }
        Profile(String key,String folder,String base,String pack,List<Loaders.Choice> parts,String initialLanguage,LaunchExtras extras)throws Exception{
            this.initialLanguage=initialLanguage;this.extras=extras;
            this.key=safe(key);this.folder=name(folder);this.base=safe(base);
            this.pack=pack.isEmpty()?"":safe(pack);this.parts=new ArrayList<>(parts);
        }
        public String title(){return Loaders.label(base,parts);}
        // Only loaders that discover mods in this instance's mods directory count.
        // OptiFine, Fabric API and standalone LabyMod do not supply that loader.
        public boolean hasLiteLoader(){
            return !pack.isEmpty()&&parts.stream().anyMatch(c->c.k==Loaders.Kind.LITE);
        }
        public boolean supportsMods(){
            if(pack.isEmpty())return false;
            for(Loaders.Choice part:parts)switch(part.k){
                case FORGE:case NEO:case FABRIC:case QUILT:case LEGACY:case LITE:return true;
                default:break;
            }
            return false;
        }
        JSONObject encode()throws Exception{
            JSONArray a=new JSONArray();
            for(Loaders.Choice c:parts)a.put(c.json());
            return new JSONObject().put("folder",folder).put("base",base).put("pack",pack).put("parts",a)
                .put("initialLanguage",initialLanguage).put("jvmArgs",extras.jvm).put("gameArgs",extras.game);
        }
        static Profile decode(String key,JSONObject o)throws Exception{
            List<Loaders.Choice> list=new ArrayList<>();JSONArray a=o.getJSONArray("parts");
            for(int i=0;i<a.length();i++)list.add(new Loaders.Choice(a.getJSONObject(i)));
            return new Profile(key,o.getString("folder"),o.getString("base"),o.getString("pack"),list,
                o.optString("initialLanguage",""),new LaunchExtras(o.optString("jvmArgs",""),o.optString("gameArgs","")));
        }
    }
    public enum Change { SAME, UPGRADE, SWITCH }
    // 只有游戏版本不变、组件种类一致且变动可确认为加载器升级时，才保留兼容模组。无法判断的变更按切换处理。
    static Change change(Profile old,String base,Collection<Loaders.Choice> next){
        if(!old.base.equals(base)||old.parts.size()!=next.size())return Change.SWITCH;
        Map<Loaders.Kind,String> before=new EnumMap<>(Loaders.Kind.class);
        for(Loaders.Choice part:old.parts)before.put(part.k,part.ver);
        boolean upgrade=false;
        for(Loaders.Choice part:next){
            String previous=before.remove(part.k);
            if(part.ver.equals(previous))continue;
            if(previous==null||part.k.modrinth()==null||!newer(previous,part.ver))return Change.SWITCH;
            upgrade=true;
        }
        return upgrade&&old.supportsMods()?Change.UPGRADE:upgrade?Change.SWITCH:Change.SAME;
    }
    static Set<Loaders.Kind> loaders(Collection<Loaders.Choice> parts){
        Set<Loaders.Kind> kinds=EnumSet.noneOf(Loaders.Kind.class);
        for(Loaders.Choice c:parts)if(c.k.modrinth()!=null)kinds.add(c.k);
        return kinds;
    }
    public static String consequences(Profile old,String base,List<Loaders.Choice> next){
        Change change=change(old,base,next);
        if(change==Change.SAME)return Language.get("switch_same");
        if(change==Change.UPGRADE)return Language.get("switch_upgrade")+"\n"+Language.get("upgrade_warning");
        List<String> lines=new ArrayList<>();
        if(!old.base.equals(base))lines.add(Language.get("switch_mc"));
        Set<Loaders.Kind> from=loaders(old.parts),to=loaders(next);
        if(!from.isEmpty()&&to.isEmpty())lines.add(Language.get("switch_remove"));
        else if(from.isEmpty()&&!to.isEmpty())lines.add(Language.get("switch_add"));
        else if(!from.equals(to))lines.add(Language.get("switch_loader"));
        else if(!from.isEmpty()){
            boolean different=false;
            for(Loaders.Choice a:old.parts)for(Loaders.Choice b:next)
                if(from.contains(a.k)&&a.k==b.k&&!a.ver.equals(b.ver))different=true;
            if(different)lines.add(Language.get("switch_loader_version"));
            else if(old.base.equals(base))lines.add(Language.get("switch_components"));
        }else if(!next.isEmpty()||!old.parts.isEmpty())lines.add(Language.get("switch_standalone"));
        lines.add(Language.get("switch_warning"));
        return String.join("\n",lines);
    }
    // Compare numeric releases, including Forge branch suffixes and NeoForge beta builds.
    private static boolean newer(String previous,String next){
        String[] a=previous.split("[-+]",2),b=next.split("[-+]",2);
        try{
            int order=ModCheck.cmp(b[0],a[0]);
            if(order!=0)return order>0;
            return a.length==2&&a[1].matches("(?i)(alpha|beta|rc)\\d*")&&b.length==1;
        }catch(NumberFormatException unknown){return false;}
    }
    public Profiles(GameStore s){store=s;dir=new File(s.root,"catalog/profiles");}
    public File file(String key)throws IOException{return VerifiedFiles.child(dir,safe(key)+".json");}
    public Profile get(String key)throws Exception{return Profile.decode(key,new JSONObject(read(file(key))));}
    void publish(Profile p)throws Exception{save(file(p.key),p.encode().toString());}
    public void open()throws Exception{
        File done=new File(dir,"migrated");
        if(!done.exists()){
            for(String key:store.installed())if(!file(key).exists())publish(new Profile(key,key,key,"",Collections.emptyList()));
            save(done,"1");
        }
        File[] list=dir.listFiles();if(list==null)return;
        Arrays.sort(list,Comparator.comparingLong(File::lastModified).reversed());
        for(File f:list)if(f.getName().endsWith(".json")){
            String k=f.getName().substring(0,f.getName().length()-5);
            try{all.put(k,get(k));}catch(Exception e){throw new IOException(Language.get("msg_corrupt_instance_record")+k,e);}
        }
        // 重命名可能涉及多个账号的目录。若上次中断时实例记录仍指向旧名，就把已移动的目录回滚。
        File pending=new File(dir,"rename");
        if(pending.exists()){
            JSONObject op=new JSONObject(read(pending));Profile p=all.get(op.getString("id"));
            if(p!=null&&p.folder.equals(op.getString("old")))moveAll(name(op.getString("new")),p.folder);
            Files.delete(pending.toPath());
        }
    }
    static String name(String input)throws IOException{
        String s=Normalizer.normalize(input.trim(),Normalizer.Form.NFC);
        if(s.isEmpty()||s.startsWith(".")||s.endsWith(".")||s.matches(".*[\\\\/:*?\"<>|\\p{Cntrl}].*")||
            s.chars().anyMatch(Character::isISOControl)||s.getBytes(StandardCharsets.UTF_8).length>220)
            throw new IOException(Language.get("msg_folder_name_is_empty_too_long_or"));
        return s;
    }
    // Resolve Android's alias for the app root first. Reject links below that root.
    public static File gameDir(File home,String player,Profile p)throws IOException{
        if(!player.matches("(?i)[a-f0-9]{32}"))throw new IOException(Language.get("msg_invalid_file_path"));
        File dir=home.getCanonicalFile();
        // 实例配置由各账号共享，存档、模组和 options.txt 按玩家目录隔离。逐级检查路径，防止链接指向其他实例。
        for(String part:new String[]{"players",player,p.folder}){
            dir=new File(dir,part);
            if(Files.isSymbolicLink(dir.toPath())||!dir.equals(dir.getCanonicalFile()))
                throw new IOException(Language.get("msg_invalid_file_path"));
        }
        return dir;
    }
    List<File> parents(){
        List<File> dirs=new ArrayList<>();dirs.add(new File(store.root,"instances"));
        File[] players=new File(store.root,"players").listFiles();
        if(players!=null)for(File f:players)if(f.isDirectory()&&f.getName().matches("(?i)[a-f0-9]{32}"))dirs.add(f);
        return dirs;
    }
    boolean used(String folder){
        for(Profile p:all.values())if(folder.equalsIgnoreCase(p.folder))return true;
        for(File dir:parents())if(new File(dir,folder).exists())return true;
        return false;
    }
    public String available(String input,String auto)throws IOException{return available(input,auto,null);}
    String suggestion(Profile p)throws IOException{return available("",p.title(),p.folder);}
    private String available(String input,String auto,String current)throws IOException{
        boolean empty=input.trim().isEmpty();
        String first=name(empty?auto:input),s=first;
        for(int i=1;!s.equalsIgnoreCase(current)&&used(s);i++){
            if(!empty)throw new IOException(Language.get("msg_folder_name_already_in_use"));
            s=name(first+"-"+i);
        }
        return s;
    }
    void moveAll(String from,String to)throws Exception{
        for(File dir:parents()){
            File old=new File(dir,from),next=new File(dir,to);
            if(!old.exists())continue;
            if(!old.isDirectory()||Files.isSymbolicLink(old.toPath())||next.exists())throw new IOException(Language.get("msg_folder_conflict_existing_files_were_preserved"));
            Files.move(old.toPath(),next.toPath(),StandardCopyOption.ATOMIC_MOVE);
        }
    }
    public Profile rename(Profile old,String input)throws Exception{
        String folder=name(input);
        if(folder.equals(old.folder))return old;
        available(folder,"");
        Profile next=new Profile(old.key,folder,old.base,old.pack,old.parts,old.initialLanguage,old.extras);
        File op=new File(dir,"rename");
        save(op,new JSONObject().put("old",old.folder).put("new",folder).put("id",old.key).toString());
        try{moveAll(old.folder,folder);publish(next);}
        catch(Exception ex){moveAll(folder,old.folder);op.delete();throw ex;}
        op.delete();all.put(old.key,next);return next;
    }
    public Profile commit(Profile old,String name,String base,String pack,List<Loaders.Choice> parts)throws Exception{
        return commit(old,name,base,pack,parts,"");
    }
    public void delete(String key)throws Exception{
        Profile p=get(key);
        for(Profile other:all.values())if(!other.key.equals(key)&&p.folder.equalsIgnoreCase(other.folder))
            throw new IOException(Language.get("msg_folder_conflict_existing_files_were_preserved"));
        List<File> targets=new ArrayList<>();
        for(File parent:parents()){
            File base=store.root.getCanonicalFile();
            File expected=new File(base,store.root.toPath().relativize(parent.toPath()).toString());
            if(!expected.equals(parent.getCanonicalFile()))throw new IOException(Language.get("msg_invalid_file_path"));
            File folder=VerifiedFiles.child(expected,p.folder);
            if(!folder.getCanonicalFile().equals(folder.getAbsoluteFile().toPath().normalize().toFile())||
                    Files.isSymbolicLink(folder.toPath()))throw new IOException(Language.get("msg_invalid_file_path"));
            if(folder.exists())targets.add(folder);
        }
        for(File folder:targets){
            ModPack.remove(folder);
            if(folder.exists())throw new IOException(Language.get("deletefail14"));
        }
        org.mcpel.launcher.h2so4.game.TouchLayouts.forget(store.root,key);
        Files.delete(file(key).toPath());
        if(!p.pack.isEmpty()&&all.values().stream().noneMatch(q->!q.key.equals(key)&&p.pack.equals(q.pack))){
            File pack=VerifiedFiles.child(store.root,"packs/"+p.pack);
            if(!Files.isSymbolicLink(pack.getParentFile().toPath()))ModPack.remove(pack);
        }
    }
    void configure(String key,LaunchExtras extras)throws Exception{
        extras.validate();
        Profile p=get(key);
        Profile next=new Profile(p.key,p.folder,p.base,p.pack,p.parts,p.initialLanguage,extras);
        publish(next);all.put(key,next);
    }
    Profile commit(Profile old,String name,String base,String pack,List<Loaders.Choice> parts,String language)throws Exception{
        return install(old,name,base,pack,parts,language,null);
    }
    public Profile install(Profile old,String name,String base,String pack,List<Loaders.Choice> parts,String language,String player)throws Exception{
        String folder=old==null?available(name,Loaders.label(base,parts)):old.folder;
        Profile p=new Profile(old==null?UUID.randomUUID().toString():old.key,folder,base,pack,parts,
            old==null?language:old.initialLanguage,old==null?LaunchExtras.EMPTY:old.extras);
        File game=new File(store.root,"instances/"+folder);
        if(old==null){Files.createDirectories(game.getParentFile().toPath());Files.createDirectory(game.toPath());}
        try{
            if(player==null)publish(p);
            else{
                ActivePack active=new ActivePack(store.root,p);
                Change change=old==null?Change.SAME:change(old,base,parts);
                if(change==Change.SAME)active.stageMods(gameDir(store.root,player,p),()->publish(p));
                else{
                    // The profile is shared across accounts, but each has its own mods directory.
                    List<LocalContent> folders=new ArrayList<>();
                    folders.add(new LocalContent(this,old,player,true));
                    for(File parent:parents()){
                        String id=parent.getName();
                        if(id.equals(player)||id.equals("instances")||!new File(parent,folder).isDirectory())continue;
                        folders.add(new LocalContent(this,old,id,true));
                    }
                    active.stageSwitch(folders,p,change,()->publish(p));
                }
            }
        }catch(Exception ex){if(old==null)game.delete();throw ex;}
        if(player!=null)try{ExternalInstances.mark(gameDir(store.root,player,p),p);}
        catch(IOException ignored){} // Publishing succeeded. The next scan will retry the portable hint.
        return p;
    }
}
