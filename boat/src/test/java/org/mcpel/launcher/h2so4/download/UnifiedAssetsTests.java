package org.mcpel.launcher.h2so4.download;

import java.io.File;
import java.nio.file.*;
import java.util.Comparator;
import org.json.JSONObject;
import static org.mcpel.launcher.h2so4.download.BackendTests.sha;

/** Synthetic data only. No audio or game downloads in this test. */
public class UnifiedAssetsTests {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("unified-scan");
        try{
            String disc=sha("SHA-1","disc"),music=sha("SHA-1","music");
            expected=sha("SHA-1","normal");
            GameStore store=new GameStore(dir.toFile(),null){
                void fetch(VerifiedFiles.Item item,java.util.function.BooleanSupplier stop)throws java.io.IOException{
                    if(item.name.endsWith("/"+expected))GameStore.save(file(item),"normal");
                    else if(item.name.endsWith("/"+music))GameStore.save(file(item),"music");
                    else if(item.name.endsWith("/"+disc))GameStore.save(file(item),"disc");
                    else throw new AssertionError("unexpected asset requested: "+item.name);
                }
            };
            GameStore.Plan plan=new GameStore.Plan();
            JSONObject objects=new JSONObject();
            for(String k:new String[]{"minecraft/sounds/records/a.ogg","minecraft/sounds/alias.ogg","minecraft/sounds/music_disc/a.ogg"})
                objects.put(k,new JSONObject().put("hash",disc));
            objects.put("music/test.ogg",new JSONObject().put("hash",music));
            objects.put("minecraft/sounds/effect.ogg",new JSONObject().put("hash",expected));
            String text=new JSONObject().put("objects",objects).toString();
            plan.index=new VerifiedFiles.Item("assets/indexes/t.json\t"+sha("SHA-1",text)+"\thttps://resources.download.minecraft.net/test");
            plan.add(plan.index);GameStore.save(store.file(plan.index),text);
            File track=store.file(GameStore.object(music));
            GameStore.save(track,"corrupt");
            GameStore.Scan scan=store.scan(plan,()->false,s->{});
            require(scan.checked==4&&scan.broken==1&&scan.missing==2&&scan.bad.size()==3&&!scan.complete());
            store.repair(plan,scan,()->false,s->{});
            scan=store.scan(plan,()->false,s->{});
            require(scan.ok()&&scan.complete()&&scan.missing==0&&scan.broken==0);
            GameStore.save(track,"corrupt");
            Files.delete(store.file(GameStore.object(disc)).toPath());
            MusicAssets before=MusicAssets.check(store,plan,null,()->false,s->{});
            require(before.total==2&&before.damaged==1&&before.missing==1&&before.remaining()==2);
            MusicAssets wrong=MusicAssets.check(store,plan,h->h.equals(music)?BackendTests.data("wrong"):null,()->false,s->{});
            require(wrong.restored==0&&wrong.unreadable==1&&GameStore.read(track).equals("corrupt"));
            MusicAssets partial=MusicAssets.check(store,plan,h->h.equals(music)?BackendTests.data("music"):null,()->false,s->{});
            require(partial.restored==1&&partial.remaining()==1);
            try{
                MusicAssets.check(store,plan,h->BackendTests.data("disc"),()->true,s->{});
                throw new AssertionError("cancellation ignored");
            }catch(java.io.InterruptedIOException expectedCancel){}
            MusicAssets done=MusicAssets.check(store,plan,h->{
                if(!h.equals(disc))throw new AssertionError("read an unrelated or verified file");
                return BackendTests.data("disc");
            },()->false,s->{});
            require(done.restored==1&&done.remaining()==0);
            require(MusicAssets.check(store,plan,null,()->false,s->{}).remaining()==0);
            require(store.scan(plan,()->false,s->{}).complete());
            GameStore.save(store.file(plan.index),"corrupt");
            try{
                MusicAssets.check(store,plan,null,()->false,s->{});
                throw new AssertionError("damaged index accepted");
            }catch(java.io.IOException expectedIndex){}
            System.out.println("PASS unified assets and local music repair, aliases, cancellation, partial copy, invalid data and index");
        }finally{
            try(var paths=Files.walk(dir)){
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);
            }
        }
    }
    static String expected;
}
