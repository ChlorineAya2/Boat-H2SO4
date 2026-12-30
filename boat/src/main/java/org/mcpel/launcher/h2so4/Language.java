package org.mcpel.launcher.h2so4;
import android.content.Context;
import android.content.res.Resources;
import java.util.concurrent.ConcurrentHashMap;

/** Resolve Android resources without holding a reference to an Activity. */
final class Language {
    static volatile Resources resources;
    static final ConcurrentHashMap<String,Integer> ids=new ConcurrentHashMap<>();
    static void init(Context c){resources=c.getResources();}
    static String get(String key){
        Resources r=resources;
        int id=ids.computeIfAbsent(key,k->r.getIdentifier(k,"string","org.mcpel.launcher.h2so4"));
        return r.getString(id);
    }
}
