package org.mcpel.launcher.h2so4.report;

import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.BoatApp;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;
import org.mcpel.launcher.h2so4.loader.Loaders;

import android.app.*;
import android.content.*;
import android.graphics.Typeface;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;

public final class LogPages {
    private static final String PROJECT = "ChlorineAya2/Boat-H2SO4";
    static final int LOGS=11,HISTORY=12,GAME=13,LAUNCHER=14,REPORT=15;
    final Home ui;final Instances rows;
    public LogPages(Home home){ui=home;rows=ui.instances;}
    public void back(){
        if(ui.sheet==REPORT)history();
        else if(ui.sheet==GAME||ui.sheet==LAUNCHER)logs();
        else ui.settings();
    }
    public void settings(LinearLayout list){
        rows.section(list,Language.get("msg_diagnostics"));
        LinearLayout group=rows.group(list);
        rows.entry(group,"log",Language.get("msg_logs"),Language.get("msg_minecraft_and_launcher"),null,this::logs);
        rows.divide(group);
        rows.entry(group,"warning",Language.get("msg_crash_history"),Language.get("msg_review_and_share_recent_reports"),null,this::history);
        rows.divide(group);
        rows.entry(group,"tune",Language.get("msg_test_crash"),Language.get("msg_trigger_a_test_error_and_return_home"),null,()->{
            new Thread(()->{throw new BoatApp.UserTest();},"UserCrashTest").start();
        });
        rows.section(list,Language.get("msg_about"));
        group=rows.group(list);
        String lang=ui.prefs.getString("language","");
        String[] labels={Language.get("msg_system_default"),Language.get("msg_separator_350"),"English"};
        rows.entry(group,"language",Language.get("msg_language"),labels[lang.equals("en")?2:lang.equals("zh-CN")?1:0],null,()->{
            rows.show(rows.dialog(Language.get("msg_language")).setItems(labels,(d,i)->{
                ui.prefs.edit().putString("language",new String[]{"","zh-CN","en"}[i]).commit();
                Language.init(BoatApp.local(ui.getApplicationContext()));
                ui.recreate();
            }));
        });
        rows.divide(group);
        rows.entry(group,"home",Language.get("project_home"),"GitHub · Boat-H2SO4",null,()->openGitHub(PROJECT));
        rows.divide(group);
        rows.entry(group,"feedback",Language.get("project_feedback"),"GitHub Issues",null,()->openGitHub(PROJECT+"/issues"));
        rows.divide(group);
        rows.entry(group,"code",Language.get("open_projects"),Language.get("open_projects_hint"),null,this::projects);
        ui.text(list,AppVersion.label(),13,56,ui.MUTED,false).setGravity(Gravity.CENTER);
    }
    private void openGitHub(String path){
        try{ui.startActivity(new Intent(Intent.ACTION_VIEW,Uri.parse("https://github.com/"+path)));}
        catch(ActivityNotFoundException|SecurityException e){rows.toast(Language.get("open_failed"));}
    }
    void projects(){
        LinearLayout list=ui.open(16,Language.get("open_projects"));ui.pad(list,18,4,18,20);
        LinearLayout group=rows.group(list);
        String[][] refs={
            {"Fold Craft Launcher","FCL-Team/FoldCraftLauncher"},
            {"PojavLauncher","PojavLauncherTeam/PojavLauncher"},
            {"MCDB","AstralNext/MCDB"},{"MCIM Translate","mcmod-info-mirror/mcim-translate"},
            {"OpenJDK · Android","PojavLauncherTeam/android-openjdk-build-multiarch"},
            {"OpenJDK · FCL","FCL-Team/Android-OpenJDK-Build"},
            {"GL4ES","PojavLauncherTeam/gl4es"},{"LTW","PojavLauncherTeam/LTW"},
            {"MobileGlues","MobileGL-Dev/MobileGlues"},{"LWJGL","LWJGL/lwjgl3"},
            {"Caciocavallo","FCL-Team/caciocavallo17"},{"JNA","java-native-access/jna"},
            {"OpenAL Soft","kcat/openal-soft"},{"SPIRV-Cross","KhronosGroup/SPIRV-Cross"},
            {"SDL","libsdl-org/SDL"},{"XZ for Java","tukaani-project/xz-java"}
        };
        for(String[] ref:refs){
            if(group.getChildCount()>0)rows.divide(group);
            rows.entry(group,"code",ref[0],ref[1],null,()->openGitHub(ref[1]));
        }
    }
    void logs(){
        LinearLayout list=ui.open(LOGS,Language.get("msg_logs"));ui.pad(list,18,4,18,20);
        ArrayList<File> files=new ArrayList<>();
        files.add(Reports.f("launcher.txt"));
        files.add(new File(ui.getCacheDir(),"loader-step.log"));
        try{
            File game=Reports.gameFolder();
            files.add(VerifiedFiles.child(game,"boot.log"));
            File logs=VerifiedFiles.child(game,"logs");
            File[] recent=logs.listFiles((d,name)->name.endsWith(".log")||name.endsWith(".log.gz"));
            if(recent!=null)Collections.addAll(files,recent);
        }catch(Exception ignored){}
        files.removeIf(f->!f.isFile());
        LinearLayout g=rows.group(list);
        rows.entry(g,"game",Language.get("msg_minecraft_log"),Language.get("msg_latest_game_startup_and_runtime_log"),null,()->view(GAME,null));
        rows.divide(g);
        rows.entry(g,"log",Language.get("msg_launcher_log"),Language.get("msg_startup_installation_and_errors"),null,()->view(LAUNCHER,null));
        if(!files.isEmpty())batch(list,files,this::logs);
    }
    void batch(LinearLayout list,List<File> files,Runnable refresh){
        TextView btn=ui.text(list,Language.get("batch14"),15,52,ui.ERROR,true);
        btn.setGravity(Gravity.CENTER);btn.setBackground(ui.ripple(0,24));
        btn.setOnClickListener(v->{
            boolean[] checked=new boolean[files.size()];
            String[] labels=new String[checked.length];
            for(int i=0;i<checked.length;i++)labels[i]=files.get(i).getName()+"\n"+
                java.text.DateFormat.getDateTimeInstance().format(new Date(files.get(i).lastModified()));
            rows.show(rows.dialog(Language.get("batch14")).setMultiChoiceItems(labels,checked,(d,i,on)->checked[i]=on)
                .setNegativeButton(Language.get("msg_cancel"),null)
                .setNeutralButton(Language.get("all14"),null)
                .setPositiveButton(Language.get("delete14"),(d,i)->{
                    List<File> selected=new ArrayList<>();
                    for(int j=0;j<checked.length;j++)if(checked[j])selected.add(files.get(j));
                    if(selected.isEmpty())return;
                    rows.show(rows.dialog(Language.get("delete14")+" · "+selected.size()).setMessage(Language.get("permanent14"))
                        .setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("delete14"),(confirm,k)->{
                            int failed=0;
                            for(File file:selected)try{
                                if(!file.getCanonicalFile().equals(file.getAbsoluteFile())||!file.isFile()||!file.delete())failed++;
                            }catch(IOException ex){failed++;}
                            if(failed>0)rows.toast(Language.get("deletefail14")+" "+failed);
                            refresh.run();
                        }));
                }));
            AlertDialog dialog=rows.modal;
            dialog.getButton(-3).setOnClickListener(b->{
                boolean all=true;for(boolean c:checked)all&=c;
                Arrays.fill(checked,!all);
                for(int i=0;i<checked.length;i++)dialog.getListView().setItemChecked(i,!all);
            });
        });
    }
    void history(){
        LinearLayout list=ui.open(HISTORY,Language.get("msg_crash_history"));ui.pad(list,18,6,18,20);
        File[] reports=Reports.history();
        if(reports.length==0){ui.text(list,Language.get("msg_no_crash_reports_yet"),15,64,ui.MUTED,false);return;}
        batch(list,Arrays.asList(reports),this::history);
        LinearLayout g=rows.group(list);
        for(int i=0;i<reports.length;i++){
            File file=reports[i];
            if(i>0)rows.divide(g);
            String title=file.getName().endsWith("-game.txt")?Language.get("msg_game_crash"):file.getName().endsWith("-test.txt")?Language.get("msg_test_crash"):Language.get("msg_launcher_crash");
            rows.entry(g,"warning",title,java.text.DateFormat.getDateTimeInstance().format(new Date(file.lastModified())),null,()->view(REPORT,file));
        }
    }
    public void notifyCrash(){
        if(ui.isFinishing()||ui.isDestroyed()||!Reports.pending())return;
        File report=Reports.consume();if(report==null)return;
        ui.close();
        boolean game=report.getName().endsWith("-game.txt");
        String reason;
        try(BufferedReader in=new BufferedReader(new InputStreamReader(new FileInputStream(report),"UTF-8"))){reason=in.readLine();}
        catch(IOException e){reason=Language.get("msg_see_crash_history");}
        LinearLayout view=ui.box(null,false,-1,-2);ui.pad(view,16,10,16,0);
        ui.pad(ui.text(view,reason,15,52,ui.FG,false),8,4,8,10);
        ui.option(view,Language.get("msg_minecraft_log"),null,false,true,()->{rows.dismiss();view(GAME,null);});
        ui.option(view,Language.get("msg_launcher_log"),null,false,true,()->{rows.dismiss();view(LAUNCHER,null);});
        ui.option(view,Language.get("msg_crash_history"),null,false,true,()->{rows.dismiss();history();});
        rows.show(rows.dialog(game?Language.get("msg_game_crash"):Language.get("msg_launcher_crash")).setView(DialogScroll.wrap(view)).setPositiveButton(Language.get("msg_close"),null));
    }
    void view(int which,File report){
        String title=which==GAME?Language.get("msg_minecraft_log"):which==LAUNCHER?Language.get("msg_launcher_log"):Language.get("msg_crash_report");
        String filename=which==GAME?"minecraft-log.txt":which==LAUNCHER?"launcher-log.txt":report.getName();
        LinearLayout list=ui.open(which,title);ui.pad(list,16,0,16,20);
        TextView output=ui.text(list,Language.get("msg_reading"),13,54,ui.FG,false);output.setTypeface(Typeface.MONOSPACE);output.setTextIsSelectable(true);
        ui.pad(output,12,14,12,14);output.setBackground(ui.bg(ui.CARD,16));
        LinearLayout panel=ui.modal;
        ScrollView scrolling=ui.content;
        output.setBreakStrategy(android.text.Layout.BREAK_STRATEGY_SIMPLE);
        output.setHyphenationFrequency(android.text.Layout.HYPHENATION_FREQUENCY_NONE);
        new Thread(()->{
            String value=which==GAME?Reports.gameLog():ReportText.tail(which==LAUNCHER?Reports.f("launcher.txt"):report,524288);
            List<String> pages=ReportText.pages(value);
            ui.runOnUiThread(()->{
                if(ui.isDestroyed()||ui.modal!=panel)return;
                if(value.trim().isEmpty()){output.setText(Language.get("msg_no_log_yet"));return;}
                ui.pad(ui.text(panel,Language.get("msg_check_for_personal_information_before_sharing"),12,28,ui.MUTED,false),22,0,16,0);
                LinearLayout actions=ui.box(panel,true,-1,-2);ui.pad(actions,16,6,16,16);
                action(actions,Language.get("msg_save_txt"),false,()->export(filename,value));
                ui.gap(actions,10,0);
                action(actions,Language.get("msg_share_txt"),true,()->share(filename,value));
                if(pages.size()==1){output.setText(pages.get(0));return;}
                LinearLayout nav=ui.box(null,true,-1,-2);panel.addView(nav,panel.indexOfChild(scrolling)+1);
                ui.pad(nav,18,0,18,0);
                TextView back=ui.text(nav,"‹",23,44,ui.ACC,true);ui.weight(back);
                TextView page=ui.text(nav,"",14,44,ui.MUTED,true);ui.weight(page);
                TextView next=ui.text(nav,"›",23,44,ui.ACC,true);ui.weight(next);
                for(TextView v:new TextView[]{back,page,next})v.setGravity(Gravity.CENTER);
                int[] at={pages.size()-1};
                Runnable draw=()->{
                    output.setText(pages.get(at[0]));page.setText((at[0]+1)+" / "+pages.size());
                    back.setEnabled(at[0]>0);next.setEnabled(at[0]+1<pages.size());
                    back.setAlpha(back.isEnabled()?1:.25f);next.setAlpha(next.isEnabled()?1:.25f);
                    scrolling.scrollTo(0,0);
                };
                back.setOnClickListener(v->{at[0]--;draw.run();});
                next.setOnClickListener(v->{at[0]++;draw.run();});
                draw.run();
            });
        },"ReadReport").start();
    }
    void action(LinearLayout row,String label,boolean filled,Runnable task){
        TextView b=ui.text(row,label,15,50,filled?ui.ON_ACC:ui.ACC,true);
        b.setGravity(Gravity.CENTER);ui.weight(b);b.setBackground(ui.ripple(filled?ui.ACC:ui.TINT,26));ui.press(b,label,task);
    }
    void export(String name,String value){
        try{
            GameStore.save(new File(ui.getCacheDir(),"export.txt"),value);
            ui.startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                .setType("text/plain").putExtra(Intent.EXTRA_TITLE,name),82);
        }catch(Exception e){rows.toast(Language.get("msg_cannot_save_file"));}
    }
    public void save(Uri uri){
        new Thread(()->{
            File cache=new File(ui.getCacheDir(),"export.txt");
            try(InputStream in=new FileInputStream(cache);OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")){
                if(out==null)throw new IOException();
                Loaders.copy(in,out,2097152,()->false);out.flush();
            }catch(Exception e){ui.runOnUiThread(()->rows.toast(Language.get("msg_cannot_save_file")));return;}
            cache.delete();ui.runOnUiThread(()->rows.toast(Language.get("msg_txt_saved")));
        },"SaveText").start();
    }
    void share(String name,String value){
        try{
            Uri file=ReportProvider.publish(ui,name,value);
            Intent send=new Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_STREAM,file)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);send.setClipData(ClipData.newRawUri(name,file));
            ui.startActivity(Intent.createChooser(send,Language.get("msg_share_txt")));
        }catch(Exception e){rows.toast(Language.get("msg_cannot_share_file"));}
    }
}

