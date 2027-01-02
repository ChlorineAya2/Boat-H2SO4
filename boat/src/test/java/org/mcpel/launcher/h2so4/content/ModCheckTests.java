package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.ProfileTests;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ModPack;
import org.mcpel.launcher.h2so4.loader.ActivePack;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.content.LocalContentTests.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

public final class ModCheckTests {
    static ModCheck scan(Profiles.Profile profile,LocalContent local)throws Exception{
        return new ModCheck(profile,local,local.list());
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-modchecks-").toFile();
        try{
            expect(ModCheck.matches("1.20.1",">=1.20 <1.21"));
            expect(!ModCheck.matches("1.21","[1.20,1.21)"));
            expect(ModCheck.matches("1.20.1","[1.20.1]"));
            expect(!ModCheck.matches("1.20.1","1.18.x || ~1.19.1"));
            expect(ModCheck.matches("1.20.1","~1.20"));
            expect(ModCheck.matches("1.20.1","1.20.x"));
            expect(ModCheck.matches("1.20.1","[1.19,1.20),[1.20.1,)"));
            expect(!ModCheck.matches("1.19.2",">=1.20.1"));
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            Profiles.Profile fabric=db.commit(null,"Fabric","1.20.1","test",Arrays.asList(ProfileTests.choice(FABRIC)));
            Profiles.Profile forge=db.commit(null,"Forge","1.20.1","test2",Arrays.asList(ProfileTests.choice(FORGE)));
            Profiles.Profile plain=db.commit(null,"Vanilla","1.20.1","",Collections.emptyList());
            db.open();
            Modrinth home=new Modrinth(plain,true,"neoforge","1.21.1");
            expect(home.home&&home.game.equals("1.21.1")&&home.loader.equals("neoforge")&&home.profile.base.equals("1.20.1"));
            expect(home.searchUrl("",0).contains("downloads")&&home.searchUrl("key",0).contains("downloads"));
            expect(home.searchUrl(new ResourceTranslations.Query("key"),0,true).contains("index=updated"));
            expect(new Modrinth(null,true,"","1.20.1").loader.equals("fabric"));
            LocalContent c=new LocalContent(db,fabric,A,true);
            c.add("a.jar",false,f->archive(f,"fabric.mod.json",
                "{\"id\":\"test\",\"version\":\"1.1\",\"depends\":{\"minecraft\":\"1.20.x\",\"library\":\">=1.2\"},\"suggests\":{\"optional\":\"*\"}}"));
            expect(scan(fabric,c).problems().contains(get("check_missing")+"library"));
            ModCheck.Info test=scan(fabric,c).mods.get(0);
            expect(test.missing.size()==1&&test.missing.get("library").range.equals(">=1.2")&&!test.incompatible);
            expect(test.version().equals("1.1")&&test.game().equals("1.20.x")&&test.loader().equals("Fabric"));
            JSONObject deps=new JSONObject().put("Dep123",new JSONObject().put("name","Library").put("slug","library").put("pin","Ver32"));
            test.missing.clear();test.missing("library",">=1.2",deps);
            expect(test.missing.get("Dep123").pin.equals("Ver32"));
            c.add("b.jar",false,f->archive(f,"fabric.mod.json","{\"id\":\"library\",\"version\":\"1.3\"}"));
            expect(scan(fabric,c).problems().isEmpty());
            c.toggle(c.list().get(1));expect(scan(fabric,c).problems().contains(get("check_off")+"library"));
            c.toggle(c.list().get(0));expect(scan(fabric,c).problems().isEmpty());
            List<LocalContent.Entry> list=c.list();new ModCheck(fabric,c,list);
            expect(!list.get(0).warning.isEmpty());
            c.add("c.jar",false,f->archive(f,"fabric.mod.json","{\"id\":\"wrong\",\"version\":\"1\",\"depends\":{\"minecraft\":[\"1.19.x\",\"1.21.x\"]}}"));
            expect(scan(fabric,c).problems().contains(get("check_game")));
            LocalContent alias=new LocalContent(db,fabric,B,true);
            alias.add("needs.jar",false,f->archive(f,"fabric.mod.json",
                "{\"id\":\"needs\",\"version\":\"1\",\"depends\":{\"fabric\":\">=0.83.0+1.20\"}}"));
            expect(scan(fabric,alias).problems().contains(get("check_missing")+"Fabric API"));
            alias.add("api.jar",false,f->archive(f,"fabric.mod.json","{\"id\":\"fabric-api\",\"version\":\"0.90.0+1.20.1\"}"));
            expect(scan(fabric,alias).problems().isEmpty());
            alias.add("deceptive-name.jar",false,f->archive(f,"fabric.mod.json",
                "{\"id\":\"different_mod\",\"name\":\"Sodium\",\"version\":\"1.0\"}"));
            expect(!scan(fabric,alias).state("sodiumProject","sodium","Sodium","").equals("ok"));
            expect(!scan(fabric,alias).hasSodium());
            expect(InstanceWarnings.collect(alias.game,fabric).messages.isEmpty());
            alias.add("钠.jar",false,f->archive(f,"fabric.mod.json",
                "{\"id\":\"sodium\",\"name\":\"Sodium\",\"version\":\"0.5.13\"}"));
            expect(scan(fabric,alias).hasSodium());
            expect(InstanceWarnings.optimizations(alias.game,fabric).equals(Arrays.asList("Sodium")));
            expect(InstanceWarnings.collect(c.game,fabric).messages.isEmpty());
            alias.add("renamed.jar",false,f->archive(f,"fabric.mod.json",
                "{\"id\":\"lithium\",\"name\":\"锂\",\"version\":\"0.11.4\"}"));
            InstanceWarnings detected=InstanceWarnings.collect(alias.game,fabric);
            expect(detected.hasOptimizationMods&&detected.messages.get(0).contains("Sodium、Lithium"));
            InstanceWarnings vanilla=InstanceWarnings.collect(alias.game,plain);
            expect(!vanilla.hasOptimizationMods&&vanilla.messages.isEmpty());
            Profiles.Profile opti=db.commit(null,"Opti","1.20.1","opti",Arrays.asList(ProfileTests.choice(OPTI)));
            expect(InstanceWarnings.optimizations(alias.game,opti).equals(Arrays.asList("OptiFine")));
            for(LocalContent.Entry e:alias.list())if(e.name.equals("钠.jar"))alias.toggle(e);
            expect(!scan(fabric,alias).hasSodium());
            expect(InstanceWarnings.optimizations(alias.game,fabric).equals(Arrays.asList("Lithium")));
            List<String> args19=new ArrayList<>();
            expect(!ActivePack.sodiumCompatibility(args19,"1.20.1",false)&&args19.isEmpty());
            expect(!ActivePack.sodiumCompatibility(args19,"1.21.1",true)&&args19.isEmpty());
            expect(ActivePack.sodiumCompatibility(args19,"1.20.1",true));
            expect(!ActivePack.sodiumCompatibility(args19,"1.20.1",true)&&args19.equals(Collections.singletonList("-Dsodium.checks.issue2561=false")));
            args19.set(0,"-Dsodium.checks.issue2561=true");
            expect(!ActivePack.sodiumCompatibility(args19,"1.20.1",true)&&args19.size()==1&&args19.get(0).endsWith("=true"));
            alias.add("multi.jar",false,f->archive(f,"fabric.mod.json",FAB,"META-INF/mods.toml",
                "[[mods]]\nmodId=\"demo\"\n[[dependencies.demo]]\nmodId=\"forge_only\"\nmandatory=true"));
            expect(scan(fabric,alias).problems().isEmpty());
            LocalContent fc=new LocalContent(db,forge,A,true);
            fc.add("foo.jar",false,f->archive(f,"META-INF/mods.toml",
                "[[mods]]\nmodId=\"example\"\n[[dependencies.example]]\nmodId=\"minecraft\"\nmandatory=true\nversionRange=\"[1.21,)\"\n"+
                "[[dependencies.example]]\nmodId=\"library\"\nmandatory=true\n[[dependencies.example]]\nmodId=\"skip\"\nmandatory=false"));
            String msg=scan(forge,fc).problems();
            ModCheck.Info both=scan(forge,fc).mods.get(0);
            expect(both.incompatible&&both.missing.size()==1&&both.missing.containsKey("library"));
            expect(both.game().equals("[1.21,)")&&both.loader().equals("Forge"));
            expect(PackMetadata.packRange(new JSONObject(PACK).getJSONObject("pack")).equals("MC 1.20 – 1.20.1"));
            expect(PackMetadata.packRange(new JSONObject("{supported_formats:[15,34]}")).equals("MC 1.20 – 1.21.1"));
            expect(PackMetadata.packRange(new JSONObject("{supported_formats:{min_inclusive:18,max_inclusive:22}}")).equals("MC 1.20.2 – 1.20.4"));
            expect(PackMetadata.packRange(new JSONObject("{min_format:[69,0],max_format:[88,0]}")).equals("MC 1.21.9 – 26.2"));
            expect(PackMetadata.packRange(new JSONObject("{min_format:108,max_format:112}")).endsWith("108 – 112"));
            expect(msg.contains("library")&&!msg.contains("skip")&&msg.contains(get("check_game")));
            fc.add("fab.jar",false,f->archive(f,"fabric.mod.json",FAB));
            expect(scan(forge,fc).problems().contains(get("check_loader")));
            byte[] bytes=Files.readAllBytes(c.list().get(2).file.toPath());
            Modrinth.Project p=new Modrinth.Project(new JSONObject().put("project_id","ab123").put("title","Parent"));
            Modrinth.Release r=ModrinthTests.file(home,p,ModrinthTests.version("neoforge","1.21.1","home.jar",bytes));
            home.install(db,A,r,()->false,x->{},()->new ByteArrayInputStream(bytes));
            LocalContent raw=new LocalContent(db,plain,A,true);
            ModCheck checked=scan(plain,raw);
            expect(checked.state("ab123","","","Ver1").equals("ok"));
            expect(checked.state("ab123","","","Ver2").equals("version"));
            expect(checked.problems().contains(get("check_game"))&&checked.problems().contains(get("check_loader")));
            Files.move(raw.list().get(0).file.toPath(),new File(raw.dir,"renamed.jar").toPath());
            expect(scan(plain,raw).state("ab123","","","Ver1").equals("ok"));
            raw.toggle(raw.list().get(0));
            expect(scan(plain,raw).state("ab123","","","").equals("off"));
            File altered=raw.list().get(0).file;
            long time=altered.lastModified();bytes[4]^=1;
            Files.write(altered.toPath(),bytes);altered.setLastModified(time);
            expect(scan(plain,raw).state("ab123","","","").equals("missing"));
            System.out.println("PASS mod checks, dependencies, disabled mods, home filters: "+checks);
        }finally{ModPack.remove(root);}
    }
}
