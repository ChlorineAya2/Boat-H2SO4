package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.instance.Profiles;

import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import java.io.*;
import java.util.*;
import java.util.jar.*;
import java.nio.file.*;
import org.json.*;
public final class ComponentTests {
    static void check(boolean value){if(!value)throw new AssertionError();}
    static void entry(JarOutputStream out,String name,String value)throws Exception{
        out.putNextEntry(new JarEntry(name));out.write(value.getBytes("UTF-8"));out.closeEntry();
    }
    static File sample(File dir,String name,String text)throws Exception{
        File f=File.createTempFile("sample-",".jar",dir);
        try(JarOutputStream out=new JarOutputStream(new FileOutputStream(f))){entry(out,name,text);}
        return f;
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory("loader-test").toFile();
        try{
            File game=new File(home,"instances/test");game.mkdirs();
            File pack=new File(home,"packs/test"),mods=new File(pack,"mods");mods.mkdirs();
            File loader=sample(home,"fabric.mod.json","{\"id\":\"fabricloader\",\"version\":\"0.16.14\"}");
            check(JarImport.identify(loader).kind==FABRIC);
            check(JarImport.identify(sample(home,"install_profile.json","{\"version\":\"neoforge-21.1.2\",\"minecraft\":\"1.21.1\"}")).kind==NEO);
            check(JarImport.identify(sample(home,"install_profile.json","{\"version\":\"1.20.1-forge-47.2.18\",\"minecraft\":\"1.20.1\"}")).version.equals("47.2.18"));
            try{JarImport.identify(sample(home,"foo","random"));throw new AssertionError();}catch(IOException expected){}
            File api=sample(mods,"fabric.mod.json","{\"id\":\"fabric-api\",\"version\":\"0.1.0\"}");
            check(JarImport.identify(api).kind==API);
            File restricted=sample(home,"fabric.mod.json","{\"id\":\"fabric-api\",\"depends\":{\"fabricloader\":\">=0.16.10\"}}");
            VersionSpec spec=VersionSpec.ALL[6];
            ModPack.checkApi(restricted,"0.16.10",spec);ModPack.checkApi(restricted,"0.20.1",spec);
            try{ModPack.checkApi(restricted,"0.16.9",spec);throw new AssertionError();}catch(IOException expected){}
            for(String rule:List.of("\"depends\":{\"minecraft\":\">=1.21- <1.21.2-\"}",
                    "\"depends\":{\"fabricloader\":[\">=0.21\",\"<0.16\"]}",
                    "\"depends\":{\"java\":\">=26\"}","\"jars\":[{\"file\":\"META-INF/jars/absent.jar\"}]")){
                File invalid=sample(home,"fabric.mod.json","{\"id\":\"fabric-api\","+rule+"}");
                try{ModPack.checkApi(invalid,"0.20.1",spec);throw new AssertionError(rule);}catch(IOException expected){}
            }
            JSONObject r=new JSONObject().put("base","1.20.1").put("mods",new JSONObject().put(api.getName(),digest(api,"SHA-256")));
            GameStore.save(new File(pack,"pack.json"),r.toString());
            ActivePack active=new ActivePack(home,new Profiles.Profile("test","test","1.20.1","test",Collections.emptyList()));
            ActivePack vanilla=new ActivePack(home,new Profiles.Profile("test","test","1.20.1","",Collections.emptyList()));
            active.verify();active.stage(game);File installed=new File(game,"mods/"+api.getName());
            check(installed.isFile());vanilla.stage(game);check(!installed.exists());
            Files.copy(api.toPath(),installed.toPath());
            active.stage(game);vanilla.stage(game);check(installed.exists());Files.delete(installed.toPath());
            active.stage(game);GameStore.save(installed,"user modified");vanilla.stage(game);
            check(GameStore.read(installed).equals("user modified"));
            try{active.stage(game);throw new AssertionError();}catch(IOException expected){}
            GameStore.save(api,"invalid");
            try{active.verify();throw new AssertionError();}catch(IOException expected){}
            try{maven("net.bad:../hi:1");throw new AssertionError();}catch(IOException expected){}
            System.out.println("PASS installer identification, invalid archives, managed mods, user edits, file checks");
        }finally{ModPack.remove(home);}
    }
}
