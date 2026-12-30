package com.tungsten.fcl.game.sdl;
import org.libsdl.app.*;
public final class SdlBridge {
    public static volatile boolean enabled;
    public static boolean getSdlEnabled(){return enabled;}
    public static boolean getSdlImeAutoShowEnabled(){return false;}
    public static boolean setNativeTextInputActive(boolean value){return false;}
    public static synchronized boolean setup(){
        if(!enabled){
            SDL.setupJNI();
            enabled=true;
            SDLSurface s=SDLActivity.getSDLSurface();
            s.surfaceCreated(null);
            s.nativeResize(org.lwjgl.glfw.CallbackBridge.windowWidth,org.lwjgl.glfw.CallbackBridge.windowHeight);
            SDLActivity.onNativeSurfaceChanged();
        }
        return true;
    }
}
