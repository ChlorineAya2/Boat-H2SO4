package net.kdt.pojavlaunch.utils;
public class JREUtils {
 static {
    System.loadLibrary("exithook");
    System.loadLibrary("pojavexec");
    System.loadLibrary("pojavexec_awt");
 }
 public static native int chdir(String path);
 public static native boolean dlopen(String path);
 public static native void setLdLibraryPath(String path);
 public static native void setupBridgeWindow(Object surface);
 public static native void releaseBridgeWindow();
 public static native void initializeHooks();
 public static native void setupExitMethod(android.content.Context ctx);
}
