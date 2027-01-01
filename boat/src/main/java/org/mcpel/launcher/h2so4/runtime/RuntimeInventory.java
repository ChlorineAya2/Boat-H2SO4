package org.mcpel.launcher.h2so4.runtime;

import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.game.VersionSpec;

import java.io.*;
import java.util.*;

/** Read-only inventory. A verified local archive can repair an unpacked runtime at launch. */
public final class RuntimeInventory {
    public interface Assets { InputStream open(String name)throws IOException; }
    static final String[] GL={"libgl4es_114.so","libltw.so","libmobileglues.so"};
    final File home,nativeDir;
    final Assets assets;
    public final Set<String> missing=new LinkedHashSet<>();
    private final Set<Integer> absentDrivers=new HashSet<>();
    RuntimeInventory(File home,File nativeDir,Assets assets){
        this.home=home;this.nativeDir=nativeDir;this.assets=assets;
    }
    String hash(String name)throws IOException{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(assets.open(name+".zip.hash"),"UTF-8"))){
            String line=r.readLine();
            if(line==null||!line.matches("[0-9a-f]{64}"))throw new IOException(name);
            return line;
        }
    }
    boolean bundled(String name)throws IOException{
        try(InputStream in=assets.open(name+".zip")){return VerifiedFiles.validStream(in,hash(name));}
        catch(FileNotFoundException absent){return false;}
    }
    boolean cached(String name)throws IOException{
        File zip=new File(home,"packages/"+name+".zip");
        return zip.isFile()&&VerifiedFiles.valid(zip,hash(name));
    }
    boolean javaReady(int level)throws IOException{
        String name="java"+level;
        File root=new File(home,"runtime/"+level);
        boolean needsArchive=false;
        for(Map.Entry<String,String> e:VerifiedFiles.manifest(assets.open(name+".sha256")).entrySet()){
            File file=VerifiedFiles.child(root,e.getKey());
            if(level==8&&e.getKey().equals(VerifiedFiles.AWT8)){
                if(!VerifiedFiles.valid(file,VerifiedFiles.AWT8_HASH)&&
                    !VerifiedFiles.valid(new File(nativeDir,"libawt_xawt.so"),VerifiedFiles.AWT8_HASH))return false;
            }else if(!needsArchive&&!VerifiedFiles.valid(file,e.getValue()))needsArchive=true;
            if(needsArchive&&level!=8)break;
        }
        return !needsArchive||cached(name)||bundled(name);
    }
    File driver(int index,Map<String,String> hashes)throws IOException{
        String name=GL[index],hash=hashes.get(name);
        if(hash==null)throw new IOException(name);
        if(VerifiedFiles.valid(new File(nativeDir,name),hash))return nativeDir;
        File root=new File(home,"runtime/graphics");
        return VerifiedFiles.valid(new File(root,name),hash)?root:null;
    }
    public boolean needs(int level,int renderer,boolean javaPicker){
        return javaPicker?missing.contains("java"+level):absentDrivers.contains(renderer);
    }
    RuntimeInventory scan()throws IOException{
        for(int level:VersionSpec.JAVA){
            if(level!=0&&!javaReady(level))missing.add("java"+level);
        }
        Map<String,String> hashes=VerifiedFiles.manifest(assets.open("graphics.sha256"));
        for(int i=0;i<GL.length;i++)if(driver(i,hashes)==null)absentDrivers.add(i);
        if(!absentDrivers.isEmpty()){
            if(cached("graphics"))absentDrivers.clear();
            else missing.add("graphics");
        }
        return this;
    }
}
