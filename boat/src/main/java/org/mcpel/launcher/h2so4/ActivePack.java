package org.mcpel.launcher.h2so4;
import java.io.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.VerifiedFiles.child;

final class ActivePack {
    final File root;
    final JSONObject json;
    final String main;
    final int minimum;
    ActivePack(File home,Profiles.Profile p)throws Exception{
        root=child(home,"packs/"+(p.pack.isEmpty()?"vanilla":p.pack));
        json=p.pack.isEmpty()?new JSONObject():new JSONObject(GameStore.read(new File(root,"pack.json")));
        if(!p.base.equals(json.optString("base",p.base)))throw new IOException(Language.get("msg_loader_and_game_versions_do_not_match"));
        main=json.optString("main","net.minecraft.client.main.Main");minimum=json.optInt("java",8);
    }
    void append(String key,List<String> values)throws Exception{
        JSONArray a=json.optJSONArray(key);if(a==null)return;
        for(int i=0;i<a.length();i++){
            String s=a.getString(i);
            // Older profiles excluded the Android LWJGL implementation from Forge's module layer.
            if(key.equals("jvm")&&s.startsWith("-DignoreList="))s=s.replace(",lwjgl-glfw-classes","");
            values.add(key.equals("cp")?child(root,s).toString():s);
        }
    }
    void verify()throws Exception{
        for(String key:new String[]{"hashes","mods"}){
            JSONObject a=json.optJSONObject(key);if(a==null)continue;
            for(Iterator<String> it=a.keys();it.hasNext();){
                String s=it.next();File f=child(root,(key.equals("mods")?"mods/":"")+s);
                if(!VerifiedFiles.valid(f,a.getString(s)))throw new IOException(Language.get("msg_damaged_component")+f.getName());
            }
        }
    }
    // The pack is shared, but removing a managed mod applies to only this player.
    static List<Loaders.Choice> visibleParts(File home,Profiles.Profile p,String player)throws Exception{
        List<Loaders.Choice> result=null;
        for(Loaders.Choice c:p.parts){
            if(!Loaders.asMod(c.k,p.parts))continue;
            File removed=LocalContent.target(Profiles.gameDir(home,player,p),".boat-removed.json");
            if(!removed.isFile())break;
            String name=c.file(p.base);
            String hash=new JSONObject(GameStore.read(removed)).optString(name,"");
            if(hash.isEmpty())continue;
            JSONObject mods=new ActivePack(home,p).json.optJSONObject("mods");
            if(mods!=null&&hash.equals(mods.optString(name))){
                if(result==null)result=new ArrayList<>(p.parts);
                result.remove(c);
            }
        }
        return result==null?p.parts:result;
    }
    void stageMods(File game)throws Exception{stageMods(game,null);}
    interface Publish {void run()throws Exception;}
    // Keep old managed files, including disabled ones, until the profile has been written.
    private static final class Changes {
        final Map<File,File> backups=new LinkedHashMap<>();
        final List<File> created=new ArrayList<>();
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
            for(File f:created)try{Files.deleteIfExists(f.toPath());}catch(IOException e){failure.addSuppressed(e);}
            for(Map.Entry<File,File> e:backups.entrySet())try{
                Files.move(e.getValue().toPath(),e.getKey().toPath(),StandardCopyOption.REPLACE_EXISTING);
            }catch(IOException err){failure.addSuppressed(err);}
        }
    }
    void stageMods(File game,Publish publish)throws Exception{
        Changes changes=new Changes();
        try{
            applyMods(game,publish!=null,changes);
            if(publish!=null)publish.run();
        }catch(Exception failure){
            changes.rollback(failure);throw failure;
        }
        for(File backup:changes.backups.values())backup.delete();
    }
    private void applyMods(File game,boolean explicit,Changes changes)throws Exception{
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
        for(Iterator<String> it=old.keys();it.hasNext();){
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
    void stage(File game)throws Exception{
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
