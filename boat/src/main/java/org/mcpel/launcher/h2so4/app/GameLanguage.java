package org.mcpel.launcher.h2so4.app;

import org.mcpel.launcher.h2so4.download.GameStore;

import java.io.*;
import java.util.*;
import org.json.*;

/** Select from the installed version's asset index. English (US) is in the client JAR. */
public final class GameLanguage {
    public static String choose(File index,String tags){return choose(index,tags,null);}
    public static String choose(File index,String tags,File client){
        SortedSet<String> supported=new TreeSet<>();
        supported.add("en_us");
        try{
            JSONObject objects=new JSONObject(GameStore.read(index)).getJSONObject("objects");
            String prefix="minecraft/lang/";
            for(Iterator<String> it=objects.keys();it.hasNext();){
                String key=it.next();
                if(!key.startsWith(prefix)||!(key.endsWith(".json")||key.endsWith(".lang")))continue;
                String code=key.substring(prefix.length(),key.lastIndexOf('.')).toLowerCase(Locale.ROOT);
                if(code.matches("[a-z]{2,4}(_[a-z0-9]{2,8})?"))supported.add(code);
            }
        }catch(IOException|JSONException ignored){
            // Direct launch can skip missing files. Do not touch existing preferences.
        }
        // Clients before the asset service (e.g. 1.5.2) keep translations in their JAR.
        if(client!=null&&client.isFile())try(java.util.zip.ZipFile jar=new java.util.zip.ZipFile(client)){
            Enumeration<? extends java.util.zip.ZipEntry> entries=jar.entries();
            while(entries.hasMoreElements()){
                String path=entries.nextElement().getName().toLowerCase(Locale.ROOT);
                if(path.matches("(assets/minecraft/)?lang/[a-z]{2,4}(_[a-z0-9]{2,8})?\\.lang"))
                    supported.add(path.substring(path.lastIndexOf('/')+1,path.length()-5));
            }
        }catch(IOException ignored){}
        return choose(supported,tags);
    }
    static String choose(SortedSet<String> codes,String tags){
        for(String tag:tags.split(",")){
            Locale locale=Locale.forLanguageTag(tag.trim());
            String lang=locale.getLanguage();
            String region=locale.getCountry().toLowerCase(Locale.ROOT);
            String script=locale.getScript();
            switch(lang){
                case "iw":lang="he";break;
                case "in":lang="id";break;
                case "ji":lang="yi";break;
                case "nb":lang="no";break;
            }
            if(lang.isEmpty())continue;
            if(lang.equals("zh")){
                boolean hk=region.equals("hk")||region.equals("mo");
                boolean trad=script.equals("Hant")||(!script.equals("Hans")&&(hk||region.equals("tw")));
                if(trad&&hk&&codes.contains("zh_hk"))return "zh_hk";
                if(trad&&codes.contains("zh_tw"))return "zh_tw";
                if(codes.contains("zh_cn"))return "zh_cn";
            }
            String exact=lang+"_"+region;
            if(codes.contains(exact))return exact;
            if(codes.contains(lang))return lang;
            String common=lang+"_"+lang;
            switch(lang){
                case "en":common="en_us";break;
                case "pt":common="pt_br";break;
                case "es":common=region.equals("419")?"es_mx":"es_es";break;
                case "ar":common="ar_sa";break;
                case "sr":common=script.equals("Latn")?"sr_cs":"sr_sp";break;
            }
            if(codes.contains(common))return common;
            for(String code:codes)if(code.startsWith(lang+"_"))return code;
        }
        return "en_us";
    }
    public static String format(String code,boolean old){
        if(code==null||!code.matches("[a-z]{2,4}(_[a-z0-9]{2,8})?"))code="en_us";
        int split=code.indexOf('_');
        return old&&split>=0?code.substring(0,split+1)+code.substring(split+1).toUpperCase(Locale.ROOT):code;
    }
}
