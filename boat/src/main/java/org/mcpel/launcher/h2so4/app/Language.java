package org.mcpel.launcher.h2so4.app;

import android.content.Context;
import android.content.res.Resources;
import java.util.concurrent.ConcurrentHashMap;

/** Resolve Android resources without holding a reference to an Activity. */
public final class Language {
    static volatile Resources resources;
    static final ConcurrentHashMap<String,Integer> ids=new ConcurrentHashMap<>();
    private static String packageName;
    public static void init(Context c){packageName=c.getPackageName();resources=c.getResources();}
    public static String get(String key){
        Resources r=resources;
        int id=ids.computeIfAbsent(key,k->r.getIdentifier(k,"string",packageName));
        return r.getString(id);
    }
}
