package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.loader.Loaders;
import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.*;

/** 管理页只读已安装资源。关联记录独立于兼容性索引，不把第三方译名当作前置或版本依据。 */
final class LocalResourceNames {
    final ResourceTranslations translations;
    final String type;
    LocalResourceNames(ResourceTranslations translations,boolean mods){
        this(translations,mods?"mod":"resourcepack");
    }
    LocalResourceNames(ResourceTranslations translations,String type){this.translations=translations;this.type=type;}
    File file(String hash){return new File(translations.cache,"hash/"+hash+".json");}
    static String project(JSONObject row,String hash){
        if(row==null)return "";
        String id=row.optString("project_id","");
        JSONArray files=row.optJSONArray("files");
        if(files==null||!id.matches("[A-Za-z0-9]{2,32}"))return "";
        for(int i=0;i<files.length();i++){
            JSONObject f=files.optJSONObject(i);
            JSONObject hashes=f==null?null:f.optJSONObject("hashes");
            if(hashes!=null&&hash.equalsIgnoreCase(hashes.optString("sha512")))return id;
        }
        return "";
    }
    // 只批量查询未知文件的 SHA-512，不上传文件名、路径和内容。失败不算未收录，未收录一天后再试。
    Map<LocalContent.Entry,JSONObject> identify(List<LocalContent.Entry> entries,JSONObject index,BooleanSupplier stop){
        Map<LocalContent.Entry,JSONObject> result=new LinkedHashMap<>();
        Map<String,List<LocalContent.Entry>> pending=new LinkedHashMap<>();
        for(LocalContent.Entry e:entries){
            if(stop.getAsBoolean())return result;
            if(!e.file.isFile()||java.nio.file.Files.isSymbolicLink(e.file.toPath()))continue;
            try{
                JSONObject origin=e.info==null?null:e.info.origin;
                if(origin==null){
                    String hash=Loaders.digest(e.file,"SHA-512");
                    origin=index.optJSONObject(hash);
                    if(origin==null){
                        File f=file(hash);
                        origin=translations.read(f);
                        if(origin==null||System.currentTimeMillis()-f.lastModified()>
                            (origin.optString("project","").isEmpty()?1:30)*ResourceTranslations.DAY){
                            pending.computeIfAbsent(hash,k->new ArrayList<>()).add(e);
                        }
                    }
                }
                if(origin!=null&&!origin.optString("project","").isEmpty())result.put(e,origin);
            }catch(Exception unreadable){/* 文件在刷新期间被移走。 */}
        }
        if(!pending.isEmpty())try{
            JSONObject body=new JSONObject().put("algorithm","sha512").put("hashes",new JSONArray(pending.keySet()));
            JSONObject rows=new JSONObject(ResourceTranslations.request(Modrinth.API+"version_files",body,stop));
            for(String hash:pending.keySet()){
                GameStore.check(stop);
                String id=project(rows.optJSONObject(hash),hash);
                JSONObject record=new JSONObject().put("project",id);
                ResourceTranslations.save(file(hash),record);
                if(!id.isEmpty())for(LocalContent.Entry e:pending.get(hash))result.put(e,record);
            }
        }catch(Exception offline){/* 匹配可选，离线仍可管理。 */}
        return result;
    }
    static final class Label {
        final String original,zh;
        Label(String original,String zh){
            this.original=original.length()<=160?original.replaceAll("\\p{Cntrl}"," ").trim():"";
            this.zh=zh;
        }
    }
    // ZIP 内通常没有项目原名。优先读校验值关联的安装记录，外部包再用同一市场项目的中英对照。
    Label label(JSONObject origin,BooleanSupplier stop){
        if(!type.equals(origin.optString("type",type)))return new Label("","");
        String original=origin.optString("title","");
        String zh=ResourceTranslations.translation(origin,"zh",160);
        if(zh.isEmpty()||original.isEmpty()){
            JSONObject row=translations.title(origin.optString("project",""),type,stop);
            if(row!=null){
                if(original.isEmpty())original=row.optString("en","");
                if(zh.isEmpty())zh=ResourceTranslations.translation(row,"zh",160);
            }
        }
        return new Label(original,zh);
    }
}
