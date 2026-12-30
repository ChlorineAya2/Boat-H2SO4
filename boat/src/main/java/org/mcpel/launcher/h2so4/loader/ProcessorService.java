package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.report.ReportText;
import org.mcpel.launcher.h2so4.report.Reports;
import org.mcpel.launcher.h2so4.runtime.RuntimeDepot;
import org.mcpel.launcher.h2so4.settings.MemorySettings;

import android.app.Service;
import android.content.*;
import android.os.*;
import android.system.Os;
import java.io.*;
import java.util.*;
import java.util.jar.*;
import java.util.function.BooleanSupplier;
import net.kdt.pojavlaunch.utils.JREUtils;
import com.oracle.dalvik.VMLauncher;

/** A fresh native JVM per installer step. No account bundle or session pipe. */
public final class ProcessorService extends Service {
    public static ModPack.Runner runner(Context context){
        Context app=context.getApplicationContext();
        return (level,cp,main,params,stop)->{
            GameStore.check(stop);
            if(main==null)try(JarFile jar=new JarFile(cp.get(0))){
                main=jar.getManifest().getMainAttributes().getValue("Main-Class");
            }
            if(main==null||!main.matches("[\\w.$]+"))throw new IOException(Language.get("msg_invalid_processor_entry_point"));
            File rt=new File(app.getFilesDir(),"runtime/"+level);
            RuntimeDepot.javaFiles(app,level);
            List<String> paths=new ArrayList<>();for(File f:cp)paths.add(f.getAbsolutePath());
            String token="proc-"+UUID.randomUUID();File result=new File(app.getCacheDir(),token);
            Intent i=new Intent(app,ProcessorService.class).putExtra("level",level).putExtra("cp",String.join(":",paths))
                .putExtra("main",main).putExtra("token",token).putExtra("args",params.toArray(new String[0]));
            app.startService(i);
            long end=SystemClock.elapsedRealtime()+300000;
            try{
                while(!result.isFile()){
                    GameStore.check(stop);
                    if(SystemClock.elapsedRealtime()>end)throw new IOException(Language.get("msg_installer_processor_timed_out"));
                    Thread.sleep(150);
                }
                String state=GameStore.read(result);
                Thread.sleep(350);
                if(!"0".equals(state)){
                    String reason=ReportText.tail(new File(app.getCacheDir(),"loader-step.log"),24576);
                    Reports.log("Processor "+main+" "+state+"\n"+reason);
                    throw new IOException(main+Language.get("msg_failed")+state+"\n"+ReportText.reason(reason,""));
                }
            }finally{if(!result.isFile())app.stopService(i);result.delete();}
        };
    }
    public IBinder onBind(Intent i){return null;}
    volatile File result;
    static volatile ProcessorService active;
    public static void exit(int code){ProcessorService s=active;if(s!=null)s.complete(String.valueOf(code));}
    synchronized void complete(String message){
        if(result==null)return;
        try{GameStore.save(result,message);}catch(Exception ignored){}
        result=null;stopSelf();android.os.Process.killProcess(android.os.Process.myPid());
    }
    public void onDestroy(){super.onDestroy();android.os.Process.killProcess(android.os.Process.myPid());}
    public int onStartCommand(Intent i,int flags,int start){
        active=this;result=new File(getCacheDir(),i.getStringExtra("token"));
        new Thread(()->{
            try{
                int jdk=i.getIntExtra("level",17);
                String nat=getApplicationInfo().nativeLibraryDir,home=getFilesDir().toString(),jre=home+"/runtime/"+jdk+"/jre";
                String lib=jre+(jdk==8?"/lib/aarch64":"/lib"),tmp=getCacheDir().toString();
                String path=lib+"/jli:"+lib+":/system/lib64:/vendor/lib64:"+nat;
                Os.setenv("LD_LIBRARY_PATH",path,true);Os.setenv("JAVA_HOME",jre,true);
                Os.setenv("TMPDIR",tmp,true);Os.setenv("HOME",home,true);Os.setenv("POJAV_NATIVEDIR",nat,true);
                JREUtils.setLdLibraryPath(lib+"/server:"+path);JREUtils.chdir(tmp);
                try(FileOutputStream log=new FileOutputStream(tmp+"/loader-step.log")){log.flush();}
                net.kdt.pojavlaunch.Logger.begin(tmp+"/loader-step.log");
                for(String n:new String[]{"jli","server/libjvm","verify","java","net","nio","zip"})
                    JREUtils.dlopen(lib+(jdk==8&&n.equals("jli")?"/jli/":"/")+(n.contains("/")?n:"lib"+n)+".so");
                for(File f:new File(lib).listFiles())if(f.getName().endsWith(".so"))JREUtils.dlopen(f.getAbsolutePath());
                JREUtils.setupExitMethod(getApplicationContext());JREUtils.initializeHooks();
                List<String> args=new ArrayList<>(Arrays.asList("java","-Xms96M","-Xmx"+Math.min(1536,Math.max(512,MemorySettings.sample(this,VersionSpec.ALL[6]).recommended))+"M","-XX:ActiveProcessorCount=3",
                    "-Djava.home="+jre,"-Djava.io.tmpdir="+tmp,"-Duser.home="+tmp,"-Djava.awt.headless=true",
                    "-Djava.library.path="+nat+":"+lib,"-cp",i.getStringExtra("cp"),i.getStringExtra("main")));
                Collections.addAll(args,i.getStringArrayExtra("args"));
                complete(""+VMLauncher.launchJVM(args.toArray(new String[0])));
            }catch(Throwable e){complete(e.toString());}
        },"InstallerJVM").start();
        return START_NOT_STICKY;
    }
}
