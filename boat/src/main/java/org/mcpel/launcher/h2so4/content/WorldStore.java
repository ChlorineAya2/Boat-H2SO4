package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.instance.Profiles;
import java.io.*;
import java.nio.channels.*;
import java.nio.file.*;
import java.nio.file.attribute.BasicFileAttributes;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.zip.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

final class WorldStore {
    final File game,saves,backups;
    WorldStore(Profiles db,Profiles.Profile profile,String player)throws Exception{
        game=LocalContent.instanceDir(db,profile,player);
        // 原版用游戏目录下并列的 saves 和 backups，不能按启动器全局目录混放不同账号和实例的世界。
        saves=LocalContent.directory(game,"saves");
        backups=LocalContent.directory(game,"backups");
    }
    static final class Entry {
        final File file;
        final boolean backup;
        final WorldData data;
        final long modified,length;
        Entry(File file,boolean backup,WorldData data){
            this.file=file;this.backup=backup;this.data=data;
            File source=backup?file:new File(file,"level.dat");
            modified=source.lastModified();length=source.length();
        }
        String title(){return data==null||data.name.isEmpty()?file.getName():data.name;}
        // 备份里的图标和 level.dat 同级，不能假定 ZIP 根目录就是世界目录。
        byte[] icon()throws IOException{
            if(data==null||Files.isSymbolicLink(file.toPath()))return null;
            if(!backup)return PackMetadata.read(file,null,"icon.png",1024*1024);
            try(ZipFile zip=new ZipFile(file)){
                String name=level(zip).getName();
                return PackMetadata.read(file,zip,name.substring(0,name.lastIndexOf('/')+1)+"icon.png",1024*1024);
            }
        }
        long time(){return !backup&&data!=null&&data.played>0?data.played:modified;}
    }
    List<Entry> list(boolean history)throws IOException{
        List<Entry> items=new ArrayList<>();
        File dir=history?backups:saves;
        if(!dir.exists())return items;
        File[] files=dir.listFiles();
        if(files==null)throw LocalContent.invalid();
        for(File file:files){
            LocalContent.check();
            if(Files.isSymbolicLink(file.toPath())||file.getName().startsWith("."))continue;
            WorldData data=null;
            if(history){
                if(!file.isFile()||!file.getName().toLowerCase(Locale.ROOT).endsWith(".zip"))continue;
                try(ZipFile z=new ZipFile(file)){data=WorldData.read(z.getInputStream(level(z)));}
                catch(InterruptedIOException stop){throw stop;}
                catch(IOException|IllegalArgumentException ignored){}
            }else{
                if(!file.isDirectory()||!new File(file,"level.dat").isFile())continue;
                try{data=WorldData.read(file);}
                catch(InterruptedIOException stop){throw stop;}
                catch(IOException ignored){}
            }
            items.add(new Entry(file,history,data));
        }
        items.sort(Comparator.comparingLong(Entry::time).reversed());
        return items;
    }
    private static ZipEntry level(ZipFile zip)throws IOException{
        if(zip.size()>1000000)throw new IOException(get("world_limit"));
        ZipEntry result=null;
        for(Enumeration<? extends ZipEntry> it=zip.entries();it.hasMoreElements();){
            LocalContent.check();
            ZipEntry e=it.nextElement();
            if(!e.isDirectory()&&(e.getName().equals("level.dat")||e.getName().endsWith("/level.dat"))){
                if(result!=null)throw WorldData.bad();
                result=e;
            }
        }
        if(result==null)throw WorldData.bad();
        return result;
    }
    private static File unique(File dir,String base,String suffix)throws IOException{
        LocalContent.segment(base);
        if(base.startsWith("."))throw LocalContent.invalid();
        for(int i=0;;i++){
            File dest=LocalContent.target(dir,base+(i==0?"":" ("+i+")")+suffix);
            if(!Files.exists(dest.toPath(),LinkOption.NOFOLLOW_LINKS))return dest;
        }
    }
    private File existing(Entry entry,boolean backup)throws IOException{
        File f=LocalContent.target(backup?backups:saves,entry.file.getName());
        if(backup!=entry.backup||!f.equals(entry.file)||(backup?!f.isFile():!f.isDirectory()))throw LocalContent.invalid();
        File source=backup?f:LocalContent.target(f,"level.dat");
        if(!source.isFile()||source.lastModified()!=entry.modified||source.length()!=entry.length)
            throw new IOException(get("world_changed"));
        if(!backup)unlocked(f);
        return f;
    }
    static void unlocked(File world)throws IOException{
        File lock=LocalContent.target(world,"session.lock");
        if(!lock.exists())return;
        try(FileChannel ch=FileChannel.open(lock.toPath(),StandardOpenOption.WRITE);
            FileLock held=ch.tryLock()){
            if(held==null)throw new IOException(get("world_busy"));
        }catch(OverlappingFileLockException busy){throw new IOException(get("world_busy"));}
    }
    void deleteAll(List<Entry> selected,boolean history)throws IOException{
        for(Entry entry:selected){LocalContent.check();existing(entry,history);}
        for(Entry entry:selected){LocalContent.check();delete(entry);}
    }
    void delete(Entry entry)throws IOException{
        File f=existing(entry,entry.backup);
        if(entry.backup)Files.delete(f.toPath());
        else LocalContent.erase(f);
    }
    File backup(Entry entry)throws IOException{
        File world=existing(entry,false);
        WorldData.read(world);
        Files.createDirectories(backups.toPath());
        File temp=File.createTempFile(".boat-",".part",backups);
        try{
            ArchiveCheck check=new ArchiveCheck(true);
            try(ZipOutputStream zip=new ZipOutputStream(new BufferedOutputStream(Files.newOutputStream(temp.toPath())))){
                Files.walkFileTree(world.toPath(),new SimpleFileVisitor<Path>(){
                    int count;
                    @Override public FileVisitResult visitFile(Path path,BasicFileAttributes attrs)throws IOException{
                        LocalContent.check();
                        if(!attrs.isRegularFile())throw LocalContent.invalid();
                        if(path.endsWith("session.lock"))return FileVisitResult.CONTINUE;
                        if(++count>check.entries)throw check.limit();
                        String key=saves.toPath().relativize(path).toString().replace(File.separatorChar,'/');
                        ZipEntry item=new ZipEntry(key);
                        ArchiveCheck.path(item);zip.putNextEntry(item);
                        try(InputStream in=Files.newInputStream(path)){check.copy(in,zip,null);}
                        zip.closeEntry();
                        return FileVisitResult.CONTINUE;
                    }
                });
            }
            // 写完后重读生成的 ZIP，确保元数据、目录结构和每个文件的 CRC 均可用于恢复。
            try(ZipFile zip=new ZipFile(temp)){
                WorldData.read(zip.getInputStream(level(zip)));
                new ArchiveCheck(true).verify(zip);
            }
            existing(entry,false);LocalContent.check();
            String base=LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss",Locale.ROOT))+"_"+world.getName();
            return Files.move(temp.toPath(),unique(backups,base,".zip").toPath()).toFile();
        }finally{Files.deleteIfExists(temp.toPath());}
    }
    File restore(Entry entry)throws IOException{
        File zip=existing(entry,true);
        String name=zip.getName();
        return extract(zip,name.substring(0,name.length()-4));
    }
    File add(String input,boolean folder,LocalContent.Writer writer)throws Exception{
        String name=LocalContent.segment(input);
        if(!folder&&!name.toLowerCase(Locale.ROOT).endsWith(".zip"))throw WorldData.bad();
        Files.createDirectories(game.toPath());
        File temp=folder?Files.createTempDirectory(game.toPath(),".world-").toFile():File.createTempFile(".world-",".part",game);
        try{
            writer.copy(temp);LocalContent.check();
            if(!folder)return extract(temp,name.substring(0,name.length()-4));
            Files.deleteIfExists(LocalContent.target(temp,"session.lock").toPath());
            return publish(temp,name);
        }finally{if(temp.exists())LocalContent.erase(temp);}
    }
    // 兼容玩家自行压缩的根目录和原版的“世界名/level.dat”。只接受一个世界，禁止跨目录解压。
    private File extract(File archive,String fallback)throws IOException{
        File temp=Files.createTempDirectory(game.toPath(),".world-").toFile();
        try(ZipFile zip=new ZipFile(archive)){
            ZipEntry meta=level(zip);
            WorldData.read(zip.getInputStream(meta));
            String full=ArchiveCheck.path(meta);
            String prefix=full.substring(0,full.length()-"level.dat".length());
            String name=prefix.isEmpty()?fallback:new File(prefix).getName();
            ArchiveCheck check=new ArchiveCheck(true);
            Set<String> seen=new HashSet<>();
            for(Enumeration<? extends ZipEntry> it=zip.entries();it.hasMoreElements();){
                LocalContent.check();
                ZipEntry e=it.nextElement();
                String path=ArchiveCheck.path(e);
                if(!seen.add(path))throw WorldData.bad();
                if(e.isDirectory()){
                    if(e.getSize()!=0)throw WorldData.bad();
                    continue;
                }
                if(!path.startsWith(prefix))throw WorldData.bad();
                String relative=path.substring(prefix.length());
                if(relative.equals("session.lock")){
                    try(InputStream in=zip.getInputStream(e)){check.copy(in,null,e);}
                    continue;
                }
                Path out=temp.toPath().resolve(relative);
                if(!out.normalize().startsWith(temp.toPath()))throw WorldData.bad();
                Files.createDirectories(out.getParent());
                try(InputStream in=zip.getInputStream(e);OutputStream dest=Files.newOutputStream(out,StandardOpenOption.CREATE_NEW)){
                    check.copy(in,dest,e);
                }
            }
            return publish(temp,name);
        }catch(ZipException|EOFException|IllegalArgumentException error){throw WorldData.bad();}
        finally{if(temp.exists())LocalContent.erase(temp);}
    }
    // 所有导入和恢复都先在 saves 外验证。同名时只新建副本，绝不覆盖或合并已有世界。
    private File publish(File temp,String name)throws IOException{
        WorldData.read(temp);
        Files.createDirectories(saves.toPath());
        File dest=unique(saves,name,"");
        LocalContent.check();
        return Files.move(temp.toPath(),dest.toPath()).toFile();
    }
}
