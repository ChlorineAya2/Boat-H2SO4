package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.Sources;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.Loaders;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.net.URLEncoder;
import java.security.MessageDigest;
import org.json.*;

/** A catalog is bound to the installed profile, never the current home-screen selection. */
final class Modrinth {
    static final String API="https://api.modrinth.com/v2/",CDN="https://cdn.modrinth.com/";
    static final int PAGE=12;
    final Profiles.Profile profile;
    final boolean mods,home,data;
    final String world;
    final String game;
    final List<String> loaders=new ArrayList<>(),labels=new ArrayList<>();
    final String type,loader;
    Modrinth(Profiles.Profile profile,boolean mods){this(profile,mods,"");}
    Modrinth(Profiles.Profile profile,boolean mods,String preferred){
        this(profile,mods,preferred,null);
    }
    Modrinth(Profiles.Profile profile,boolean mods,String preferred,String browseGame){
        this(profile,mods,preferred,browseGame,false,null);
    }
    static Modrinth data(Profiles.Profile profile,String browseGame,String world){
        return new Modrinth(profile,false,"",browseGame,true,world);
    }
    private Modrinth(Profiles.Profile profile,boolean mods,String preferred,String browseGame,boolean data,String world){
        this.profile=profile;this.mods=mods;this.data=data;this.world=world;type=mods?"mod":data?"datapack":"resourcepack";
        home=browseGame!=null;
        game=home?browseGame:profile.base;
        if(mods&&!home&&!profile.supportsMods())throw new IllegalArgumentException(Language.get("local_mod_unavailable"));
        if(home&&mods){
            for(Loaders.Kind k:Loaders.Kind.values())if(k.modrinth()!=null){
                loaders.add(k.modrinth());labels.add(k.title);
            }
            if(!loaders.contains(preferred)){
                preferred="fabric";
                if(profile!=null)for(Loaders.Choice c:profile.parts)if(c.k.modrinth()!=null){preferred=c.k.modrinth();break;}
            }
        }else if(mods)for(Loaders.Choice c:profile.parts){
            String name=c.k.modrinth();
            if(name!=null&&!loaders.contains(name)){loaders.add(name);labels.add(c.k.title);}
        }
        // A restored preference can never introduce another loader into this instance.
        loader=data?"datapack":!mods?"":loaders.contains(preferred)?preferred:loaders.contains("forge")?"forge":loaders.get(0);
    }
    String filter(){
        return "Minecraft "+game+(mods?" · "+labels.get(loaders.indexOf(loader)):"");
    }
    static boolean has(JSONArray a,String s){
        if(a!=null)for(int i=0;i<a.length();i++)if(s.equals(a.optString(i)))return true;
        return false;
    }
    boolean matchesLoader(JSONArray candidates){
        return has(candidates,mods||data?loader:"minecraft");
    }
    static String encode(String s)throws IOException{return URLEncoder.encode(s,"UTF-8").replace("+","%20");}
    String searchUrl(String q,int offset)throws Exception{
        return searchUrl(new ResourceTranslations.Query(q),offset,false);
    }
    String searchUrl(ResourceTranslations.Query q,int offset,boolean updated)throws Exception{
        JSONArray facets=new JSONArray().put(new JSONArray().put("project_type:"+type))
            .put(new JSONArray().put("versions:"+game));
        if(mods){
            facets.put(new JSONArray().put("categories:"+loader))
                .put(new JSONArray().put("client_side!=unsupported"));
        }
        // 中文候选项目取并集，再由市场统一筛选游戏版本、加载器及排序，翻页沿用同一批 ID。
        JSONArray ids=new JSONArray();
        for(String id:q.names.keySet())ids.put("project_id:"+id);
        if(ids.length()>0)facets.put(ids);
        return API+"search?facets="+encode(facets.toString())+"&query="+encode(ids.length()==0?q.text:"")+"&index="+
            (updated?"updated":"downloads")+"&limit="+PAGE+"&offset="+offset;
    }
    String versionsUrl(Project p)throws Exception{
        return API+"project/"+p.id+"/version?include_changelog=false&game_versions="+encode(new JSONArray().put(game).toString())+
            (mods||data?"&loaders="+encode(new JSONArray().put(loader).toString()):"");
    }
    static class Project {
        final String id,title,author,summary,icon,slug;
        volatile String zh="";
        String display(){return zh.isEmpty()?title:zh;}
        Project(JSONObject p){
            id=p.optString("project_id",p.optString("id"));slug=p.optString("slug","");title=p.optString("title");author=p.optString("author");
            summary=p.optString("description").trim();icon=p.optString("icon_url","");
        }
    }
    static class Results {
        final List<Project> items=new ArrayList<>();
        int next;
    }
    Results parseResults(String text,int offset)throws Exception{
        JSONObject root=new JSONObject(text);
        JSONArray hits=root.getJSONArray("hits");
        Results page=new Results();
        for(int i=0;i<hits.length();i++){
            JSONObject x=hits.optJSONObject(i);
            if(x==null||!has(x.optJSONArray("versions"),game))continue;
            // 同一个项目可同时发布模组和数据包。搜索结果可能标成 mod，安装时还要逐版本筛选 datapack ZIP。
            if(data){
                if(!has(x.optJSONArray("all_project_types"),"datapack")&&!matchesLoader(x.optJSONArray("categories"))&&
                    !type.equals(x.optString("project_type")))continue;
            }else if(!type.equals(x.optString("project_type")))continue;
            if(mods&&(!matchesLoader(x.optJSONArray("categories"))||"unsupported".equals(x.optString("client_side"))))continue;
            Project p=new Project(x);
            if(p.id.matches("[A-Za-z0-9]{1,32}")&&!p.title.isEmpty())page.items.add(p);
        }
        int end=offset+hits.length();
        page.next=hits.length()>0&&end<root.optInt("total_hits")?end:-1;
        return page;
    }
    Results search(ResourceTranslations.Query query,int offset,boolean updated,BooleanSupplier stop)throws Exception{
        return parseResults(Sources.text(searchUrl(query,offset,updated),2*1024*1024,stop),offset);
    }
    static final class Release {
        final Project project;
        final Modrinth owner;
        final String number,channel,date,filename,installName,zh,url,hash,loader,id;
        final JSONArray games,tags;
        final Map<String,String> pins=new LinkedHashMap<>();
        final List<String> unresolved=new ArrayList<>();
        final Map<String,Project> details=new LinkedHashMap<>();
        final long size;
        final List<String> required=new ArrayList<>();
        Release(Modrinth owner,Project p,JSONObject version,JSONObject file,String loader)throws Exception{
            this.owner=owner;project=p;this.loader=loader;number=version.getString("version_number");
            channel=version.getString("version_type");date=version.optString("date_published","");
            id=version.getString("id");games=version.getJSONArray("game_versions");tags=version.getJSONArray("loaders");
            filename=LocalContent.segment(file.getString("filename"));
            zh=p.zh;
            installName=LocalContent.segment(ResourceTranslations.fileName(filename,zh,number,loader));
            size=file.getLong("size");url=file.getString("url");
            hash=file.getJSONObject("hashes").getString("sha512");
            JSONArray deps=version.optJSONArray("dependencies");
            if(deps!=null)for(int i=0;i<deps.length();i++){
                JSONObject dep=deps.getJSONObject(i);
                if("required".equals(dep.optString("dependency_type"))){
                    String id=dep.optString("project_id","");
                    String pin=dep.optString("version_id","");
                    if(!id.matches("[A-Za-z0-9]{1,32}")||id.equals("null")){
                        if(pin.matches("[A-Za-z0-9]{1,32}")&&!pin.equals("null")){
                            unresolved.add(pin);continue;
                        }
                        id="?";
                    }
                    if(!required.contains(id))required.add(id);
                    if(!pin.equals("null")&&pin.matches("[A-Za-z0-9]{1,32}"))pins.put(id,pin);
                }
            }
        }
    }
    boolean accepts(String name){
        String lower=name.toLowerCase(Locale.ROOT);
        if(!mods)return lower.endsWith(".zip");
        return lower.endsWith(".jar")||loader.equals("liteloader")&&lower.endsWith(".litemod");
    }
    // Search facets are project-wide. A release must match both fields on the SAME version.
    List<Release> parseVersions(Project p,String json)throws Exception{
        JSONArray rows=new JSONArray(json);
        List<Release> result=new ArrayList<>();
        for(int i=0;i<rows.length();i++){
            JSONObject row=rows.optJSONObject(i);
            if(row==null||!p.id.equals(row.optString("project_id"))||!has(row.optJSONArray("game_versions"),game))continue;
            JSONArray tags=row.optJSONArray("loaders");
            if(!data&&"server_only".equals(row.optString("environment"))||!matchesLoader(tags)||!row.optString("status","listed").equals("listed"))continue;
            String id=row.optString("id");
            JSONArray files=row.optJSONArray("files");
            if(files==null||!id.matches("[A-Za-z0-9]{1,32}"))continue;
            for(int j=0;j<files.length();j++){
                JSONObject file=files.optJSONObject(j);
                if(file==null||!data&&!file.optBoolean("primary",files.length()==1))continue;
                try{
                    Release r=new Release(this,p,row,file,loader);
                    if(!r.url.startsWith(CDN+"data/"+p.id+"/versions/")||
                        !r.hash.matches("(?i)[0-9a-f]{128}")||r.size<=0||r.size>2147483648L||
                        !accepts(r.filename)||
                        r.filename.startsWith(".")||!r.channel.matches("release|beta|alpha"))continue;
                    if(data&&!file.optBoolean("primary",files.length()==1)){
                        boolean primaryZip=false;
                        for(int k=0;k<files.length();k++){
                            JSONObject sibling=files.optJSONObject(k);
                            if(sibling!=null&&sibling.optBoolean("primary")&&accepts(sibling.optString("filename")))primaryZip=true;
                        }
                        if(primaryZip)continue;
                    }
                    result.add(r);break;
                }catch(JSONException|IOException malformed){/* skip an unusable file */}
            }
        }
        result.sort(Comparator.comparingInt((Release r)->r.channel.equals("release")?0:1)
            .thenComparing(r->r.date,Comparator.reverseOrder()));
        return result;
    }
    List<Release> versions(Project p,BooleanSupplier stop)throws Exception{
        return parseVersions(p,Sources.text(versionsUrl(p),12*1024*1024,stop));
    }
    // A parent's pin is a requirement, not a reason to hide the rest of the catalog.
    static void prioritize(List<Release> versions,String pin){
        if(!pin.isEmpty())versions.sort(Comparator.comparingInt(v->pin.equals(v.id)?0:1));
    }
    void dependencies(Release r,BooleanSupplier stop)throws Exception{
        if(!r.unresolved.isEmpty()){
            try{
                JSONArray versions=new JSONArray(Sources.text(API+"versions?ids="+encode(new JSONArray(r.unresolved).toString()),
                    4194304,stop));
                for(int i=0;i<versions.length();i++){
                    JSONObject v=versions.getJSONObject(i);
                    String project=v.getString("project_id"),pin=v.getString("id");
                    if(project.matches("[a-zA-Z0-9]{1,32}")&&r.unresolved.remove(pin)){
                        if(!r.required.contains(project))r.required.add(project);
                        r.pins.put(project,pin);
                    }
                }
            }catch(Exception offline){GameStore.check(stop);}
            if(!r.unresolved.isEmpty()&&!r.required.contains("?"))r.required.add("?");
        }
        if(r.required.isEmpty())return;
        try{
            JSONArray ids=new JSONArray();
            for(String id:r.required)if(!id.equals("?")&&ids.length()<50)ids.put(id);
            if(ids.length()>0){
                JSONArray data=new JSONArray(Sources.text(API+"projects?ids="+encode(ids.toString()),4*1024*1024,stop));
                for(int i=0;i<data.length();i++){
                    JSONObject p=data.getJSONObject(i);
                    if(r.required.contains(p.optString("id")))r.details.put(p.getString("id"),new Project(p));
                }
            }
        }catch(Exception ignored){GameStore.check(stop);}
        for(String id:r.required)if(!r.details.containsKey(id)&&!id.equals("?"))
            r.details.put(id,new Project(new JSONObject().put("id",id).put("title",id)));
    }
    static void transfer(Release r,InputStream in,File tmp,BooleanSupplier stop,GameStore.Progress progress)throws Exception{
        MessageDigest sha=MessageDigest.getInstance("SHA-512");
        byte[] buf=new byte[65536];long done=0,last=0;
        try(OutputStream out=new FileOutputStream(tmp)){
            for(int n;(n=in.read(buf))!=-1;){
                GameStore.check(stop);
                done+=n;
                if(done>r.size)throw new IOException(Language.get("online_bad_file"));
                sha.update(buf,0,n);out.write(buf,0,n);
                long now=System.nanoTime();
                if(now-last>250000000L||done==r.size){
                    progress.show(r.installName+"\n"+(done*100/r.size)+"%  ·  "+size(done)+" / "+size(r.size));last=now;
                }
            }
        }
        GameStore.check(stop);
        if(done!=r.size)throw new IOException(Language.get("online_bad_file"));
        byte[] digest=sha.digest();
        for(int i=0;i<digest.length;i++){
            int expected=Integer.parseInt(r.hash.substring(i*2,i*2+2),16);
            if(expected!=(digest[i]&255))throw new IOException(Language.get("online_bad_file"));
        }
    }
    static String size(long bytes){
        return bytes<1048576?Math.max(1,bytes/1024)+" KiB":String.format(Locale.getDefault(),"%.1f MiB",bytes/1048576.0);
    }
    interface Stream {InputStream open()throws IOException;}
    void install(Profiles db,String player,Release r,BooleanSupplier stop,GameStore.Progress progress)throws Exception{
        install(db,player,r,stop,progress,()->Sources.open(r.url,false,stop));
    }
    void install(Profiles db,String player,Release r,BooleanSupplier stop,GameStore.Progress progress,Stream source)throws Exception{
        install(db,player,r,stop,progress,source,world);
    }
    void install(Profiles db,String player,Release r,BooleanSupplier stop,GameStore.Progress progress,Stream source,String save)throws Exception{
        GameStore.check(stop);
        if(profile==null||data!=(save!=null)||data&&(!DataPacks.supported(game)||!game.equals(profile.base)||
            world!=null&&!world.equals(save)))throw LocalContent.invalid();
        Profiles.Profile current=db.get(profile.key);
        if(r.owner!=this||!current.base.equals(profile.base)||mods&&!home&&(!current.supportsMods()||
            !loader.equals(new Modrinth(current,true,loader).loader)))throw LocalContent.invalid();
        LocalContent content=new LocalContent(db,profile,player,mods,save);
        // 切换语言、翻译更新或手动改名后，也不能重复安装同一个文件。
        File[] existing=content.dir.listFiles();
        if(existing!=null)for(File entry:existing){
            GameStore.check(stop);
            String name=entry.getName();
            if(name.endsWith(LocalContent.OFF))name=name.substring(0,name.length()-LocalContent.OFF.length());
            if(!accepts(name)||name.startsWith(".")||java.nio.file.Files.isSymbolicLink(entry.toPath()))continue;
            if(entry.isFile()&&entry.length()==r.size&&r.hash.equalsIgnoreCase(Loaders.digest(entry,"SHA-512")))
                throw new IOException(Language.get("online_duplicate")+entry.getName());
        }
        content.add(r.installName,false,tmp->{
            try(InputStream in=source.open()){transfer(r,in,tmp,stop,progress);}
            if(mods){
                PackMetadata incoming=PackMetadata.inspect(tmp,true);
                if(incoming==null)throw new IOException(Language.get(r.filename.toLowerCase(Locale.ROOT).endsWith(".litemod")?"local_bad_lite":"local_bad_mod"));
                if(!incoming.modId.isEmpty())for(LocalContent.Entry e:content.list()){
                    GameStore.check(stop);
                    if(incoming.modId.equals(e.meta.modId))throw new IOException(Language.get("online_duplicate")+e.file.getName());
                }
            }
            // Revalidate the instance after a long transfer and before committing the temporary file.
            new LocalContent(db,profile,player,mods,save);
            GameStore.check(stop);
        });
        ModCheck.remember(content,r);
    }
}
