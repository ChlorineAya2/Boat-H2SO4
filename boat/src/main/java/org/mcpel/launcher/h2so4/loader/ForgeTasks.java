package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.Sources;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.zip.*;
import java.util.regex.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.child;
final class ForgeTasks {
    final ModPack b;
    final File lib;
    final String base;
    ForgeTasks(ModPack b){this.b=b;lib=b.lib;base=b.base;}
    void libraries(ZipFile z,JSONArray list,boolean launch)throws Exception{
        if(list==null)return;
        for(int i=0;i<list.length();i++){
            JSONObject r=list.getJSONObject(i);String n=r.getString("name");
            if(!allowed(r)||n.startsWith("org.lwjgl")||n.contains("natives-")||!r.optBoolean("clientreq",true))continue;
            String path=maven(n);File f=child(lib,path);
            JSONObject d=r.optJSONObject("downloads"),a=d==null?null:d.optJSONObject("artifact");
            String hash=a==null?"":a.optString("sha1");
            if(!f.exists()){
                b.progress.show(Language.get("msg_download_401")+f.getName());
                if(z.getEntry("maven/"+path)!=null)b.unpack(z,"maven/"+path,f);
                else if(a!=null){
                    String url=a.optString("url");
                    if(url.isEmpty()){if(launch)b.add(f);continue;}
                    try{b.acquire(url,hash,f);}
                    catch(IOException first){
                        check(b.stop);
                        boolean verified=hash.matches("[a-fA-F0-9]{40}")&&
                            (url.equals(NF+path)||url.equals(FM+path))&&!f.exists();
                        if(Sources.mode!=2||!verified)throw failure(f,first);
                        try{
                            // Central publishes many of the installer dependencies with identical hashes.
                            if(path.startsWith("net/neoforged/")||path.startsWith("net/minecraftforge/"))
                                b.acquire(url,hash,f);
                            else b.acquire(CENTRAL+path,hash,f);
                        }catch(IOException retry){check(b.stop);retry.addSuppressed(first);throw failure(f,retry);}
                    }
                }else{
                    String root=r.optString("url",MC).replace("http://","https://").replace("https://files.minecraftforge.net/maven/",FM);
                    try{b.dep(n,root,"",false);}catch(FileNotFoundException e){b.dep(n,FM,"",false);}
                }
            }
            if(!matches(f,hash))throw new IOException(Language.get("msg_dependency_verification_failed")+n);
            if(launch)b.add(f);
        }
    }
    static IOException failure(File file,IOException cause){
        return new IOException(file.getName()+" · "+cause.getMessage(),cause);
    }
    void install(Choice c)throws Exception{
        File jar=b.net.download(c.url,c.hash,b.stop);
        try(ZipFile z=new ZipFile(jar)){
            JSONObject p=ModPack.json(z,"install_profile.json"),old=p.optJSONObject("install");
            if(!base.equals((old==null?p:old).getString("minecraft")))throw new IOException(Language.get("msg_installer_targets_another_game_version"));
            JSONObject v=old==null?ModPack.json(z,"version.json"):p.getJSONObject("versionInfo");
            if(old!=null)b.unpack(z,old.getString("filePath"),child(lib,maven(old.getString("path"))));
            libraries(z,p.optJSONArray("libraries"),false);
            libraries(z,v.getJSONArray("libraries"),true);
            b.main=v.getString("mainClass");
            JSONObject a=v.optJSONObject("arguments");
            if(a!=null){
                for(String key:new String[]{"game","jvm"}){
                    JSONArray args=a.optJSONArray(key);if(args==null)continue;
                    for(int i=0;i<args.length();i++)if(args.get(i) instanceof String){
                        String arg=args.getString(i).replace("$"+"{library_directory}",lib.toString()).replace("$"+"{classpath_separator}",File.pathSeparator)
                            .replace("$"+"{version_name}",base);
                        if(arg.startsWith("-DignoreList="))arg+=",session-entry,00-bridge";
                        (key.equals("game")?b.game:b.jvm).put(arg);
                    }
                }
            }else{
                Matcher m=Pattern.compile("--tweakClass\\s+([\\w.]+)").matcher(v.optString("minecraftArguments"));
                while(m.find())b.tweak(m.group(1));
            }
            JSONArray steps=p.optJSONArray("processors");
            if(steps!=null&&steps.length()>0)processors(jar,z,p,steps);
        }
    }
    String arg(String s,Map<String,String> vars)throws Exception{
        if(s.startsWith("[")&&s.endsWith("]"))return child(lib,maven(s.substring(1,s.length()-1))).toString();
        if(s.startsWith("'")&&s.endsWith("'"))return s.substring(1,s.length()-1);
        for(Map.Entry<String,String> e:vars.entrySet())s=s.replace("{"+e.getKey()+"}",e.getValue());
        if(s.contains("{"))throw new IOException(Language.get("msg_unknown_installer_argument")+s);
        return s;
    }
    void processors(File jar,ZipFile z,JSONObject p,JSONArray steps)throws Exception{
        Map<String,String> vars=new LinkedHashMap<>();vars.put("SIDE","client");vars.put("ROOT",b.dir.toString());
        vars.put("MINECRAFT_JAR",b.store.file(b.plan.client).toString());vars.put("INSTALLER",jar.toString());vars.put("LIBRARY_DIR",lib.toString());
        JSONObject data=p.getJSONObject("data");
        for(Iterator<String> it=data.keys();it.hasNext();){
            String k=it.next(),v=data.getJSONObject(k).optString("client","");
            if(v.startsWith("/")){
                File target=child(b.dir,v.substring(1));b.unpack(z,v.substring(1),target);v=target.toString();
            }else v=arg(v,vars);
            if(v.startsWith(lib.toString()+File.separator))Files.createDirectories(new File(v).getParentFile().toPath());
            vars.put(k,v);
        }
        for(int i=0;i<steps.length();i++){
            JSONObject r=steps.getJSONObject(i);
            if(r.has("sides")&&!r.getJSONArray("sides").toString().contains("\"client\""))continue;
            List<File> classpath=new ArrayList<>();classpath.add(child(lib,maven(r.getString("jar"))));
            JSONArray libs=r.getJSONArray("classpath"),args=r.getJSONArray("args");List<String> values=new ArrayList<>();
            for(int j=0;j<libs.length();j++)classpath.add(child(lib,maven(libs.getString(j))));
            for(int j=0;j<args.length();j++)values.add(arg(args.getString(j),vars));
            if(values.contains("DOWNLOAD_MOJMAPS")){
                JSONObject rec=new JSONObject(read(b.store.receipt(base)));Entry entry=new Entry(rec.getJSONObject("entry"));
                JSONObject map=new JSONObject(read(b.store.file(entry.meta))).getJSONObject("downloads").getJSONObject("client_mappings");
                b.acquire(map.getString("url"),map.getString("sha1"),new File(values.get(values.indexOf("--output")+1)));continue;
            }
            b.progress.show(Language.get("msg_patching_client")+(i+1)+" / "+steps.length()+"\n"+classpath.get(0).getName());
            b.runner.run(Math.max(b.javaLevel,17),classpath,null,values,b.stop);
            JSONObject out=r.optJSONObject("outputs");
            if(out!=null)for(Iterator<String> it=out.keys();it.hasNext();){
                String k=it.next(),hash=arg(out.getString(k),vars);
                if(!matches(new File(arg(k,vars)),hash))throw new IOException(Language.get("msg_patch_verification_failed")+k);
            }
        }
        if(vars.containsKey("PATCHED")&&!new File(vars.get("PATCHED")).isFile())throw new IOException(Language.get("msg_missing_patched_client"));
    }
}
