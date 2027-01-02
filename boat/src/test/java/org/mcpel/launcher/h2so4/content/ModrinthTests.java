package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.ProfileTests;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;

import java.io.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.content.LocalContentTests.*;

public final class ModrinthTests {
    static JSONObject version(String loader,String base,String file,byte[] bytes)throws Exception{
        StringBuilder hash=new StringBuilder();
        for(byte b:MessageDigest.getInstance("SHA-512").digest(bytes))hash.append(String.format("%02x",b&255));
        JSONObject f=new JSONObject().put("primary",true).put("filename",file)
            .put("url",Modrinth.CDN+"data/ab123/versions/Ver1/file").put("hashes",new JSONObject().put("sha512",hash.toString()))
            .put("size",bytes.length);
        return new JSONObject().put("id","Ver1").put("project_id","ab123").put("version_number","1.0")
            .put("version_type","release").put("files",new JSONArray().put(f))
            .put("loaders",new JSONArray().put(loader)).put("game_versions",new JSONArray().put(base));
    }
    static Modrinth.Release file(Modrinth catalog,Modrinth.Project project,JSONObject version)throws Exception{
        return catalog.parseVersions(project,new JSONArray().put(version).toString()).get(0);
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-online-").toFile();
        try{
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            String mc="1.20.1";
            Profiles.Profile fabric=db.commit(null,"Fabric",mc,"pack",Arrays.asList(ProfileTests.choice(FABRIC),ProfileTests.choice(API)));
            Profiles.Profile vanilla=db.commit(null,"Plain",mc,"",Collections.emptyList());
            Profiles.Profile opti=db.commit(null,"Opti",mc,"optipack",Arrays.asList(ProfileTests.choice(OPTI)));
            db.open();
            for(Profiles.Profile p:Arrays.asList(vanilla,opti)){
                try{new Modrinth(p,true);throw new AssertionError();}catch(IllegalArgumentException expected){checks++;}
            }
            Modrinth mods=new Modrinth(fabric,true),packs=new Modrinth(vanilla,false);
            expect(mods.loaders.equals(Arrays.asList("fabric"))&&packs.loaders.isEmpty());
            expect(mods.searchUrl("A + &",12).contains("query=A%20%2B%20%26")&&mods.searchUrl("",12).contains("offset=12"));
            JSONObject hit=new JSONObject().put("project_id","ab123").put("title","Test").put("project_type","mod")
                .put("versions",new JSONArray().put(mc)).put("categories",new JSONArray().put("fabric"));
            JSONArray hits=new JSONArray().put(hit).put(new JSONObject(hit.toString()).put("client_side","unsupported"))
                .put(new JSONObject(hit.toString()).put("categories",new JSONArray().put("forge")));
            Modrinth.Results page=mods.parseResults(new JSONObject().put("hits",hits).put("total_hits",20).toString(),0);
            expect(page.items.size()==1&&page.next==3);
            Modrinth.Project p=page.items.get(0);
            ResourceTranslations zh=new ResourceTranslations(root,true),en=new ResourceTranslations(root,false);
            expect(zh.resolve("钠","mod",()->false).text.equals("Sodium"));
            expect(en.resolve("机械动力","mod",()->false).text.equals("Create"));
            expect(zh.resolve("Sodium","mod",()->false).text.equals("Sodium"));
            JSONObject named=new JSONObject().put("id","ab123").put("type","mod").put("zh","示例模组");
            ResourceTranslations.Query translated=ResourceTranslations.matches("示例","mod",new JSONArray().put(named)
                .put(new JSONObject(named.toString()).put("id","../bad")).put(new JSONObject(named.toString()).put("type","resourcepack").put("id","wrong")));
            String updated=mods.searchUrl(translated,12,true);
            expect(translated.names.size()==1&&updated.contains("project_id%3Aab123")&&updated.contains("index=updated")&&updated.contains("fabric")&&updated.contains("offset=12"));
            expect(packs.searchUrl("Test",0).contains("index=downloads"));
            ResourceTranslations.save(new File(zh.cache,"6162.json"),new JSONObject().put("ab123",named));
            en.localize(p,"mod",()->false);expect(p.display().equals("Test"));
            zh.localize(p,"mod",()->false);expect(p.display().equals("示例模组")&&p.title.equals("Test"));p.zh="";
            expect(ResourceTranslations.fileName("x.litemod","模/组","v1","liteloader").equals("模_组-liteloader-v1.litemod"));
            expect(ResourceTranslations.fileName("x.jar","模".repeat(150),"版".repeat(80),"neoforge").getBytes("UTF-8").length<246);
            expect(!packs.versionsUrl(p).contains("loaders")&&mods.versionsUrl(p).contains("fabric"));
            File archive=new File(root,"sample.jar");archive(archive,"fabric.mod.json",FAB);
            byte[] jar=Files.readAllBytes(archive.toPath());
            String old="1.12.2";
            Profiles.Profile pair=db.commit(null,"Pair",old,"both",Arrays.asList(ProfileTests.choice(LITE),ProfileTests.choice(FORGE)));
            Modrinth forge=new Modrinth(pair,true),lite=new Modrinth(pair,true,"liteloader");
            expect(Loaders.conflict(old,pair.parts)==null&&forge.loaders.size()==2&&forge.loader.equals("forge"));
            expect(new Modrinth(pair,true,"fabric").loader.equals("forge")&&new Modrinth(fabric,true,"forge").loader.equals("fabric"));
            expect(lite.filter().equals("Minecraft 1.12.2 · LiteLoader")&&forge.filter().equals("Minecraft 1.12.2 · Forge"));
            expect(lite.searchUrl("Test",0).contains("liteloader")&&!lite.searchUrl("Test",0).contains("forge"));
            expect(forge.versionsUrl(p).contains("forge")&&!forge.versionsUrl(p).contains("liteloader"));
            JSONArray both=new JSONArray().put(version("forge",old,"forge.jar",jar))
                .put(version("liteloader",old,"lite.jar",jar)).put(version("liteloader",mc,"wrong.jar",jar));
            List<Modrinth.Release> l=lite.parseVersions(p,both.toString()),f=forge.parseVersions(p,both.toString());
            expect(l.size()==1&&l.get(0).filename.equals("lite.jar")&&f.size()==1&&f.get(0).filename.equals("forge.jar"));
            reject(()->lite.install(db,A,f.get(0),()->false,x->{},()->new ByteArrayInputStream(jar)));
            expect(new Modrinth(pair,false).loaders.isEmpty());
            expect(lite.accepts("test.litemod")&&!forge.accepts("test.litemod")&&!mods.accepts("test.litemod"));
            LocalContent mixed=new LocalContent(db,pair,A,true);
            reject(()->mixed.add("bad.litemod",false,dest->archive(dest,"fabric.mod.json",FAB)));
            archive(archive,"litemod.json","{\"name\":\"malilib\",\"mcversion\":\"1.12.2\"}","mcmod.info","[{\"modid\":\"malilib\"}]");
            byte[] liteData=Files.readAllBytes(archive.toPath());
            mixed.add("manual.LITEMOD",false,dest->Files.write(dest.toPath(),liteData));
            expect(mixed.list().get(0).name.equals("manual.litemod"));
            mixed.delete(mixed.list().get(0));
            reject(()->new LocalContent(db,fabric,A,true).add("manual.litemod",false,dest->Files.write(dest.toPath(),liteData)));
            Modrinth.Release special=file(lite,p,version("liteloader",old,"test.litemod",liteData));
            lite.install(db,A,special,()->false,x->{},()->new ByteArrayInputStream(liteData));
            expect(mixed.list().get(0).meta.kind.equals("LiteLoader"));
            mixed.toggle(mixed.list().get(0));
            expect(mixed.list().get(0).disabled&&mixed.list().get(0).name.equals("test.litemod"));
            mixed.delete(mixed.list().get(0));
            expect(mixed.list().isEmpty());
            JSONObject v=version("fabric",mc,"sample.jar",jar);
            JSONObject unsafe=version("fabric",mc,"sample.jar",jar);
            unsafe.getJSONArray("files").getJSONObject(0).put("url","https://example.com/other.jar");
            JSONArray inputs=new JSONArray().put(version("forge",mc,"other.jar",jar))
                .put(version("fabric","1.20","wrong.jar",jar)).put(version("fabric",mc,"../bad.jar",jar))
                .put(version("fabric",mc,"bad.zip",jar)).put(unsafe)
                .put(version("fabric",mc,"server.jar",jar).put("environment","server_only"))
                .put(version("fabric",mc,"beta.jar",jar).put("version_type","beta"))
                .put(v.put("dependencies",new JSONArray().put(new JSONObject().put("project_id","dep").put("dependency_type","required"))));
            List<Modrinth.Release> options=mods.parseVersions(p,inputs.toString());
            expect(options.size()==2&&options.get(0).filename.equals("sample.jar")&&options.get(0).required.equals(Arrays.asList("dep")));
            Modrinth.Release first=options.get(0);
            JSONObject second=version("fabric",mc,"older.jar",jar).put("id","Older").put("version_number","0.9");
            var choices=mods.parseVersions(p,new JSONArray().put(v).put(second).toString());
            Modrinth.prioritize(choices,"Older");
            expect(choices.size()==2&&choices.get(0).id.equals("Older")&&choices.get(1).id.equals("Ver1"));
            Modrinth.prioritize(choices,"Unknown");
            expect(choices.size()==2);
            LocalContent local=new LocalContent(db,fabric,A,true);
            byte[] corrupt=jar.clone();corrupt[0]^=1;
            reject(()->mods.install(db,A,first,()->false,x->{},()->new ByteArrayInputStream(corrupt)));
            reject(()->mods.install(db,A,first,()->false,x->{},()->new ByteArrayInputStream(jar,0,8)));
            boolean[] stop={false};
            reject(()->mods.install(db,A,first,()->stop[0],x->stop[0]=true,()->new ByteArrayInputStream(jar)));
            reject(()->packs.install(db,A,first,()->false,x->{},()->new ByteArrayInputStream(jar)));
            expect(local.dir.list().length==0);
            mods.install(db,A,first,()->false,x->{},()->new ByteArrayInputStream(jar));
            expect(local.list().size()==1&&new LocalContent(db,fabric,B,true).list().isEmpty()&&new LocalContent(db,vanilla,A,true).list().isEmpty());
            local.toggle(local.list().get(0));
            reject(()->mods.install(db,A,first,()->false,x->{},()->{throw new AssertionError();}));
            reject(()->mods.install(db,A,options.get(1),()->false,x->{},()->new ByteArrayInputStream(jar)));
            expect(local.dir.list().length==1&&local.list().get(0).disabled);
            archive(archive,"pack.mcmeta",PACK,"assets/demo/test","demo");
            byte[] zip=Files.readAllBytes(archive.toPath());
            p.zh="示例材质";
            Modrinth.Release resource=file(packs,p,version("minecraft",mc,"test.zip",zip));
            p.zh="";
            expect(resource.filename.equals("test.zip")&&resource.installName.equals("示例材质-1.0.zip"));
            packs.install(db,A,resource,()->false,x->{},()->new ByteArrayInputStream(zip));
            LocalContent localPacks=new LocalContent(db,vanilla,A,false);
            LocalContent.Entry installed=localPacks.list().get(0);
            expect(installed.name.equals(resource.installName));
            File renamed=new File(localPacks.dir,"renamed.zip");Files.move(installed.file.toPath(),renamed.toPath());
            LocalResourceNames lookup=new LocalResourceNames(zh,false);
            installed=localPacks.list().get(0);
            JSONObject record=lookup.identify(Collections.singletonList(installed),ModCheck.index(localPacks),()->false).get(installed);
            LocalResourceNames.Label label=lookup.label(record,()->false);
            expect(label.original.equals("Test")&&label.zh.equals("示例材质")&&renamed.exists());
            expect(lookup.label(new JSONObject(record.toString()).put("type","mod"),()->false).zh.isEmpty());
            ResourceTranslations.save(new File(zh.cache,"6364.json"),new JSONObject().put("cd123",
                new JSONObject().put("type","resourcepack").put("en","Default Dark Mode").put("zh","默认暗色模式")));
            LocalResourceNames.Label external=lookup.label(new JSONObject().put("project","cd123"),()->false);
            expect(external.original.equals("Default Dark Mode")&&external.zh.equals("默认暗色模式"));
            expect(LocalResourceNames.project(version("minecraft",mc,"test.zip",zip),resource.hash).equals("ab123"));
            expect(LocalResourceNames.project(version("minecraft",mc,"test.zip",zip),"different").isEmpty());
            reject(()->packs.install(db,A,resource,()->false,x->{},()->{throw new AssertionError();}));
            Modrinth freePacks=new Modrinth(vanilla,false,"","1.21.1");
            expect(freePacks.searchUrl("",0).contains("1.21.1")&&!freePacks.searchUrl("",0).contains("1.20.1"));
            expect(freePacks.loaders.isEmpty()&&freePacks.versionsUrl(p).contains("1.21.1"));
            archive(archive,"pack.mcmeta",PACK,"assets/demo/test","newer");
            byte[] newer=Files.readAllBytes(archive.toPath());
            JSONObject other=version("minecraft","1.21.1","other.zip",newer);
            expect(packs.parseVersions(p,new JSONArray().put(other).toString()).isEmpty());
            freePacks.install(db,A,file(freePacks,p,other),()->false,x->{},()->new ByteArrayInputStream(newer));
            expect(new LocalContent(db,vanilla,A,false).list().size()==2&&db.get(vanilla.key).base.equals(mc));
            expect(new LocalContent(db,fabric,A,false).list().isEmpty());
            db.commit(fabric,"Fabric","1.21","other",Arrays.asList(ProfileTests.choice(NEO)));
            reject(()->mods.install(db,A,first,()->false,x->{},()->new ByteArrayInputStream(jar)));
            System.out.println("PASS Modrinth filters, URLs, checksums, rollback, duplicates and isolation: "+checks);
        }finally{ModPack.remove(root);}
    }
}
