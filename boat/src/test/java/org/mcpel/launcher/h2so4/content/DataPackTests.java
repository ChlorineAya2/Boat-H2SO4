package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ModPack;
import static org.mcpel.launcher.h2so4.content.LocalContentTests.*;

public final class DataPackTests {
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-data-tests-").toFile();
        try{
            for(String v:new String[]{"1.7.10","1.12.2","17w42a","a1.2.3","b1.8.1","rd-132211"})expect(!DataPacks.supported(v));
            for(String v:new String[]{"17w43a","1.13","1.13.2","1.20.1","1.21.11","26.1","26.4-snapshot-1"})expect(DataPacks.supported(v));
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            Profiles.Profile p=db.commit(null,"Data","1.20.1","",Collections.emptyList());
            Profiles.Profile old=db.commit(null,"Old","1.12.2","",Collections.emptyList());
            WorldStore s=new WorldStore(db,p,A);
            for(String name:new String[]{"One","Two"})
                s.add(name,true,dir->Files.write(dir.toPath().resolve("level.dat"),WorldStoreTests.nbt(name,true)));
            reject(()->new LocalContent(db,p,A,false,"../One"));
            reject(()->new LocalContent(db,p,B,false,"One"));
            reject(()->new LocalContent(db,old,A,false,"One"));
            reject(()->new LocalContent(db,p,A,false,"absent"));
            LocalContent first=new LocalContent(db,p,A,false,"One");
            LocalContent second=new LocalContent(db,p,A,false,"Two");
            String path="data/boat/functions/test.mcfunction";
            first.add("folder",true,dir->{
                GameStore.save(new File(dir,"pack.mcmeta"),PACK);
                GameStore.save(new File(dir,path),"# test");
            });
            expect(first.list().size()==1&&second.list().isEmpty());
            first.toggle(first.list().get(0));
            expect(first.list().get(0).disabled&&first.dir.list().length==0);
            first.toggle(first.list().get(0));
            expect(new File(first.dir,"folder/"+path).isFile());
            reject(()->first.add("invalid.zip",false,f->archive(f,"pack.mcmeta",PACK,"assets/a/k","text")));
            reject(()->first.add("fake",true,f->GameStore.save(new File(f,"pack.mcmeta"),PACK)));
            reject(()->first.add("fake.zip",false,f->archive(f,"pack.mcmeta",PACK,"data/boat/","")));
            File archive=new File(root,"source.zip");
            archive(archive,"pack.mcmeta",PACK,path,"# test");
            byte[] bytes=Files.readAllBytes(archive.toPath());
            Modrinth market=Modrinth.data(p,null,"One");
            JSONObject hit=new JSONObject().put("project_id","ab123").put("title","Example").put("project_type","mod")
                .put("versions",new JSONArray().put(p.base)).put("categories",new JSONArray().put("datapack"));
            String json=new JSONObject().put("hits",new JSONArray().put(hit)).toString();
            Modrinth.Project project=market.parseResults(json,0).items.get(0);
            expect(market.searchUrl("",0).contains("project_type%3Adatapack"));
            expect(market.versionsUrl(project).contains("datapack"));
            JSONArray versions=new JSONArray().put(ModrinthTests.version("fabric",p.base,"test.jar",bytes))
                .put(ModrinthTests.version("datapack","1.19","test.zip",bytes))
                .put(ModrinthTests.version("datapack",p.base,"test.zip",bytes));
            List<Modrinth.Release> files=market.parseVersions(project,versions.toString());
            expect(files.size()==1&&files.get(0).installName.equals("test.zip"));
            Modrinth.Release r=files.get(0);
            reject(()->market.install(db,A,r,()->false,x->{},()->new ByteArrayInputStream(bytes),"Two"));
            market.install(db,A,r,()->false,x->{},()->new ByteArrayInputStream(bytes));
            expect(first.list().size()==2&&second.list().isEmpty()&&new File(s.saves,"One/datapacks/test.zip").isFile());
            reject(()->second.deleteAll(first.list()));
            first.deleteAll(first.list());expect(first.list().isEmpty());
            File gallery=new File(s.game,"screenshots");
            GameStore.save(new File(gallery,"img.png"),"image");
            GameStore.save(new File(gallery,"img2.JPG"),"image");
            GameStore.save(new File(gallery,".hidden.png"),"keep");
            GameStore.save(new File(gallery,"file.txt"),"keep");
            Screenshots shots=new Screenshots(db,p,A);
            List<Screenshots.Shot> items=shots.list();
            expect(items.size()==2);
            reject(()->new Screenshots(db,p,B).deleteAll(items));
            GameStore.save(items.get(1).file,"changed");
            reject(()->shots.deleteAll(items));
            expect(shots.list().size()==2);
            shots.deleteAll(shots.list());expect(shots.list().isEmpty()&&gallery.list().length==2);
            System.out.println("PASS data packs, screenshots, version filters, per-world isolation: "+checks);
        }finally{ModPack.remove(root);}
    }
}
