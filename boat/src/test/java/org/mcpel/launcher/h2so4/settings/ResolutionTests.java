package org.mcpel.launcher.h2so4.settings;

import org.mcpel.launcher.h2so4.game.VersionSpec;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
public final class ResolutionTests {
    static int n;
    static void check(boolean ok){if(!ok)throw new AssertionError("resolution check "+n);n++;}
    public static void main(String[] args)throws Exception{
        Path tmp=Files.createTempDirectory("resolution-test");
        try{
            File a=tmp.resolve("1.20/options.txt").toFile(),b=tmp.resolve("1.7.10/options.txt").toFile();
            VersionSpec v=VersionSpec.ALL[6];
            check(Resolution.read(a)==null);
            Resolution.write(a,v,new Resolution(1560,720),"zh_cn");
            check(Resolution.read(a).same(new Resolution(1560,720)));
            check(Resolution.text(a).contains("lang:zh_cn"));
            Resolution.write(b,VersionSpec.ALL[0],null,"zh_cn");
            check(Resolution.text(b).contains("lang:zh_CN")&&Resolution.read(b)==null);
            String original=Resolution.text(b);
            Resolution.legacyFramebuffer(b);
            Resolution.legacyFramebuffer(b);
            check(Resolution.text(b).equals(original+"fboEnable:false\n"));
            Files.writeString(b.toPath(),original+"fboEnable:true");
            Resolution.legacyFramebuffer(b);
            check(Resolution.text(b).equals(original+"fboEnable:true"));
            String raw="key_forward:key.keyboard.w\r\nlang:zh_cn\r\nmod:名称:123\r\n";
            Files.write(a.toPath(),(raw+"overrideWidth:99\r\noverrideHeight:12\r\noverrideWidth:NaN").getBytes(StandardCharsets.UTF_8));
            check(Resolution.read(a)==null);
            Resolution.write(a,v,new Resolution(1040,480));
            check(Files.readString(a.toPath()).equals(raw+"overrideWidth:1040\r\noverrideHeight:480\r\n"));
            check(Resolution.read(b)==null);
            Resolution.write(a,v,null);check(Resolution.read(a)==null);
            check(Files.readString(a.toPath()).equals(raw+"overrideWidth:0\r\noverrideHeight:0\r\n"));
            Resolution picked=new Resolution(1950,900);
            VersionSpec sdl=VersionSpec.ALL[12];
            Resolution.write(a,sdl,picked);
            Resolution.prepareSdl(a,sdl,picked.buffer(100));
            check(!Resolution.marker(a).exists()&&picked.same(Resolution.read(a)));
            Resolution.prepareSdl(a,sdl,picked.buffer(65));
            check(Resolution.read(a)==null&&picked.same(Resolution.read(Resolution.marker(a))));
            Files.writeString(a.toPath(),"soundCategory_master:0.44\n",StandardOpenOption.APPEND);
            // Simulate process loss and a fresh Home resuming with only the files.
            Resolution.restore(new File(a.getPath()),sdl);
            check(!Resolution.marker(a).exists()&&picked.same(Resolution.read(a)));
            check(Files.readString(a.toPath()).contains(raw+"soundCategory_master:0.44"));
            String once=Resolution.text(a);
            Resolution.restore(a,sdl);
            check(once.equals(Resolution.text(a)));
            Resolution.prepareSdl(a,sdl,picked.buffer(65));
            Resolution.write(a,sdl,new Resolution(1560,720));
            Resolution.restore(a,sdl);
            check(Resolution.read(a).same(new Resolution(1560,720)));
            check(Resolution.read(b)==null);
            for(int[] d:new int[][]{{2340,1080},{1920,1080},{1280,720},{2560,1600},{3200,1440},{800,480},{3840,2160}}){
                Resolution screen=new Resolution(d[0],d[1]);
                List<Resolution> sizes=screen.choices();sizes.add(screen);
                check(screen.recommended(2048,true)<=screen.recommended(11264,false));
                for(Resolution r:sizes){
                    Resolution.write(a,v,r);check(Resolution.read(a).same(r));
                    check(r.buffer(100).same(r));int last=0;
                    for(int p=-10;p<125;p++){
                        Resolution f=r.buffer(p);
                        check(f.h>=360&&f.h<=r.h&&f.h>=last&&f.w<=r.w);
                        check(f.h%2==0&&f.w%2==0);
                        check(Math.abs(f.w-f.h*(double)r.w/r.h)<=1.01);
                        check(Resolution.scale(p)>=50&&Resolution.scale(p)<=100&&Resolution.scale(p)%5==0);
                        last=f.h;
                    }
                }
            }
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(tmp)){
                for(Path p:files.sorted(Comparator.reverseOrder()).toList())Files.delete(p);
            }
        }
        System.out.println("PASS resolution checks="+n);
    }
}
