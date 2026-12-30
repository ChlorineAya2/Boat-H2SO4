package net.kdt.pojavlaunch;
public class ExitActivity {
 public static void showExitMessage(android.content.Context context,int code,boolean signal){
    org.mcpel.launcher.h2so4.ProcessorService.exit(code);org.mcpel.launcher.h2so4.Reports.nativeExit(code);
    android.util.Log.i("BoatGame","Exit code "+code);
 }
}
