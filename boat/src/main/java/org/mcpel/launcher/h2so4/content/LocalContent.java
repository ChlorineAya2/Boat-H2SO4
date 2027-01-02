package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.instance.Profiles;

import java.io.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.*;
import org.json.JSONObject;

/** One player's content in one instance. A list entry never supplies an arbitrary destination. */
public final class LocalContent {
    public static final String OFF=".disabled";
    public final File game,dir;
    final boolean mods,lite,data;
    final File disabledDir;
    final String world;
    public LocalContent(Profiles db,Profiles.Profile profile,String player,boolean mods)throws Exception{
        this(db,profile,player,mods,null);
    }
    LocalContent(Profiles db,Profiles.Profile profile,String player,boolean mods,String world)throws Exception{
        this.world=world;data=world!=null;
        lite=mods&&profile.hasLiteLoader();
        this.mods=mods;game=instanceDir(db,profile,player);
        if(data){
            if(mods||!DataPacks.supported(profile.base))throw invalid();
            File save=DataPacks.world(game,world);
            dir=directory(save,"datapacks");
            // 文件夹改后缀仍会被游戏识别，停用时移到同一世界的相邻目录，备份仍能包含它。
            disabledDir=directory(save,"datapacks.disabled");
        }else{
            dir=directory(game,mods?"mods":"resourcepacks");disabledDir=null;
        }
    }
    static File instanceDir(Profiles db,Profiles.Profile profile,String player)throws Exception{
        Profiles.Profile current=db.get(profile.key);
        if(!profile.folder.equals(current.folder)||!profile.pack.equals(current.pack))throw invalid();
        for(Profiles.Profile p:db.all.values())
            if(!p.key.equals(profile.key)&&p.folder.equalsIgnoreCase(profile.folder))throw invalid();
        return Profiles.gameDir(db.store.root,player,profile);
    }
    public static File directory(File game,String name)throws IOException{
        File f=new File(game,name);
        if(Files.isSymbolicLink(f.toPath())||f.exists()&&!f.isDirectory())throw invalid();
        return f;
    }
    public static IOException invalid(){return new IOException(Language.get("msg_invalid_file_path"));}
    static String segment(String name)throws IOException{
        if(name==null||name.isEmpty()||name.equals(".")||name.equals("..")||name.contains("/")||
            name.contains("\\")||name.contains(":")||name.chars().anyMatch(Character::isISOControl))throw invalid();
        return name;
    }
    public static File target(File parent,String name)throws IOException{
        File f=new File(parent,segment(name));
        if(Files.isSymbolicLink(f.toPath()))throw invalid();
        return f;
    }
    public static final class Entry {
        public final File file;
        final PackMetadata meta;
        public final String name;
        public final boolean disabled;
        final long modified,size;
        String warning="";
        ModCheck.Info info;
        Entry(File file,PackMetadata meta,boolean disabled,boolean stripSuffix){
            this.file=file;this.meta=meta;this.disabled=disabled;
            modified=file.lastModified();size=file.length();
            String raw=file.getName();
            name=stripSuffix?raw.substring(0,raw.length()-OFF.length()):raw;
        }
    }
    public List<Entry> list()throws IOException{
        List<Entry> result=new ArrayList<>();
        collect(result,dir,false);
        if(data)collect(result,disabledDir,true);
        result.sort(Comparator.comparing(a->a.name,String.CASE_INSENSITIVE_ORDER));
        return result;
    }
    private void collect(List<Entry> result,File folder,boolean disabled)throws IOException{
        if(!folder.exists())return;
        File[] files=folder.listFiles();
        if(files==null)throw invalid();
        for(File f:files){
            check();
            String name=f.getName().toLowerCase(Locale.ROOT);
            if(name.startsWith(".")||Files.isSymbolicLink(f.toPath()))continue;
            boolean off=mods&&name.endsWith(OFF);
            String base=off?name.substring(0,name.length()-OFF.length()):name;
            boolean liteFile=lite&&base.endsWith(".litemod");
            if(mods?(!liteFile&&!base.endsWith(".jar")):(!f.isDirectory()&&!name.endsWith(".zip")))continue;
            PackMetadata m=PackMetadata.inspect(f,mods,data);
            if(m!=null&&(!liteFile||m.kind.equals("LiteLoader")))result.add(new Entry(f,m,off||disabled,off));
        }
    }
    public static void check()throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted())throw new InterruptedIOException();
    }
    private IOException bad(){return new IOException(Language.get(data?"data_invalid":mods?"local_bad_mod":"local_bad_pack"));}
    private void free(String name,File except)throws IOException{
        free(dir,name,except);
        if(data)free(disabledDir,name,except);
    }
    private void free(File parent,String name,File except)throws IOException{
        if(!parent.exists())return;
        File[] files=parent.listFiles();if(files==null)throw invalid();
        for(File f:files)if(!f.equals(except)&&(f.getName().equalsIgnoreCase(name)||mods&&f.getName().equalsIgnoreCase(name+OFF)))
            throw new IOException(Language.get("local_duplicate")+name);
    }
    public interface Writer {void copy(File dest)throws Exception;}
    public void add(String input,boolean folder,Writer writer)throws Exception{
        String name=segment(input);
        if(name.startsWith(".")||folder&&mods)throw bad();
        if(!folder){
            String ext=!mods?".zip":lite&&name.toLowerCase(Locale.ROOT).endsWith(".litemod")?".litemod":".jar";
            if(!name.toLowerCase(Locale.ROOT).endsWith(ext))throw bad();
            name=name.substring(0,name.length()-ext.length())+ext;
        }
        Files.createDirectories(dir.toPath());
        File dest=target(dir,name);free(name,null);
        // 先在临时位置检查包内元数据，确认格式和名称都有效后再移入实例，避免半成品出现在列表。
        File temp=folder?Files.createTempDirectory(dir.toPath(),".import-").toFile():File.createTempFile(".import-",".part",dir);
        try{
            writer.copy(temp);check();
            PackMetadata meta=PackMetadata.inspect(temp,mods,data);
            if(mods&&name.endsWith(".litemod")&&(meta==null||!meta.kind.equals("LiteLoader")))
                throw new IOException(Language.get("local_bad_lite"));
            if(meta==null)throw bad();
            if(!folder)ArchiveCheck.resource(temp);
            if(data)DataPacks.world(game,world);
            check();free(name,null);
            Files.move(temp.toPath(),dest.toPath());
        }finally{if(temp.exists())erase(temp);}
    }
    private File existing(Entry entry)throws IOException{
        File f=target(data&&entry.disabled?disabledDir:dir,entry.file.getName());
        if(!entry.file.equals(f)||!f.exists()||entry.modified!=f.lastModified()||entry.size!=f.length()||PackMetadata.inspect(f,mods,data)==null)throw invalid();
        return f;
    }
    public void toggle(Entry e)throws IOException{
        if(data){
            File from=existing(e),parent=e.disabled?dir:disabledDir;
            free(e.name,from);Files.createDirectories(parent.toPath());
            Files.move(from.toPath(),target(parent,e.name).toPath());return;
        }
        if(!mods)throw invalid();
        // 启用和禁用只切换文件后缀。改名前检查两种名称，避免覆盖玩家后来放入的同名文件。
        File from=existing(e);free(e.name,from);
        Files.move(from.toPath(),target(dir,e.disabled?e.name:e.name+OFF).toPath());
    }
    void deleteAll(List<Entry> selected)throws Exception{
        // 先复核整批条目的归属，再逐个沿用单删逻辑，以保留托管模组的删除记录。
        for(Entry e:selected){check();existing(e);}
        for(Entry e:selected){check();delete(e);}
    }
    public void delete(Entry e)throws Exception{
        File from=existing(e);
        if(mods){
            File record=target(game,".boat-mods.json");
            if(record.exists()){
                JSONObject owned=new JSONObject(GameStore.read(record));
                String hash=owned.optString(e.name,"");
                if(!hash.isEmpty()&&VerifiedFiles.valid(from,hash)){
                    // Keep the opt-out for this exact managed binary across restarts and repairs.
                    File removed=target(game,".boat-removed.json");
                    JSONObject skipped=removed.exists()?new JSONObject(GameStore.read(removed)):new JSONObject();
                    skipped.put(e.name,hash);
                    GameStore.save(removed,skipped.toString());
                }
            }
        }
        if(from.isFile())ModCheck.forget(this,from);
        erase(from);
    }
    static void erase(File f)throws IOException{
        Files.walkFileTree(f.toPath(),new SimpleFileVisitor<Path>(){
            public FileVisitResult visitFile(Path path,BasicFileAttributes attrs)throws IOException{
                Files.delete(path);return FileVisitResult.CONTINUE;
            }
            public FileVisitResult postVisitDirectory(Path path,IOException error)throws IOException{
                if(error!=null)throw error;
                Files.delete(path);return FileVisitResult.CONTINUE;
            }
        });
    }
}
