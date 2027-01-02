package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.loader.Loaders;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.BooleanSupplier;
import java.util.zip.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.*;

/** Only files below the private game root are managed. Nothing scans saves or player settings. */
public class GameStore {
    static final String MANIFEST="https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    public interface Assets { InputStream open(String name)throws IOException; }
    public interface Progress { void show(String text); }
    public final File root,registry;
    final Assets bundle;
    public GameStore(File root,Assets assets){
        this.root=root;bundle=assets;registry=new File(root,"catalog/installed");
    }
    public static String safe(String id)throws IOException{
        if(!id.matches("[A-Za-z0-9][A-Za-z0-9_.+~ -]{0,79}")||id.contains("..")||!id.equals(id.trim()))throw new IOException(Language.get("msg_invalid_version_id"));
        return id;
    }
    public static String read(File f)throws IOException{return new String(Files.readAllBytes(f.toPath()),StandardCharsets.UTF_8);}
    public static void save(File f,String text)throws IOException{
        Files.createDirectories(f.getParentFile().toPath());
        File part=File.createTempFile(".catalog-",".tmp",f.getParentFile());
        try{
            Files.write(part.toPath(),text.getBytes(StandardCharsets.UTF_8));
            Files.move(part.toPath(),f.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{part.delete();}
    }
    public static final class Entry {
        public final String id,type,date;
        public final boolean extra;
        public String era(){
            if(id.startsWith("in-"))return "Indev";
            if(id.startsWith("inf-"))return "Infdev";
            if(id.startsWith("rd-"))return "Pre-Classic";
            if(type.equals("old_beta"))return "Beta";
            if(type.equals("old_alpha"))return id.startsWith("c")?"Classic":"Alpha";
            return date.endsWith("04-01")||id.startsWith("2.0_")?Language.get("april14"):"";
        }
        public int tab(){return extra?3:type.equals("release")?0:type.equals("snapshot")?1:2;}
        public final Item meta;
        final JSONObject source;
        public Entry(JSONObject v)throws Exception{
            source=v;id=safe(v.getString("id"));type=v.getString("type");
            date=v.getString("releaseTime").substring(0,10);
            String hash=v.getString("sha1");
            meta=new Item("catalog/metadata/"+hash+".json\t"+hash+"\t"+v.getString("url"));
            extra=v.optBoolean("extra",false);
            if(extra){
                if(!meta.url.toString().startsWith("https://zkitefly.github.io/unlisted-versions-of-minecraft/files/"))
                    throw new IOException(Language.get("msg_invalid_metadata_source"));
            }else if(!meta.url.getHost().equals("piston-meta.mojang.com")||!meta.url.getPath().startsWith("/v1/packages/"+hash+"/"))
                throw new IOException(Language.get("msg_invalid_metadata_source"));
        }
    }
    static List<Entry> catalog(String json)throws Exception{
        JSONArray array=new JSONObject(json).getJSONArray("versions");
        List<Entry> result=new ArrayList<>();Set<String> seen=new HashSet<>();
        for(int i=0;i<array.length();i++){
            JSONObject v=array.getJSONObject(i);
            if(v.has("extra")||!Arrays.asList("release","snapshot","old_alpha","old_beta").contains(v.optString("type")))continue;
            try{Entry e=new Entry(v);if(seen.add(e.id))result.add(e);}catch(Exception ignored){}
        }
        if(result.isEmpty())throw new IOException(Language.get("msg_empty_official_version_list"));
        return result;
    }
    public void supplement(List<Entry> list)throws Exception{
        Set<String> seen=new HashSet<>();
        for(Entry e:list)seen.add(e.id);
        ByteArrayOutputStream out=new ByteArrayOutputStream();
        try(InputStream in=bundle.open("extra/extra.json")){Loaders.copy(in,out,1048576,ACTIVE);}
        JSONArray a=new JSONArray(out.toString("UTF-8"));
        for(int i=0;i<a.length();i++){
            Entry e=new Entry(a.getJSONObject(i));
            if(seen.add(e.id))list.add(e);
        }
    }
    public static void check(BooleanSupplier stop)throws IOException{
        if(stop.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException(Language.get("msg_canceled"));
    }
    public List<Entry> online(BooleanSupplier stop)throws Exception{
        String raw=Sources.text(MANIFEST,8388608,stop);
        List<Entry> list=catalog(raw);check(stop);save(new File(root,"catalog/list.json"),raw);return list;
    }
    public List<Entry> cached()throws Exception{return catalog(read(new File(root,"catalog/list.json")));}
    public static final class Plan {
        public VersionSpec spec;
        public final LinkedHashMap<String,Item> core=new LinkedHashMap<>();
        public Item index,client;
        public String main="net.minecraft.client.main.Main";
        public boolean positional,alpha,session,virtual;
        void add(Item item)throws IOException{
            Item old=core.put(item.name,item);
            if(old!=null&&!old.hash.equals(item.hash))throw new IOException(Language.get("msg_conflicting_manifest_entries"));
        }
        void add(String name,JSONObject file)throws Exception{
            if(name.contains("\t")||name.contains("\n")||name.contains(":")||name.contains("..")||name.contains("\\"))throw new IOException(Language.get("msg_invalid_library_path"));
            add(new Item(name+"\t"+file.getString("sha1")+"\t"+file.getString("url")));
        }
    }
    public static boolean allowed(JSONObject lib)throws Exception{
        JSONArray rules=lib.optJSONArray("rules");if(rules==null)return true;
        boolean allow=false;
        for(int i=0;i<rules.length();i++){
            JSONObject rule=rules.getJSONObject(i),os=rule.optJSONObject("os");
            if(os!=null&&(!"linux".equals(os.optString("name","linux"))||!"aarch64".equals(os.optString("arch","aarch64"))))continue;
            if(rule.has("features"))continue;
            allow="allow".equals(rule.getString("action"));
        }
        return allow;
    }
    static Plan parse(Entry entry,JSONObject v,int data)throws Exception{
        String id=entry.id;
        String main=v.optString("mainClass");
        if(!id.equals(v.getString("id"))||!Arrays.asList("net.minecraft.client.main.Main","net.minecraft.launchwrapper.Launch",
            "com.mojang.rubydung.RubyDung","com.mojang.minecraft.Minecraft","net.minecraft.client.Minecraft").contains(main))
            throw new IOException(Language.get("msg_unsupported_game_entry_point"));
        JSONObject java=v.optJSONObject("javaVersion");
        int level=java==null?8:java.getInt("majorVersion");
        int jdk=level<=8?8:level<=17?17:level<=21?21:25;
        if(level<1||level>25)throw new IOException(Language.get("msg_requires_java")+level+Language.get("msg_maximum_supported_version_is_java_25"));
        Plan plan=new Plan();
        // 按元数据中的参数格式识别旧版启动方式。快照和特殊版本的名称无法可靠反映参数格式。
        String args=v.has("minecraftArguments")?v.getString("minecraftArguments"):v.getJSONObject("arguments").getJSONArray("game").toString();
        plan.main=main;plan.virtual=!args.contains("--assetIndex");
        plan.positional=args.startsWith("$"+"{auth_player_name}");
        plan.alpha=args.contains("net.minecraft.launchwrapper.AlphaVanillaTweaker");
        plan.session=args.contains("--session");
        boolean sdl=false,queue=false;
        JSONArray libs=v.getJSONArray("libraries");String jna="";
        for(int i=0;i<libs.length();i++){
            JSONObject lib=libs.getJSONObject(i);
            if(!allowed(lib))continue;
            String key=lib.getString("name");
            if(key.startsWith("org.lwjgl:lwjgl:"))queue=true;
            if(key.startsWith("org.lwjgl:lwjgl-sdl:"))sdl=true;
            if(key.startsWith("net.java.dev.jna:jna:")){
                String version=key.split(":")[2].split("-")[0];
                if(version.matches("5\\.(1[3-8]\\.0|19\\.1)"))jna=version;
            }
            if(key.startsWith("org.lwjgl")||key.startsWith("net.java.jinput:jinput-platform")||
                key.startsWith("net.java.jutils:jutils")||key.contains(":linux-")||key.contains(":natives-"))continue;
            JSONObject artifact=lib.getJSONObject("downloads").optJSONObject("artifact");
            if(artifact!=null)plan.add("libraries/"+artifact.getString("path"),artifact);
        }
        if(sdl&&jdk!=25)throw new IOException(Language.get("msg_unsupported_sdl_runtime"));
        String client="versions/"+id+"/"+id+".jar";
        plan.add(client,v.getJSONObject("downloads").getJSONObject("client"));plan.client=plan.core.get(client);
        JSONObject idx=v.getJSONObject("assetIndex");
        String index=safe(idx.getString("id"));
        String path="assets/indexes/"+index+".json";
        plan.add(path,idx);plan.index=plan.core.get(path);
        String filename="";
        if(v.has("logging")){
            JSONObject log=v.getJSONObject("logging").getJSONObject("client").getJSONObject("file");
            filename=safe(log.getString("id"));plan.add("assets/log_configs/"+filename,log);
        }else if(!plan.virtual)throw new IOException(Language.get("msg_missing_supported_logging_configuration"));
        int renderer=jdk==25||jdk==21&&"client-1.21.2.xml".equals(filename)?2:0;
        plan.spec=new VersionSpec(id,index,jdk,data,renderer,jna,sdl,filename,args.contains("--userProperties"),
            queue,args.contains("--userType"),args.contains("--clientId"),entry.date.compareTo("2016-12-20")<0,entry.type,
            args.contains("--quickPlaySingleplayer"));
        return plan;
    }
    public File file(Item item)throws IOException{return child(root,item.name);}
    public File receipt(String id)throws IOException{return child(registry,safe(id)+".json");}
    static VersionSpec previous(String id){
        for(VersionSpec v:VersionSpec.ALL)if(v.id.equals(id))return v;
        return null;
    }
    Plan legacy(VersionSpec spec)throws Exception{
        Plan p=new Plan();p.spec=spec;
        try(BufferedReader br=new BufferedReader(new InputStreamReader(bundle.open(spec.id+".tsv"),"UTF-8"))){
            for(String line;(line=br.readLine())!=null;){
                Item item=new Item(line);
                if(item.name.startsWith("assets/objects/"))continue;
                if(item.name.startsWith("assets/indexes/"))p.index=item;
                if(item.name.startsWith("versions/"))p.client=item;
                p.add(item);
            }
        }
        if(p.index==null||p.client==null)throw new IOException(Language.get("msg_invalid_legacy_manifest"));return p;
    }
    // Receipts are only published after a complete install. Interrupted downloads stay reusable.
    public void migrate()throws Exception{
        File done=new File(root,"catalog/migrated-16");
        if(done.exists())return;
        for(VersionSpec v:VersionSpec.ALL){
            if(!receipt(v.id).exists()&&(new File(root,"versions/"+v.id+"/"+v.id+".jar").isFile()||
                new File(root,"instances/"+v.id+"/options.txt").isFile()))save(receipt(v.id),"legacy");
        }
        save(done,"1");
    }
    public List<String> installed(){
        List<String> result=new ArrayList<>();
        File[] files=registry.listFiles();
        if(files!=null)for(File f:files)if(f.isFile()&&f.getName().endsWith(".json")){
            String name=f.getName().substring(0,f.getName().length()-5);
            try{result.add(safe(name));}catch(IOException ignored){}
        }
        result.sort((a,b)->Long.compare(new File(registry,b+".json").lastModified(),new File(registry,a+".json").lastModified()));
        return result;
    }
    public Plan plan(String id)throws Exception{
        String record=read(receipt(id));
        if(record.equals("legacy")&&previous(id)!=null)return legacy(previous(id));
        JSONObject receipt=new JSONObject(record);
        Entry entry=new Entry(receipt.getJSONObject("entry"));
        if(!id.equals(entry.id))throw new IOException(Language.get("msg_version_record_mismatch"));
        File meta=file(entry.meta);
        if(!valid(meta,entry.meta.hash))throw new IOException(Language.get("msg_missing_or_damaged_metadata_run_repair"));
        return parse(entry,new JSONObject(read(meta)),receipt.optInt("data",0));
    }
    static int dataVersion(File jar){
        try(ZipFile zip=new ZipFile(jar)){
            ZipEntry e=zip.getEntry("version.json");if(e==null||e.getSize()>1048576)return 0;
            try(BufferedReader br=new BufferedReader(new InputStreamReader(zip.getInputStream(e),"UTF-8"))){
                StringBuilder s=new StringBuilder();
                for(String line;(line=br.readLine())!=null;)s.append(line);
                return new JSONObject(s.toString()).optInt("world_version",0);
            }
        }catch(Exception ignored){return 0;}
    }
    public static final class Scan {
        public final List<Item> bad=new ArrayList<>();
        public int missing,broken,checked;
        boolean incompleteIndex;
        public boolean complete(){return ok()&&missing==0&&broken==0;}
        public String summary(){
            return Language.get("msg_checked")+checked+Language.get("msg_files_missing")+missing+Language.get("msg_damaged")+broken+Language.get("msg_separator_133")+
                (incompleteIndex?Language.get("msg_nassets_will_be_checked_after_the_index"):"");
        }
        public boolean ok(){return bad.isEmpty();}
    }
    static boolean music(String key){
        String path="/"+key.toLowerCase(Locale.ROOT);
        return path.contains("/music/")||path.contains("/records/")||path.contains("/music_disc/")||path.contains("/music_discs/")||path.contains("/streaming/");
    }
    static Set<String> musicHashes(JSONObject objects,BooleanSupplier stop)throws Exception{
        // Never enqueue an audio object for download under a different alias.
        Set<String> local=new TreeSet<>();
        for(Iterator<String> it=objects.keys();it.hasNext();){
            check(stop);String key=it.next();
            if(music(key))local.add(objects.getJSONObject(key).getString("hash"));
        }
        return local;
    }
    static Item object(String hash)throws IOException{
        if(!hash.matches("[0-9a-f]{40}"))throw new IOException(Language.get("msg_invalid_asset_hash"));
        String key=hash.substring(0,2)+"/"+hash;
        return new Item("assets/objects/"+key+"\t"+hash+"\thttps://resources.download.minecraft.net/"+key);
    }
    /** Local-only lookup. Newer clients ship a 1x1 stand-in inside the jar. */
    public File titlePanorama(Plan plan)throws IOException,JSONException{
        if(plan.index==null||!file(plan.index).isFile())return null;
        JSONObject assets=new JSONObject(read(file(plan.index))).getJSONObject("objects");
        JSONObject entry=assets.optJSONObject("minecraft/textures/gui/title/background/panorama_0.png");
        if(entry==null)return null;
        Item panorama=object(entry.getString("hash"));
        File f=file(panorama);
        return f.isFile()&&f.length()<=8388608&&valid(f,panorama.hash)?f:null;
    }
    boolean verify(Scan result,Item item)throws IOException{
        return verify(result,item,true);
    }
    boolean verify(Scan result,Item item,boolean repairable)throws IOException{
        File f=file(item);result.checked++;
        try{if(valid(f,item.hash))return true;}catch(IOException ignored){}
        if(f.isFile())result.broken++;else result.missing++;
        if(repairable)result.bad.add(item);
        return false;
    }
    public Scan scan(Plan plan,BooleanSupplier stop,Progress progress)throws Exception{
        Scan result=new Scan();
        progress.show(Language.get("msg_checking_client_libraries_and_logging_configuration"));
        for(Item item:plan.core.values()){
            check(stop);
            if(!verify(result,item)&&item==plan.index)result.incompleteIndex=true;
        }
        // 资源索引损坏时无法枚举对象，必须先修复索引再扫描。多个资源名指向同一哈希时只校验一次。
        if(result.incompleteIndex)return result;
        JSONObject objects=new JSONObject(read(file(plan.index))).getJSONObject("objects");
        Set<String> seen=new HashSet<>();int n=0;
        for(Iterator<String> it=objects.keys();it.hasNext();){
            check(stop);String key=it.next();
            if(++n%150==0)progress.show(Language.get("msg_checking_assets")+n+" / "+objects.length());
            String hash=objects.getJSONObject(key).getString("hash");
            if(seen.add(hash))verify(result,object(hash));
        }
        return result;
    }
    public File legacyAssets(Plan plan,File game)throws Exception{
        File dest=child(game,plan.positional?"resources":"legacy-assets");
        Files.createDirectories(dest.toPath());
        JSONObject objects=new JSONObject(read(file(plan.index))).getJSONObject("objects");
        for(Iterator<String> it=objects.keys();it.hasNext();){
            String key=it.next();
            String hash=objects.getJSONObject(key).getString("hash");
            File source=file(object(hash)),target=child(dest,key);
            if(!source.isFile()||target.exists())continue;
            if(music(key)&&!valid(source,hash))continue;
            try(InputStream in=new FileInputStream(source)){VerifiedFiles.install(in,target,hash,ACTIVE);}
        }
        return dest;
    }
    void fetch(Item item,BooleanSupplier stop)throws IOException{
        download(item,file(item),stop);
    }
    public void repair(Plan plan,Scan scan,BooleanSupplier stop,Progress progress)throws Exception{
        if(scan.incompleteIndex){
            progress.show(Language.get("msg_repairing_asset_index"));fetch(plan.index,stop);
            scan=scan(plan,stop,progress);
        }
        if(scan.ok())return;
        final List<Item> tasks=scan.bad;
        int total=tasks.size();
        progress.show(Language.get("msg_downloading_0")+total);
        AtomicInteger cursor=new AtomicInteger(),done=new AtomicInteger();
        ExecutorService pool=Executors.newFixedThreadPool(Math.min(5,total));
        CompletionService<Void> finished=new ExecutorCompletionService<>(pool);
        try{
            for(int i=0;i<Math.min(5,total);i++)finished.submit(()->{
                for(int k;(k=cursor.getAndIncrement())<total;){
                    check(stop);Item task=tasks.get(k);fetch(task,stop);
                    int n=done.incrementAndGet();
                    if(total<100||n%10==0||n==total)progress.show(Language.get("msg_downloading")+n+" / "+total);
                }
                return null;
            });
            for(int i=0;i<Math.min(5,total);i++)finished.take().get();
        }catch(ExecutionException ex){throw new IOException(Language.get("msg_download_failed")+ex.getCause().getMessage(),ex);}
        finally{pool.shutdownNow();}
        check(stop);
        // 下载任务完成后按整份清单复查，防止遗漏损坏项或把中途变化的文件当成修复成功。
        Scan after=scan(plan,stop,progress);
        if(!after.ok())throw new IOException(Language.get("msg_repair_incomplete")+after.summary());
    }
    Plan prepare(Entry entry,BooleanSupplier stop,Progress progress)throws Exception{
        progress.show(Language.get("msg_fetching_metadata_for")+entry.id+Language.get("msg_separator_144"));
        File meta=file(entry.meta);
        if(!valid(meta,entry.meta.hash)){
            if(entry.extra)try(InputStream in=bundle.open("extra/"+entry.meta.hash+".json")){
                VerifiedFiles.install(in,meta,entry.meta.hash,stop);
            }else fetch(entry.meta,stop);
        }
        return parse(entry,new JSONObject(read(meta)),0);
    }
    public void install(Entry entry,BooleanSupplier stop,Progress progress)throws Exception{
        Plan plan=prepare(entry,stop,progress);
        Scan pending=scan(plan,stop,progress);
        repair(plan,pending,stop,progress);check(stop);
        int data=dataVersion(file(plan.client));
        if(data==0&&previous(entry.id)!=null)data=previous(entry.id).data;
        JSONObject record=new JSONObject().put("entry",entry.source).put("data",data);
        // 最后才写安装记录。被取消的下载可以复用已校验的文件，但不能提前计入已安装版本。
        check(stop);save(receipt(entry.id),record.toString());
    }
    public void recover(String id,BooleanSupplier stop,Progress progress)throws Exception{
        Entry entry=null;
        try{entry=new Entry(new JSONObject(read(receipt(id))).getJSONObject("entry"));}catch(Exception ignored){}
        if(entry==null||!id.equals(entry.id)){
            List<Entry> entries=online(stop);supplement(entries);
            for(Entry e:entries)if(e.id.equals(id)){entry=e;break;}
        }
        if(entry==null||!id.equals(entry.id))throw new IOException(Language.get("msg_official_version_not_found"));
        install(entry,stop,progress);
    }
}


