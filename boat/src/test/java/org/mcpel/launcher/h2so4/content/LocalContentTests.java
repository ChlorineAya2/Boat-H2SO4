package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.*;
import org.json.JSONObject;

public final class LocalContentTests {
    public static int checks;
    public static void expect(boolean ok){if(!ok)throw new AssertionError("content check "+(checks+1));checks++;}
    public interface Attempt {void run()throws Exception;}
    public static void reject(Attempt a)throws Exception{
        try{a.run();throw new AssertionError("expected rejection");}catch(IOException expected){checks++;}
    }
    public static void archive(File f,String... entries)throws Exception{
        try(ZipOutputStream z=new ZipOutputStream(new FileOutputStream(f))){
            for(int i=0;i<entries.length;i+=2){
                z.putNextEntry(new ZipEntry(entries[i]));z.write(entries[i+1].getBytes("UTF-8"));z.closeEntry();
            }
        }
    }
    static final String FAB="{\"id\":\"demo\",\"version\":\"1.0\",\"icon\":{\"64\":\"icon.png\"}}";
    static final String PACK="{\"pack\":{\"pack_format\":15,\"description\":\"demo\"}}";
    public static final String A="a".repeat(32),B="b".repeat(32);
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-content-").toFile();
        try{
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            Profiles.Profile one=db.commit(null,"One","1.20.1","",Collections.emptyList());
            Profiles.Profile two=db.commit(null,"Two","1.20.1","",Collections.emptyList());
            db.open();
            LocalContent m=new LocalContent(db,one,A,true),p=new LocalContent(db,one,A,false);
            LocalContent other=new LocalContent(db,two,A,true),alt=new LocalContent(db,one,B,true);
            m.add("Demo.JAR",false,f->archive(f,"fabric.mod.json",FAB,"icon.png","icon"));
            expect(m.list().size()==1&&other.list().isEmpty()&&alt.list().isEmpty());
            LocalContent.Entry item=m.list().get(0);
            expect(item.name.equals("Demo.jar")&&item.meta.label.equals("demo")&&item.meta.image(item.file).length==4);
            m.toggle(item);expect(new File(m.dir,"Demo.jar.disabled").exists()&&m.list().get(0).disabled);
            reject(()->m.add("demo.jar",false,f->{}));
            reject(()->other.delete(m.list().get(0)));
            m.toggle(m.list().get(0));expect(!m.list().get(0).disabled);
            reject(()->m.add("../escape.jar",false,f->{}));
            reject(()->m.add("test.zip",false,f->archive(f,"fabric.mod.json",FAB)));
            reject(()->m.add("test.jar",false,f->archive(f,"unrelated","")));
            reject(()->m.add("bad.jar",false,f->archive(f,"fabric.mod.json","{}")));
            reject(()->m.add("loader.jar",false,f->archive(f,"fabric.mod.json",FAB.replace("demo","fabricloader"))));
            reject(()->m.add("cancel.jar",false,f->{throw new InterruptedIOException();}));
            expect(m.dir.list().length==1);
            String[][] metadata={
                {"quilt.mod.json","{\"quilt_loader\":{\"id\":\"test\",\"version\":\"1\",\"metadata\":{\"name\":\"Sample\"}}}"},
                {"META-INF/mods.toml","[[mods]]\nmodId=\"demo\"\ndisplayName=\"Sample\""},
                {"META-INF/neoforge.mods.toml","[[mods]] # test\nmodId = 'demo'\nlogoFile=\"foo.png\""},
                {"mcmod.info","[{\"modid\":\"sample\"}]"},
                {"litemod.json","{\"name\":\"test\",\"mcversion\":\"1.12.2\"}"}
            };
            int id=0;for(String[] meta:metadata)m.add("mod"+(++id)+".jar",false,f->archive(f,meta));
            archive(new File(m.dir,"junk.jar"),"test","fake");
            archive(new File(m.dir,"not.jar.bak"),"fabric.mod.json",FAB);
            expect(m.list().size()==6);
            p.add("pack.zip",false,f->archive(f,"pack.mcmeta",PACK,"pack.png","png"));
            p.add("tree",true,f->{
                GameStore.save(new File(f,"pack.mcmeta"),"{\"pack\":{\"description\":\"new\",\"min_format\":[75,0],\"max_format\":76}}");
                GameStore.save(new File(f,"assets/x/lang/test.json"),"{}");
            });
            reject(()->p.add("data.zip",false,f->archive(f,"pack.mcmeta",PACK,"data/demo/test.json","{}")));
            reject(()->p.add("bad.zip",false,f->archive(f,"nested/pack.mcmeta",PACK)));
            reject(()->p.add("bad",true,f->GameStore.save(new File(f,"pack.mcmeta"),"{\"pack\":{}}")));
            reject(()->p.add("incomplete",true,f->{GameStore.save(new File(f,"pack.mcmeta"),PACK);throw new IOException();}));
            expect(p.dir.list().length==2&&p.list().size()==2);
            expect(p.list().get(0).meta.image(p.list().get(0).file).length==3);
            expect(p.list().get(1).meta.image(p.list().get(1).file)==null);
            expect(new LocalContent(db,two,A,false).list().isEmpty());
            p.delete(p.list().get(1));p.delete(p.list().get(0));expect(p.list().isEmpty());
            for(LocalContent.Entry e:m.list())m.delete(e);
            expect(m.list().isEmpty()&&m.dir.list().length==2);
            File pack=new File(root,"packs/component"),api=new File(pack,"mods/api.jar");api.getParentFile().mkdirs();
            archive(api,"fabric.mod.json",FAB);
            JSONObject hashes=new JSONObject().put("api.jar",Loaders.digest(api,"SHA-256"));
            GameStore.save(new File(pack,"pack.json"),new JSONObject().put("mods",hashes).toString());
            Profiles.Profile next=db.commit(one,"","1.20.1","component",Collections.emptyList());
            reject(()->new LocalContent(db,one,A,true));
            ActivePack active=new ActivePack(root,next);
            LocalContent managed=new LocalContent(db,next,A,true);
            active.stage(managed.game);managed.toggle(managed.list().get(0));active.stage(managed.game);
            expect(managed.list().size()==1&&managed.list().get(0).disabled);
            managed.delete(managed.list().get(0));active.stage(managed.game);active.stage(managed.game);
            expect(managed.list().isEmpty());
            active.stage(alt.game);expect(alt.list().size()==1);
            managed.add("api.jar",false,f->archive(f,"fabric.mod.json",FAB));
            active.stage(managed.game);expect(managed.list().size()==1);
            db.rename(next,"Renamed");expect(new LocalContent(db,db.get(next.key),A,true).list().size()==1);
            System.out.println("PASS local content, isolation, toggles, filters, icons, pack trees, rollback, managed mods: "+checks);
        }finally{ModPack.remove(root);}
    }
}
