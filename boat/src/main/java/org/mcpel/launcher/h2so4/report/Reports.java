package org.mcpel.launcher.h2so4.report;

import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.BoatApp;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.home.Home;

import java.io.*;
import java.nio.file.*;
import java.text.SimpleDateFormat;
import java.util.*;
import static org.mcpel.launcher.h2so4.report.ReportText.*;

public final class Reports {
    static File dir;
    public static void init(File home){dir=new File(home,"diagnostics");dir.mkdirs();}
    public static File f(String n){return new File(dir,n);}
    static String stamp(){return new SimpleDateFormat("yyyy-MM-dd HH:mm:ss",Locale.ROOT).format(new Date());}
    public static synchronized void log(String event){
        try{
            File out=f("launcher.txt");
            if(out.length()>196608)GameStore.save(out,tail(out,98304));
            try(FileOutputStream stream=new FileOutputStream(out,true)){
                stream.write((stamp()+"  "+clean(event)+"\n").getBytes("UTF-8"));
            }
        }catch(Exception ignored){}
    }
    static File gameFolder()throws IOException{
        String path=GameStore.read(f("last-game"));
        if(!path.matches("(?i)[a-f0-9]{32}/[^/]+"))throw new IOException();
        return VerifiedFiles.child(new File(dir.getParentFile(),"players"),path);
    }
    public static void beginGame(File folder){
        try{
            // 先清除上次的退出标记，再记录本次实例和开始时间。进程意外终止时，首页仍能找到对应日志。
            f("game-exit").delete();
            GameStore.save(f("last-game"),folder.getParentFile().getName()+"/"+folder.getName());
            GameStore.save(f("started"),""+System.currentTimeMillis());
        }catch(Exception ignored){}
    }
    static String gameLog(){
        try{
            File game=gameFolder();StringBuilder b=new StringBuilder();
            long since=Long.parseLong(GameStore.read(f("started")))-1000;
            for(String s:new String[]{"boot.log","logs/latest.log"}){
                File file=VerifiedFiles.child(game,s);
                if(file.isFile()&&file.lastModified()>=since)b.append("── "+s+" ──\n").append(tail(file,98304)).append("\n");
            }
            File[] list=VerifiedFiles.child(game,"crash-reports").listFiles((d,n)->n.endsWith(".txt")&&n.startsWith("crash-"));
            if(list!=null&&list.length>0){
                File newest=Collections.max(Arrays.asList(list),Comparator.comparingLong(File::lastModified));
                if(newest.lastModified()>=since)b.append("── "+newest.getName()+" ──\n").append(tail(VerifiedFiles.child(game,"crash-reports/"+newest.getName()),65536));
            }
            return b.toString();
        }catch(Exception err){return "";}
    }
    public static void nativeExit(int code){
        if(dir==null||!android.app.Application.getProcessName().endsWith(":game"))return;
        try{GameStore.save(f("game-exit"),String.valueOf(code));}catch(IOException ignored){}
    }
    static String exitDetail(Home ui){
        if(android.os.Build.VERSION.SDK_INT<30)return "";
        try{
            long since=Long.parseLong(GameStore.read(f("started")))-1000;
            android.app.ActivityManager am=ui.getSystemService(android.app.ActivityManager.class);
            for(android.app.ApplicationExitInfo info:am.getHistoricalProcessExitReasons(ui.getPackageName(),0,12)){
                if(info.getTimestamp()<since||!info.getProcessName().endsWith(":game"))continue;
                String reason;
                switch(info.getReason()){
                    case android.app.ApplicationExitInfo.REASON_CRASH_NATIVE:reason="Native crash";break;
                    case android.app.ApplicationExitInfo.REASON_LOW_MEMORY:reason="Low memory";break;
                    case android.app.ApplicationExitInfo.REASON_ANR:reason="ANR";break;
                    case android.app.ApplicationExitInfo.REASON_SIGNALED:reason="Signal";break;
                    case android.app.ApplicationExitInfo.REASON_CRASH:reason="Android crash";break;
                    default:reason="Exit "+info.getReason();
                }
                return "Android · "+reason+" ("+info.getStatus()+") · PSS "+info.getPss()/1024+" MiB";
            }
        }catch(Exception ignored){}
        return "";
    }
    public static void endGame(Home ui,boolean ok){
        String result="";
        try{result=GameStore.read(f("game-exit"));}catch(Exception ignored){}
        // 原生进程退出时可能没有 Activity 成功回调。结合退出标记和已有报告判断，避免误报或重复记录。
        if(!ok&&!"0".equals(result)&&!pending()){
            String info=gameLog(),fallback=result.isEmpty()?Language.get("msg_the_game_process_ended_without_an_exit"):Language.get("msg_game_exited_with_code")+result;
            if(result.isEmpty()&&ReportText.stopped(info)){log("Minecraft closed");return;}
            String detail=exitDetail(ui);
            if(!detail.isEmpty()){log(detail);if(result.isEmpty())fallback=detail;info=detail+"\n"+info;}
            record(true,reason(info,fallback),info,false);
        }
        log("Minecraft "+(ok||result.equals("0")?"closed":"exited "+result));
    }
    static File[] history(){
        File[] files=dir.listFiles((d,n)->n.matches("report-[0-9]+-[a-z]+\\.txt"));
        if(files==null)return new File[0];
        Arrays.sort(files,Comparator.comparing(File::getName).reversed());return files;
    }
    public static void exception(boolean game,Throwable e){
        StringWriter buffer=new StringWriter();e.printStackTrace(new PrintWriter(buffer));
        String raw=clean(buffer.toString());
        String message=e instanceof BoatApp.UserTest?e.getMessage():reason(raw,raw.split("\n")[0]);
        record(game,message,raw+(game?"\n"+gameLog():""),e instanceof BoatApp.UserTest);
    }
    public static synchronized void record(boolean game,String message,String trace,boolean test){
        try{
            String kind=test?"test":game?"game":"ui";
            String name="report-"+System.currentTimeMillis()+"-"+kind+".txt";
            String text=clean(message.substring(0,Math.min(message.length(),480)))+"\n"+stamp()+"  ·  "+AppVersion.label()+"  ·  "+(game?"Minecraft":"Launcher")+
                "  ·  Android "+android.os.Build.VERSION.SDK_INT+"\n\n"+clean(trace);
            GameStore.save(f(name),text);GameStore.save(f("pending"),name);
            log(kind+"  "+message+(game?"":"\n"+trace));
            File[] list=history();
            for(int i=30;i<list.length;i++)list[i].delete();
        }catch(Exception ignored){}
    }
    public static boolean pending(){return f("pending").exists();}
    static File consume(){
        try{
            String key=GameStore.read(f("pending"));f("pending").delete();
            if(key.matches("report-[0-9]+-[a-z]+\\.txt")&&f(key).isFile())return f(key);
        }catch(Exception ignored){}
        return null;
    }
}
