package org.mcpel.launcher.h2so4.settings;

import org.mcpel.launcher.h2so4.app.GameLanguage;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.game.VersionSpec;

import java.io.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;

/** Game window size in options.txt, before the launcher-wide render scale. */
public final class Resolution {
    static final int MIN=50, STEP=5, MAX=100, FLOOR=360;
    public final int w,h;
    public Resolution(int w,int h){this.w=w;this.h=h;}
    public String toString(){return w+" × "+h;}
    boolean same(Resolution b){return b!=null&&w==b.w&&h==b.h;}
    static int even(double v){return Math.max(2,2*(int)Math.round(v/2));}
    public static int scale(int percent){return Math.max(MIN,Math.min(MAX,Math.round(percent/(float)STEP)*STEP));}
    int recommended(int ramMb,boolean low){
        int target=low||ramMb<4096?480:ramMb<6144?540:ramMb<8192?600:720;
        return scale((int)Math.round(100*Math.sqrt((double)target*target*2/(w*(double)h))));
    }
    Resolution atHeight(int height){return new Resolution(even((double)w*height/h),height);}
    public Resolution buffer(int percent){
        int height=Math.min(h,Math.max(FLOOR,even(h*scale(percent)/100.0)));
        return height==h?this:atHeight(height);
    }
    List<Resolution> choices(){
        List<Resolution> result=new ArrayList<>();
        for(int h0:new int[]{480,540,720,900,1080,1440})if(h0<h)result.add(atHeight(h0));
        return result;
    }
    static String defaults(VersionSpec v,String language){
        return "version:"+v.data+"\nonboardAccessibility:false\nmaxFps:30\nguiScale:2\nrenderDistance:4\nsimulationDistance:5\n"
            +"lang:"+GameLanguage.format(language,v.oldLanguage)+"\nsoundCategory_master:0.65\nsoundCategory_music:0.18\n";
    }
    public static String text(File options)throws IOException{
        if(!options.exists())return "";
        if(options.length()>4*1024*1024)throw new IOException(Language.get("msg_options_txt_is_too_large"));
        // Round-trip arbitrary mod-specific bytes. Only ASCII fields are edited.
        return new String(Files.readAllBytes(options.toPath()),StandardCharsets.ISO_8859_1);
    }
    // 保留玩家显式设置，只有旧版未配置过帧缓冲时才写入兼容值。
    public static void legacyFramebuffer(File options)throws IOException{
        String body=text(options);
        for(String line:body.split("\\r?\\n"))if(line.startsWith("fboEnable:"))return;
        String nl=body.contains("\r\n")?"\r\n":"\n";
        save(options,body+(body.endsWith("\n")?"":nl)+"fboEnable:false"+nl);
    }
    static int parse(String s){
        try{return Integer.parseInt(s.trim());}catch(NumberFormatException ex){return 0;}
    }
    public static Resolution read(File options)throws IOException{
        int x=0,y=0;
        for(String line:text(options).split("\\r?\\n")){
            if(line.startsWith("overrideWidth:"))x=parse(line.substring(14));
            if(line.startsWith("overrideHeight:"))y=parse(line.substring(15));
        }
        return x>=480&&y>=FLOOR&&x>=y&&x<=8192&&y<=4096&&x*(long)y<=16777216L?new Resolution(x,y):null;
    }
    static File marker(File options){return new File(options.getParentFile(),".boat-sdl-size");}
    public static synchronized void prepareSdl(File options,VersionSpec spec,Resolution buffer)throws IOException{
        Resolution source=read(options);
        if(source==null||source.same(buffer))return;
        // Only journal the dimensions. Never replace game edits with an old copy of options.txt.
        File pending=marker(options);
        if(pending.exists())throw new IOException(Language.get("msg_restore_the_game_resolution_first"));
        // 只记录原始宽高，避免恢复分辨率时覆盖玩家在游戏里修改的语言、键位等设置。
        write(pending,spec,source);
        write(options,spec,null);
    }
    public static synchronized void restore(File options,VersionSpec spec)throws IOException{
        File pending=marker(options);
        if(!pending.exists())return;
        Resolution original=read(pending);
        if(original==null)throw new IOException(Language.get("msg_cannot_read_previous_resolution"));
        if(read(options)==null)write(options,spec,original);
        Files.deleteIfExists(pending.toPath());
    }
    static void write(File options,VersionSpec spec,Resolution size)throws IOException{
        write(options,spec,size,"en_us");
    }
    public static void write(File options,VersionSpec spec,Resolution size,String language)throws IOException{
        String old=options.exists()?text(options):options.getName().equals("options.txt")?defaults(spec,language):"";
        String nl=old.contains("\r\n")?"\r\n":"\n";
        String body=old.replaceAll("(?m)^(?:overrideWidth|overrideHeight):[^\\r\\n]*(?:\\r?\\n|$)","");
        if(!body.isEmpty()&&!body.endsWith("\n"))body+=nl;
        body+="overrideWidth:"+(size==null?0:size.w)+nl+"overrideHeight:"+(size==null?0:size.h)+nl;
        save(options,body);
    }
    private static void save(File options,String body)throws IOException{
        Path parent=options.getParentFile().toPath();
        Files.createDirectories(parent);
        Path tmp=Files.createTempFile(parent,"res-",".tmp");
        try{
            Files.write(tmp,body.getBytes(StandardCharsets.ISO_8859_1));
            Files.move(tmp,options.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
        }finally{Files.deleteIfExists(tmp);}
    }
}
