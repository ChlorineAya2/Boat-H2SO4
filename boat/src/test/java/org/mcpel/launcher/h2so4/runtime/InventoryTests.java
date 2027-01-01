package org.mcpel.launcher.h2so4.runtime;

import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import java.util.*;
import java.util.zip.*;
import java.io.*;
import java.nio.file.*;

public final class InventoryTests {
    private static void check(boolean b){if(!b)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Path home=Files.createTempDirectory("boat-inventory-");
        Path nat=Files.createDirectories(home.resolve("lib"));
        try(ZipFile apk=new ZipFile(args.length==0?"Boat_H2SO4.apk":args[0])){
            RuntimeInventory.Assets all=name->{
                ZipEntry e=apk.getEntry("assets/"+name);
                if(e==null)throw new FileNotFoundException(name);
                return apk.getInputStream(e);
            };
            RuntimeInventory.Assets slim=name->{
                if(name.endsWith(".zip"))throw new FileNotFoundException(name);
                return all.open(name);
            };
            for(String lib:new String[]{"libawt_xawt.so","libgl4es_114.so","libltw.so","libmobileglues.so"}){
                ZipEntry e=apk.getEntry("lib/arm64-v8a/"+lib);
                if(e!=null)try(InputStream in=apk.getInputStream(e)){Files.copy(in,nat.resolve(lib));}
            }
            boolean full=apk.getEntry("assets/slim")==null;
            var original=new RuntimeInventory(home.toFile(),nat.toFile(),all).scan();
            check(original.missing.size()==(full?0:5));
            check(Files.notExists(home.resolve("runtime")));
            for(String name:RuntimeInventory.GL)Files.deleteIfExists(nat.resolve(name));
            var empty=new RuntimeInventory(home.toFile(),nat.toFile(),slim).scan();
            check(empty.missing.equals(Set.of("java8","java17","java21","java25","graphics")));
            if(full){
                Path zip=Files.createDirectories(home.resolve("packages")).resolve("java17.zip");
                try(InputStream in=all.open("java17.zip")){Files.copy(in,zip);}
                check(empty.javaReady(17));
                Files.writeString(zip,"bad checksum");check(!empty.javaReady(17));
                File rt=home.resolve("runtime/17").toFile();
                VerifiedFiles.runtime(rt,all.open("java17.sha256"),()->all.open("java17.zip"));
                check(empty.javaReady(17));
                Files.writeString(rt.toPath().resolve("jre/lib/server/libjvm.so"),"bad checksum");
                check(!empty.javaReady(17)&&original.javaReady(17));
                File graphics=home.resolve("runtime/graphics").toFile();
                VerifiedFiles.runtime(graphics,all.open("graphics.sha256"),()->new FileInputStream("graphics.zip"));
                Files.writeString(graphics.toPath().resolve(RuntimeInventory.GL[1]),"wrong lib");
                var partial=new RuntimeInventory(home.toFile(),nat.toFile(),slim).scan();
                check(!partial.needs(17,0,false)&&partial.needs(17,1,false)&&!partial.needs(17,2,false));
                check(partial.needs(17,1,true)&&partial.missing.contains("graphics"));
                check(!VersionSpec.ALL[12].supports(25,1));
            }
            System.out.println("PASS runtime inventory "+(full?"full, slim, cached ZIP, corrupted Java and individual renderer":"slim APK"));
        }finally{
            try(var paths=Files.walk(home)){
                for(Path path:paths.sorted(Comparator.reverseOrder()).toList())Files.deleteIfExists(path);
            }
        }
    }
}
