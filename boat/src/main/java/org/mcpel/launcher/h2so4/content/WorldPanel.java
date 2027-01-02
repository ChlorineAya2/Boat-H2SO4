package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.home.*;
import org.mcpel.launcher.h2so4.instance.Instances;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.text.DateFormat;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

final class WorldPanel {
    final ContentPage page;
    final Home ui;
    final Instances db;
    boolean history;
    WorldPanel(ContentPage p,boolean history){page=p;ui=p.ui;db=p.db;this.history=history;}
    interface Change {File apply(WorldStore store)throws Exception;}
    void importWorld(int request,Uri uri){
        history=false;
        load(s->new ContentImport(ui,null,s,request,uri).installed);
    }
    void load(Change change){
        final int g=++page.generation,y=change==null?0:ui.content.getScrollY();
        boolean tab=history;
        page.busy=true;page.actions.setAlpha(.5f);
        page.body.removeAllViews();
        page.body.addView(new ProgressBar(ui),-1,ui.u(48));
        if(change!=null)ui.text(page.body,get("world_working"),14,36,ui.MUTED,false).setGravity(Gravity.CENTER);
        // 存档和备份只在本地读取，不进入资源市场识别及校验值上传流程。
        page.worker.execute(()->{
            List<WorldStore.Entry> entries=new ArrayList<>();
            String problem=null;
            File result=null;
            try{
                WorldStore store=new WorldStore(db.profiles,page.profile,page.player);
                if(change!=null)try{result=change.apply(store);}
                catch(Exception e){problem=ContentPage.message(e);}
                LocalContent.check();
                entries.addAll(store.list(result!=null?result.isFile():tab));
            }catch(Exception e){problem=ContentPage.message(e);}
            String error=problem;
            File dest=result;
            ui.runOnUiThread(()->{
                if(!page.active(g))return;
                // 成功后定位到结果所在的列表。校验失败时保留当前页，便于玩家核对来源。
                if(dest!=null)history=dest.isFile();
                page.busy=false;page.actions.setAlpha(1);page.body.removeAllViews();
                page.count.setText("  ·  "+entries.size());
                LinearLayout tabs=ui.box(page.body,true,-1,48);
                tabs.setBackground(ui.bg(ui.CARD,24));
                tab(tabs,false);tab(tabs,true);
                String note=get(history?"world_history_note":"world_note");
                ui.pad(ui.text(page.body,note,13,24,ui.MUTED,false),6,10,6,4);
                if(error!=null)ui.pad(ui.text(page.body,error,14,44,ui.ERROR,false),6,8,6,8);
                if(dest!=null)db.toast(get(dest.isDirectory()?"world_added":"world_saved")+dest.getName());
                if(entries.isEmpty()){
                    ui.gap(page.body,0,32);
                    ui.text(page.body,get(history?"world_no_backups":"world_empty"),16,48,ui.FG,true).setGravity(Gravity.CENTER);
                }else{
                    BatchDelete.button(page,entries,e->e.file.getName(),chosen->load(s->{s.deleteAll(chosen,history);return null;}));
                    append(db.group(page.body),entries,0);
                }
                page.body.post(()->{if(page.active(g))ui.content.scrollTo(0,error!=null||dest!=null?0:y);});
            });
        });
    }
    private void tab(LinearLayout row,boolean backups){
        String text=get(backups?"world_history":"world_list");
        TextView t=ui.text(row,text,15,48,history==backups?ui.ACC:ui.MUTED,true);
        ui.weight(t);t.setGravity(Gravity.CENTER);
        t.setBackground(ui.ripple(history==backups?ui.TINT:0,24));
        t.setSelected(history==backups);
        ui.press(t,text,()->{if(history!=backups){history=backups;page.limit=32;load(null);}});
    }
    private void append(LinearLayout group,List<WorldStore.Entry> entries,int start){
        int end=Math.min(entries.size(),page.limit);
        for(int i=start;i<end;i++){
            if(i>0)db.divide(group);
            row(group,entries.get(i));
        }
        if(end<entries.size()){
            TextView more=ui.text(group,get("msg_load_more"),15,52,ui.ACC,true);
            more.setGravity(Gravity.CENTER);more.setBackground(ui.ripple(0,22));
            ui.press(more,get("msg_load_more"),()->{group.removeView(more);page.limit+=32;append(group,entries,end);});
        }
    }
    private void row(LinearLayout group,WorldStore.Entry e){
        LinearLayout row=ui.box(group,true,-1,-2);ui.pad(row,12,10,6,10);
        int g=page.generation;
        LinearLayout info=WorldRow.info(ui,row,e,page.worker,()->page.active(g));
        info.setTooltipText(e.title()+" · "+e.file.getName());
        if(e.data==null)ui.text(info,get("world_invalid"),12,20,ui.ERROR,false);
        else{
            String version=e.data.version.isEmpty()?"":"MC "+e.data.version+" · ";
            String date=DateFormat.getDateTimeInstance(DateFormat.SHORT,DateFormat.SHORT).format(new Date(e.time()));
            ui.text(info,version+date,12,20,ui.MUTED,false);
            org.mcpel.launcher.h2so4.game.VersionSpec spec=db.configs.get(page.profile.key);
            if(!e.backup&&spec!=null&&spec.quickPlay){
                TextView play=ui.text(info,get("world_play"),14,44,ui.ACC,true);
                play.setBackground(ui.ripple(0,18));
                ui.press(play,get("world_play")+" "+e.title(),()->{
                    if(!page.active(g)||page.busy)return;
                    // 选定启动方式之后才开始检查。取消和返回只收起弹窗。
                    db.show(db.dialog(get("world_play")).setMessage(e.title()+"\n"+page.profile.folder+" / "+e.file.getName())
                        .setPositiveButton(get("world_play_check"),(d,n)->ui.launchWorld(page.profile.key,page.player,e.file.getName(),false))
                        .setNeutralButton(get("world_play_skip"),(d,n)->ui.launchWorld(page.profile.key,page.player,e.file.getName(),true))
                        .setNegativeButton(get("msg_cancel"),null));
                });
            }
            if(e.backup)ui.text(info,android.text.format.Formatter.formatFileSize(ui,e.length),12,18,ui.MUTED,false);
            String action=get(e.backup?"world_restore":"world_backup");
            TextView btn=ui.text(row,action,14,46,ui.ACC,true);
            btn.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            ui.pad(btn,10,0,10,0);btn.setBackground(ui.ripple(ui.TINT,24));
            ui.press(btn,action+" "+e.title(),()->{
                if(!e.backup){load(s->s.backup(e));return;}
                db.show(db.dialog(action).setMessage(e.file.getName()+"\n\n"+get("world_restore_note"))
                    .setNegativeButton(get("msg_cancel"),null)
                    .setPositiveButton(action,(d,i)->load(s->s.restore(e))));
            });
        }
        Glyph remove=ui.glyph(row,"trash",ui.ERROR,48);remove.setBackground(ui.ripple(0,24));
        ui.press(remove,get("delete14")+" "+e.title(),()->db.show(db.dialog(get("local_delete"))
            .setMessage(page.profile.folder+" · "+get(e.backup?"world_history":"world_list")+"\n"+e.file.getName()+"\n\n"+get("batch_warning"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("delete14"),(d,i)->load(s->{s.delete(e);return null;}))));
    }
}
