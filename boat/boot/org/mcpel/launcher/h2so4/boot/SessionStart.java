package org.mcpel.launcher.h2so4.boot;
import java.io.*;
import java.lang.reflect.*;
public final class SessionStart {
    public static void main(String[] args)throws Exception{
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
            Class.forName("org.lwjgl.glfw.GLFW");
            entry=System.getProperty("org.mcpel.launcher.h2so4.boot.modEntry");
        }
        try{Class.forName(entry).getMethod("main",String[].class).invoke(null,(Object)args);}
        catch(InvocationTargetException error){
            Throwable cause=error.getCause();
            if(cause instanceof Exception)throw (Exception)cause;
            if(cause instanceof Error)throw (Error)cause;
            throw error;
        }
        String marker=System.getProperty("org.mcpel.launcher.h2so4.boot.normal");
        if(marker!=null)try(FileOutputStream out=new FileOutputStream(marker)){out.write('0');}catch(IOException ignored){}
    }
}
