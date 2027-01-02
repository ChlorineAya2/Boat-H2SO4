package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.content.LocalContent;
import org.mcpel.launcher.h2so4.content.ModCheck;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.instance.Profiles;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.child;

public final class ActivePack {
    final File root;
    final JSONObject json;
    public final String main;
    public final int minimum;
    public ActivePack(File home,Profiles.Profile p)throws Exception{
        root=child(home,"packs/"+(p.pack.isEmpty()?"vanilla":p.pack));
        json=p.pack.isEmpty()?new JSONObject():new JSONObject(GameStore.read(new File(root,"pack.json")));
        if(!p.base.equals(json.optString("base",p.base)))throw new IOException(Language.get("msg_loader_and_game_versions_do_not_match"));
        main=json.optString("main","net.minecraft.client.main.Main");minimum=json.optInt("java",8);
    }
    public void append(String key,List<String> values)throws Exception{
        JSONArray a=json.optJSONArray(key);if(a==null)return;
        for(int i=0;i<a.length();i++){
            String s=a.getString(i);
            // Older profiles excluded the Android LWJGL implementation from Forge's module layer.
            if(key.equals("jvm")&&s.startsWith("-DignoreList="))s=s.replace(",lwjgl-glfw-classes","");
            values.add(key.equals("cp")?child(root,s).toString():s);
        }
    }
    // 1.20.1 的安卓桥使用 LWJGL 3.3.3-snapshot。沿用 FCL 的 Sodium 兼容参数，
    // 仅处理已确认的版本组合，保留玩家显式设置，不替换桥接库或修改模组 JAR。
    public static boolean sodiumCompatibility(List<String> args,String base,boolean enabled){
        if(!enabled||!"1.20.1".equals(base))return false;
        String key="-Dsodium.checks.issue2561";
        for(String arg:args)if(arg.equals(key)||arg.startsWith(key+"="))return false;
        args.add(key+"=false");
        return true;
    }
    public void verify()throws Exception{
        for(String key:new String[]{"hashes","mods"}){
            JSONObject a=json.optJSONObject(key);if(a==null)continue;
            for(Iterator<String> it=a.keys();it.hasNext();){
                String s=it.next();File f=child(root,(key.equals("mods")?"mods/":"")+s);
                if(!VerifiedFiles.valid(f,a.getString(s)))throw new IOException(Language.get("msg_damaged_component")+f.getName());
            }
        }
    }
    // The pack is shared, but removing a managed mod applies to only this player.
    public static boolean hasManagedMods(Profiles.Profile p){
        for(Loaders.Choice c:p.parts)if(Loaders.asMod(c.k,p.parts))return true;
        return false;
    }
    public static List<Loaders.Choice> visibleParts(File home,Profiles.Profile p,String player)throws Exception{
        List<Loaders.Choice> result=null;
        JSONObject removedMods=null,mods=null;
        for(Loaders.Choice c:p.parts){
            if(!Loaders.asMod(c.k,p.parts))continue;
            if(removedMods==null){
                File removed=LocalContent.target(Profiles.gameDir(home,player,p),".boat-removed.json");
                if(!removed.isFile())break;
                removedMods=new JSONObject(GameStore.read(removed));
            }
            String name=c.file(p.base);
            String hash=removedMods.optString(name,"");
            if(hash.isEmpty())continue;
            if(mods==null)mods=new ActivePack(home,p).json.optJSONObject("mods");
            if(mods==null)break;
            if(hash.equals(mods.optString(name))){
                if(result==null)result=new ArrayList<>(p.parts);
                result.remove(c);
            }
        }
        return result==null?p.parts:result;
    }
    public void stageMods(File game)throws Exception{stageMods(game,null);}
    public interface Publish {void run()throws Exception;}
    // Keep old managed files, including disabled ones, until the profile has been written.
    private static final class Changes {
        final Map<File,File> backups=new LinkedHashMap<>();
        final List<File> created=new ArrayList<>();
        final Map<File,File> disabled=new LinkedHashMap<>();
        void disable(File on)throws IOException{
            LocalContent.check();
            File folder=on.getParentFile();
            String name=on.getName();
            File off=LocalContent.target(folder,name+LocalContent.OFF);
            if(off.exists())throw new IOException(Language.get("local_duplicate")+off.getName());
            Files.move(on.toPath(),off.toPath());
            disabled.put(off,on);
        }
        void preserve(File f,boolean move)throws IOException{
            if(!f.exists()){created.add(f);return;}
            File backup=File.createTempFile(".boat-", ".bak",f.getParentFile());
            try{
                if(move)Files.move(f.toPath(),backup.toPath(),StandardCopyOption.REPLACE_EXISTING);
                else Files.copy(f.toPath(),backup.toPath(),StandardCopyOption.REPLACE_EXISTING);
                backups.put(f,backup);
            }catch(IOException e){backup.delete();throw e;}
        }
        void rollback(Exception failure){
            for(Map.Entry<File,File> e:disabled.entrySet())try{
                Files.move(e.getKey().toPath(),e.getValue().toPath());
            }catch(IOException err){failure.addSuppressed(err);}
            for(File f:created)try{Files.deleteIfExists(f.toPath());}catch(IOException e){failure.addSuppressed(e);}
            for(Map.Entry<File,File> e:backups.entrySet())try{
                Files.move(e.getValue().toPath(),e.getKey().toPath(),StandardCopyOption.REPLACE_EXISTING);
            }catch(IOException err){failure.addSuppressed(err);}
        }
    }
    public void stageMods(File game,Publish publish)throws Exception{
        transact(changes->applyMods(game,publish!=null,false,changes),publish);
    }
    public void stageSwitch(List<LocalContent> folders,Profiles.Profile next,Profiles.Change change,Publish publish)throws Exception{
        transact(changes->{
            // 切换版本或加载器时禁用全部模组。兼容升级只禁用明确不兼容的模组，各账号目录分别处理。
            boolean reset=change==Profiles.Change.SWITCH;
            for(LocalContent local:folders){
                LocalContent.check();
                applyMods(local.game,local==folders.get(0),reset,changes);
                if(reset)disableAll(local.dir,changes,true);
                else{
                    ModCheck check=new ModCheck(next,local,local.list());
                    for(ModCheck.Info info:check.mods)
                        if(!info.item.disabled&&info.incompatible)changes.disable(info.item.file);
                }
            }
        },publish);
    }
    private static void disableAll(File dir,Changes changes,boolean includeVersions)throws IOException{
        if(!dir.exists())return;
        File[] files=dir.listFiles();
        if(files==null)throw LocalContent.invalid();
        for(File f:files){
            String name=f.getName().toLowerCase(Locale.ROOT);
            if(Files.isSymbolicLink(f.toPath()))continue;
            if(f.isFile()&&(name.endsWith(".jar")||name.endsWith(".litemod")))changes.disable(f);
            // Older versions of Forge also scan mods/<minecraft version>/.
            else if(includeVersions&&f.isDirectory()&&name.matches("[0-9]+([.][0-9]+)+"))disableAll(f,changes,false);
        }
    }
    private interface Stage {void run(Changes changes)throws Exception;}
    private static void transact(Stage stage,Publish publish)throws Exception{
        Changes changes=new Changes();
        try{
            // 先暂存模组变更，再提交实例配置。任一步失败都要回滚，避免旧配置配上新模组。
            stage.run(changes);
            LocalContent.check();
            if(publish!=null)publish.run();
        }catch(Exception failure){
            changes.rollback(failure);throw failure;
        }
        for(File backup:changes.backups.values())backup.delete();
    }
    private void applyMods(File game,boolean explicit,boolean keepPrevious,Changes changes)throws Exception{
        // 分别记录启动器管理的文件和玩家主动删除的版本，避免普通启动把玩家删除的同一份模组装回来。
        File record=LocalContent.target(game,".boat-mods.json");
        File removed=LocalContent.target(game,".boat-removed.json");
        JSONObject old=record.exists()?new JSONObject(GameStore.read(record)):new JSONObject();
        JSONObject skipped=removed.exists()?new JSONObject(GameStore.read(removed)):new JSONObject();
        JSONObject need=json.optJSONObject("mods");if(need==null)need=new JSONObject();
        if(need.length()==0&&old.length()==0&&skipped.length()==0)return;
        File folder=LocalContent.directory(game,"mods");
        Files.createDirectories(folder.toPath());
        JSONObject owned=new JSONObject(),remaining=new JSONObject();
        for(Iterator<String> it=need.keys();it.hasNext();){
            String n=it.next(),hash=need.getString(n);
            File on=LocalContent.target(folder,n),off=LocalContent.target(folder,n+LocalContent.OFF);
            File existing=on.exists()?on:off;
            if(!explicit&&hash.equals(skipped.optString(n))&&(!existing.exists()||!VerifiedFiles.valid(existing,hash))){
                remaining.put(n,hash);
                continue;
            }
            if(existing.exists()&&(on.exists()&&off.exists()||!VerifiedFiles.valid(existing,hash)))
                throw new IOException(Language.get("msg_a_mod_with_this_name_already_exists")+n);
        }
        // On a version switch, leave retired components as disabled files for the player.
        if(!keepPrevious)for(Iterator<String> it=old.keys();it.hasNext();){
            String n=it.next();
            if(!need.has(n))for(String suffix:new String[]{"",LocalContent.OFF}){
                File f=LocalContent.target(folder,n+suffix);
                if(f.exists()&&VerifiedFiles.valid(f,old.getString(n)))changes.preserve(f,true);
            }
        }
        for(Iterator<String> it=need.keys();it.hasNext();){
            String n=it.next(),hash=need.getString(n);
            if(remaining.has(n))continue;
            File on=LocalContent.target(folder,n);
            if(on.exists()||LocalContent.target(folder,n+LocalContent.OFF).exists()){
                // A byte-identical reimport after removal restores the same managed component.
                if(hash.equals(old.optString(n))||hash.equals(skipped.optString(n)))owned.put(n,hash);
                continue;
            }
            try(InputStream in=new FileInputStream(child(root,"mods/"+n))){
                VerifiedFiles.install(in,on,hash,VerifiedFiles.ACTIVE);
                changes.created.add(on);owned.put(n,hash);
            }
        }
        if(!old.toString().equals(owned.toString())){
            changes.preserve(record,false);GameStore.save(record,owned.toString());
        }
        if(!remaining.toString().equals(skipped.toString())){
            changes.preserve(removed,false);GameStore.save(removed,remaining.toString());
        }
    }
    // Forge 1.7.10's threaded splash leaves GL4ES without a valid framebuffer
    // when Minecraft creates LoadingScreenRenderer. Keep in-game FBOs enabled.
    public static void prepareLegacySplash(File game,Profiles.Profile p,int renderer)throws IOException{
        if(renderer!=0||!"1.7.10".equals(p.base)||p.parts.stream().noneMatch(c->c.k==Loaders.Kind.FORGE))return;
        File config=LocalContent.target(game,"config");
        Files.createDirectories(config.toPath());
        Path file=LocalContent.target(config,"splash.properties").toPath();
        if(Files.exists(file)){
            Properties splash=new Properties();
            try(InputStream in=Files.newInputStream(file)){splash.load(in);}
            if(!Boolean.parseBoolean(splash.getProperty("enabled","true")))return;
        }
        // Properties.load uses the last value. Preserve custom colors, comments and encoding.
        Files.write(file,"\nenabled=false\n".getBytes(java.nio.charset.StandardCharsets.US_ASCII),
            StandardOpenOption.CREATE,StandardOpenOption.APPEND);
    }
    public void stage(File game)throws Exception{
        stageMods(game);
        JSONObject hashes=json.optJSONObject("hashes");
        if(hashes!=null)for(Iterator<String> it=hashes.keys();it.hasNext();){
            String key=it.next();if(!key.startsWith("assets/"))continue;
            String n=key.substring(7,key.length()-45)+".jar";
            File target=child(game,"labymod-neo/assets/"+n);
            if(!VerifiedFiles.valid(target,hashes.getString(key)))try(InputStream in=new FileInputStream(child(root,key))){
                VerifiedFiles.install(in,target,hashes.getString(key),VerifiedFiles.ACTIVE);
            }
        }
    }
}
