package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.content.ModCheck;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.download.GameStore;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;
import java.util.regex.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.child;

public final class ModPack {
    interface Runner {void run(int jdk,List<File> cp,String main,List<String> args,BooleanSupplier stop)throws Exception;}
    final GameStore store;final Loaders net;final Plan plan;
    final File dir,lib;final String id,base;
    final BooleanSupplier stop;final Progress progress;final Runner runner;
    final JSONObject desc=new JSONObject(),hashes=new JSONObject(),mods=new JSONObject();
    final JSONArray cp=new JSONArray(),jvm=new JSONArray(),game=new JSONArray();
    final Set<String> added=new HashSet<>();
    String main="net.minecraft.client.main.Main";int javaLevel;
    ModPack(GameStore s,Plan p,BooleanSupplier stop,Progress progress,Runner runner)throws Exception{
        store=s;plan=p;this.stop=stop;this.progress=progress;this.runner=runner;
        base=p.spec.id;javaLevel=p.spec.java;net=new Loaders(s.root);
        id=UUID.randomUUID().toString();dir=child(s.root,"packs/"+id);lib=new File(dir,"libraries");
        Files.createDirectories(lib.toPath());
    }
    public static String install(GameStore s,Plan p,List<Choice> parts,BooleanSupplier stop,Progress progress,Runner runner)throws Exception{
        if(parts.isEmpty())return "";
        String why=conflict(p.spec.id,parts);if(why!=null)throw new IOException(why);
        ModPack pack=new ModPack(s,p,stop,progress,runner);
        try{pack.build(parts);return pack.id;}catch(Exception e){remove(pack.dir);throw e;}
    }
    public static void remove(File file){
        if(!Files.isSymbolicLink(file.toPath())){File[] files=file.listFiles();if(files!=null)for(File f:files)remove(f);}
        file.delete();
    }
    String relative(File f){return dir.toPath().relativize(f.toPath()).toString().replace(File.separatorChar,'/');}
    void add(File f)throws Exception{if(added.add(relative(f)))cp.put(relative(f));}
    void tweak(String name){main="net.minecraft.launchwrapper.Launch";game.put("--tweakClass").put(name);}
    static JSONObject json(ZipFile z,String path)throws Exception{
        ZipEntry e=z.getEntry(path);if(e==null)throw new IOException(Language.get("msg_missing_installer_entry")+path);
        ByteArrayOutputStream b=new ByteArrayOutputStream();
        try(InputStream in=z.getInputStream(e)){copy(in,b,8388608,()->false);}
        return new JSONObject(b.toString("UTF-8"));
    }
    void unpack(ZipFile z,String path,File dest)throws Exception{
        ZipEntry e=z.getEntry(path);if(e==null)throw new IOException(Language.get("msg_missing")+path);
        Files.createDirectories(dest.getParentFile().toPath());
        try(InputStream in=z.getInputStream(e);OutputStream out=new FileOutputStream(dest)){copy(in,out,268435456,stop);}
    }
    File acquire(String url,String hash,File dest)throws Exception{
        check(stop);progress.show(Language.get("msg_download_401")+dest.getName());
        File src=net.download(url,hash,stop);
        Files.createDirectories(dest.getParentFile().toPath());
        if(!dest.exists())Files.copy(src.toPath(),dest.toPath());
        if(dest.getName().endsWith(".jar"))try(ZipFile z=new ZipFile(dest)){if(z.size()==0)throw new IOException(Language.get("msg_empty_jar"));}
        return dest;
    }
    File dep(String name,String repo,String hash,boolean launch)throws Exception{
        String path=maven(name);File f=child(lib,path);
        if(!f.exists()){
            try{acquire(repo+path,hash,f);}
            catch(FileNotFoundException ex){
                if(repo.equals(MC)||repo.equals(FM))acquire(CENTRAL+path,hash,f);else throw ex;
            }
        }
        if(launch)add(f);return f;
    }
    static void checkApi(File api,String loader,VersionSpec spec)throws Exception{
        try(ZipFile zip=new ZipFile(api)){
            JSONObject meta=json(zip,"fabric.mod.json");
            if(!"fabric-api".equals(meta.optString("id"))&&!"fabric".equals(meta.optString("id")))
                throw new IOException(Language.get("msg_invalid_fabric_api_archive"));
            // Fabric API is a container. Loader discovery fails if an advertised module is missing.
            JSONArray jars=meta.optJSONArray("jars");
            if(jars!=null)for(int i=0;i<jars.length();i++){
                JSONObject module=jars.optJSONObject(i);
                String path=module==null?jars.optString(i):module.optString("file");
                ZipEntry nested=zip.getEntry(path);
                if(nested==null||nested.isDirectory()||nested.getSize()<=0)
                    throw new IOException(Language.get("msg_invalid_fabric_api_archive")+" · "+path);
            }
            JSONObject deps=meta.optJSONObject("depends");
            if(deps==null)return;
            String required=ModCheck.alternatives(deps.opt("fabricloader"));
            if(!ModCheck.matches(loader,required))
                throw new IOException("Fabric API · Fabric Loader "+required+" ("+loader+")");
            String game=ModCheck.alternatives(deps.opt("minecraft"));
            if(spec.id.matches("[0-9]+(?:\\.[0-9]+)+")&&!ModCheck.matches(spec.id,game))
                throw new IOException("Fabric API · Minecraft "+game+" ("+spec.id+")");
            String java=ModCheck.alternatives(deps.opt("java"));
            for(int jdk:VersionSpec.JAVA)if(jdk>=spec.java&&ModCheck.matches(Integer.toString(jdk),java))return;
            throw new IOException("Fabric API · Java "+java);
        }
    }
    void installMod(Choice choice,String fabric)throws Exception{
        File mod=acquire(choice.url,choice.hash,child(dir,"mods/"+choice.file(base)));
        if(choice.k==API)checkApi(mod,fabric,plan.spec);
        else if(choice.k==OPTI){
            JarImport jar=JarImport.identify(mod);
            if(jar.kind!=OPTI||!base.equals(jar.mc)||!choice.ver.equals(jar.version))
                throw new IOException(Language.get("msg_jar_does_not_match_a_published_release"));
        }
        mods.put(mod.getName(),digest(mod,"SHA-256"));
    }
    void build(List<Choice> parts)throws Exception{
        boolean forge=false;
        String fabric="";
        for(Choice c:parts)if(c.k==FORGE)forge=true;else if(c.k==FABRIC)fabric=c.ver;
        for(Choice c:parts){
            check(stop);progress.show(Language.get("msg_install_293")+c.label());
            // 先判断组件在当前组合中是否作为普通模组安装，避免给已有加载器的实例再设置一个启动入口。
            if(asMod(c.k,parts)){installMod(c,fabric);continue;}
            switch(c.k){
            case FABRIC:case LEGACY:case QUILT:knot(c);break;
            case FORGE:case NEO:new ForgeTasks(this).install(c);break;
            case LITE:
                dep("net.minecraft:launchwrapper:1.12",MC,"",true);
                if(!forge)dep("org.ow2.asm:asm-all:5.2",CENTRAL,"",true);
                add(acquire(c.url,c.hash,new File(lib,c.file(base))));tweak("com.mumfrey.liteloader.launch.LiteLoaderTweaker");break;
            case LABY:laby(c);break;
            case OPTI:optifine(c);break;
            }
        }
        index(lib);
        for(int i=0;i<cp.length();i++)if(!hashes.has(cp.getString(i)))throw new IOException(Language.get("msg_missing_component")+cp.getString(i));
        // 把入口、类路径、启动参数和文件摘要一起保存。游戏启动时由 ActivePack 读取这份配置。
        desc.put("main",main).put("java",javaLevel).put("cp",cp).put("jvm",jvm).put("game",game)
            .put("hashes",hashes).put("mods",mods).put("base",base);
        check(stop);save(new File(dir,"pack.json"),desc.toString());
    }
    void index(File folder)throws Exception{
        File[] files=folder.listFiles();if(files==null)return;
        for(File f:files){check(stop);if(f.isDirectory())index(f);else if(f.getName().endsWith(".jar"))hashes.put(relative(f),digest(f,"SHA-256"));}
    }
    void knot(Choice c)throws Exception{
        JSONObject r=c.row,meta=r.getJSONObject("launcherMeta");Object entry=meta.get("mainClass");
        main=entry instanceof String?(String)entry:((JSONObject)entry).getString("client");
        if(!main.matches("(net\\.fabricmc|org\\.quiltmc)\\.loader\\.(impl\\.)?launch\\.knot\\.KnotClient"))throw new IOException(Language.get("msg_unsupported_loader_entry_point"));
        JSONObject libs=meta.getJSONObject("libraries");
        for(String part:new String[]{"common","client"}){
            JSONArray a=libs.optJSONArray(part);if(a==null)continue;
            for(int i=0;i<a.length();i++){
                JSONObject item=a.getJSONObject(i);dep(item.getString("name"),item.optString("url",FA),item.optString("sha1"),true);
            }
        }
        JSONObject intermediary=r.optJSONObject("intermediary");
        if(intermediary!=null&&!intermediary.optString("maven").isEmpty())
            dep(intermediary.getString("maven"),c.k==LEGACY?LG:FA,"",true);
        JSONObject loader=r.getJSONObject("loader");
        add(acquire(c.url,c.hash,child(lib,maven(loader.getString("maven")))));
    }
    void laby(Choice c)throws Exception{
        String ref=safe(c.row.getString("commitReference"));
        JSONObject profile=new JSONObject(net.data(LA+"download/manifest/labymod4/production/"+base+"/"+ref+".json",stop));
        if(!base.equals(profile.getString("_minecraftVersion")))throw new IOException(Language.get("msg_labymod_version_mismatch"));
        javaLevel=Math.max(javaLevel,profile.getJSONObject("javaVersion").getInt("majorVersion"));
        JSONArray libs=new JSONObject(net.data(LA+"libraries/production.json",stop)).getJSONArray("libraries");
        for(int i=0;i<libs.length();i++){
            JSONObject r=libs.getJSONObject(i);String n=r.getString("name"),v=r.optString("minecraftVersion","all");
            if(!v.equals("all")&&!v.equals(base)||n.startsWith("org.lwjgl")||n.contains("natives-"))continue;
            add(acquire(r.getString("url"),r.optString("sha1"),child(lib,maven(n))));
        }
        add(acquire(c.url,c.hash,new File(lib,"LabyMod-4.jar")));
        main=profile.getString("mainClass");
        jvm.put("-Dnet.labymod.running-version="+base).put("--add-opens=java.base/java.net=ALL-UNNAMED");
        game.put("--dummyMinecraftClass").put("net.minecraft.client.main.Main");
        JSONObject assets=c.row.getJSONObject("assets");
        for(Iterator<String> it=assets.keys();it.hasNext();){
            String key=safe(it.next()),sha=assets.getString(key);
            File f=acquire(LA+"download/assets/labymod4/production/"+ref+"/"+key+"/"+sha+".jar",sha,new File(dir,"assets/"+key+"-"+sha+".jar"));
            hashes.put(relative(f),digest(f,"SHA-256"));
        }
    }
    void optifine(Choice c)throws Exception{
        File installer=net.download(c.url,c.hash,stop),target=new File(lib,c.file(base));
        try(ZipFile z=new ZipFile(installer)){
            String wrapper=null;
            for(Enumeration<? extends ZipEntry> it=z.entries();it.hasMoreElements();){
                String s=it.nextElement().getName();if(s.matches("launchwrapper[-.\\w]*\\.jar"))wrapper=s;
            }
            if(wrapper==null)dep("net.minecraft:launchwrapper:1.12",MC,"",true);
            else{File f=new File(lib,wrapper);unpack(z,wrapper,f);add(f);}
            if(z.getEntry("optifine/Patcher.class")!=null){
                progress.show(Language.get("msg_applying_optifine_client_patch"));
                runner.run(javaLevel,Collections.singletonList(installer),"optifine.Patcher",
                    Arrays.asList(store.file(plan.client).toString(),installer.toString(),target.toString()),stop);
            }else Files.copy(installer.toPath(),target.toPath());
        }
        try(ZipFile z=new ZipFile(target)){if(z.getEntry("optifine/OptiFineTweaker.class")==null)throw new IOException(Language.get("msg_incomplete_optifine_patch"));}
        add(target);tweak("optifine.OptiFineTweaker");
    }
}
