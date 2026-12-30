package org.lwjgl.glfw;
public class CallbackBridge {
 public static int windowWidth,windowHeight;
 public static native void nativeResetInputState();
 public static native void setupBridgeWindow(Object surface);
 public static boolean notifyLauncher(int type,int[] args){
    return type==0 && com.tungsten.fcl.game.sdl.SdlBridge.setup();
 }
 public interface Listener {void changed(boolean grabbed);}
 public static volatile Listener listener;
 public static void onGrabStateChanged(boolean grab){
    Listener l=listener;
    if(l!=null)l.changed(grab);
 }
 public static String accessAndroidClipboard(int action,String value){return "";}
 public static void onDirectInputEnable(){}
 public static native void nativeSetUseInputStackQueue(boolean b);
 public static native boolean nativeSendChar(char c);
 public static native boolean nativeSendCharMods(char c,int i);
 public static native void nativeSendKey(int a,int b,int c,int d);
 public static native void nativeSendCursorPos(float x,float y);
 public static native void nativeSendMouseButton(int a,int b,int c);
 public static native void nativeSendScroll(double x,double y);
 public static native void nativeSendScreenSize(int w,int h);
}
