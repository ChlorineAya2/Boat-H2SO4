package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.loader.Loaders;
import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import java.util.function.BooleanSupplier;
import org.json.*;

/** 译名来自 MCDB，简介来自 MCIM。第三方服务只提供展示信息，版本和下载仍由 Modrinth 校验。 */
final class ResourceTranslations {
    static final String TITLES="https://mcdb.astral.fan/api/v1/i18n/";
    static final String SEARCH="https://search.mcdb.astral.fan/v1/search";
    static final String SUMMARY="https://mod.mcimirror.top/translate/modrinth";
    static final long DAY=86400000L;
    final File cache;
    final boolean chinese;
    ResourceTranslations(File dir,boolean chinese){
        cache=new File(dir,"resource-i18n");this.chinese=chinese;
    }
    static boolean hasHan(String value){
        return value.codePoints().anyMatch(cp->Character.UnicodeScript.of(cp)==Character.UnicodeScript.HAN);
    }
    static String request(String url,JSONObject body,BooleanSupplier stop)throws Exception{
        GameStore.check(stop);
        HttpURLConnection c=(HttpURLConnection)new URL(url).openConnection();
        try{
            c.setConnectTimeout(4200);c.setReadTimeout(5200);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent","ChlorineAya2/"+AppVersion.userAgent()+" (https://github.com/ChlorineAya2/Boat-H2SO4)");
            c.setRequestProperty("Accept","application/json");
            if(body!=null){
                c.setRequestMethod("POST");c.setDoOutput(true);
                c.setRequestProperty("Content-Type","application/json; charset=utf-8");
                byte[] bytes=body.toString().getBytes(StandardCharsets.UTF_8);
                c.setFixedLengthStreamingMode(bytes.length);
                try(OutputStream out=c.getOutputStream()){out.write(bytes);}
            }
            if(c.getResponseCode()!=200)throw new IOException("HTTP "+c.getResponseCode());
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=c.getInputStream()){Loaders.copy(in,data,4194304,stop);}
            return data.toString("UTF-8");
        }finally{c.disconnect();}
    }
    static final class Query {
        final String text;
        final Map<String,String> names=new LinkedHashMap<>();
        Query(String text){this.text=text;}
    }
    // 通用词及常见别名走市场全文搜索，避免模糊译名接口的条数限制漏掉热门项目。
    static String keyword(String text){
        switch(text){
            case "钠":return "Sodium";
            case "锂":return "Lithium";
            case "玉":return "Jade";
            case "虹膜":return "Iris";
            case "光影":return "Shader";
            case "机械动力":return "Create";
            case "小地图":return "Minimap";
            case "地图":return "Map";
            case "背包":return "Backpack";
            case "优化":case "性能":return "Optimization";
            case "模组菜单":return "Mod Menu";
            case "高清":return "HD";
            case "原版":return "Vanilla";
            case "生物动作优化":return "Fresh Animations";
            case "矿物":return "Ore";
            case "冒险":return "Adventure";
            default:return text;
        }
    }
    Query resolve(String text,String type,BooleanSupplier stop)throws IOException{
        String term=keyword(text);
        Query result=new Query(term);
        if(!hasHan(term))return result;
        try{
            JSONObject body=new JSONObject().put("q",text).put("limit",50).put("type",type);
            return matches(text,type,new JSONObject(request(SEARCH,body,stop)).getJSONArray("hits"));
        }catch(Exception offline){GameStore.check(stop);return result;}
    }
    static Query matches(String text,String type,JSONArray hits){
        Query result=new Query(text);
        for(int i=0;i<hits.length()&&result.names.size()<50;i++){
            JSONObject h=hits.optJSONObject(i);
            if(h==null||!matchesType(type,h.optString("type")))continue;
            String id=h.optString("id","");
            if(id.matches("[a-zA-Z0-9]{2,32}"))result.names.put(id,translation(h,"zh",160));
        }
        return result;
    }
    static String translation(JSONObject x,String key,int limit){
        if(x==null)return "";
        String value=x.optString(key,"").trim();
        return value.length()<=limit&&hasHan(value)&&!value.matches("(?s).*\\p{Cc}.*")?value:"";
    }
    JSONObject read(File f){
        try{if(f.isFile()&&f.length()<=4194304)return new JSONObject(GameStore.read(f));}
        catch(Exception ignored){}
        return null;
    }
    static void save(File f,JSONObject json){
        try{GameStore.save(f,json.toString());}catch(IOException ignored){}
    }
    // MCDB 按项目 ID 前两字节分片。仅缓存访问过的分片，断网时允许沿用已有译名。
    JSONObject title(String id,String type,BooleanSupplier stop){
        if(!chinese||!id.matches("[A-Za-z0-9]{2,32}")||stop.getAsBoolean())return null;
        String hex=Integer.toHexString(id.charAt(0))+Integer.toHexString(id.charAt(1));
        File f=new File(cache,hex+".json");
        JSONObject data=read(f);
        if(data==null||System.currentTimeMillis()-f.lastModified()>7*DAY)try{
            JSONObject newer=new JSONObject(request(TITLES+hex+".json",null,stop));
            if(newer.length()>0){data=newer;save(f,data);}
        }catch(Exception ignored){}
        JSONObject row=data==null?null:data.optJSONObject(id);
        return row!=null&&matchesType(type,row.optString("type"))?row:null;
    }
    // 一些同时提供模组和数据包的项目在译名库里只标为 mod，最终的类型仍由市场和文件校验确认。
    private static boolean matchesType(String requested,String actual){
        return requested.equals(actual)||requested.equals("datapack")&&actual.equals("mod");
    }
    void localize(Modrinth.Project p,String type,BooleanSupplier stop){
        if(!chinese||!p.zh.isEmpty())return;
        JSONObject row=title(p.id,type,stop);
        p.zh=translation(row,"zh",160);
    }
    Map<String,String> descriptions(List<Modrinth.Project> projects,BooleanSupplier stop){
        Map<String,String> out=new HashMap<>();
        if(!chinese||projects.isEmpty())return out;
        try{
            JSONArray ids=new JSONArray();
            for(Modrinth.Project p:projects)ids.put(p.id);
            JSONArray rows=new JSONArray(request(SUMMARY,new JSONObject().put("project_ids",ids),stop));
            for(int i=0;i<rows.length();i++){
                JSONObject row=rows.optJSONObject(i);
                String value=translation(row,"translated",1000);
                if(value.isEmpty())continue;
                for(Modrinth.Project p:projects)if(p.id.equals(row.optString("project_id"))&&
                    p.summary.equals(row.optString("original","").trim()))out.put(p.id,value);
            }
        }catch(Exception ignored){}
        return out;
    }
    // 文件名与网络标识分离，限制 UTF-8 长度并为禁用后缀留空间。
    static String fileName(String original,String zh,String number,String loader){
        if(!hasHan(zh)||original.lastIndexOf('.')<1)return original;
        String label=clean(zh,44);
        if(!hasHan(label))return original;
        String version=clean(number,28);
        String suffix=loader.isEmpty()||version.toLowerCase(Locale.ROOT).contains(loader)?"":"-"+loader;
        return label+suffix+(version.isEmpty()?"":"-"+version)+original.substring(original.lastIndexOf('.'));
    }
    static String clean(String input,int count){
        String value=input.replaceAll("[\\\\/:*?\"<>|\\p{C}]","_").replaceFirst("^[. ]+","").trim();
        int end=value.offsetByCodePoints(0,Math.min(count,value.codePointCount(0,value.length())));
        String part=value.substring(0,end);
        while(part.getBytes(StandardCharsets.UTF_8).length>count*3)
            part=part.substring(0,part.offsetByCodePoints(part.length(),-1));
        return part.replaceFirst("[. ]+$","");
    }
}
