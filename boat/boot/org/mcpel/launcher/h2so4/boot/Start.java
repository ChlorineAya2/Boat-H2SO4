package org.mcpel.launcher.h2so4.boot;
public final class Start {
    public static void main(String[] args) throws Exception {
        // Initialize GLFW before MemoryUtil to avoid a circular lookup of the input buffers.
        String root=new java.io.File(Start.class.getProtectionDomain().getCodeSource().getLocation().toURI()).getParent();
        System.setProperty("org.lwjgl.openal.libname",root+"/libopenal.so");
        Class.forName("org.lwjgl.glfw.GLFW");
        System.err.println("Boat_H2SO4: GLFW ready");
        Class.forName("net.minecraft.client.main.Main").getMethod("main",String[].class).invoke(null,(Object)args);
    }
}
