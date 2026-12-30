package org.mcpel.launcher.h2so4;

import android.app.Activity;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.*;
import android.net.Uri;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import static org.mcpel.launcher.h2so4.Language.get;

final class ContentPage {
    static final int PAGE=30;
    final Home ui;
    final Instances db;
    final Profiles.Profile profile;
    final String player;
    final boolean mods;
    final LinearLayout body;
    LinearLayout actions;
    TextView count,folder;
    final ExecutorService worker=Executors.newSingleThreadExecutor();
    volatile int generation;
    int limit=32;
    boolean busy;
    static void open(Home ui,String id,boolean mods){
        Profiles.Profile profile=ui.instances.profile(id);
        if(profile==null){ui.instances.manage();return;}
        if(mods&&!profile.supportsMods()){
            if(ui.sheet==3&&id.equals(ui.instances.detailId))ui.instances.offerModLoader(id);
            else ui.instances.detail(id,ui.instances.listY);
            return;
        }
        new ContentPage(ui,profile,mods);
    }
    private ContentPage(Home ui,Profiles.Profile p,boolean mods){
        this.ui=ui;db=ui.instances;profile=p;this.mods=mods;player=ui.playerId();
        String title=get(mods?"msg_mods":"local_packs");
        body=ui.open(PAGE,title,header->heading(header,title));
        ui.contentPage=this;
        ui.pad(body,16,8,16,24);
        refresh(null);
    }
    void heading(LinearLayout header,String title){
        LinearLayout labels=ui.box(header,false,-1,-2);ui.weight(labels);
        LinearLayout top=ui.box(labels,true,-1,-2);
        TextView name=ui.text(top,title,20,28,ui.FG,true);
        name.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        name.setSingleLine();name.setEllipsize(TextUtils.TruncateAt.END);
        count=ui.text(top,"",13,24,ui.MUTED,false);
        count.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        folder=ui.text(labels,profile.folder,13,21,ui.MUTED,false);
        folder.setSingleLine();folder.setEllipsize(TextUtils.TruncateAt.MIDDLE);
        updateTitle();
        ui.gap(header,8,0);
        actions=ui.box(header,true,-2,48);
        LinearLayout pill=ui.box(actions,true,-2,38);
        ui.pad(pill,14,0,mods?14:10,0);pill.setBackground(ui.bg(ui.TINT,20));
        String label=get(mods?"msg_import_jar":"local_import");
        TextView text=ui.text(pill,label,14,36,ui.ACC,true);
        text.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        if(!mods){ui.gap(pill,4,0);ui.glyph(pill,"down",ui.ACC,18);}
        actions.setBackground(ui.ripple(0,24));
        ui.press(actions,label,this::chooseImport);
    }
    void updateTitle(){
        folder.setTooltipText(profile.folder+"\n"+ui.users.name()+" · "+db.description(profile.key));
    }
    void save(Bundle b){
        b.putString("contentId",profile.key);b.putString("contentUser",player);b.putBoolean("mods",mods);
        b.putInt("listY",db.listY);
    }
    static void restore(Home ui,Bundle b){
        if(!ui.playerId().equals(b.getString("contentUser")))return;
        ui.instances.listY=b.getInt("listY");
        open(ui,b.getString("contentId"),b.getBoolean("mods"));
    }
    void close(){worker.shutdownNow();}
    void back(){db.detail(profile.key,db.listY);}
    void chooseImport(){
        if(busy)return;
        if(mods){pick(ContentImport.JAR);return;}
        PopupMenu menu=new PopupMenu(ui,actions,Gravity.END);
        menu.getMenu().add(0,ContentImport.ZIP,0,get("local_zip"));
        menu.getMenu().add(0,ContentImport.TREE,1,get("local_tree"));
        menu.setOnMenuItemClickListener(item->{pick(item.getItemId());return true;});
        menu.show();
    }
    void pick(int request){
        Intent i=request==ContentImport.JAR?DocumentTypes.jar():request==ContentImport.ZIP?DocumentTypes.zip():
            new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        try{ui.startActivityForResult(i,request);}catch(RuntimeException e){db.toast(get("open_failed"));}
    }
    void result(int request,int result,Intent data){
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null)return;
        Uri uri=data.getData();
        refresh(c->new ContentImport(ui,c,request,uri));
    }
    interface Change {void apply(LocalContent content)throws Exception;}
    boolean active(int g){return g==generation&&ui.contentPage==this&&!ui.isDestroyed()&&!ui.isFinishing();}
    void refresh(Change change){
        final int g=++generation,y=ui.content.getScrollY();
        busy=true;actions.setAlpha(.55f);body.removeAllViews();
        ProgressBar bar=new ProgressBar(ui);body.addView(bar,-1,ui.u(38));
        worker.execute(()->{
            List<LocalContent.Entry> items=new ArrayList<>();
            String problem=null;
            try{
                LocalContent c=new LocalContent(db.profiles,profile,player,mods);
                if(change!=null)try{change.apply(c);}catch(Exception e){problem=message(e);}
                LocalContent.check();
                if(mods)try{new ActivePack(db.store.root,profile).stageMods(c.game);}
                    catch(Exception e){if(problem==null)problem=message(e);}
                items.addAll(c.list());
            }catch(Exception e){problem=message(e);}
            final String error=problem;
            ui.runOnUiThread(()->{
                if(!active(g))return;
                busy=false;actions.setAlpha(1);body.removeAllViews();
                if(mods){updateTitle();if(profile.key.equals(ui.selected))ui.refresh();}
                if(error!=null)ui.pad(ui.text(body,error,14,48,ui.ERROR,false),6,8,6,8);
                count.setText(items.isEmpty()?"":"  ·  "+items.size());
                if(items.isEmpty()){
                    ui.gap(body,0,56);
                    LinearLayout icon=ui.box(body,true,-1,52);icon.setGravity(Gravity.CENTER);
                    Glyph mark=ui.glyph(icon,mods?"mods":"cube",ui.ACC,52);
                    mark.setBackground(ui.bg(ui.TINT,26));
                    ui.gap(body,0,12);
                    TextView empty=ui.text(body,get(mods?"local_empty_mods":"local_empty_packs"),16,28,ui.FG,true);
                    empty.setGravity(Gravity.CENTER);
                }else append(db.group(body),items,0,g);
                TextView hint=ui.text(body,get(mods?"local_trust":"local_select"),13,24,ui.MUTED,false);
                hint.setGravity(Gravity.CENTER);ui.pad(hint,8,items.isEmpty()?4:12,8,0);
                body.post(()->{if(active(g))ui.content.scrollTo(0,y);});
            });
        });
    }
    static String message(Exception e){
        String m=e.getMessage();
        return m==null||m.length()>350?get("msg_task_incomplete"):m;
    }
    void append(LinearLayout list,List<LocalContent.Entry> items,int start,int g){
        int end=Math.min(items.size(),limit);
        for(int i=start;i<end;i++){
            if(i>0)db.divide(list);
            row(list,items.get(i),g);
        }
        if(items.size()>end){
            TextView more=ui.text(list,get("msg_load_more"),15,52,ui.ACC,true);
            more.setGravity(Gravity.CENTER);more.setBackground(ui.ripple(0,22));
            ui.press(more,get("msg_load_more"),()->{
                list.removeView(more);limit+=32;append(list,items,end,g);
            });
        }
    }
    void row(LinearLayout list,LocalContent.Entry item,int g){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,12,12,4,12);
        FrameLayout art=new FrameLayout(ui);row.addView(art,ui.u(46),ui.u(46));
        art.setBackground(ui.bg(ui.BG,12));art.setClipToOutline(true);
        art.addView(new Glyph(ui,"unknown",ui.MUTED),-1,-1);
        if(!item.meta.icon.isEmpty())worker.execute(()->{
            if(g!=generation||Thread.currentThread().isInterrupted())return;
            Bitmap image=thumbnail(item);
            if(image!=null)ui.runOnUiThread(()->{
                if(!active(g))return;
                ImageView icon=new ImageView(ui);icon.setImageBitmap(image);icon.setScaleType(ImageView.ScaleType.FIT_CENTER);
                art.removeAllViews();art.addView(icon,-1,-1);
            });
        });
        ui.gap(row,12,0);LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        String name=item.meta.label.isEmpty()?item.name:item.meta.label;
        TextView title=ui.text(labels,name,16,24,ui.FG,true);title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        String kind=item.meta.kind;
        if(mods){
            TextView file=ui.text(labels,item.name,12,19,ui.MUTED,false);
            file.setSingleLine();file.setEllipsize(TextUtils.TruncateAt.MIDDLE);
            kind+="  ·  "+get(item.disabled?"local_off":"local_on");
        }
        TextView badge=ui.text(labels,kind,12,24,item.disabled?ui.MUTED:ui.ACC,true);
        badge.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        badge.setBackground(ui.bg(item.disabled?ui.BG:ui.TINT,12));ui.pad(badge,9,2,9,2);
        if(mods){
            Switch toggle=new Switch(ui);toggle.setChecked(!item.disabled);toggle.setMinHeight(ui.u(48));
            toggle.setThumbTintList(ColorStateList.valueOf(item.disabled?ui.MUTED:ui.ON_ACC));
            toggle.setTrackTintList(ColorStateList.valueOf(item.disabled?ui.BG:ui.ACC));
            toggle.setSwitchMinWidth(ui.u(44));
            row.addView(toggle,ui.u(54),-2);
            ui.press(toggle,name+" · "+get(item.disabled?"local_enable":"local_disable"),()->refresh(c->c.toggle(item)));
            if(item.disabled)art.setAlpha(.55f);
        }
        Glyph delete=ui.glyph(row,"trash",ui.ERROR,48);delete.setBackground(ui.ripple(0,24));
        ui.press(delete,get("delete14")+" "+item.name,()->db.show(db.dialog(get("local_delete"))
            .setMessage(profile.folder+"\n"+item.file.getName()+"\n\n"+get("local_confirm"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("delete14"),(d,i)->refresh(c->c.delete(item)))));
    }
    static Bitmap thumbnail(LocalContent.Entry item){
        try{
            byte[] data=item.meta.image(item.file);if(data==null)return null;
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
            BitmapFactory.decodeByteArray(data,0,data.length,opts);
            int size=Math.max(opts.outWidth,opts.outHeight);
            if(size<=0||size>8192)return null;
            opts.inJustDecodeBounds=false;opts.inSampleSize=1;
            while(size/opts.inSampleSize>192)opts.inSampleSize*=2;
            return BitmapFactory.decodeByteArray(data,0,data.length,opts);
        }catch(RuntimeException malformed){return null;}
    }
}
