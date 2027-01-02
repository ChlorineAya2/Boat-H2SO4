package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import org.json.*;

/** Read metadata and icons only. No class loading and no archive extraction. */
final class PackMetadata {
    final String label,kind,icon,modId;
    String packRange="";
    private PackMetadata(String label,String kind,String icon){this(label,kind,icon,"");}
    private PackMetadata(String label,String kind,String icon,String modId){
        this.modId=modId;
        this.label=label.length()>160?"":label.replaceAll("\\p{Cntrl}"," ").trim();
        this.kind=kind;this.icon=icon;
    }
    static byte[] read(File file,ZipFile zip,String path,int limit)throws IOException{
        InputStream source;
        if(zip==null){
            if(!path.equals("pack.mcmeta")&&!path.equals("pack.png")&&!path.equals("icon.png"))return null;
            File child=new File(file,path);
            if(!Files.isRegularFile(child.toPath(),LinkOption.NOFOLLOW_LINKS)||child.length()>limit)return null;
            source=Files.newInputStream(child.toPath());
        }else{
            ZipEntry e=zip.getEntry(path);
            if(e==null||e.isDirectory()||e.getSize()>limit)return null;
            source=zip.getInputStream(e);
        }
        try(InputStream in=source;ByteArrayOutputStream bytes=new ByteArrayOutputStream()){
            byte[] buf=new byte[8192];
            for(int n;(n=in.read(buf))!=-1;){
                if(bytes.size()+n>limit)return null;
                bytes.write(buf,0,n);
            }
            return bytes.toByteArray();
        }
    }
    static String text(File file,ZipFile z,String name)throws IOException{
        byte[] bytes=read(file,z,name,1024*1024);
        return bytes==null?"":new String(bytes,StandardCharsets.UTF_8).replaceFirst("^\\uFEFF","").trim();
    }
    private static boolean number(Object n){
        return n instanceof Number&&((Number)n).doubleValue()>=0&&((Number)n).doubleValue()==((Number)n).intValue();
    }
    private static boolean format(Object v){
        if(number(v))return true;
        if(!(v instanceof JSONArray))return false;
        JSONArray a=(JSONArray)v;
        return (a.length()==1||a.length()==2&&number(a.opt(1)))&&number(a.opt(0));
    }
    private static final Pattern DATA_PATH=Pattern.compile("data/[a-z0-9_.-]+/[^/]+/.+");
    private static PackMetadata pack(File file,ZipFile z,boolean datapack)throws Exception{
        JSONObject p=new JSONObject(text(file,z,"pack.mcmeta")).getJSONObject("pack");
        Object desc=p.opt("description");
        if(!(desc instanceof String||desc instanceof JSONObject||desc instanceof JSONArray))return null;
        if(!number(p.opt("pack_format"))&&!(format(p.opt("min_format"))&&format(p.opt("max_format"))))return null;
        // A data-only pack can have identical metadata, but belongs in a world's datapacks.
        boolean assets=false,data=false;
        if(z==null){
            assets=new File(file,"assets").isDirectory();
            data=datapack?DataPacks.hasContent(file):new File(file,"data").isDirectory();
        }else{
            for(Enumeration<? extends ZipEntry> it=z.entries();it.hasMoreElements()&&!(datapack?data:assets);){
                ZipEntry entry=it.nextElement();
                String path=entry.getName();
                if(path.startsWith("assets/"))assets=true;
                if(path.startsWith("data/")&&(!datapack||!entry.isDirectory()&&DATA_PATH.matcher(path).matches()))data=true;
            }
        }
        if(datapack?!data:data&&!assets)return null;
        PackMetadata m=new PackMetadata("",z==null?Language.get("local_folder"):"ZIP","pack.png");
        // 数据包和资源包的格式编号含义不同，数据包直接显示声明的格式，避免误用资源包版本范围。
        m.packRange=datapack?getDataFormat(p):packRange(p);
        return m;
    }
    static String getDataFormat(JSONObject p){
        Object low=p.opt("min_format"),high=p.opt("max_format");
        if(!format(low)||!format(high))low=high=p.opt("pack_format");
        return Language.get("pack_format_label")+value(low)+(value(low).equals(value(high))?"":" – "+value(high));
    }
    // Java Edition release boundaries from version.json (mcmeta summary/versions).
    static final String[] FORMATS={
        "1:1.6.1:1.8.9","2:1.9:1.10.2","3:1.11:1.12.2","4:1.13:1.14.4","5:1.15:1.16.1",
        "6:1.16.2:1.16.5","7:1.17:1.17.1","8:1.18:1.18.2","9:1.19:1.19.2","12:1.19.3",
        "13:1.19.4","15:1.20:1.20.1","18:1.20.2","22:1.20.3:1.20.4","32:1.20.5:1.20.6",
        "34:1.21:1.21.1","42:1.21.2:1.21.3","46:1.21.4","55:1.21.5","63:1.21.6","64:1.21.7:1.21.8",
        "69:1.21.9:1.21.10","75:1.21.11","84:26.1:26.1.2","88:26.2","97:26.3","104:26.4:26.4.1"
    };
    private static int major(Object x){return x instanceof JSONArray?((JSONArray)x).optInt(0,-1):number(x)?((Number)x).intValue():-1;}
    private static int minor(Object x){return x instanceof JSONArray?((JSONArray)x).optInt(1,0):0;}
    private static String value(Object x){return major(x)+(minor(x)>0?"."+minor(x):"");}
    static String packRange(JSONObject p){
        Object lo=p.opt("pack_format"),hi=lo,formats=p.opt("supported_formats");
        if(format(p.opt("min_format"))&&format(p.opt("max_format"))){
            lo=p.opt("min_format");hi=p.opt("max_format");
        }else if(formats instanceof JSONObject){
            lo=((JSONObject)formats).opt("min_inclusive");hi=((JSONObject)formats).opt("max_inclusive");
        }else if(formats instanceof JSONArray&&((JSONArray)formats).length()==2){
            lo=((JSONArray)formats).opt(0);hi=((JSONArray)formats).opt(1);
        }else if(number(formats))lo=hi=formats;
        if(!format(lo)||!format(hi)||major(lo)>major(hi))lo=hi=p.opt("pack_format");
        if(!format(lo))return Language.get("version_unknown");
        String start="",end="";
        for(String row:FORMATS){
            String[] parts=row.split(":");
            int code=Integer.parseInt(parts[0]);
            if(code<major(lo)||code>major(hi)||code==major(lo)&&minor(lo)>0)continue;
            if(start.isEmpty())start=parts[1];
            end=parts[parts.length-1];
        }
        if(!start.isEmpty()&&major(hi)<=104)return "MC "+start+(start.equals(end)?"":" – "+end);
        return Language.get("pack_format_label")+value(lo)+(value(lo).equals(value(hi))?"":" – "+value(hi));
    }
    private static String string(JSONObject o,String key){
        return o!=null&&o.opt(key) instanceof String?o.optString(key).trim():"";
    }
    private static String icon(JSONObject o){
        JSONObject sizes=o.optJSONObject("icon");
        if(sizes==null)return string(o,"icon");
        int best=Integer.MAX_VALUE;String result="";
        for(Iterator<String> it=sizes.keys();it.hasNext();){
            String key=it.next();
            try{
                int size=Integer.parseInt(key);
                if(size>0&&Math.abs(size-128)<best&&!string(sizes,key).isEmpty()){
                    result=string(sizes,key);best=Math.abs(size-128);
                }
            }catch(NumberFormatException ignored){}
        }
        return result;
    }
    private static PackMetadata jsonMod(String type,JSONObject o,JSONObject details){
        String id=string(o,"id");
        if(!id.matches("[a-z][a-z0-9_-]{1,63}")||string(o,"version").isEmpty()||
            id.equals("fabricloader")||id.equals("quilt_loader"))return null;
        String title=string(details,"name");
        String path=icon(details);
        return new PackMetadata(title.isEmpty()?id:title,type,path.isEmpty()?"assets/"+id+"/icon.png":path,id);
    }
    private static final Pattern FIELD=Pattern.compile("^\\s*(modId|displayName|logoFile)\\s*=\\s*([\"'])(.*?)\\2\\s*(?:#.*)?$");
    private static PackMetadata forge(String data,String kind){
        boolean section=false;
        String id="",title="",path="";
        for(String line:data.split("\n")){
            String s=line.trim();
            if(s.startsWith("[")){
                if(section)break;
                section=s.matches("\\[\\[\\s*mods\\s*\\]\\]\\s*(?:#.*)?");
            }else if(section){
                Matcher m=FIELD.matcher(s);
                if(m.matches())switch(m.group(1)){
                    case "modId":id=m.group(3);break;
                    case "displayName":title=m.group(3);break;
                    case "logoFile":path=m.group(3);break;
                }
            }
        }
        return id.matches("[a-z][a-z0-9_]{1,63}")?new PackMetadata(title.isEmpty()?id:title,kind,path,id):null;
    }
    private static PackMetadata mod(File f,ZipFile z)throws Exception{
        if(z.getEntry("install_profile.json")!=null)return null;
        if(z.getEntry("fabric.mod.json")!=null){
            JSONObject o=new JSONObject(text(f,z,"fabric.mod.json"));
            PackMetadata m=jsonMod("Fabric",o,o);
            if(m!=null)return m;
        }
        if(z.getEntry("quilt.mod.json")!=null){
            JSONObject o=new JSONObject(text(f,z,"quilt.mod.json")).getJSONObject("quilt_loader");
            PackMetadata m=jsonMod("Quilt",o,o.optJSONObject("metadata"));
            if(m!=null)return m;
        }
        for(String type:new String[]{"NeoForge","Forge"}){
            String path="META-INF/"+(type.equals("Forge")?"":"neoforge.")+"mods.toml";
            if(z.getEntry(path)!=null){
                PackMetadata m=forge(text(f,z,path),type);
                if(m!=null)return m;
            }
        }
        if(z.getEntry("optifine/OptiFineTweaker.class")!=null||z.getEntry("optifine/OptiFineForgeTweaker.class")!=null)
            return new PackMetadata("OptiFine","OptiFine","");
        // LiteLoader archives can also carry mcmod.info for the Forge mod list.
        if(z.getEntry("litemod.json")!=null){
            JSONObject o=new JSONObject(text(f,z,"litemod.json"));
            String id=string(o,"name");
            if(!id.isEmpty()&&!string(o,"mcversion").isEmpty())
                return new PackMetadata(id,"LiteLoader",string(o,"logoFile"),"lite:"+id.toLowerCase(Locale.ROOT));
        }
        if(z.getEntry("mcmod.info")!=null){
            Object obj=new JSONTokener(text(f,z,"mcmod.info")).nextValue();
            if(obj instanceof JSONObject&&((JSONObject)obj).has("modList"))obj=((JSONObject)obj).getJSONArray("modList");
            JSONObject o=obj instanceof JSONArray?((JSONArray)obj).getJSONObject(0):(JSONObject)obj;
            String id=string(o,"modid");
            if(!id.isEmpty())return new PackMetadata(string(o,"name").isEmpty()?id:string(o,"name"),"Forge",string(o,"logoFile"),id);
        }
        return null;
    }
    static PackMetadata inspect(File f,boolean mods){
        return inspect(f,mods,false);
    }
    static PackMetadata inspect(File f,boolean mods,boolean data){
        try{
            if(Files.isSymbolicLink(f.toPath()))return null;
            if(f.isDirectory())return mods?null:pack(f,null,data);
            if(!f.isFile())return null;
            try(ZipFile zip=new ZipFile(f)){return mods?mod(f,zip):pack(f,zip,data);}
        }catch(Exception|StackOverflowError invalid){return null;}
    }
    byte[] image(File f){
        if(icon.isEmpty()||Files.isSymbolicLink(f.toPath()))return null;
        try(ZipFile z=f.isDirectory()?null:new ZipFile(f)){
            return read(f,z,icon.replaceFirst("^/+",""),4*1024*1024);
        }catch(Exception ignored){return null;}
    }
}
