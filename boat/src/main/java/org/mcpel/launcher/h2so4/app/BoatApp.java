package org.mcpel.launcher.h2so4.app;

import org.mcpel.launcher.h2so4.download.Sources;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.report.Reports;

import android.app.*;
import android.content.*;
import android.content.res.*;
import android.os.*;
import java.util.Locale;

public final class BoatApp extends Application {
    public static Context local(Context context){
        String tag=context.getSharedPreferences("home",0).getString("language","");
        if(tag.isEmpty())return context;
        Configuration cfg=new Configuration(context.getResources().getConfiguration());
        cfg.setLocale(Locale.forLanguageTag(tag));
        return context.createConfigurationContext(cfg);
    }
    public static final class UserTest extends RuntimeException {
        public UserTest(){super(Language.get("msg_you_triggered_this_crash_for_testing_please"));}
    }
    public static volatile Home visible;
    public void onCreate(){
        super.onCreate();
        try{
            AppVersion.name=getPackageManager().getPackageInfo(getPackageName(),0).versionName;
        }catch(android.content.pm.PackageManager.NameNotFoundException ignored){}
        Language.init(local(this));
        Reports.init(getFilesDir());
        Sources.mode=getSharedPreferences("home",0).getInt("source",2);
        String process=getProcessName();
        boolean game=process.endsWith(":game");
        if(!game&&!process.endsWith(":ui"))return;
        // A successful return is marked explicitly by the session bridge.
        // ART shutdown also runs for failed JVM launches and is not a clean-exit signal.
        Thread.UncaughtExceptionHandler base=Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread,error)->{
            try{
                Reports.exception(game,error);
                Home screen=visible;
                if(!game&&thread!=Looper.getMainLooper().getThread()&&screen!=null&&!screen.isFinishing()){
                    screen.runOnUiThread(()->{screen.close();screen.recreate();});
                    return;
                }
                if(!game&&screen!=null&&thread==Looper.getMainLooper().getThread()){
                    screen.setResult(Activity.RESULT_CANCELED);
                    screen.finish();
                }
            }catch(Throwable ignored){}
            base.uncaughtException(thread,error);
        });
    }
}
