package org.mcpel.launcher.h2so4.game;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import org.mcpel.launcher.h2so4.files.DocumentTypes;
import org.mcpel.launcher.h2so4.app.BoatColors;
import android.view.*;
import android.widget.*;
import java.io.*;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.settings.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** A separate picker: editing another instance must not change the home selection. */
public final class LayoutPage {
    public static final int REQUEST=933,IMPORT=934,EXPORT=935;
    private int pending=-1;
    private static final int TYPES=32,PLANS=33;
    private final Home ui;
    private String key;
    private boolean playing;
    public LayoutPage(Home home){ui=home;}
    String title(boolean game){return get(game?"layout_game":"layout_menu");}
    static String description(TouchLayouts.Group group,int id){
        String note=group.plans.get(id).description;
        return note.isEmpty()?get("layout_no_description"):note;
    }
    static String name(TouchLayouts.Group group,int id){
        if(id==TouchLayouts.DEFAULT)return get("layout_default");
        TouchLayouts.Plan p=group.plans.get(id);
        return p.customName.isEmpty()?get("layout_plan")+" "+p.nameSuffix:p.customName;
    }
    public void instances(){
        ui.layoutList=true;
        ui.instances.scanCopies();
        LinearLayout list=ui.open(4,get("msg_touch_controls"));
        String hint=get(ui.instances.configs.isEmpty()?"msg_no_instances_yet_install_a_game_to":"layout_pick");
        ui.pad(ui.text(list,hint,14,46,ui.MUTED,false),14,0,14,0);
        ui.instances.views.populate(false,this::types);
    }
    public boolean back(){
        if(ui.sheet==PLANS)types(key);
        else if(ui.sheet==TYPES)instances();
        else return false;
        return true;
    }
    void types(String id){
        key=id;
        LinearLayout list=ui.open(TYPES,get("msg_touch_controls"));
        ui.instances.views.header(list,key);
        LinearLayout card=ui.box(list,false,-1,-2);
        card.setBackground(ui.bg(ui.CARD,22));
        ui.instances.entry(card,"game",title(true),get("layout_game_hint"),null,()->plans(true));
        ui.instances.divide(card);
        ui.instances.entry(card,"menu",title(false),get("layout_menu_hint"),null,()->plans(false));
        ui.pad(ui.text(list,get("layout_bindings"),13,44,ui.MUTED,false),14,16,14,8);
    }
    TouchLayouts read(String id){
        try{return new TouchLayouts(ui.getFilesDir(),id);}
        catch(IOException e){ui.instances.toast(get("layout_error"));return null;}
    }
    private void recovery(String id,TouchLayouts data,boolean launch,Runnable resume){
        ui.instances.show(ui.instances.dialog(get("layout_missing"))
            .setMessage(ui.instances.folder(id)+"\n\n"+get("layout_recover_hint"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get(launch?"layout_restore_start":"layout_restore"),(d,n)->{
                try{data.recover();resume.run();}
                catch(IOException e){ui.instances.toast(get("layout_error"));}
            }));
    }
    public boolean check(String id,Runnable resume){
        TouchLayouts data=read(id);
        if(data==null)return false;
        if(data.needsLaunchRecovery()){recovery(id,data,true,resume);return false;}
        try{data.initialize();}catch(IOException e){ui.instances.toast(get("layout_error"));return false;}
        if(data.ready())return true;
        boolean game=data.game.current()==null,menu=data.menu.current()==null;
        String missing=game&&menu?title(true)+" · "+title(false):title(game);
        ui.instances.show(ui.instances.dialog(get("layout_required"))
            .setMessage(ui.instances.folder(id)+"\n"+missing+"\n\n"+get("layout_required_hint"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("layout_manage"),(d,i)->{key=id;if(game&&menu)types(id);else plans(game);}));
        return false;
    }
    void change(java.util.function.Consumer<TouchLayouts.Group> edit){
        TouchLayouts data=read(key);if(data==null)return;
        edit.accept(data.group(playing));
        try{data.save();plans(playing);}
        catch(IOException e){ui.instances.toast(get("layout_error"));}
    }
    void chooseDestination(int id,String label){
        String origin=key;
        boolean scene=playing;
        java.util.List<String> targets=new java.util.ArrayList<>(ui.instances.order());
        targets.remove(origin);targets.add(0,origin);
        LinearLayout header=ui.box(null,false,-1,-2);
        ui.pad(header,22,14,22,8);
        ui.text(header,get("layout_copy_to"),21,36,ui.FG,true);
        TextView detail=ui.text(header,title(scene)+" · "+label,14,26,ui.MUTED,false);
        detail.setMaxLines(2);detail.setEllipsize(android.text.TextUtils.TruncateAt.END);
        BaseAdapter adapter=new BaseAdapter(){
            public int getCount(){return targets.size();}
            public String getItem(int i){return targets.get(i);}
            public long getItemId(int i){return i;}
            public View getView(int i,View recycled,ViewGroup parent){
                return ui.instances.views.destination(getItem(i),i==0,recycled);
            }
        };
        ui.instances.show(ui.instances.dialog(get("layout_copy_to")).setCustomTitle(header)
            .setAdapter(adapter,(d,index)->copy(origin,targets.get(index),scene,id))
            .setNegativeButton(get("msg_cancel"),null));
    }
    void copy(String origin,String target,boolean scene,int id){
        if(ui.instances.profile(origin)==null||ui.instances.profile(target)==null){
            ui.instances.toast(get("layout_error"));return;
        }
        TouchLayouts source=read(origin);if(source==null)return;
        boolean local=origin.equals(target);
        TouchLayouts destination=local?source:read(target);
        if(destination==null)return;
        if(destination.needsRecovery()){
            recovery(target,destination,false,()->copy(origin,target,scene,id));return;
        }
        try{
            TouchLayouts.Plan copy=destination.copyFromAndSave(source,scene,id,get("layout_default"));
            if(copy==null){ui.instances.toast(get("layout_limit"));return;}
            ui.instances.toast(get("layout_copied")+" · "+name(destination.group(scene),copy.id)
                +(local?"":" → "+ui.instances.folder(target)));
            if(!local)return;
            plans(scene);
            ScrollView list=ui.content;
            list.post(()->list.fullScroll(View.FOCUS_DOWN));
        }catch(IOException e){ui.instances.toast(get("layout_error"));}
    }
    public void saveState(Bundle state){
        if(ui.sheet!=PLANS)return;
        // 系统文件选择器打开期间，安卓可能重建首页。必须恢复当时选定的目标实例和场景，不能改用首页当前实例。
        state.putString("layoutTarget",key);
        state.putBoolean("layoutGame",playing);
        state.putInt("layoutFile",pending);
    }
    public void restoreState(Bundle state){
        key=state.getString("layoutTarget");
        if(key==null||ui.instances.profile(key)==null)return;
        pending=state.getInt("layoutFile",-1);
        plans(state.getBoolean("layoutGame"));
    }
    private void pick(int id,String label){
        boolean exporting=id!=0;
        Intent intent=new Intent(exporting?Intent.ACTION_CREATE_DOCUMENT:Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
        if(exporting){
            String clean=label.replaceAll("[^\\p{L}\\p{N}()（）_-]+","_");
            if(clean.length()>48)clean=clean.substring(0,clean.offsetByCodePoints(0,Math.min(32,clean.codePointCount(0,clean.length()))));
            intent.putExtra(Intent.EXTRA_TITLE,"Boat-"+LayoutFile.scene(playing)+"-"+clean+".json");
        }
        pending=id;
        try{ui.startActivityForResult(intent,exporting?EXPORT:IMPORT);}
        catch(RuntimeException e){pending=-1;ui.instances.toast(get("layout_file_error"));}
    }
    public void fileResult(int request,int result,Intent data){
        final int id=pending;pending=-1;
        if(result!=Activity.RESULT_OK)return;
        final String target=key;
        final boolean game=playing,exporting=request==EXPORT;
        Uri uri=data==null?null:data.getData();
        if(id<0||exporting!=(id>0)||uri==null||!"content".equals(uri.getScheme())||ui.instances.profile(target)==null){
            ui.instances.toast(get("layout_file_error"));return;
        }
        boolean grid=ui.getSharedPreferences("game-touch",android.content.Context.MODE_MULTI_PROCESS).getBoolean("grid",true);
        Resolution screen=DisplaySettings.screen(ui);
        File options=DisplaySettings.options(ui,target);
        int percent=DisplaySettings.percent(ui);
        ui.instances.task(get(exporting?"layout_export":"layout_import"),job->{
            try{
                DocumentTypes.check(ui,IMPORT,uri);
                if(exporting){
                    byte[] bytes=LayoutFile.export(new TouchLayouts(ui.getFilesDir(),target),game,id,get("layout_default"),grid);
                    if(job.getAsBoolean())return ()->{};
                    try(OutputStream out=ui.getContentResolver().openOutputStream(uri,"wt")){out.write(bytes);}
                    return ()->ui.instances.toast(get("layout_exported"));
                }
                try(InputStream in=ui.getContentResolver().openInputStream(uri)){
                    LayoutFile incoming=LayoutFile.read(in,game);
                    TouchControls.Hotbar bar=ControlLayout.previewBar(options,screen,percent);
                    return ()->install(target,game,incoming,screen,bar);
                }
            }catch(LayoutFile.WrongScene e){
                return ()->ui.instances.toast(get("layout_wrong_scene")+" · "+title(!game));
            }catch(Exception e){
                return ()->ui.instances.toast(get(exporting?"layout_file_error":"layout_invalid_file"));
            }
        });
    }
    // 文件读取在后台完成。写入前重新核对页面目标并读取最新方案列表，避免覆盖期间发生的编辑。
    private void install(String target,boolean game,LayoutFile file,Resolution screen,TouchControls.Hotbar bar){
        if(ui.instances.profile(target)==null||!target.equals(key)||game!=playing){ui.instances.toast(get("layout_error"));return;}
        TouchLayouts data=read(target);if(data==null)return;
        try{
            TouchLayouts.Plan plan=data.importAndSave(game,file);
            if(plan==null){ui.instances.toast(get("layout_limit"));return;}
            String label=name(data.group(game),plan.id);
            TouchSettings settings=new TouchSettings(ui);
            ControlLayout preview=ControlLayout.imported(data,plan,game,bar,screen,ui.getResources().getDisplayMetrics().density,
                settings.fallbackGrid,settings.swap,settings.showSlots);
            plans(game);
            ScrollView list=ui.content;
            list.post(()->list.fullScroll(View.FOCUS_DOWN));
            if(preview.conflicts().isEmpty()){
                ui.instances.toast(get("layout_imported")+" · "+label);
            }else{
                ui.instances.show(ui.instances.dialog(get("layout_imported"))
                    .setMessage(label+"\n\n"+get("layout_import_overlap"))
                    .setNegativeButton(get("msg_close"),null)
                    .setPositiveButton(get("layout_edit"),(d,n)->edit(plan.id,true)));
            }
        }catch(IOException e){ui.instances.toast(get("layout_error"));}
    }
    void plans(boolean game){
        TouchLayouts data=read(key);if(data==null)return;
        if(data.needsRecovery()){recovery(key,data,false,()->plans(game));return;}
        playing=game;
        TouchLayouts.Group group=data.group(game);
        LinearLayout list=ui.open(PLANS,title(game));
        ui.instances.views.header(list,key);
        LinearLayout tools=ui.box(list,true,-1,-2);
        LinearLayout add=ui.option(tools,get("layout_create"),null,false,true,
            ()->{if(group.full())ui.instances.toast(get("layout_limit"));else change(g->g.create());});
        ui.weight(add);add.setBackground(ui.ripple(ui.TINT,22));ui.glyph(add,"add",ui.ACC,22);
        ui.gap(tools,8,0);
        LinearLayout open=ui.option(tools,get("layout_import"),null,false,true,
            ()->{if(group.full())ui.instances.toast(get("layout_limit"));else pick(0,"");});
        ui.weight(open);open.setBackground(ui.ripple(ui.TINT,22));ui.glyph(open,"download",ui.ACC,22);
        if(group.full())tools.setAlpha(.6f);
        ui.pad(ui.text(list,get(group.full()?"layout_limit":group.current()==null?"layout_required_hint":"layout_edit_hint"),13,48,
            group.current()==null?ui.ERROR:ui.MUTED,false),14,10,14,10);
        for(int id:group.plans.keySet()){
            boolean selected=group.active==id;
            String label=name(group,id);
            LinearLayout card=ui.box(list,false,-1,-2);
            card.setBackground(id==TouchLayouts.DEFAULT?BoatColors.defaultLayout(ui.CARD,ui.ACC,ui.u(22),ui.u(1)):ui.bg(ui.CARD,22));
            LinearLayout row=ui.box(card,true,-1,-2);ui.pad(row,16,4,12,4);
            TextView heading=ui.text(row,label,16,48,ui.FG,true);
            heading.setMaxLines(1);heading.setEllipsize(android.text.TextUtils.TruncateAt.END);ui.weight(heading);
            if(id!=TouchLayouts.DEFAULT){
                TextView mode=ui.text(row,get(group.plans.get(id).keys.hand.label),12,28,ui.MUTED,false);
                mode.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));ui.pad(mode,6,0,12,0);
            }
            if(id==TouchLayouts.DEFAULT){
                TextView locked=ui.text(row,get("layout_locked"),12,28,ui.MUTED,true);
                locked.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
                ui.pad(locked,10,0,10,0);locked.setBackground(ui.bg(ui.BG,14));
            }else{
                ui.glyph(row,"edit",ui.ACC,22);
                row.setBackground(ui.ripple(0,20));
                ui.press(row,label+" · "+get("layout_edit"),()->edit(id));
            }
            String note=description(group,id);
            TextView summary=ui.text(card,note,13,24,ui.MUTED,false);
            ui.pad(summary,16,0,16,6);
            summary.setMaxLines(2);summary.setEllipsize(android.text.TextUtils.TruncateAt.END);
            if(!group.plans.get(id).description.isEmpty())ui.press(summary,note,()->ui.instances.show(
                ui.instances.dialog(label).setMessage(note).setPositiveButton(get("msg_done"),null)));
            LinearLayout actions=ui.box(card,true,-1,-2);ui.pad(actions,8,0,8,6);
            TextView use=ui.text(actions,get(selected?"layout_active":"layout_apply"),14,44,ui.ACC,true);
            ui.weight(use);use.setGravity(Gravity.CENTER);use.setBackground(ui.ripple(selected?ui.TINT:0,22));
            if(!selected)ui.press(use,get("layout_apply")+" · "+label,()->change(g->g.select(id)));
            TextView duplicate=ui.text(actions,get("layout_copy"),14,44,ui.ACC,true);
            ui.weight(duplicate);duplicate.setGravity(Gravity.CENTER);duplicate.setBackground(ui.ripple(0,22));
            ui.press(duplicate,get("layout_copy")+" · "+label,()->chooseDestination(id,label));
            TextView export=ui.text(actions,get("layout_export"),14,44,ui.ACC,true);
            ui.weight(export);export.setGravity(Gravity.CENTER);export.setBackground(ui.ripple(0,22));
            ui.press(export,get("layout_export")+" · "+label,()->pick(id,label));
            if(id==TouchLayouts.DEFAULT){ui.gap(list,0,10);continue;}
            TextView remove=ui.text(actions,get("delete14"),14,44,ui.ERROR,true);
            ui.weight(remove);remove.setGravity(Gravity.CENTER);remove.setBackground(ui.ripple(0,22));
            ui.press(remove,get("delete14")+" · "+label,()->ui.instances.show(ui.instances.dialog(get("layout_remove"))
                .setMessage(title(game)+" · "+label+(selected?"\n\n"+get("layout_required_hint"):""))
                .setNegativeButton(get("msg_cancel"),null)
                .setPositiveButton(get("delete14"),(d,i)->change(g->g.remove(id)))));
            ui.gap(list,0,10);
        }
    }
    void edit(int id){edit(id,false);}
    private void edit(int id,boolean highlight){
        Resolution size=DisplaySettings.selected(ui,key);
        if(size==null)size=DisplaySettings.screen(ui);
        size=size.buffer(DisplaySettings.percent(ui));
        Intent edit=new Intent(ui,LayoutEditor.class).putExtra("instance",key).putExtra("game",playing)
            .putExtra("highlightOverlaps",highlight)
            .putExtra("plan",id).putExtra("width",size.w).putExtra("height",size.h)
            .putExtra("options",DisplaySettings.options(ui,key).getPath());
        ui.startActivityForResult(edit,REQUEST);
    }
    public void returned(int result,Intent data){
        if(data!=null){
            key=data.getStringExtra("instance");
            if(ui.instances.profile(key)!=null&&(ui.sheet!=PLANS||result==Activity.RESULT_OK))plans(data.getBooleanExtra("game",false));
        }
        if(result==Activity.RESULT_OK)ui.instances.toast(get("layout_saved"));
    }
}
