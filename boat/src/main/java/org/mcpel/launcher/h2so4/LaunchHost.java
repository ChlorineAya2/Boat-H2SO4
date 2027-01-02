package org.mcpel.launcher.h2so4;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.report.Reports;

import android.app.*;
import android.content.*;
import android.content.pm.ActivityInfo;
import android.content.res.Configuration;
import android.os.*;
/** Owns the task independently of the launcher UI and the native game JVM. */
public final class LaunchHost extends Activity {
    // 只对宿主和首页应用平板旋转策略。游戏和按键编辑器仍由清单独立锁定横屏。
    public static boolean orientLauncher(Activity activity,Configuration config){
        boolean tablet=config.smallestScreenWidthDp>=600;
        int target=tablet?ActivityInfo.SCREEN_ORIENTATION_FULL_USER:ActivityInfo.SCREEN_ORIENTATION_PORTRAIT;
        if(activity.getRequestedOrientation()!=target)activity.setRequestedOrientation(target);
        return tablet;
    }
    @Override public void onConfigurationChanged(Configuration config){
        super.onConfigurationChanged(config);
        orientLauncher(this,config);
    }
    long last;
    protected void onCreate(Bundle saved){
        super.onCreate(saved);
        if(!isTaskRoot()&&Intent.ACTION_MAIN.equals(getIntent().getAction())){finish();return;}
        orientLauncher(this,getResources().getConfiguration());
        if(saved==null)open();
    }
    void open(){startActivityForResult(new Intent(this,Home.class),1);overridePendingTransition(0,0);}
    protected void onActivityResult(int code,int result,Intent data){
        super.onActivityResult(code,result,data);
        // 首页和游戏分别运行在 :ui 和 :game 进程。首页异常结束时由宿主重新打开，短时间内再次失败就停止重试，避免循环崩溃。
        if(code!=1||result==RESULT_OK){finish();return;}
        long now=SystemClock.elapsedRealtime();
        if(last!=0&&now-last<6000){finish();return;}
        last=now;
        if(!Reports.pending())Reports.record(false,Language.get("msg_the_launcher_interface_closed_unexpectedly"),"",false);
        open();
    }
}
