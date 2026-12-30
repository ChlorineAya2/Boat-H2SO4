package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.app.Language;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.JSONObject;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.*;

/** Match the installed version's asset index against a player-selected local copy. */
final class MusicAssets {
    interface Library { InputStream open(String hash)throws IOException; }
    int total,missing,damaged,restored,unreadable;
    int remaining(){return missing+damaged-restored;}

    static MusicAssets check(GameStore store,GameStore.Plan plan,Library library,
                             BooleanSupplier cancel,GameStore.Progress progress)throws Exception{
        if(plan.index==null||!valid(store.file(plan.index),plan.index.hash))
            throw new IOException(Language.get("music_index"));
        JSONObject objects=new JSONObject(GameStore.read(store.file(plan.index))).getJSONObject("objects");
        Set<String> hashes=GameStore.musicHashes(objects,cancel);
        MusicAssets result=new MusicAssets();
        result.total=hashes.size();
        int i=0;
        for(String hash:hashes){
            GameStore.check(cancel);
            File target=store.file(GameStore.object(hash));
            progress.show(Language.get(library==null?"music_check":"music_copy")+"  "+(++i)+" / "+result.total);
            if(valid(target,hash))continue;
            if(target.exists())result.damaged++;else result.missing++;
            if(library==null)continue;
            try(InputStream in=library.open(hash)){
                if(in==null)continue;
                install(in,target,hash,cancel);
                result.restored++;
            }catch(IOException e){
                GameStore.check(cancel);
                result.unreadable++;
            }
        }
        return result;
    }
}
