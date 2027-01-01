package org.mcpel.launcher.h2so4.settings;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.SystemLanguages;
import org.mcpel.launcher.h2so4.download.Sources;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;

import android.app.Activity;
import android.app.ActivityManager;
import android.content.res.ColorStateList;
import android.graphics.Point;
import android.view.*;
import android.widget.*;
import java.io.*;

public final class DisplaySettings {
    public static final int HUB=7, PAGE=8;
    public static final String SCALE="render.percent";
    public static Resolution screen(Activity ui){
        Point p=new Point();
        ui.getWindowManager().getDefaultDisplay().getRealSize(p);
        return new Resolution(Math.max(p.x,p.y),Math.min(p.x,p.y));
    }
    public static int recommend(Activity ui){
        ActivityManager am=ui.getSystemService(ActivityManager.class);
        ActivityManager.MemoryInfo info=new ActivityManager.MemoryInfo();am.getMemoryInfo(info);
        return screen(ui).recommended((int)(info.totalMem>>20),am.isLowRamDevice());
    }
    public static int percent(Home ui){return Resolution.scale(ui.prefs.getInt(SCALE,recommend(ui)));}
    public static File options(Home ui,String id){
        return new File(ui.getFilesDir(),"players/"+ui.playerId()+"/"+ui.instances.folder(id)+"/options.txt");
    }
    public static Resolution selected(Home ui,String id){
        if(id==null)return null;
        try{
            File file=options(ui,id);
            VersionSpec spec=ui.instances.configs.get(id);
            if(spec!=null)Resolution.restore(file,spec);
            return Resolution.read(file);
        }catch(IOException ex){return null;}
    }
    public static String describe(Resolution value){return value==null?Language.get("msg_match_screen"):value.toString();}
    public static void choose(Instances owner,LinearLayout list,VersionSpec v){
        Home ui=owner.ui;
        Resolution display=screen(ui),current=selected(ui,owner.detailId);
        int scale=percent(ui);
        LinearLayout choices=ui.box(null,false,-1,-2);ui.pad(choices,12,8,12,0);
        ScrollView scroll=new ScrollView(ui);scroll.addView(choices,-1,-2);
        ui.pad(ui.text(choices,Language.get("msg_only_applies_to")+v.id+Language.get("msg_lower_resolutions_still_fill_the_screen"),14,44,ui.MUTED,false),14,0,12,6);
        java.util.List<Resolution> sizes=display.choices();
        if(current!=null&&sizes.stream().noneMatch(current::same))sizes.add(current);
        sizes.add(0,null);
        for(Resolution size:sizes){
            Resolution game=size==null?display:size;
            String name=size==null?Language.get("msg_match_screen_84")+game:game.toString();
            ui.option(choices,name,Language.get("msg_render_at")+game.buffer(scale),size==null?current==null:size.same(current),true,()->{
                try{
                    File file=options(ui,owner.detailId);
                    Resolution.write(file,v,size,SystemLanguages.forFirstWrite(ui,owner.profile(owner.detailId),v,file));
                    owner.dismiss();owner.renderDetail(list,owner.detailId);
                }catch(IOException ex){owner.toast(Language.get("msg_cannot_save_options_txt_check_storage_and"));}
            });
        }
        owner.show(owner.dialog(Language.get("msg_game_resolution")).setView(scroll).setNegativeButton(Language.get("msg_cancel"),null));
    }
    public static void hub(Home ui){
        LinearLayout list=ui.open(HUB,Language.get("msg_launcher_settings"));ui.pad(list,18,4,18,20);
        Instances rows=ui.instances;
        rows.section(list,Language.get("msg_all_instances"));
        LinearLayout group=rows.group(list);
        int mb=MemorySettings.forLaunch(ui.prefs);
        rows.entry(group,"java",Language.get("msg_game_memory"),mb==0?Language.get("msg_automatic"):Language.get("msg_manual")+mb+" MB",null,()->ui.memoryPage=new MemorySettings(ui));
        rows.divide(group);
        int p=percent(ui);
        rows.entry(group,"display",Language.get("msg_render_resolution"),p+"%"+(p==recommend(ui)?Language.get("msg_recommended"):""),null,()->new DisplaySettings(ui));
        rows.divide(group);
        String[] sources={Language.get("official14"),"BMCLAPI",Language.get("auto14")};
        rows.entry(group,"download",Language.get("sources14"),sources[Sources.mode],null,()->{
            LinearLayout panel=ui.box(null,false,-1,-2);ui.pad(panel,12,8,12,4);
            for(int i=0;i<sources.length;i++){
                int choice=i;
                ui.option(panel,sources[i],null,i==Sources.mode,true,()->{
                    Sources.mode=choice;Sources.preferMirror.clear();ui.prefs.edit().putInt("source",choice).apply();
                    rows.catalog=null;rows.dismiss();hub(ui);
                });
            }
            ui.pad(ui.text(panel,Language.get("routes14"),13,38,ui.MUTED,false),16,10,16,0);
            ScrollView scroll=new ScrollView(ui);scroll.addView(panel,-1,-2);
            rows.show(rows.dialog(Language.get("sources14")).setView(scroll).setNegativeButton(Language.get("msg_cancel"),null));
        });
        ui.wall.settings(group);ui.depot.settings(group);
        ui.logs.settings(list);
    }
    final Home ui;
    final Resolution game;
    final int recommended;
    final TextView percentLabel,pixels,apply,less,more,note;
    final SeekBar slider;
    int value;
    public DisplaySettings(Home home){
        ui=home;
        Resolution override=selected(ui,ui.selected);
        game=override==null?screen(ui):override;
        recommended=recommend(ui);
        LinearLayout list=ui.open(PAGE,Language.get("msg_render_resolution"));ui.pad(list,20,16,20,20);
        LinearLayout card=ui.box(list,false,-1,-2);ui.pad(card,18,18,18,18);card.setBackground(ui.bg(ui.CARD,26));
        ui.text(card,Language.get("msg_render_scale_all_instances"),14,25,ui.MUTED,false);
        percentLabel=ui.text(card,"",40,64,ui.ACC,true);
        LinearLayout row=ui.box(card,true,-1,-2);
        less=button(row,-1);
        slider=new SeekBar(ui);slider.setContentDescription(Language.get("msg_render_scale"));
        slider.setMax((Resolution.MAX-Resolution.MIN)/Resolution.STEP);
        slider.setProgressTintList(ColorStateList.valueOf(ui.ACC));slider.setThumbTintList(ColorStateList.valueOf(ui.ACC));
        slider.setProgressBackgroundTintList(ColorStateList.valueOf(ui.TINT));slider.setSplitTrack(false);
        row.addView(slider,new LinearLayout.LayoutParams(0,ui.u(48),1));
        more=button(row,1);
        ui.gap(card,0,10);
        apply=ui.text(card,"",15,48,ui.ACC,true);apply.setGravity(Gravity.CENTER);
        apply.setBackground(ui.ripple(ui.TINT,24));apply.setOnClickListener(view->update(recommended,true));
        ui.gap(list,0,16);
        String id=ui.selected==null?Language.get("msg_screen"):ui.instances.folder(ui.selected);
        ui.text(list,Language.get("msg_preview")+id,15,42,ui.FG,true);
        LinearLayout preview=ui.box(list,false,-1,-2);preview.setBackground(ui.bg(ui.CARD,22));ui.pad(preview,18,12,18,12);
        metric(preview,Language.get("msg_game_resolution")).setText(game.toString());
        pixels=metric(preview,Language.get("msg_rendered_size"));
        note=ui.text(list,"",14,58,ui.MUTED,false);ui.pad(note,4,16,4,0);
        slider.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onProgressChanged(SeekBar bar,int pos,boolean user){
                if(user)update(Resolution.MIN+pos*Resolution.STEP,true);
            }
            public void onStartTrackingTouch(SeekBar bar){}
            public void onStopTrackingTouch(SeekBar bar){}
        });
        update(percent(ui),false);
    }
    TextView metric(LinearLayout parent,String name){
        LinearLayout row=ui.box(parent,true,-1,-2);
        ui.weight(ui.text(row,name,14,38,ui.MUTED,false));
        TextView t=ui.text(row,"",16,38,ui.FG,true);t.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));return t;
    }
    TextView button(LinearLayout row,int sign){
        TextView btn=ui.text(row,sign>0?"+":"−",24,48,ui.ACC,true);
        btn.setLayoutParams(new LinearLayout.LayoutParams(ui.u(48),ui.u(48)));btn.setGravity(Gravity.CENTER);
        btn.setBackground(ui.ripple(ui.BG,24));
        ui.press(btn,(sign>0?Language.get("msg_increase"):Language.get("msg_decrease"))+Language.get("msg_by_5_percentage_points"),()->update(value+sign*Resolution.STEP,true));return btn;
    }
    void update(int p,boolean save){
        value=Resolution.scale(p);
        if(save)ui.prefs.edit().putInt(SCALE,value).apply();
        percentLabel.setText(value+"%");
        slider.setProgress((value-Resolution.MIN)/Resolution.STEP);
        if(android.os.Build.VERSION.SDK_INT>=30)slider.setStateDescription(value+"%");
        less.setEnabled(value>Resolution.MIN);more.setEnabled(value<Resolution.MAX);
        less.setAlpha(less.isEnabled()?1:.35f);more.setAlpha(more.isEnabled()?1:.35f);
        boolean same=value==recommended;
        apply.setText((same?Language.get("msg_recommended_103"):Language.get("msg_use_recommended"))+recommended+"%");
        apply.setEnabled(!same);apply.setAlpha(same?.74f:1);
        pixels.setText(game.buffer(value).toString());
        note.setText(Language.get("msg_a_lower_scale_reduces_gpu_load_while")+
            (game.h*value<Resolution.FLOOR*100?Language.get("msg_nfor_readable_menus_minimum_render_height_is")+Resolution.FLOOR+Language.get("msg_px"):""));
    }
}
