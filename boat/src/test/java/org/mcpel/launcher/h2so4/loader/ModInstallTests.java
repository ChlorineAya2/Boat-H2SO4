package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.content.LocalContent;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.instance.Profiles;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.jar.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.loader.ComponentTests.*;

public final class ModInstallTests {
    static final String MC="1.7.10", A="aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa", B="bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb";
    static Choice forge(String v)throws Exception{
        return parse(FORGE,MC,"<version>"+MC+"-"+v+"</version>").get(0);
    }
    static Choice opt(String mc,String patch,String req)throws Exception{
        JSONObject row=new JSONObject().put("mcversion",mc).put("type","HD_U").put("patch",patch).put("forge",req);
        return parse(OPTI,mc,new JSONArray().put(row).toString()).get(0);
    }
    static void pairs()throws Exception{
        Choice f=forge("10.13.4.1614-1.7.10"),o=opt(MC,"E7","Forge #1614");
        check(o.forge.equals("#1614")&&f.url.endsWith("1614-1.7.10-installer.jar"));
        check(conflict(MC,List.of(f,o))==null&&conflict(MC,List.of(o,f))==null);
        check(asMod(OPTI,List.of(f,o))&&!asMod(OPTI,List.of(o))&&asMod(API,List.of()));
        check(conflict(MC,List.of(f,new Choice(o.json().put("forge",""))))==null);
        for(String invalid:new String[]{"Forge N/A","",null,"Forge #614","Forge #16140","Forge 10.12.4.1614","not 10.13.4.1614"})
            check(conflict(MC,List.of(f,opt(MC,"E7",invalid)))!=null);
        check(conflict(MC,List.of(forge("10.13.4.1566-1.7.10"),o))!=null);
        check(conflict("1.12.2",List.of(f,o))!=null);
        check(conflict("1.12.2",List.of(opt("1.12.2","G5","Forge #2847"),new Choice(FORGE,"14.23.5.2847","","","",null)))==null);
        Choice i=opt("1.20.1","I6","Forge 47.2.18"),modern=new Choice(FORGE,"47.2.18","","","",null);
        check(conflict("1.20.1",List.of(i,modern))==null&&warning("1.20.1",List.of(i,modern))!=null);
        check(conflict("1.20.1",List.of(i,new Choice(FORGE,"47.2.19","","","",null)))!=null);
        check(conflict(MC,List.of(o,new Choice(FABRIC,"0.15.1","","","",null)))!=null);
    }
    static void fixtures(File forge,File opt)throws Exception{
        JSONObject old=new JSONObject().put("minecraft",MC).put("path","net.minecraftforge:forge:1.7.10-10.13.4.1614-1.7.10").put("filePath","forge.jar");
        JSONObject v=new JSONObject().put("libraries",new JSONArray().put(new JSONObject().put("name",old.getString("path"))))
            .put("mainClass","net.minecraft.launchwrapper.Launch").put("minecraftArguments","--tweakClass cpw.mods.fml.common.launcher.FMLTweaker");
        try(JarOutputStream out=new JarOutputStream(new FileOutputStream(forge))){
            entry(out,"install_profile.json",new JSONObject().put("install",old).put("versionInfo",v).toString());
            entry(out,"forge.jar","test");
        }
        try(JarOutputStream out=new JarOutputStream(new FileOutputStream(opt))){
            entry(out,"optifine/OptiFineTweaker.class","test");entry(out,"Config.class","OptiFine_1.7.10_HD_U_E7");
        }
    }
    static void install(File home,File samples)throws Exception{
        GameStore store=new GameStore(home,null);
        GameStore.Plan plan=new GameStore.Plan();plan.spec=VersionSpec.ALL[0];
        Choice f=forge("10.13.4.1614-1.7.10"),o=opt(MC,"E7","Forge #1614");
        File cache=new Loaders(home).cache;cache.mkdirs();
        File installer=new File(cache,key(f.url)+".bin"),mod=new File(cache,key(o.url)+".bin");
        if(samples==null)fixtures(installer,mod);
        else{
            for(File dep:new File(samples,"test1614/catalog/loader-cache").listFiles())
                Files.copy(dep.toPath(),new File(cache,dep.getName()).toPath());
            Files.copy(new File(samples,"forge1614.jar").toPath(),installer.toPath());
            Files.copy(new File(samples,"of-E7.jar").toPath(),mod.toPath());
            String xml=GameStore.read(new File(samples,"forge-list.xml"));
            for(String mc:List.of(MC,"1.8.9","1.12.2","1.16.5","1.20.1","1.21.1")){
                List<Choice> fs=parse(FORGE,mc,xml),os=parse(OPTI,mc,GameStore.read(new File(samples,"of-"+mc+".json")));
                int matched=0;
                for(Choice c:os)for(Choice build:fs)if(conflict(mc,List.of(c,build))==null){matched++;break;}
                System.out.println(mc+" matched "+matched+"/"+os.size());check(matched>0);
                if(mc.equals(MC))check(matched==os.size());
            }
            check(JarImport.identify(new File(samples,"of-I6.jar")).version.equals("HD_U_I6"));
        }
        check(JarImport.identify(installer).version.equals(f.ver)&&JarImport.identify(mod).version.equals(o.ver));
        List<Choice> parts=List.of(f,o);
        try{ModPack.install(store,plan,List.of(forge("10.13.4.1566"),o),()->false,x->{},null);throw new AssertionError();}
        catch(IOException expected){check(!new File(home,"packs").exists());}
        String pack=ModPack.install(store,plan,parts,()->false,x->{},null);
        Profiles db=new Profiles(store);
        Profiles.Profile p=db.install(null,"Demo",MC,pack,parts,"",A);db.all.put(p.key,p);
        ActivePack active=new ActivePack(home,p);active.verify();
        check(active.json.getJSONArray("game").toString().contains("FMLTweaker"));
        LocalContent content=new LocalContent(db,p,A,true);
        File splash=new File(content.game,"config/splash.properties");
        ActivePack.prepareLegacySplash(content.game,p,1);
        check(!splash.exists());
        ActivePack.prepareLegacySplash(content.game,p,0);
        check(GameStore.read(splash).trim().equals("enabled=false"));
        GameStore.save(splash,"# custom\nrotate=true\nenabled=true");
        ActivePack.prepareLegacySplash(content.game,p,0);
        String patched=GameStore.read(splash);
        check(patched.equals("# custom\nrotate=true\nenabled=true\nenabled=false\n"));
        ActivePack.prepareLegacySplash(content.game,p,0);
        check(GameStore.read(splash).equals(patched));
        check(content.list().size()==1&&content.list().get(0).name.equals(o.file(MC)));
        check(VerifiedFiles.valid(content.list().get(0).file,digest(mod,"SHA-256")));
        content.toggle(content.list().get(0));active.stageMods(content.game);
        check(content.list().get(0).disabled&&ActivePack.visibleParts(home,p,A).size()==2);
        content.delete(content.list().get(0));active.stageMods(content.game);
        check(content.list().isEmpty()&&ActivePack.visibleParts(home,db.get(p.key),A).size()==1);
        check(ActivePack.visibleParts(home,p,B).size()==2);
        content.add(o.file(MC),false,tmp->Files.copy(mod.toPath(),tmp.toPath(),StandardCopyOption.REPLACE_EXISTING));
        active.stageMods(content.game);check(ActivePack.visibleParts(home,p,A).size()==2);
        content.delete(content.list().get(0));active.stageMods(content.game);
        db.install(p,"ignored",MC,pack,parts,"",A);
        check(content.list().size()==1&&ActivePack.visibleParts(home,p,A).size()==2);
        content.toggle(content.list().get(0));
        ActivePack vanilla=new ActivePack(home,new Profiles.Profile(p.key,p.folder,MC,"",List.of()));
        try{vanilla.stageMods(content.game,()->{throw new IOException("publish failed");});throw new AssertionError();}
        catch(IOException expected){check(expected.getMessage().equals("publish failed"));}
        check(content.list().size()==1&&content.list().get(0).disabled);
        Profiles.Profile plain=db.install(p,"ignored",MC,"",List.of(),"",A);
        new ActivePack(home,plain).stageMods(content.game);
        check(!plain.supportsMods()&&content.list().size()==1&&content.list().get(0).disabled);
        System.out.println("PASS "+o.file(MC)+" install, disable, remove, isolate, reimport, reinstall and switch");
    }
    static void fabricApi(File home)throws Exception{
        GameStore store=new GameStore(home,null);
        GameStore.Plan plan=new GameStore.Plan();plan.spec=VersionSpec.ALL[6];
        File cache=new Loaders(home).cache;
        String base=plan.spec.id;
        JSONObject row=new JSONObject().put("loader",new JSONObject().put("maven","net.fabricmc:fabric-loader:0.16.10"))
            .put("launcherMeta",new JSONObject().put("mainClass","net.fabricmc.loader.impl.launch.knot.KnotClient").put("libraries",new JSONObject()));
        Choice loader=new Choice(FABRIC,"0.16.10","fixture-loader","","",row);
        Choice api=new Choice(API,"0.92.0+1.20.1","fixture-api","","",null);
        Files.copy(sample(home,"fabric.mod.json","{}").toPath(),new File(cache,key(loader.url)+".bin").toPath());
        File jar=sample(home,"fabric.mod.json","{\"id\":\"fabric-api\",\"version\":\"0.92.0+1.20.1\",\"depends\":{\"fabricloader\":\">=0.16.10\"}}");
        Files.copy(jar.toPath(),new File(cache,key(api.url)+".bin").toPath());
        List<Choice> parts=List.of(loader,api);
        String pack=ModPack.install(store,plan,parts,()->false,x->{},null);
        Profiles db=new Profiles(store);
        Profiles.Profile p=db.install(null,"Fabric",base,pack,parts,"",A);
        LocalContent content=new LocalContent(db,p,A,true);
        check(content.list().size()==1&&content.list().get(0).name.equals(api.file(base)));
        content.delete(content.list().get(0));
        check(ActivePack.visibleParts(home,p,A).size()==1&&ActivePack.visibleParts(home,p,B).size()==2);
        System.out.println("PASS Fabric API bundled install, labels and isolation");
    }
    public static void main(String[] args)throws Exception{
        pairs();
        File home=Files.createTempDirectory("boat-mod-test").toFile();
        try{install(home,args.length==0?null:new File(args[0]));fabricApi(home);}
        finally{ModPack.remove(home);}
    }
}
