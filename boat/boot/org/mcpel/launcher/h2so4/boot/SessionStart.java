package org.mcpel.launcher.h2so4.boot;
import java.io.*;
import java.lang.reflect.*;
public final class SessionStart {
    // 原生 EGL 桥在 GLFW 初始化时仍会读取 POJAV_RENDERER，不能 unsetenv。
    // 只在启用钠的兼容模式下，避免游戏 JVM 将这项桥接配置误判为启动器身份。
    static void isolateNativeRenderer(){
        if(!Boolean.getBoolean("org.mcpel.launcher.h2so4.boot.nativeRenderer"))return;
        try{
            java.util.Map<String,String> env=System.getenv();
            if(!env.containsKey("POJAV_RENDERER"))return;
            Field backing=env.getClass().getDeclaredField("m");
            backing.setAccessible(true);
            ((java.util.Map<?,?>)backing.get(env)).remove("POJAV_RENDERER");
        }catch(ReflectiveOperationException|RuntimeException ex){
            System.err.println("Boat: native renderer isolation unavailable: "+ex);
        }
    }
    public static void main(String[] args)throws Exception{
        isolateNativeRenderer();
        // 这段代码运行在游戏 JVM 内，与安卓端 Menu.start 配对。只替换约定位置的 via-pipe，避免误改玩家参数。
        String fd=System.getProperty("org.mcpel.launcher.h2so4.boot.fd");
        if(fd==null||!fd.matches("[0-9]+"))throw new IOException("Missing session channel");
        String ticket;
        try(DataInputStream in=new DataInputStream(new FileInputStream("/proc/self/fd/"+fd))){
            ticket=in.readUTF();
        }
        if(ticket.isEmpty())throw new IOException("Session unavailable");
        boolean inserted=false;
        for(int i=0;i+1<args.length;i++){
            if((args[i].equals("--accessToken")||args[i].equals("--session")||i==0&&!args[0].startsWith("--"))&&args[i+1].equals("via-pipe")){
                args[i+1]=ticket;inserted=true;break;
            }
        }
        if(!inserted)throw new IOException("Missing argument");
        String entry=System.getProperty("org.mcpel.launcher.h2so4.boot.entry");
        if("org.mcpel.launcher.h2so4.boot.Start".equals(entry)&&!"net.minecraft.client.main.Main".equals(System.getProperty("org.mcpel.launcher.h2so4.boot.modEntry"))){
            java.net.URL source=Class.forName("org.mcpel.launcher.h2so4.boot.Start").getProtectionDomain().getCodeSource().getLocation();
            System.setProperty("org.lwjgl.openal.libname",new File(new File(source.toURI()).getParentFile(),"libopenal.so").toString());
            entry=System.getProperty("org.mcpel.launcher.h2so4.boot.modEntry");
            // Knot loads LWJGL in its own class loader. Preloading GLFW in the
            // parent claims the JNI libraries before the game can load them.
            // Fabric 和 Quilt 由自己的类加载器加载 GLFW。父加载器提前占用 JNI 库会导致游戏启动失败。
            if(!entry.startsWith("net.fabricmc.loader.")&&!entry.startsWith("org.quiltmc.loader."))
                Class.forName("org.lwjgl.glfw.GLFW");
        }
        Crosshair.start();
        try{Class.forName(entry).getMethod("main",String[].class).invoke(null,(Object)args);}
        catch(InvocationTargetException error){
            Throwable cause=error.getCause();
            if(cause instanceof Exception)throw (Exception)cause;
            if(cause instanceof Error)throw (Error)cause;
            throw error;
        }
        // 只有游戏入口正常返回才写退出标记，异常路径交给启动器的崩溃检测处理。
        String marker=System.getProperty("org.mcpel.launcher.h2so4.boot.normal");
        if(marker!=null)try(FileOutputStream out=new FileOutputStream(marker)){out.write('0');}catch(IOException ignored){}
    }
}
