package com.tungsten.fclauncher.bridge;
public final class FCLBridge {
    public static void openLink(String url){}
    public native int redirectStdio(String path);
    public native int chdir(String path);
    public native long dlopen(String path);
    public native void setLdLibraryPath(String path);
    public native void setupExitTrap(FCLBridge bridge);
    public static native void initializeHooks();
    public void onExit(int code){org.mcpel.launcher.h2so4.report.Reports.nativeExit(code);android.util.Log.i("Boat_H2SO4","Exit "+code);}
    public void receiveLog(String message){}
}
