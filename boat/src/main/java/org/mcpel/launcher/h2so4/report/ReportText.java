package org.mcpel.launcher.h2so4.report;

import java.util.regex.*;
import java.io.*;
import java.nio.charset.StandardCharsets;
public final class ReportText {
    private static final Pattern SECRET=Pattern.compile("(?i)^.*(?:access[_ -]?token|refresh[_ -]?token|id_token|authorization|bearer\\s|identitytoken|xbl3\\.0|client_secret|device_code|user_code|password|session id|--username|--uuid|--xuid|cookie:|eyJ[\\w-]{15,}\\.).*$",Pattern.MULTILINE);
    public static String clean(String text){
        StringBuilder bounded=new StringBuilder(Math.min(text.length(),524288));
        for(int i=0;i<text.length();){
            int j=text.indexOf('\n',i);if(j<0)j=text.length();
            if(j-i>4096)bounded.append("[long line omitted]");
            else bounded.append(text,i,j);
            if(j<text.length())bounded.append('\n');
            i=j+1;
        }
        return SECRET.matcher(bounded).replaceAll("[redacted]")
            .replaceAll("(?i)\\b[\\w.+-]+@[\\w.-]+\\.[a-z]{2,}\\b","[email]")
            .replaceAll("(?i)\\b[0-9a-f]{8}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{4}-?[0-9a-f]{12}\\b","[id]")
            .replaceAll("(?i)(https?://[^\\s?]+)\\?[^\\s]+","$1?[redacted]");
    }
    public static String tail(File f,int bytes){
        if(!f.isFile())return "";
        try(RandomAccessFile r=new RandomAccessFile(f,"r")){
            int count=(int)Math.min(r.length(),bytes);
            long offset=r.length()-count;
            r.seek(offset);
            byte[] b=new byte[count];r.readFully(b);
            String s=new String(b,StandardCharsets.UTF_8);
            if(offset>0){int end=s.indexOf('\n');s=end<0?"[long line omitted]":s.substring(end+1);}
            return clean(s);
        }catch(IOException e){return "";}
    }
    public static java.util.List<String> pages(String text){
        java.util.List<String> pages=new java.util.ArrayList<>();
        int start=0,lines=0;
        for(int i=0;i<text.length();i++){
            if(text.charAt(i)=='\n')lines++;
            if((lines>=100||i-start>=3999)&&!Character.isHighSurrogate(text.charAt(i))){
                pages.add(text.substring(start,i+1));start=i+1;lines=0;
            }
        }
        if(start<text.length()||pages.isEmpty())pages.add(text.substring(start));
        return pages;
    }
    public static boolean wrapperFailed(String text){
        return text.contains("net.minecraft.launchwrapper.Launch.launch(")&&
            (text.contains("Unable to launch")||text.contains("Caused by: "))&&!stopped(text);
    }
    static boolean stopped(String info){
        // 旧版 java.util.logging 输出 [INFO] Stopping!，新版才在级别后加冒号。
        int i=Math.max(info.lastIndexOf("]: Stopping!"),info.lastIndexOf("[INFO] Stopping!"));
        return i>=0&&!info.substring(i).contains("FATAL")&&!info.contains("---- Minecraft Crash Report");
    }
    public static String reason(String text,String fallback){
        String found="";
        boolean fatal=false;
        for(String s:text.split("\n")){
            s=s.trim();
            if(s.contains("Narrator$InitializeException")||s.contains("Failed to load library flite"))continue;
            if(s.contains("Unable to launch")||s.contains("Exception in thread")||s.contains("FATAL")||s.startsWith("---- Minecraft Crash Report")||s.contains("Description: ")){
                found=s;fatal=true;
            }else if(fatal&&s.contains("Caused by:"))found=s;
            else if(!fatal&&s.length()<1024&&s.matches("^(?:[a-zA-Z0-9_$]+\\.)+[a-zA-Z0-9_$]*(Exception|Error): .+"))found=s;
        }
        return found.isEmpty()?fallback:found.substring(0,Math.min(found.length(),320));
    }
}
