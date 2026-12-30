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
    // Never replace a player's own file or delete a modified managed JAR.
    void stage(File game)throws Exception{
        File record=new File(game,".boat-mods.json");
        JSONObject old=record.exists()?new JSONObject(GameStore.read(record)):new JSONObject();
        JSONObject need=json.optJSONObject("mods");if(need==null)need=new JSONObject();
        JSONObject owned=new JSONObject();
        File folder=new File(game,"mods");
        if(need.length()>0||old.length()>0){
            Files.createDirectories(folder.toPath());
            for(Iterator<String> it=need.keys();it.hasNext();){
                String n=it.next();File target=child(folder,n);
                if(target.exists()&&!VerifiedFiles.valid(target,need.getString(n)))throw new IOException(Language.get("msg_a_mod_with_this_name_already_exists")+n);
            }
            for(Iterator<String> it=old.keys();it.hasNext();){
                String n=it.next();File f=child(folder,n);
                if(!need.has(n)&&f.exists()&&VerifiedFiles.valid(f,old.getString(n)))Files.delete(f.toPath());
            }
            for(Iterator<String> it=need.keys();it.hasNext();){
                String n=it.next();File target=child(folder,n);
                if(target.exists()){
                    if(need.getString(n).equals(old.optString(n)))owned.put(n,need.getString(n));
                    continue;
                }
                try(InputStream in=new FileInputStream(child(root,"mods/"+n))){
                    VerifiedFiles.install(in,target,need.getString(n),VerifiedFiles.ACTIVE);
                    owned.put(n,need.getString(n));
                }
            }
            GameStore.save(record,owned.toString());
        }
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
