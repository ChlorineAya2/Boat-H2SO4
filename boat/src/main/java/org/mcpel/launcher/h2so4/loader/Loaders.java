package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.Sources;

import org.json.*;
import java.util.*;
import java.io.*;
import java.util.function.BooleanSupplier;
import java.util.regex.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.net.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;

public final class Loaders {
    public enum Kind {
        FORGE("Forge"), NEO("NeoForge"), FABRIC("Fabric"), QUILT("Quilt"), OPTI("OptiFine"),
        LITE("LiteLoader"), LEGACY("LegacyFabric"), LABY("LabyMod"), API("Fabric API");
        public final String title;Kind(String s){title=s;}
        public String modrinth(){
            switch(this){
                case FORGE:return "forge";
                case NEO:return "neoforge";
                case FABRIC:return "fabric";
                case QUILT:return "quilt";
                case LEGACY:return "legacy-fabric";
                case LITE:return "liteloader";
                default:return null;
            }
        }
        public String icon(){return (this==API?FABRIC:this).title.toLowerCase(Locale.ROOT);}
    }
    static final String FM="https://maven.minecraftforge.net/",NF="https://maven.neoforged.net/releases/",
        BM="https://bmclapi2.bangbang93.com/",FA="https://maven.fabricmc.net/",LG="https://maven.legacyfabric.net/",
        QU="https://maven.quiltmc.org/repository/release/",LA="https://releases.r2.labymod.net/api/v1/",
        MC="https://libraries.minecraft.net/",CENTRAL="https://repo.maven.apache.org/maven2/";
    public static final class Choice {
        public final Kind k;public final String ver,url,hash,forge;final JSONObject row;
        public Choice(Kind k,String version,String url,String hash,String forge,JSONObject row)throws Exception{
            this.k=k;this.ver=safe(version);this.url=url;this.hash=hash;this.row=row;
            // Re-read the original declaration for profiles saved before build numbers were supported.
            this.forge=k==Kind.OPTI?forgeRequirement(row!=null&&row.has("forge")?row.optString("forge",""):forge):forge;
        }
        public Choice(JSONObject j)throws Exception{this(Kind.valueOf(j.getString("kind")),j.getString("version"),j.getString("url"),j.optString("hash"),j.optString("forge"),j.optJSONObject("row"));}
        public JSONObject json()throws Exception{return new JSONObject().put("kind",k.name()).put("version",ver).put("url",url).put("hash",hash).put("forge",forge).put("row",row);}
        String file(String base){return k.title.replace(" ","")+"-"+base+"-"+ver+".jar";}
        public String label(){return k.title+" "+ver;}
    }
    private static final Pattern FORGE_REQUIREMENT=Pattern.compile("(?i)^(?:forge\\s*)?(?:#\\s*(\\d+)|(\\d+(?:\\.\\d+)*))$");
    static String forgeRequirement(String text){
        Matcher m=FORGE_REQUIREMENT.matcher(text.trim());
        if(!m.matches())return "";
        if(m.group(1)!=null)return "#"+m.group(1);
        String v=m.group(2);
        return v.contains(".")?v:"#"+v;
    }
    static boolean forgeMatches(String version,String requirement){
        // The Maven branch (e.g. -1.7.10) is needed for downloads, but is not a build number.
        String core=version.split("-",2)[0];
        if(requirement.isEmpty()||!core.matches("\\d+(?:\\.\\d+)+"))return false;
        return requirement.startsWith("#")?core.substring(core.lastIndexOf('.')+1).equals(requirement.substring(1)):core.equals(requirement);
    }
    static boolean asMod(Kind k,Collection<Choice> parts){
        if(k==Kind.API)return true;
        if(k==Kind.OPTI)for(Choice c:parts)if(c.k==Kind.FORGE)return true;
        return false;
    }
    public static String label(String base,Collection<Choice> parts){
        StringBuilder b=new StringBuilder(base);
        for(Choice c:parts)b.append("-").append(c.k.title.replace(" ","")).append("-").append(c.ver);
        return b.toString();
    }
    public static String warning(String base,Collection<Choice> parts){
        if(base.matches("1\\.(?:[0-9]|1[0-2])(?:\\..*)?"))return null;
        boolean opt=false;String other=null;
        for(Choice c:parts){
            if(c.k==Kind.OPTI)opt=true;
            else if(c.k!=Kind.API)other=c.k.title;
        }
        return opt&&other!=null?Language.get("msg_combination_not_recommended_recent_optifine_builds_and")+other+Language.get("msg_may_conflict_causing_crashes_or_visual_glitches"):null;
    }
    public static String conflict(String base,Collection<Choice> parts){
        EnumMap<Kind,Choice> set=new EnumMap<>(Kind.class);
        for(Choice c:parts)if(set.put(c.k,c)!=null)return Language.get("msg_choose_one_version_per_component");
        if(set.containsKey(Kind.API)&&!set.containsKey(Kind.FABRIC))return Language.get("msg_fabric_api_requires_fabric");
        Choice primary=null;
        for(Choice c:parts){
            if(c.k==Kind.API||c.k==Kind.OPTI||c.k==Kind.LITE)continue;
            if(primary!=null)return primary.k.title+Language.get("msg_and")+c.k.title+Language.get("msg_cannot_run_together");
            primary=c;
        }
        if(primary!=null&&primary.k!=Kind.FORGE&&(set.containsKey(Kind.OPTI)||set.containsKey(Kind.LITE)))
            return primary.k.title+Language.get("msg_cannot_be_combined_directly_with_the_selected");
        Choice opt=set.get(Kind.OPTI);
        if(opt!=null&&opt.row!=null&&!base.equals(opt.row.optString("mcversion",base)))return Language.get("msg_installer_targets_another_game_version");
        if(primary!=null&&opt!=null&&!forgeMatches(primary.ver,opt.forge))
            return opt.forge.isEmpty()?Language.get("msg_no_compatible_forge_version_declared_for_this"):Language.get("msg_this_optifine_build_requires_forge")+opt.forge+Language.get("msg_choose_the_matching_version");
        if(set.containsKey(Kind.LITE)&&!base.matches("1\\.(7|8|9|10|11|12)(\\.\\d+)?"))return Language.get("msg_liteloader_is_not_available_for_this_game");
        return null;
    }
    public static String digest(File file,String algo)throws Exception{
        MessageDigest md=MessageDigest.getInstance(algo);
        try(InputStream in=new FileInputStream(file)){byte[] b=new byte[65536];for(int n;(n=in.read(b))!=-1;)md.update(b,0,n);}
        StringBuilder s=new StringBuilder();for(byte b:md.digest())s.append(Integer.toHexString(256+(b&255)).substring(1));return s.toString();
    }
    static String key(String url){return UUID.nameUUIDFromBytes(url.getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString();}
    public static final Set<String> hosts=new HashSet<>(Arrays.asList("maven.minecraftforge.net","maven.neoforged.net","meta.fabricmc.net",
        "meta.quiltmc.org","meta.legacyfabric.net","maven.fabricmc.net","maven.quiltmc.org","maven.legacyfabric.net",
        "releases.r2.labymod.net","api.modrinth.com","cdn.modrinth.com","bmclapi2.bangbang93.com","libraries.minecraft.net",
        "repo.maven.apache.org","repo1.maven.org","files.minecraftforge.net","maven.creeperhost.net","maven.parchmentmc.org",
        "piston-data.mojang.com","maven.ladysnake.org","maven.neoforged.net","maven.su5ed.dev","maven.architectury.dev"));
    public static void copy(InputStream in,OutputStream out,int max,BooleanSupplier stop)throws IOException{
        byte[] buf=new byte[32768];int total=0;
        for(int n;(n=in.read(buf))!=-1;){check(stop);if((total+=n)>max)throw new IOException(Language.get("msg_file_too_large"));out.write(buf,0,n);}
    }
    final File cache;
    Loaders(File root){cache=new File(root,"catalog/loader-cache");}
    File download(String url,String hash,BooleanSupplier stop)throws Exception{
        File dest=new File(cache,key(url)+".bin");
        if(dest.isFile()&&matches(dest,hash))return dest;
        Files.createDirectories(cache.toPath());
        File tmp=File.createTempFile("get-",".part",cache);
        try{
            Sources.load(url,stop,(link,watch)->{
                URL endpoint=new URL(link);
                String path=endpoint.getPath();
                String label=path.substring(path.lastIndexOf('/')+1)+"\n"+endpoint.getHost();
                Progress report=stop instanceof Progress?(Progress)stop:null;
                if(report!=null)report.show(label);
                boolean adaptive=Sources.mode==2&&(url.startsWith(NF)||url.startsWith(FM));
                try(InputStream in=Sources.open(link,watch||adaptive,stop);OutputStream out=new FileOutputStream(tmp)){
                    byte[] data=new byte[32768];long last=0;int size=0;
                    for(int n;(n=in.read(data))!=-1;){
                        check(stop);
                        if((size+=n)>256*1024*1024)throw new IOException(Language.get("msg_file_too_large"));
                        out.write(data,0,n);
                        long now=System.nanoTime();
                        if(report!=null&&now-last>500000000L){report.show(label+" · "+size/1024+" KiB");last=now;}
                    }
                }
                try{if(!matches(tmp,hash))throw new IOException(Language.get("msg_verification_failed")+new URL(url).getPath());}
                catch(Exception ex){throw new IOException(ex);}
                return null;
            });
            check(stop);
            Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
            return dest;
        }finally{tmp.delete();}
    }
    static boolean matches(File f,String hash)throws Exception{
        if(!f.isFile()||f.length()==0)return false;
        if(hash.isEmpty())return true;
        return hash.equalsIgnoreCase(digest(f,hash.length()==32?"MD5":hash.length()==40?"SHA-1":hash.length()==64?"SHA-256":"SHA-512"));
    }
    String data(String url,BooleanSupplier stop)throws Exception{
        File dest=new File(cache,key(Sources.mode+":"+url)+".meta");
        if(dest.isFile()&&System.currentTimeMillis()-dest.lastModified()<1800000)return read(dest);
        String body;
        try{body=Sources.text(url,12582912,stop);}
        catch(IOException e){check(stop);if(dest.isFile())return read(dest);throw e;}
        check(stop);
        if(!body.trim().startsWith("<html"))save(dest,body);
        return body;
    }
    static String source(Kind k,String base){
        switch(k){
        case FORGE:return FM+"net/minecraftforge/forge/maven-metadata.xml";
        case NEO:return "https://maven.neoforged.net/api/maven/versions/releases/net/neoforged/"+(base.equals("1.20.1")?"forge":"neoforge");
        case FABRIC:return "https://meta.fabricmc.net/v2/versions/loader/"+base;
        case QUILT:return "https://meta.quiltmc.org/v3/versions/loader/"+base;
        case LEGACY:return "https://meta.legacyfabric.net/v2/versions/loader/"+base;
        case OPTI:return BM+"optifine/"+base;
        case LITE:return BM+"liteloader/list";
        case LABY:return LA+"manifest/production/latest.json";
        default:return "https://api.modrinth.com/v2/project/P7dR8mSH/version?game_versions=%5B%22"+base+"%22%5D";
        }
    }
    List<Choice> list(Kind k,String base,BooleanSupplier stop)throws Exception{
        safe(base);
        if(base.contains(" "))return Collections.emptyList();
        if(k==Kind.LITE&&!base.matches("1\\.(7|8|9|10|11|12)(\\.\\d+)?"))return Collections.emptyList();
        if(k==Kind.NEO&&!base.matches("(1\\.2[0-9]|2[6-9]\\.[0-9]+)(\\.\\d+)?"))return Collections.emptyList();
        if(k==Kind.NEO&&Sources.mode==1)return neoMirror(base,stop);
        try{return parse(k,base,data(source(k,base),stop));}
        catch(IOException ex){
            check(stop);
            if(Sources.mode==2&&k==Kind.NEO)return neoMirror(base,stop);
            if(ex instanceof FileNotFoundException)return Collections.emptyList();
            if(Sources.mode==0)throw ex;
            if(k==Kind.FORGE){
                JSONArray mirror=new JSONArray(data(BM+"forge/minecraft/"+base,stop));
                StringBuilder xml=new StringBuilder();
                for(int i=0;i<mirror.length();i++){
                    JSONObject r=mirror.getJSONObject(i);
                    String branch=r.isNull("branch")?"":"-"+r.getString("branch");
                    xml.append("<version>").append(base).append("-").append(safe(r.getString("version")+branch)).append("</version>");
                }
                return parse(k,base,xml.toString());
            }
            return parse(k,base,data(source(k,base),stop));
        }
    }
    List<Choice> neoMirror(String base,BooleanSupplier stop)throws Exception{
        JSONArray mirror;
        try{mirror=new JSONArray(data(BM+"neoforge/list/"+base,stop));}
        catch(FileNotFoundException absent){return Collections.emptyList();}
        JSONArray versions=new JSONArray();
        for(int i=0;i<mirror.length();i++){
            JSONObject item=mirror.getJSONObject(i);
            if(!base.equals(item.optString("mcversion")))continue;
            String version=item.getString("rawVersion").replaceFirst("^neoforge-","");
            if(version.matches("[a-zA-Z0-9_.+-]+"))versions.put(version);
        }
        return parse(Kind.NEO,base,new JSONObject().put("versions",versions).toString());
    }
    public static int compare(String a,String b){
        String[] x=a.split("[.\\-+]"),y=b.split("[.\\-+]");
        for(int i=0;i<Math.min(x.length,y.length);i++){
            if(x[i].equals(y[i]))continue;
            try{return Integer.compare(Integer.parseInt(y[i]),Integer.parseInt(x[i]));}catch(Exception ignored){return y[i].compareToIgnoreCase(x[i]);}
        }
        return Integer.compare(x.length,y.length);
    }
    public static List<Choice> parse(Kind k,String base,String data)throws Exception{
        List<Choice> out=new ArrayList<>();
        if(k==Kind.FORGE){
            Matcher m=Pattern.compile("<version>"+Pattern.quote(base)+"-([^<]+)</version>").matcher(data);
            while(m.find()){
                String s=m.group(1),v=base+"-"+s;
                if(s.matches("[0-9][a-zA-Z0-9_.+-]*"))out.add(new Choice(k,s,FM+"net/minecraftforge/forge/"+v+"/forge-"+v+"-installer.jar","","",null));
            }
        }else if(k==Kind.NEO){
            String[] p=base.split("\\.");
            boolean old=base.equals("1.20.1");String artifact=old?"forge":"neoforge";
            String prefix=old?base+"-":(p[0].equals("1")?p[1]:p[0]+"."+p[1])+"."+(p.length==3?p[2]:"0")+".";
            JSONArray a=new JSONObject(data).getJSONArray("versions");
            for(int i=0;i<a.length();i++){String s=a.getString(i);
                if(s.startsWith(prefix))out.add(new Choice(k,old?s.substring(prefix.length()):s,NF+"net/neoforged/"+artifact+"/"+s+"/"+artifact+"-"+s+"-installer.jar","","",null));}
        }else if(k==Kind.LABY){
            JSONObject root=new JSONObject(data);JSONArray a=root.getJSONArray("minecraftVersions");
            for(int i=0;i<a.length();i++){
                JSONObject r=a.getJSONObject(i);if(!r.getString("tag").equals(base)&&!r.optString("version").equals(base))continue;
                out.add(new Choice(k,root.getString("labyModVersion"),LA+"download/labymod4/production/"+safe(root.getString("commitReference"))+".jar",root.getString("sha1"),"",root));break;
            }
        }else{
            JSONArray a=new JSONArray(data);Set<String> seen=new HashSet<>();
            for(int i=0;i<a.length();i++)try{
                JSONObject r=a.getJSONObject(i);
                if(k==Kind.LITE){
                    if(base.equals(r.getString("mcversion")))out.add(new Choice(k,r.getString("version"),BM+"liteloader/download?version="+r.getString("version"),r.optString("hash"),"",r));
                }else if(k==Kind.OPTI){
                    if(!base.equals(r.getString("mcversion")))continue;
                    String type=safe(r.getString("type")),patch=safe(r.getString("patch"));
                    out.add(new Choice(k,type+"_"+patch,BM+"optifine/"+base+"/"+type+"/"+patch,"","",r));
                }else if(k==Kind.API){
                    if(!r.getJSONArray("game_versions").toString().contains("\""+base+"\"")||!r.getJSONArray("loaders").toString().contains("\"fabric\""))continue;
                    JSONArray files=r.getJSONArray("files");
                    for(int j=0;j<files.length();j++){
                        JSONObject f=files.getJSONObject(j);
                        if(f.optBoolean("primary",false)&&f.getString("filename").endsWith(".jar")){
                            out.add(new Choice(k,r.getString("version_number"),f.getString("url"),f.getJSONObject("hashes").getString("sha512"),"",null));break;
                        }
                    }
                }else{
                    JSONObject l=r.getJSONObject("loader");String v=safe(l.getString("version"));
                    if(!seen.add(v))continue;
                    JSONObject meta=r.getJSONObject("launcherMeta");
                    Object main=meta.get("mainClass");
                    String client=main instanceof String?(String)main:((JSONObject)main).getString("client");
                    if(!client.endsWith("KnotClient"))continue;
                    String repo=k==Kind.QUILT?QU:FA;
                    String path=maven(l.getString("maven"));
                    out.add(new Choice(k,v,repo+path,l.optJSONObject("hashes")==null?"":l.getJSONObject("hashes").optString("sha1"),"",r));
                }
            }catch(Exception ignored){}
        }
        out.sort((a,b)->{
            boolean pre=a.ver.matches(".*(pre|alpha|beta|rc).*"),q=b.ver.matches(".*(pre|alpha|beta|rc).*");
            return pre==q?compare(a.ver,b.ver):pre?1:-1;
        });
        return out;
    }
    static String maven(String coord)throws IOException{
        String[] s=coord.split("@",-1),a=s[0].split(":",-1);
        if(a.length<3||a.length>4||s.length>2)throw new IOException(Language.get("msg_invalid_dependency")+coord);
        for(String x:a)if(!x.matches("[A-Za-z0-9_+.-]+")||x.contains("..")||x.startsWith("."))throw new IOException(Language.get("msg_invalid_library_path_340"));
        return a[0].replace('.','/')+"/"+a[1]+"/"+a[2]+"/"+a[1]+"-"+a[2]+(a.length==4?"-"+a[3]:"")+"."+(s.length>1?safe(s[1]):"jar");
    }
}
