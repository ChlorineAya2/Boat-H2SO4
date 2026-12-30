package org.mcpel.launcher.h2so4.download;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;

public class CatalogTests {
    static void require(boolean val,String name){if(!val)throw new AssertionError(name);}
    static class Local extends GameStore{
        int downloaded;
        final File cache;
        Local(File temp,File cache){super(temp,n->new FileInputStream(new File("lists",n)));this.cache=cache;}
        @Override void fetch(VerifiedFiles.Item item,java.util.function.BooleanSupplier stop)throws IOException{
            File source=VerifiedFiles.child(cache,item.name);
            if(item.name.startsWith("catalog/metadata/"))source=new File("meta/1.20.1.json");
            try(InputStream in=new FileInputStream(source)){VerifiedFiles.install(in,file(item),item.hash,stop);}
            synchronized(this){downloaded++;}
        }
    }
    public static void main(String[] args)throws Exception{
        List<Entry> catalog=catalog(Files.readString(Path.of(args[0])));
        System.out.println("release="+catalog.stream().filter(e->e.type.equals("release")).count()+" total="+catalog.size());
        File temp=Files.createTempDirectory(Path.of("."),"game-fixture-").toFile();
        try{
            Local store=new Local(temp,new File(args[1]));
            store.migrate();require(store.installed().isEmpty(),"fresh");
            Entry target=null;int old=0,count=0;
            for(Entry e:catalog){
                Path path=Path.of("meta",e.id+".json");
                if(!Files.isRegularFile(path))path=Path.of("catalog-test",e.id+".json");
                if(!Files.isRegularFile(path))continue;
                require(VerifiedFiles.valid(path.toFile(),e.meta.hash),"meta "+e.id);
                Plan p=parse(e,new JSONObject(Files.readString(path)),0);count++;
                if(e.id.equals("1.20.1"))target=e;
                if(previous(e.id)!=null){
                    old++;
                    Plan prev=store.legacy(previous(e.id));
                    require(prev.core.keySet().equals(p.core.keySet()),"library mismatch "+e.id);
                    require(p.spec.java==prev.spec.java&&p.spec.index.equals(prev.spec.index)&&p.spec.sdl==prev.spec.sdl&&p.spec.renderer==prev.spec.renderer&&p.spec.jna.equals(prev.spec.jna),"runtime mismatch "+e.id);
                }else{
                    int need=0;
                    for(var item:p.core.values())if(!VerifiedFiles.valid(new File(args[1],item.name),item.hash))need++;
                    System.out.println(e.id+" Java "+p.spec.java+" core missing="+need);
                }
            }
            System.out.println("parsed "+count+" legacy "+old);
            require(old==13&&target!=null,"legacy regression");
            try{store.install(target,()->true,s->{});throw new AssertionError("cancel");}catch(InterruptedIOException good){}
            require(store.installed().isEmpty(),"cancel left receipt");
            store.install(target,()->false,s->{});
            require(store.installed().equals(List.of(target.id)),"publish");
            Plan plan=store.plan(target.id);
            Scan ok=store.scan(plan,()->false,s->{});
            require(ok.ok()&&ok.checked>3000&&plan.spec.data==3465,"clean");
            int before=store.downloaded;
            File client=store.file(plan.client);
            Files.writeString(client.toPath(),"bad");
            Files.delete(store.file(plan.index).toPath());
            Scan bad=store.scan(plan,()->false,s->{});
            require(bad.missing==1&&bad.broken==1&&bad.incompleteIndex,"bad status");
            require(store.downloaded==before&&Files.readString(client.toPath()).equals("bad"),"check wrote data");
            store.repair(plan,bad,()->false,s->{});
            require(store.downloaded==before+2,"selective repair");
            Files.writeString(store.file(target.meta).toPath(),"broken");
            try{store.plan(target.id);throw new AssertionError("metadata");}catch(IOException expected){}
            store.recover(target.id,()->false,s->{});
            require(store.downloaded==before+3,"metadata recovery");
            System.out.println("PASS verification repair cancellation metadata checked="+ok.checked);
        }finally{
            try(var paths=Files.walk(temp.toPath())){for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);}
        }
    }
}
