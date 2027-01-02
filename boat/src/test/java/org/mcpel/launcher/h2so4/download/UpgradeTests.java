package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.app.GameLanguage;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ModPack;
import org.mcpel.launcher.h2so4.report.ReportText;

import org.json.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;

public final class UpgradeTests {
    static void check(boolean flag){if(!flag)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        String failed="Unable to launch\nat net.minecraft.launchwrapper.Launch.launch(Launch.java:57)\nCaused by: java.lang.UnsatisfiedLinkError: java.awt.Component.initIDs()V";
        check(ReportText.wrapperFailed(failed)&&ReportText.reason(failed,"").contains("Component.initIDs"));
        check(!ReportText.wrapperFailed(failed+"\n[main/INFO]: Stopping!"));
        check(!ReportText.wrapperFailed(failed+"\n[CLIENT] [INFO] Stopping!"));
        check(ReportText.wrapperFailed(failed+"\n[CLIENT] [INFO] Stopping!\nFATAL"));
        check(!ReportText.wrapperFailed("Caused by: java.lang.IllegalArgumentException"));
        String link="https://maven.fabricmc.net/org/fabric/check.jar";
        check(Sources.mirror(link).equals(Sources.BM+"/maven/org/fabric/check.jar"));
        check(Sources.mirror("https://login.microsoftonline.com/a").equals("https://login.microsoftonline.com/a"));
        check(Sources.mirror("https://resources.download.minecraft.net/00/a").equals(Sources.BM+"/assets/00/a"));
        Sources.mode=2;
        check(Sources.load(link,()->false,(s,watch)->{
            if(watch)throw new java.net.SocketTimeoutException();return s;
        }).equals(Sources.mirror(link)));
        check(Sources.load(link,()->false,(s,watch)->{
            if(watch)throw new IOException();return s;
        }).equals(link));
        Sources.mode=0;check(Sources.load(link,()->false,(s,w)->s).equals(link));
        Sources.mode=1;check(Sources.load(link,()->false,(s,w)->s).equals(Sources.mirror(link)));
        Sources.mode=2;
        String text="日志😀\n".repeat(60000)+"x".repeat(100000);
        String clean=ReportText.clean(text);
        List<String> pages=ReportText.pages(clean);
        check(pages.size()>590&&String.join("",pages).equals(clean)&&!clean.contains("xxx"));
        for(String page:pages)check(page.length()<=4001&&!Character.isLowSurrogate(page.charAt(0)));
        File folder=Files.createTempDirectory("boat-upgrade").toFile();
        try{
            File old=new File(folder,"old.jar");
            try(java.util.zip.ZipOutputStream out=new java.util.zip.ZipOutputStream(new FileOutputStream(old))){
                out.putNextEntry(new java.util.zip.ZipEntry("lang/zh_CN.lang"));out.closeEntry();
            }
            check(GameLanguage.choose(new File(folder,"missing.json"),"zh-CN",old).equals("zh_cn"));
            GameStore store=new GameStore(folder,n->new FileInputStream(new File("boat",n)));
            Profiles db=new Profiles(store);db.open();
            Profiles.Profile one=db.commit(null,"A","1.20.1","",List.of());
            Profiles.Profile two=db.commit(null,"B","1.20.1","",List.of());
            File first=new File(folder,"players/"+"a".repeat(32)+"/A/saves/world/test");
            File second=new File(folder,"players/"+"a".repeat(32)+"/B/saves/world/test");
            save(first,"one");save(second,"two");
            db.delete(one.key);
            check(!first.exists()&&!db.file(one.key).exists()&&read(second).equals("two")&&db.file(two.key).isFile());
            List<Entry> entries=new ArrayList<>();
            store.supplement(entries);
            int failures=0;
            for(Entry e:entries)try{
                check(e.extra&&e.tab()==3);
                JSONObject meta=new JSONObject(Files.readString(Path.of("boat/extra/"+e.meta.hash+".json")));
                Plan p=parse(e,meta,0);
                check(p.client!=null&&p.index!=null);
            }catch(Exception ex){System.err.println(e.id+" "+ex);failures++;}
            check(failures==0&&entries.size()==194);
            System.out.println("PASS 194 supplement metadata entries, log paging, deletion isolation, adaptive and fixed source routing");
        }finally{ModPack.remove(folder);}
    }
}
