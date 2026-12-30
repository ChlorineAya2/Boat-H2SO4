package org.mcpel.launcher.h2so4;

import java.io.File;
import java.nio.file.*;
import java.util.Comparator;
import org.json.JSONObject;
import static org.mcpel.launcher.h2so4.BackendTests.sha;

/** Synthetic data only. No audio or game downloads in this test. */
public class UnifiedAssetsTests {
    static void require(boolean ok){if(!ok)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path dir=Files.createTempDirectory("unified-scan");
        try{
            GameStore store=new GameStore(dir.toFile(),null){
                void fetch(VerifiedFiles.Item item,java.util.function.BooleanSupplier stop)throws java.io.IOException{
                    if(!item.name.endsWith("/"+expected))throw new AssertionError("local-only asset requested");
                    GameStore.save(file(item),"normal");
                }
            };
            GameStore.Plan plan=new GameStore.Plan();
            String disc=sha("SHA-1","disc"),music=sha("SHA-1","music");
            expected=sha("SHA-1","normal");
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
            require(scan.checked==4&&scan.broken==1&&scan.missing==2&&scan.bad.size()==1&&!scan.complete());
            store.repair(plan,scan,()->false,s->{});
            scan=store.scan(plan,()->false,s->{});
            require(scan.ok()&&!scan.complete()&&scan.missing==1&&scan.broken==1);
            GameStore.save(track,"music");GameStore.save(store.file(GameStore.object(disc)),"disc");
            require(store.scan(plan,()->false,s->{}).complete());
            System.out.println("PASS unified asset counts, aliases, corruption, repair and local recheck");
        }finally{
            try(var paths=Files.walk(dir)){
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);
            }
        }
    }
    static String expected;
}
