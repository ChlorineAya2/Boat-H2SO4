# Run with Python 3.11+ and JDK 25. Pass the source root of FoldCraftLauncher 1.3.5.5 (original or patched).
# Compile the actual download context with test doubles for Android dependencies.
from pathlib import Path
import tempfile,subprocess,sys
root=Path(sys.argv[1])/'FCL/src/main/java/com/tungsten/fclcore/task'
s=(root/'FileDownloadTask.java').read_text(encoding='utf8')
fetch=(root/'FetchTask.java').read_text(encoding='utf8')
def grab(src,begin,end):
 a=src.index(begin)
 return src[a:src.index(end,a)]
source="""import java.io.*;
import java.util.*;
import java.net.*;
import java.nio.file.*;
import java.security.*;
import java.util.concurrent.*;
import java.util.logging.*;
import static java.util.Objects.requireNonNull;
class Check {
 @interface Nullable{}
 static class Logging{static Logger LOG=Logger.getAnonymousLogger();}
 static class ChecksumMismatchException extends IOException{ChecksumMismatchException(String a,String b,String c){}}
 static MessageDigest getDigest(String name){
    try{return MessageDigest.getInstance(name);}catch(Exception e){throw new AssertionError(e);}
 }
 static class IOUtils{static final int DEFAULT_BUFFER_SIZE=8192;}
 static class Hex{static String encodeHex(byte[] b){return HexFormat.of().formatHex(b);}}
 static class FileUtils{
    static boolean makeDirectory(File f){return f.isDirectory()||f.mkdirs();}
    static void moveFile(File a,File b)throws IOException{Files.move(a.toPath(),b.toPath());}
    static void copyFile(File a,File b)throws IOException{Files.copy(a.toPath(),b.toPath(),StandardCopyOption.REPLACE_EXISTING);}
 }
 boolean caching=false,cancelled=false;
 boolean isCancelled(){return cancelled;}
 Check repository=this;
 void cacheFile(Path p,String a,String b)throws IOException{}
 void cacheRemoteFile(Path p,URLConnection c)throws IOException{}
 Check(File f,String h){file=f;integrityCheck=h==null?null:new IntegrityCheck("SHA-1",h);}
"""
source+=grab(fetch,'protected static abstract class Context','protected enum EnumCheckETag')
source+=grab(s,'public static class IntegrityCheck','    /**\n     * @param url')
source+=grab(s,'public interface IntegrityCheckHandler','public static final IntegrityCheckHandler')
source+=grab(s,'protected void useCachedResult','    /** 并行续传').replace('@Override','')
source+="""
 public static void main(String[] args)throws Exception{
    String hash=Hex.encodeHex(getDigest("SHA-1").digest("new".getBytes()));
    Path file=Path.of("target");
    for(String test:List.of("wrong","fallback","reject","aborted","cancelled","cacheBad","cacheOK","valid")){
        Files.writeString(file,"old");
        Check task=new Check(file.toFile(),test.equals("fallback")?null:hash);
        if(test.equals("reject"))task.integrityCheckHandlers.add((p,d)->{throw new IOException("reject");});
        String bytes=Set.of("wrong","fallback","cacheBad").contains(test)?"bad":"new";
        boolean ok=test.equals("valid")||test.equals("cacheOK");
        boolean failed=false;
        try{
            if(test.startsWith("cache")){
                task.useCachedResult(Files.writeString(Path.of("cached"),bytes));
            }else try(Context c=task.getContext(null,false,test.equals("fallback")?hash:null)){
                c.write(bytes.getBytes(),0,3);
                task.cancelled=test.equals("cancelled");
                c.withResult(!test.equals("aborted"));
            }
        }catch(IOException|CancellationException expected){failed=true;}
        if(!Files.readString(file).equals(ok?"new":"old"))throw new AssertionError(test+": target corrupted");
        if(failed!=( !ok&&!test.equals("aborted")))throw new AssertionError(test+": wrong status");
        if(task.tempFile!=null&&Files.exists(task.tempFile))throw new AssertionError("temporary file left");
        System.out.println("PASS "+test);
    }
 }
}
"""
with tempfile.TemporaryDirectory(dir='.') as d:
 Path(d,'Check.java').write_text(source,encoding='utf8')
 subprocess.run(['javac','-encoding','UTF-8','Check.java'],cwd=d,check=True)
 subprocess.run(['java','Check'],cwd=d,check=True)
