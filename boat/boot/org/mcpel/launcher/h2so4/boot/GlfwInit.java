package org.mcpel.launcher.h2so4.boot;

/** Executed by Fabric inside Knot, before Minecraft touches LWJGL MemoryUtil. */
public final class GlfwInit {
    public static void initialize() throws ClassNotFoundException {
        Class.forName("org.lwjgl.glfw.GLFW",true,GlfwInit.class.getClassLoader());
        System.err.println("Boat: GLFW initialized in "+GlfwInit.class.getClassLoader().getClass().getName());
    }
}
