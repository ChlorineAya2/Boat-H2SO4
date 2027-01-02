package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.instance.Profiles;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/** 截图仅从该账号、该实例的 screenshots 读取，批删时复核路径和文件状态。 */
final class Screenshots {
    private final File directory;
    Screenshots(Profiles profiles,Profiles.Profile p,String player)throws Exception{
        directory=LocalContent.directory(LocalContent.instanceDir(profiles,p,player),"screenshots");
    }
    static final class Shot {
        final File file;
        final long modified,size;
        int width,height;
        Shot(File file){this.file=file;modified=file.lastModified();size=file.length();}
    }
    List<Shot> list()throws IOException{
        List<Shot> items=new ArrayList<>();
        if(!directory.exists())return items;
        File[] all=directory.listFiles();
        if(all==null)throw LocalContent.invalid();
        for(File f:all){
            LocalContent.check();
            String name=f.getName().toLowerCase(Locale.ROOT);
            if(!name.startsWith(".")&&name.matches(".+\\.(png|jpe?g|webp)")&&
                Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS)&&f.length()>0)items.add(new Shot(f));
        }
        items.sort(Comparator.comparingLong((Shot s)->s.modified).reversed());
        return items;
    }
    File existing(Shot shot)throws IOException{
        File file=LocalContent.target(directory,shot.file.getName());
        if(!file.equals(shot.file)||!file.isFile()||file.lastModified()!=shot.modified||file.length()!=shot.size)
            throw LocalContent.invalid();
        return file;
    }
    void deleteAll(List<Shot> items)throws IOException{
        for(Shot shot:items)existing(shot);
        for(Shot shot:items)Files.delete(existing(shot).toPath());
    }
}
