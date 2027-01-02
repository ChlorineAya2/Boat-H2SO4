package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.game.VersionSpec;

import java.io.*;
import java.nio.file.*;
import java.security.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.zip.*;
import static org.mcpel.launcher.h2so4.download.VerifiedFiles.*;

public class BackendTests {
    static int tests;
    static void expect(boolean v){if(!v)throw new AssertionError("check "+(tests+1));tests++;}
    interface Attempt{void run()throws IOException;}
    static void fails(Attempt action)throws Exception{
        try{action.run();throw new AssertionError("expected failure");}catch(IOException good){tests++;}
    }
    static String sha(String alg,String val)throws Exception{
        return HexFormat.of().formatHex(MessageDigest.getInstance(alg).digest(val.getBytes("UTF-8")));
    }
    static InputStream data(String val){return new ByteArrayInputStream(val.getBytes(java.nio.charset.StandardCharsets.UTF_8));}
    public static void main(String[] args)throws Exception{
        File dir=Files.createTempDirectory(Path.of("."),"verify-").toFile();
        try{
            File dest=child(dir,"a/b.jar");
            String hash=sha("SHA-1","valid");
            install(data("valid"),dest,hash,ACTIVE);
            expect(valid(dest,hash));
            fails(()->install(data("bad"),dest,hash,ACTIVE));
            expect(valid(dest,hash));
            fails(()->install(new InputStream(){public int read()throws IOException{throw new EOFException();}},dest,hash,ACTIVE));
            expect(valid(dest,hash));
            AtomicInteger cancel=new AtomicInteger();
            fails(()->install(data("new"),dest,hash,()->cancel.incrementAndGet()>1));
            expect(valid(dest,hash));
            AtomicInteger attempts=new AtomicInteger();
            retry(()->data(attempts.incrementAndGet()<3?"wrong":"valid"),dest,hash,ACTIVE);
            expect(attempts.get()==3&&valid(dest,hash));
            attempts.set(0);
            fails(()->retry(()->{attempts.incrementAndGet();throw new FileNotFoundException();},dest,hash,ACTIVE));
            expect(attempts.get()==1);
            fails(()->retry(()->data("broken"),dest,hash,ACTIVE));
            expect(valid(dest,hash)&&dest.getParentFile().list().length==1);
            for(String name:new String[]{"","../x","dir/../x","/absolute","a\\b","C:/x","a//b"})fails(()->child(dir,name));
            for(String url:new String[]{"http://libraries.minecraft.net/x","https://other.example/x","https://foo@libraries.minecraft.net/x","https://libraries.minecraft.net:333/x"})
                fails(()->new Item("x\t"+hash+"\t"+url));
            fails(()->index(data(""),"5"));
            fails(()->runtime(dir,data("../escape\t"+"0".repeat(64)),()->data("")));
            expect(VersionSpec.bounded(-1,13,6)==6&&VersionSpec.bounded(13,13,6)==6);
            int files=0,parts=0;
            for(VersionSpec spec:VersionSpec.ALL){
                expect(spec.supports(spec.java,spec.renderer)&&!spec.supports(0,0)&&!spec.supports(spec.java,3));
                if(spec.sdl)expect(!spec.supports(spec.java,0));
                Path list=Path.of("lists",spec.id+".tsv");
                Set<String> seen=new HashSet<>();
                for(String line:Files.readAllLines(list)){
                    Item item=new Item(line);
                    child(dir,item.name);
                    expect(seen.add(item.name));
                    if(args.length>0)expect(valid(child(new File(args[0]),item.name),item.hash));
                    files++;
                }
                expect(seen.contains("versions/"+spec.id+"/"+spec.id+".jar"));
                expect(seen.contains("assets/log_configs/"+spec.log));
                expect(seen.contains(index(Files.newInputStream(list),spec.index).name));
            }
            try(ZipFile apk=new ZipFile("Boat_H2SO4.apk")){
                for(int jdk:new int[]{8,17,21,25}){
                    File root=child(dir,"rt"+jdk);
                    Source manifest=()->apk.getInputStream(apk.getEntry("assets/java"+jdk+".sha256"));
                    // 精简版只带校验清单，用本地打包输入验证解压及修复，不生成完整 APK。
                    String archive="java"+jdk+".zip";
                    Source zip=apk.getEntry("assets/slim")==null
                        ?()->apk.getInputStream(apk.getEntry("assets/"+archive))
                        :()->Files.newInputStream(Paths.get(jdk==25?"boat-java25.zip":archive));
                    List<String> cp=runtime(root,manifest.open(),zip);
                    expect(cp.isEmpty()==(jdk!=25));
                    File jar=child(root,"lwjgl-glfw-classes.jar");
                    File jvm=child(root,"jre/lib/"+(jdk==8?"aarch64/":"")+"server/libjvm.so");
                    expect(jar.isFile()&&jvm.isFile());
                    Files.writeString(jar.toPath(),"wrong");Files.delete(jvm.toPath());
                    Files.writeString(child(root,"runtime-v3.ready").toPath(),"");
                    if(jdk==25)Files.writeString(child(root,"modern/junk.jar").toPath(),"");
                    expect(cp.equals(runtime(root,manifest.open(),zip)));
                    expect(cp.equals(runtime(root,manifest.open(),()->{throw new AssertionError("unnecessary install");})));
                    parts+=new String(manifest.open().readAllBytes()).lines().count();
                }
            }
            System.out.println("PASS checks="+tests+" versions="+VersionSpec.ALL.length+" entries="+files+" runtime files="+parts);
        }finally{
            try(var paths=Files.walk(dir.toPath())){
                for(Path p:paths.sorted(Comparator.reverseOrder()).toList())Files.delete(p);
            }
        }
    }
}
