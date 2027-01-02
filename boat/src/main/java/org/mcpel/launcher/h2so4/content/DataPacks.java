package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.nio.file.Files;
import java.util.regex.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

public final class DataPacks {
    private DataPacks(){}
    private static final Pattern SNAP=Pattern.compile("(\\d{2})w(\\d{2})[a-z].*");
    private static final Pattern RELEASE=Pattern.compile("(\\d{1,3})\\.(\\d{1,3})(?:[. _-].*)?");
    public static boolean supported(String version){
        if(version==null)return false;
        Matcher m=SNAP.matcher(version);
        if(m.matches())return Integer.parseInt(m.group(1)+m.group(2))>=1743;
        m=RELEASE.matcher(version);
        if(m.matches()){
            int first=Integer.parseInt(m.group(1)),second=Integer.parseInt(m.group(2));
            return first==1?second>=13:first>=26;
        }
        return version.startsWith("3D Shareware")||version.startsWith("infinite");
    }
    // 数据包只属于一个存档。每次写入前重新确认目标，不允许缺失的存档被自动创建。
    static File world(File game,String folder)throws IOException{
        File f=LocalContent.target(LocalContent.directory(game,"saves"),folder);
        if(!f.isDirectory()||folder.startsWith("."))throw new IOException(get("world_changed"));
        WorldData.read(f);WorldStore.unlocked(f);
        return f;
    }
    static boolean hasContent(File root){
        File dir=new File(root,"data");
        if(Files.isSymbolicLink(dir.toPath()))return false;
        File[] namespaces=dir.listFiles();
        if(namespaces!=null)for(File name:namespaces)
            if(!Files.isSymbolicLink(name.toPath())&&name.isDirectory()&&name.getName().matches("[a-z0-9_.-]+")&&payload(name,0))return true;
        return false;
    }
    private static boolean payload(File dir,int depth){
        if(depth>64||Thread.currentThread().isInterrupted())return false;
        File[] files=dir.listFiles();
        if(files!=null)for(File f:files){
            if(Files.isSymbolicLink(f.toPath())||f.getName().startsWith("."))continue;
            if(f.isDirectory()?payload(f,depth+1):depth>0&&f.isFile())return true;
        }
        return false;
    }
}
