package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.app.Language;

import java.io.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;

/** Shared installer for game files, indexes and bundled Java components. */
public final class VerifiedFiles {
    public static final BooleanSupplier ACTIVE=()->false;
    private static final int BUFFER=65536;
    static final Set<String> HOSTS=new HashSet<>(Arrays.asList(
        "zkitefly.github.io","piston-data.mojang.com","piston-meta.mojang.com","libraries.minecraft.net",
        "resources.download.minecraft.net","launchermeta.mojang.com","launcher.mojang.com"));

    public static File child(File root,String name)throws IOException{
        if(name.isEmpty()||name.startsWith("/")||name.contains("\\")||name.contains(":")||
                Arrays.asList(name.split("/",-1)).stream().anyMatch(p->p.isEmpty()||p.equals(".")||p.equals("..")))
            throw new IOException(Language.get("msg_invalid_file_path"));
        File f=new File(root,name);
        if(!f.getCanonicalPath().startsWith(root.getCanonicalPath()+File.separator))
            throw new IOException(Language.get("msg_file_outside_allowed_directory"));
        return f;
    }
    public static final class Item {
        public final String name,hash;
        final URL url;
        Item(String line)throws IOException{
            String[] a=line.split("\t",-1);
            if(a.length!=3||!a[1].matches("[a-f0-9]{40}"))throw new IOException(Language.get("msg_invalid_download_manifest"));
            name=a[0];hash=a[1];url=new URL(a[2]);
            if(!url.getProtocol().equals("https")||!HOSTS.contains(url.getHost())||url.getHost().equals("zkitefly.github.io")&&!url.getPath().startsWith("/unlisted-versions-of-minecraft/files/")||url.getUserInfo()!=null||url.getPort()!=-1)
                throw new IOException(Language.get("msg_invalid_download_url"));
        }
    }
    static Item index(InputStream source,String id)throws IOException{
        try(BufferedReader reader=new BufferedReader(new InputStreamReader(source,"UTF-8"))){
            for(String s;(s=reader.readLine())!=null;){
                if(s.startsWith("assets/indexes/"+id+".json\t"))return new Item(s);
            }
        }
        throw new IOException(Language.get("msg_missing_asset_index")+id);
    }
    private static void check(BooleanSupplier cancel)throws InterruptedIOException{
        if(cancel.getAsBoolean()||Thread.currentThread().isInterrupted())throw new InterruptedIOException(Language.get("msg_canceled"));
    }
    private static MessageDigest digest(String hash)throws IOException{
        if(hash.length()!=40&&hash.length()!=64)throw new IOException(Language.get("msg_invalid_checksum"));
        try{return MessageDigest.getInstance(hash.length()==40?"SHA-1":"SHA-256");}
        catch(NoSuchAlgorithmException ex){throw new IOException(ex);}
    }
    private static boolean equal(MessageDigest md,String hash){
        int i=0;
        for(byte b:md.digest()){
            if(Character.digit(hash.charAt(i++),16)!=((b&255)>>>4)||Character.digit(hash.charAt(i++),16)!=(b&15))return false;
        }
        return true;
    }
    private static final ThreadLocal<byte[]> READ_BUFFER=ThreadLocal.withInitial(()->new byte[BUFFER]);
    public static boolean valid(File file,String hash)throws IOException{
        if(!file.isFile())return false;
        try(InputStream in=new FileInputStream(file)){return validStream(in,hash);}
    }
    public static boolean validStream(InputStream in,String hash)throws IOException{
        MessageDigest md=digest(hash);
        byte[] buf=READ_BUFFER.get();
        for(int n;(n=in.read(buf))!=-1;){check(ACTIVE);md.update(buf,0,n);}
        return equal(md,hash);
    }
    public static void install(InputStream in,File file,String hash,BooleanSupplier cancel)throws IOException{
        check(cancel);
        MessageDigest md=digest(hash);
        File dir=file.getParentFile();
        Files.createDirectories(dir.toPath());
        // 在目标目录写临时文件，边写边计算摘要。校验成功才原子替换，取消或断网时原文件仍可用。
        File tmp=File.createTempFile(".craft-",".part",dir);
        try{
            try(OutputStream out=new FileOutputStream(tmp)){
                byte[] buf=new byte[BUFFER];
                for(int n;(n=in.read(buf))!=-1;){
                    check(cancel);out.write(buf,0,n);md.update(buf,0,n);
                }
            }
            if(!equal(md,hash))throw new IOException(Language.get("msg_file_verification_failed"));
            check(cancel);
            Files.move(tmp.toPath(),file.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{tmp.delete();}
    }
    public interface Source { InputStream open()throws IOException; }
    static void retry(Source source,File file,String hash,BooleanSupplier cancel)throws IOException{
        for(int n=0;;n++){
            check(cancel);
            try(InputStream in=source.open()){
                install(in,file,hash,cancel);return;
            }catch(IOException e){
                check(cancel);
                if(e instanceof FileNotFoundException||n==2)
                    throw new IOException(file.getName()+"  "+e.getMessage(),e);
                try{Thread.sleep(300L<<n);}
                catch(InterruptedException interrupted){Thread.currentThread().interrupt();throw new InterruptedIOException(Language.get("msg_canceled"));}
            }
        }
    }
    static void download(Item item,File dest,BooleanSupplier cancel)throws IOException{
        Sources.load(item.url.toString(),cancel,(link,watch)->{
            Source src=()->Sources.open(link,watch,cancel);
            if(watch){try(InputStream in=src.open()){install(in,dest,item.hash,cancel);}}
            else retry(src,dest,item.hash,cancel);
            return null;
        });
    }

    public static final String AWT8="jre/lib/aarch64/libawt_xawt.so";
    public static final String AWT8_HASH="5079df684faa581e89af1cfc7d575e6b551569a906171d94312111aa5e3cb6fc";
    public static Map<String,String> manifest(InputStream input)throws IOException{
        Map<String,String> files=new LinkedHashMap<>();
        try(BufferedReader br=new BufferedReader(new InputStreamReader(input,"UTF-8"))){
            for(String s;(s=br.readLine())!=null;){
                String[] row=s.split("\t",-1);
                if(row.length!=2||!row[1].matches("[0-9a-f]{64}")||files.put(row[0],row[1])!=null)
                    throw new IOException(Language.get("msg_damaged_java_manifest"));
            }
        }
        if(files.isEmpty())throw new IOException(Language.get("msg_empty_java_manifest"));
        return files;
    }

    // The manifest comes from the signed APK. Never trust a marker from a previous build.
    public static List<String> runtime(File root,InputStream manifest,Source archive)throws IOException{
        return runtime(root,manifest,archive,null);
    }
    public static List<String> runtime(File root,InputStream manifest,Source archive,File androidAwt)throws IOException{
        Map<String,String> missing=new LinkedHashMap<>();
        List<String> jars=new ArrayList<>();
        for(Map.Entry<String,String> entry:manifest(manifest).entrySet()){
            String name=entry.getKey();
            File dest=child(root,name);
            // JRE 8 ships an empty XAWT stub. Use the signed APK's JNI implementation instead.
            if(androidAwt!=null&&name.equals(AWT8)){
                if(!valid(dest,AWT8_HASH))try(InputStream in=new FileInputStream(androidAwt)){
                    install(in,dest,AWT8_HASH,ACTIVE);
                }
            }else if(!valid(dest,entry.getValue()))missing.put(name,entry.getValue());
            if(name.startsWith("modern/")&&name.endsWith(".jar"))jars.add(dest.getAbsolutePath());
        }
        if(!missing.isEmpty()){
            // 只提取随应用清单列出的缺失或损坏文件。压缩包里的其他路径不参与写入。
            try(ZipInputStream zip=new ZipInputStream(new BufferedInputStream(archive.open()))){
                for(ZipEntry entry;!missing.isEmpty()&&(entry=zip.getNextEntry())!=null;){
                    String name=entry.getName(),hash=missing.remove(name);
                    if(hash!=null)install(zip,child(root,name),hash,ACTIVE);
                }
            }
            if(!missing.isEmpty())throw new IOException(Language.get("msg_missing_java_component")+missing.keySet().iterator().next());
        }
        Collections.sort(jars);return jars;
    }
}
