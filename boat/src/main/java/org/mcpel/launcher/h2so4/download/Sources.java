package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.loader.Loaders;

import java.io.*;
import java.net.*;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Route only known public distribution endpoints. Accounts never pass through here. */
public final class Sources {
    static final String BM="https://bmclapi2.bangbang93.com";
    public static volatile int mode=2; // 0 upstream, 1 BMCLAPI, 2 adaptive
    public static final Map<String,Long> preferMirror=new java.util.concurrent.ConcurrentHashMap<>();
    static final String[][] rules={
        {"piston-meta.mojang.com",""},{"launchermeta.mojang.com",""},{"piston-data.mojang.com",""},{"launcher.mojang.com",""},
        {"resources.download.minecraft.net","/assets"},{"libraries.minecraft.net","/libraries"},
        {"maven.neoforged.net/releases","/maven"},{"maven.minecraftforge.net","/maven"},
        {"files.minecraftforge.net/maven","/maven"},{"maven.fabricmc.net","/maven"},{"meta.fabricmc.net","/fabric-meta"}
    };
    static String mirror(String url){
        for(String[] rule:rules){
            String prefix="https://"+rule[0]+"/";
            if(url.startsWith(prefix))return BM+rule[1]+"/"+url.substring(prefix.length());
        }
        return url;
    }
    public interface Attempt<T>{T run(String link,boolean watch)throws IOException;}
    public static <T>T load(String url,BooleanSupplier stop,Attempt<T> task)throws IOException{
        GameStore.check(stop);
        int choice=mode;
        String alt=mirror(url);
        if(alt.equals(url)||choice==0)return task.run(url,false);
        if(choice==1)return task.run(alt,false);
        String key=new URL(url).getHost();
        // 自动模式按源站主机记住短期偏好。切换成功后暂时优先用镜像，避免每个小文件都等待同一个慢源。
        boolean reverse=preferMirror.getOrDefault(key,0L)>System.nanoTime();
        try{return task.run(reverse?alt:url,true);}
        catch(IOException first){
            GameStore.check(stop);
            try{
                T value=task.run(reverse?url:alt,false);
                if(reverse)preferMirror.remove(key);
                else preferMirror.put(key,System.nanoTime()+90000000000L);
                return value;
            }catch(IOException e){e.addSuppressed(first);throw e;}
        }
    }
    public static InputStream open(String link,boolean watch,BooleanSupplier stop)throws IOException{
        URL u=new URL(link);boolean mirror=link.startsWith(BM+"/");
        for(int step=0;step<6;step++){
            GameStore.check(stop);
            boolean cdn=step>0&&mirror;
            String host=u.getHost();
            if(!"https".equals(u.getProtocol())||u.getUserInfo()!=null||(u.getPort()!=-1&&u.getPort()!=443)||
               (!cdn&&!Loaders.hosts.contains(host)&&!VerifiedFiles.HOSTS.contains(host)))
                throw new IOException(Language.get("msg_unverified_source")+host);
            if(cdn)for(InetAddress ip:InetAddress.getAllByName(host))
                if(ip.isAnyLocalAddress()||ip.isLoopbackAddress()||ip.isSiteLocalAddress()||ip.isLinkLocalAddress()||ip.isMulticastAddress()||(ip.getAddress().length==16&&(ip.getAddress()[0]&254)==252))
                    throw new IOException(Language.get("msg_invalid_mirror_address"));
            HttpURLConnection c=(HttpURLConnection)u.openConnection();
            boolean fast=watch||mode==2&&host.equals("maven.neoforged.net")&&u.getPath().startsWith("/api/");
            c.setConnectTimeout(fast?4800:10000);c.setReadTimeout(fast?5500:20000);
            c.setUseCaches(false);c.setInstanceFollowRedirects(false);
            c.setRequestProperty("User-Agent",host.endsWith(".modrinth.com")?
                "ChlorineAya2/"+AppVersion.userAgent()+" (https://github.com/ChlorineAya2/Boat-H2SO4)":
                AppVersion.userAgent()+" (Android Minecraft launcher)");
            boolean keep=false;
            try{
                int status=c.getResponseCode();
                if(status>=300&&status<400&&c.getHeaderField("Location")!=null){
                    u=new URL(u,c.getHeaderField("Location"));continue;
                }
                if(status==404||status==410||status==400&&u.getPath().contains("/versions/loader/"))
                    throw new FileNotFoundException(host+" HTTP "+status);
                if(status!=200)throw new IOException(host+" HTTP "+status);
                InputStream in=new FilterInputStream(c.getInputStream()){
                    long since=System.nanoTime(),bytes;
                    public int read(byte[] b,int off,int len)throws IOException{
                        int n=super.read(b,off,len);
                        if(n>0&&fast){
                            bytes+=n;long now=System.nanoTime(),duration=now-since;
                            if(duration>=5000000000L){
                                if(bytes*1000000000L<duration*32768L)throw new SocketTimeoutException(host+" < 32 KiB/s");
                                bytes=0;since=now;
                            }
                        }
                        return n;
                    }
                    public void close()throws IOException{try{super.close();}finally{c.disconnect();}}
                };
                keep=true;return in;
            }finally{if(!keep)c.disconnect();}
        }
        throw new IOException(Language.get("msg_too_many_redirects"));
    }
    public static String text(String url,int max,BooleanSupplier stop)throws IOException{
        return load(url,stop,(link,watch)->{
            ByteArrayOutputStream data=new ByteArrayOutputStream();
            try(InputStream in=open(link,watch,stop)){Loaders.copy(in,data,max,stop);}
            String s=data.toString("UTF-8");
            if(s.trim().toLowerCase(Locale.ROOT).startsWith("<html")||s.trim().startsWith("<!DOCTYPE html"))throw new IOException("HTML");
            return s;
        });
    }
}
