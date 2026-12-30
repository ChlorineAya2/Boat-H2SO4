package org.mcpel.launcher.h2so4.runtime;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.files.DocumentTypes;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;
import org.mcpel.launcher.h2so4.loader.ActivePack;

import android.content.*;
import android.net.Uri;
import android.widget.*;
import java.io.*;
import java.net.*;
import java.util.*;
import org.json.JSONObject;
import java.util.function.BooleanSupplier;

public final class RuntimeDepot {
    static final String REPO="ChlorineAya2/Boat-H2SO4-Runtimes";
    // The component release is versioned independently of the launcher.
    static final String TAG="beta-1.14";
    final Home ui;
    final Instances rows;
    String pending;
    Runnable resume;
    static final String[] GL={"libgl4es_114.so","libltw.so","libmobileglues.so"};
    public RuntimeDepot(Home home){ui=home;rows=ui.instances;}
    public static class Missing extends IOException {
        public final String name;
        Missing(String file){super(file+".zip");name=file;}
    }
    static File archive(Context app,String file){return new File(app.getFilesDir(),"packages/"+file+".zip");}
    static InputStream source(Context app,String file)throws IOException{
        try{return app.getAssets().open(file+".zip");}
        catch(FileNotFoundException absent){
            File saved=archive(app,file);
            if(!saved.isFile()||!VerifiedFiles.valid(saved,expected(app,file)))throw new Missing(file);
            return new FileInputStream(saved);
        }
    }
    static String expected(Context app,String file)throws IOException{
        try(BufferedReader r=new BufferedReader(new InputStreamReader(app.getAssets().open(file+".zip.hash"),"UTF-8"))){
            return r.readLine();
        }
    }
    public static List<String> javaFiles(Context app,int level)throws IOException{
        String n="java"+level;
        return VerifiedFiles.runtime(new File(app.getFilesDir(),"runtime/"+level),app.getAssets().open(n+".sha256"),()->source(app,n),
            level==8?new File(app.getApplicationInfo().nativeLibraryDir,"libawt_xawt.so"):null);
    }
    public static String graphics(Context app,int renderer)throws IOException{
        String dir=app.getApplicationInfo().nativeLibraryDir;
        if(new File(dir,GL[renderer]).isFile())return dir;
        File root=new File(app.getFilesDir(),"runtime/graphics");
        VerifiedFiles.runtime(root,app.getAssets().open("graphics.sha256"),()->source(app,"graphics"));
        return root.toString();
    }
    public void before(String id,int level,int renderer,Runnable launch){
        rows.task(Language.get("msg_preparing_to_launch"),job->{
            ActivePack pack=new ActivePack(ui.getFilesDir(),rows.profile(id));
            int actual=Math.max(level,pack.minimum);
            job.show("Java "+actual+"  ·  "+VersionSpec.RENDER[renderer]);
            javaFiles(ui,actual);GameStore.check(job);graphics(ui,renderer);
            return launch;
        });
    }
    public void ask(String name,Runnable next){
        pending=name;resume=next;
        ui.prefs.edit().putString("pendingZip",name).apply();
        rows.show(rows.dialog(Language.get("runtime14")).setMessage(name+".zip\n\n"+Language.get("runtimehint14"))
            .setNegativeButton(Language.get("msg_cancel"),null)
            .setNeutralButton(Language.get("import14"),(d,k)->{
                Intent file=DocumentTypes.zip();
                try{ui.startActivityForResult(file,85);}catch(Exception ex){rows.toast(Language.get("msg_no_file_picker_found"));}
            }).setPositiveButton(Language.get("fetch14"),(d,k)->receive(null)));
    }
    public void settings(LinearLayout group){
        rows.divide(group);
        rows.entry(group,"folder",Language.get("repo14"),ui.prefs.getString("repo",REPO),null,this::repo);
    }
    void repo(){
        LinearLayout layout=ui.box(null,false,-1,-2);ui.pad(layout,22,12,22,0);
        ui.text(layout,Language.get("needrepo14"),14,46,ui.MUTED,false);
        EditText edit=rows.views.edit(layout,"owner/Boat-H2SO4-Runtimes");
        edit.setText(ui.prefs.getString("repo",REPO));
        rows.show(rows.dialog(Language.get("repo14")).setView(layout).setNegativeButton(Language.get("msg_cancel"),null)
            .setPositiveButton(Language.get("msg_save"),(d,k)->{
                String s=edit.getText().toString().trim();
                if(!s.matches("[A-Za-z0-9-]{1,39}/[A-Za-z0-9_.-]{1,100}")||s.contains("..")||s.endsWith("/.")){
                    rows.toast(Language.get("needrepo14"));return;
                }
                ui.prefs.edit().putString("repo",s).apply();
                ui.settings();
            }));
    }
    static InputStream github(String source)throws IOException{
        URL url=new URL(source);
        for(int i=0;i<5;i++){
            if(!url.getProtocol().equals("https")||url.getUserInfo()!=null||url.getPort()!=-1||
                !Arrays.asList("github.com","raw.githubusercontent.com","release-assets.githubusercontent.com","objects.githubusercontent.com","github-releases.githubusercontent.com").contains(url.getHost()))
                throw new IOException("GitHub URL");
            HttpURLConnection c=(HttpURLConnection)url.openConnection();
            c.setConnectTimeout(10000);c.setReadTimeout(30000);c.setInstanceFollowRedirects(false);
            boolean keep=false;
            try{
                int code=c.getResponseCode();
                if(code>=300&&code<400){url=new URL(url,c.getHeaderField("Location"));continue;}
                if(code!=200)throw new IOException("GitHub HTTP "+code);
                InputStream in=new FilterInputStream(c.getInputStream()){
                    public void close()throws IOException{try{super.close();}finally{c.disconnect();}}
                };
                keep=true;return in;
            }finally{if(!keep)c.disconnect();}
        }
        throw new IOException(Language.get("msg_too_many_redirects"));
    }
    void remote(String name,Instances.Job job)throws Exception{
        String repo=ui.prefs.getString("repo",REPO);
        String release="https://github.com/"+repo+"/releases/download/"+TAG+"/";
        try(InputStream stream=github(release+name+".zip")){
            installZip(name,stream,job,true);
            return;
        }catch(IOException failure){
            GameStore.check(job);
            // The legacy extraction index only describes Java 17+ and graphics.
            if(name.equals("java8"))throw failure;
        }
        File index=new File(ui.getCacheDir(),"components.json");
        try(BufferedReader r=new BufferedReader(new InputStreamReader(ui.getAssets().open("components.hash"),"UTF-8"))){
            String sha=r.readLine();
            if(!VerifiedFiles.valid(index,sha)){
                IOException failed=null;
                for(String link:new String[]{"https://raw.githubusercontent.com/"+repo+"/refs/tags/"+TAG+"/components.json",
                        release+"components.json"}){
                    GameStore.check(job);
                    try(InputStream in=github(link)){
                        VerifiedFiles.install(in,index,sha,job);
                        failed=null;break;
                    }catch(IOException error){if(failed==null)failed=error;else failed.addSuppressed(error);}
                }
                if(failed!=null)throw failed;
            }
        }
        JSONObject spec=new JSONObject(GameStore.read(index));
        RemoteFiles files=new RemoteFiles(spec,n->ui.getAssets().open(n),(key,url,sha)->{
            File cached=new File(ui.getCacheDir(),key+"-arm64.bin");
            if(!VerifiedFiles.valid(cached,sha))try(InputStream stream=github(url)){
                InputStream progress=new FilterInputStream(stream){
                    long sum;
                    public int read(byte[] b,int off,int len)throws IOException{
                        int n=super.read(b,off,len);
                        if(n>0){long old=sum;sum+=n;if(old/1048576!=sum/1048576)job.show("GitHub · "+key+"  "+sum/1048576+" MiB");}
                        return n;
                    }
                };
                VerifiedFiles.install(progress,cached,sha,job);
            }
            job.show(key+" · "+name);
            return cached;
        },job);
        File root=new File(ui.getFilesDir(),"runtime/"+name.replace("java",""));
        files.install(root,name,spec.getJSONObject("packages").getJSONObject(name));
    }
    void installZip(String name,InputStream stream,Instances.Job job,boolean online)throws IOException{
        if(stream==null)throw new IOException(Language.get("msg_cannot_open_file"));
        InputStream bounded=new FilterInputStream(stream){
            long size;
            public int read(byte[] b,int off,int len)throws IOException{
                int n=super.read(b,off,len);
                if(n>0){
                    long old=size;size+=n;
                    if(size>128L*1024*1024)throw new IOException(Language.get("badzip14"));
                    if(online&&old/1048576!=size/1048576)job.show("GitHub · "+name+".zip  "+size/1048576+" MiB");
                }
                return n;
            }
        };
        VerifiedFiles.install(bounded,archive(ui,name),expected(ui,name),job);
    }
    public void receive(Uri uri){
        String name=pending==null?ui.prefs.getString("pendingZip",""):pending;
        if(!name.matches("graphics|java(8|17|21|25)"))return;
        Runnable next=resume;
        rows.task(name+".zip",job->{
            if(uri!=null)DocumentTypes.check(ui,85,uri);
            File dest=archive(ui,name);
            if(uri==null)remote(name,job);
            else try(InputStream in=ui.getContentResolver().openInputStream(uri)){
                installZip(name,in,job,false);
            }
            if(name.equals("graphics"))graphics(ui,0);else javaFiles(ui,Integer.parseInt(name.substring(4)));
            dest.delete();
            return ()->{pending=null;resume=null;ui.prefs.edit().remove("pendingZip").apply();
                if(next!=null)next.run();else rows.toast(Language.get("ready14"));};
        });
    }
}
