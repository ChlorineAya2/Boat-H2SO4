package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import org.mcpel.launcher.h2so4.app.SystemLanguages;
import org.mcpel.launcher.h2so4.content.ContentPage;
import org.mcpel.launcher.h2so4.content.DataPacks;
import org.mcpel.launcher.h2so4.content.ModCheck;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.MusicRepair;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.files.InstanceDocuments;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.loader.InstallPage;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;
import org.mcpel.launcher.h2so4.loader.ProcessorService;
import org.mcpel.launcher.h2so4.report.Reports;
import org.mcpel.launcher.h2so4.runtime.RuntimeDepot;
import org.mcpel.launcher.h2so4.settings.DisplaySettings;
import org.mcpel.launcher.h2so4.settings.Resolution;

import android.app.*;
import android.text.*;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.BooleanSupplier;

public final class Instances {
    public final Home ui;
    public final GameStore store;
    public final Profiles profiles;
    public final InstanceViews views;
    public InstallPage installPage;
    public Profiles.Profile changing;
    public Profiles.Profile profile(String key){return profiles.all.get(key);}
    public String folder(String key){return profile(key)==null?key:profile(key).folder;}
    public String base(String key){return profile(key)==null?key:profile(key).base;}
    public void stopPage(){if(installPage!=null){installPage.close();installPage=null;}}

    public final Map<String,VersionSpec> configs=new LinkedHashMap<>();
    public List<GameStore.Entry> catalog;
    boolean cached;
    public AlertDialog modal;
    Job running;
    public Instances(Home home){
        ui=home;store=new GameStore(home.getFilesDir(),n->home.getAssets().open(n));
        profiles=new Profiles(store);views=new InstanceViews(this);
        try{store.migrate();profiles.open();catalogReady=true;}catch(Exception e){toast(Language.get("msg_could_not_import_instances_check_available_storage"));}
        for(String id:profiles.all.keySet())load(id);
    }
    void load(String id){
        try{configs.put(id,store.plan(base(id)).spec);}catch(Exception ex){configs.put(id,null);}
    }
    private boolean scanning,scanPending;
    private boolean catalogReady;
    public void scanCopies(){
        if(!catalogReady||ui.isFinishing()||ui.isDestroyed())return;
        if(scanning||busy()||!ui.hasWindowFocus()||Reports.pending()){scanPending=true;return;}
        scanning=true;scanPending=false;
        String player=ui.playerId();
        List<Profiles.Profile> snapshot=new ArrayList<>(profiles.all.values());
        new Thread(()->{
            ExternalInstances result=null;
            try{result=new ExternalInstances(store,snapshot,player);}
            catch(Exception ex){Reports.log("Instance scan: "+ex.getClass().getSimpleName());}
            ExternalInstances scan=result;
            ui.runOnUiThread(()->{
                scanning=false;
                if(ui.isFinishing()||ui.isDestroyed())return;
                // 扫描期间可能切换账号、删除实例或修改版本。快照过期时重新扫描，避免把结果登记到错误的账号。
                if(!Objects.equals(player,ui.playerId())||!snapshot.equals(new ArrayList<>(profiles.all.values()))){
                    scanCopies();return;
                }
                if(scan==null)return;
                if(busy()||!ui.hasWindowFocus()||Reports.pending()){scanPending=true;return;}
                reportCopies(scan,player);
                resumeScan();
            });
        },"Boat-InstanceScan").start();
    }
    public void resumeScan(){if(scanPending&&!scanning)scanCopies();}
    private void reportCopies(ExternalInstances scan,String player){
        List<String> imported=new ArrayList<>();
        for(ExternalInstances.Candidate item:scan.found)try{
            if(!ExternalInstances.register(profiles,item,player))continue;
            Profiles.Profile p=item.profile;
            configs.put(p.key,item.spec);
            imported.add(p.folder+" · "+p.title()+(item.missingLoader?"\n"+Language.get("layout_external_unmatched"):""));
        }catch(Exception failure){toast(Language.get("msg_could_not_import_instances_check_available_storage"));}
        String pref="unidentifiedInstances."+player;
        Set<String> previous=ui.prefs.getStringSet(pref,Collections.emptySet());
        Set<String> unknown=new LinkedHashSet<>(scan.unknown);
        if(!previous.equals(unknown))ui.prefs.edit().putStringSet(pref,new HashSet<>(unknown)).apply();
        unknown.removeAll(previous);
        if(imported.isEmpty()&&unknown.isEmpty())return;
        String message="";
        if(!imported.isEmpty()){
            if(ui.selected==null){ui.selected=configs.keySet().iterator().next();ui.persist();}
            ui.refreshInstanceLists();
            message=Language.get("layout_external_note")+"\n\n"+String.join("\n",imported);
        }
        if(!unknown.isEmpty())message+=(message.isEmpty()?"":"\n\n")+Language.get("layout_external_unknown")+"\n\n"+String.join("\n",unknown);
        show(dialog(Language.get(imported.isEmpty()?"msg_instances":"layout_external")).setMessage(message)
            .setPositiveButton(Language.get("msg_ok"),null));
    }
    public void toast(String s){Toast.makeText(ui,s,Toast.LENGTH_SHORT).show();}
    public boolean busy(){return running!=null||modal!=null&&modal.isShowing();}
    public void dismiss(){if(modal!=null){modal.dismiss();modal=null;}}
    public void destroy(){stopPage();views.stopLabels();if(running!=null)running.cancel();dismiss();}
    public AlertDialog show(AlertDialog.Builder b){
        dismiss();modal=b.show();
        return modal;
    }
    public AlertDialog.Builder dialog(String title){return org.mcpel.launcher.h2so4.app.BoatDialogs.builder(ui).setTitle(title);}
    public interface Work { Runnable run(Job job)throws Exception; }
    public final class Job implements BooleanSupplier,GameStore.Progress {
        final AtomicBoolean cancelled=new AtomicBoolean();
        Thread thread;TextView label;
        public boolean getAsBoolean(){return cancelled.get();}
        public void show(String msg){ui.runOnUiThread(()->{if(running==this&&!getAsBoolean())label.setText(msg);});}
        void cancel(){
            cancelled.set(true);
            if(thread!=null)thread.interrupt();
            if(running==this)running=null;
        }
    }
    public void task(String title,Work work){
        if(running!=null)return;
        Reports.log(title);
        Job job=running=new Job();
        LinearLayout layout=ui.box(null,false,-1,-2);ui.pad(layout,24,16,24,0);
        ProgressBar progress=new ProgressBar(ui,null,android.R.attr.progressBarStyleHorizontal);
        progress.setIndeterminate(true);progress.setIndeterminateTintList(android.content.res.ColorStateList.valueOf(ui.ACC));
        layout.addView(progress,-1,ui.u(12));
        job.label=ui.text(layout,Language.get("msg_preparing"),15,50,ui.MUTED,false);
        AlertDialog d=show(dialog(title).setView(DialogScroll.wrap(layout)).setNegativeButton(Language.get("msg_cancel"),(a,b)->job.cancel()));
        d.setCanceledOnTouchOutside(false);d.setOnCancelListener(a->job.cancel());
        if(title.equals(Language.get("remove14"))){d.setCancelable(false);d.getButton(AlertDialog.BUTTON_NEGATIVE).setVisibility(View.GONE);}
        startJob(title,work,job);
    }
    private void startJob(String title,Work work,Job job){
        job.thread=new Thread(()->{
            Runnable result;
            try{result=work.run(job);}
            catch(RuntimeDepot.Missing missing){result=()->ui.depot.ask(missing.name,()->task(title,work));}
            catch(Exception e){
                String message=e.getMessage()==null?e.getClass().getSimpleName():e.getMessage();
                Reports.log(message);
                result=()->show(dialog(Language.get("msg_task_incomplete")).setMessage(message+Language.get("msg_n_nverified_files_were_kept_for_the"))
                    .setNegativeButton(Language.get("msg_close"),null).setPositiveButton(Language.get("msg_retry_258"),(x,y)->task(title,work)));
            }
            final Runnable next=result;
            ui.runOnUiThread(()->{
                if(ui.isDestroyed()||ui.isFinishing()||job.getAsBoolean()||running!=job)return;
                running=null;dismiss();next.run();resumeScan();
            });
        },"InstanceTask");job.thread.start();
    }
    public final InstanceRuntime.Storage runtimeDb=new InstanceRuntime.Storage(){
        public String get(String key){return ui.prefs.getString(key,null);}
        public void put(String key,String value){ui.prefs.edit().putString(key,value).apply();}
    };
    public String detailId;
    public int listY,listPosition;
    // 同一游戏版本可以有多个实例。用实例 ID 隔离 Java 和渲染器偏好，避免修改一份配置影响其他实例。
    InstanceRuntime.Storage scoped(String key){
        return new InstanceRuntime.Storage(){
            public String get(String ignored){return runtimeDb.get("runtime.v1."+key);}
            public void put(String ignored,String value){runtimeDb.put("runtime.v1."+key,value);}
        };
    }
    public InstanceRuntime runtime(String key){return InstanceRuntime.read(scoped(key),configs.get(key));}
    // All new instances start without overrides. Refreshing or repairing an existing
    // installation must not discard a user's choices.
    void created(String id){
        InstanceRuntime.initialize(runtimeDb,id);
        load(id);
    }
    void select(String id){
        ui.selected=id;ui.persist();ui.close();ui.refresh();
    }
    public List<Loaders.Choice> visibleParts(Profiles.Profile p){
        try{return ActivePack.visibleParts(store.root,p,ui.playerId());}
        catch(Exception ex){return p.parts;}
    }
    public String description(String id){return Loaders.label(base(id),visibleParts(profile(id)));}
    public List<String> order(){
        List<String> ids=new ArrayList<>(configs.keySet());
        ids.sort((a,b)->a.equals(b)?0:a.equals(ui.selected)?-1:b.equals(ui.selected)?1:Loaders.compare(base(a),base(b)));
        return ids;
    }
    public void manage(){
        ui.layoutList=false;
        scanCopies();
        changing=null;
        LinearLayout list=ui.open(4,Language.get("msg_instances"));
        LinearLayout add=ui.option(list,Language.get("msg_install_online"),Language.get("msg_select_minecraft_and_mod_loaders"),false,true,()->browse(false));
        add.setBackground(ui.ripple(ui.TINT,22));ui.glyph(add,"download",ui.ACC,24);
        ui.gap(list,0,8);
        ui.pad(ui.text(list,Language.get("msg_installed_261")+configs.size(),14,40,ui.MUTED,true),16,0,0,0);
        if(configs.isEmpty())ui.pad(ui.text(list,Language.get("msg_no_instances_yet_install_a_game_to"),15,52,ui.FG,false),16,0,0,0);
        views.populate(false);
    }
    public void detail(String id){
        ListView list=ui.sheet==4?ui.instanceList:null;
        listPosition=list==null?0:list.getFirstVisiblePosition();
        detail(id,list==null||list.getChildCount()==0?0:list.getChildAt(0).getTop()-list.getPaddingTop());
    }
    public void detail(String id,int scrollY){
        if(id==null||!configs.containsKey(id)){manage();return;}
        detailId=id;listY=scrollY;
        LinearLayout list=ui.open(3,Language.get("msg_instance_details"));
        ui.pad(list,18,10,18,20);
        renderDetail(list,id);
    }
    public void backToList(){
        manage();
        ui.instanceList.setSelectionFromTop(Math.min(listPosition,configs.size()),listY);
    }
    public void section(LinearLayout list,String title){
        ui.pad(ui.text(list,title,14,52,ui.ACC,true),6,10,0,0);
    }
    public LinearLayout group(LinearLayout list){
        LinearLayout panel=ui.box(list,false,-1,-2);
        panel.setBackground(ui.bg(ui.CARD,24));ui.pad(panel,0,3,0,3);return panel;
    }
    public void divide(LinearLayout list){
        View line=new View(ui);line.setBackgroundColor(ui.MUTED);line.setAlpha(.18f);
        LinearLayout.LayoutParams lp=new LinearLayout.LayoutParams(-1,ui.u(1));
        lp.setMargins(ui.u(56),0,ui.u(18),0);list.addView(line,lp);
    }
    public void entry(LinearLayout list,String icon,String title,String subtitle,String tag,Runnable callback){
        entry(list,icon,title,subtitle,tag,true,callback);
    }
    void entry(LinearLayout list,String icon,String title,String subtitle,String tag,boolean available,Runnable callback){
        LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,16,14,12,14);
        if(!available)row.setAlpha(.68f);
        ui.glyph(row,icon,available?ui.ACC:ui.MUTED,24);ui.gap(row,15,0);
        LinearLayout group=ui.box(row,false,-1,-2);ui.weight(group);
        ui.text(group,title,16,25,available?ui.FG:ui.MUTED,true);
        ui.text(group,subtitle,13,22,ui.MUTED,false);
        if(tag!=null){
            boolean changed=tag.equals(Language.get("msg_modified"));
            TextView status=ui.text(row,tag,12,28,changed?ui.ACC:ui.MUTED,true);
            status.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
            status.setBackground(ui.bg(changed?ui.TINT:ui.BG,16));ui.pad(status,10,2,10,2);
        }
        if(callback!=null){
            if(available){ui.gap(row,6,0);ui.glyph(row,"next",ui.MUTED,20);}
            row.setBackground(ui.ripple(0,22));
            ui.press(row,title+Language.get("msg_separator_165")+subtitle+(tag==null?"":Language.get("msg_separator_165")+tag),callback);
        }else if(tag!=null)ui.gap(row,26,0);
    }
    void changeVersion(String id){
        changing=profile(id);
        if(changing==null){manage();return;}
        browse(false);
    }
    public void checkMods(String id,java.util.function.Consumer<Boolean> proceed){
        Profiles.Profile p=profile(id);String player=ui.playerId();
        if(p==null){manage();return;}
        int javaLevel=runtime(id).java;
        task(Language.get("check_title"),job->{
            String problems;
            boolean sodium=false;
            try{
                // 模组检查要使用最终启动的 Java 版本，加载器要求的最低版本可能高于玩家选择。
                int actual=Math.max(javaLevel,new ActivePack(ui.getFilesDir(),p).minimum);
                ModCheck scan=ModCheck.scan(profiles,p,player);
                sodium=scan.hasSodium();
                problems=scan.problems(actual);
            }
            catch(Exception e){GameStore.check(job);problems=Language.get("check_failed")+"\n"+ContentPage.message(e);}
            boolean enabled=sodium;
            Runnable launch=()->{
                if(profile(id)!=p||!player.equals(ui.playerId()))return;
                proceed.accept(enabled);
            };
            if(problems.isEmpty())return launch;
            String report=problems;
            return ()->show(dialog(Language.get("check_title")).setMessage(report)
                .setNegativeButton(Language.get("msg_cancel"),null)
                .setPositiveButton(Language.get("check_anyway"),(a,b)->launch.run()));
        });
    }
    public void offerModLoader(String id){
        show(dialog(Language.get("msg_mods")).setMessage(Language.get("local_switch_prompt"))
            .setNegativeButton(Language.get("msg_cancel"),null)
            .setPositiveButton(Language.get("local_switch_version"),(d,i)->changeVersion(id)));
    }
    public void renderDetail(LinearLayout list,String id){
        list.removeAllViews();VersionSpec v=configs.get(id);
        views.header(list,id);
        LinearLayout info=group(list);
        entry(info,"folder",Language.get("instance_files"),Language.get("instance_files_note"),null,()->InstanceDocuments.open(ui,profile(id)));
        divide(info);
        entry(info,"edit",Language.get("msg_rename_folder"),folder(id),null,()->views.rename(list,id));
        divide(info);
        entry(info,"download",Language.get("msg_change_version_and_loaders"),Language.get("msg_keep_the_folder_and_worlds"),null,()->changeVersion(id));
        section(list,Language.get("local_content"));
        LinearLayout content=group(list);
        boolean mods=profile(id).supportsMods();
        entry(content,"mods",Language.get("msg_mods"),Language.get(mods?"local_mod_caption":"local_mod_unavailable"),
            null,mods,()->ContentPage.open(ui,id,true));
        divide(content);
        entry(content,"cube",Language.get("local_packs"),Language.get("local_pack_caption"),null,()->ContentPage.open(ui,id,false));
        divide(content);
        entry(content,"world",Language.get("world_manage"),Language.get("world_caption"),null,()->ContentPage.worlds(ui,id,false));
        if(DataPacks.supported(profile(id).base)){
            divide(content);
            entry(content,"data",Language.get("data_manage"),Language.get("data_caption"),null,()->ContentPage.data(ui,id,null));
        }
        divide(content);
        entry(content,"photo",Language.get("shots_manage"),Language.get("shots_caption"),null,()->ContentPage.shots(ui,id));
        if(v!=null){
            InstanceRuntime current=runtime(detailId);
            section(list,Language.get("msg_runtime_settings"));
            LinearLayout settings=group(list);
            entry(settings,"java",Language.get("msg_java_runtime"),"Java "+current.java,InstanceRuntime.runtimeNote(current.customJava),
                    ()->picker(list,v,true));
            divide(settings);
            entry(settings,"display",Language.get("msg_renderer"),current.rendererName+(v.sdl?Language.get("msg_fixed"):""),
                    InstanceRuntime.runtimeNote(current.customRenderer),v.sdl?null:()->picker(list,v,false));
            // Fixed SDL configurations have no renderer picker. Offer only the required package.
            if(v.sdl){
                LinearLayout repair=ui.box(settings,false,-1,-2);
                ui.depot.inspect(state->{
                    if(state!=null&&state.needs(current.java,current.renderer,false)&&id.equals(detailId)){
                        divide(repair);
                        entry(repair,"download",Language.get("runtime_download"),current.rendererName,null,
                            ()->ui.depot.ask("graphics",()->renderDetail(list,id)));
                    }
                });
            }
            divide(settings);
            Resolution size=DisplaySettings.selected(ui,id);
            entry(settings,"tune",Language.get("msg_game_resolution"),DisplaySettings.describe(size),InstanceRuntime.note(size!=null),
                ()->DisplaySettings.choose(this,list,v));
            divide(settings);
            entry(settings,"edit",Language.get("arg_title"),Language.get("arg_caption"),
                InstanceRuntime.note(!profile(id).extras.empty()),()->new ArgumentEditor(this,list,id));
        }
        section(list,Language.get("msg_check_and_repair"));
        LinearLayout verify=group(list);
        entry(verify,"ok",Language.get("msg_verify_game_files"),v==null?Language.get("msg_restore_metadata_and_verify_files"):Language.get("msg_client_libraries_and_assets"),null,()->inspect(id,null));
        divide(verify);
        entry(verify,"disc",Language.get("music_title"),Language.get("music_caption"),null,()->new MusicRepair(this).explain(id));
        ui.gap(list,0,20);
        TextView del=ui.text(list,Language.get("remove14"),15,52,ui.ERROR,true);
        del.setGravity(Gravity.CENTER);del.setBackground(ui.ripple(ui.CARD,24));
        del.setOnClickListener(vw->confirmDelete(id));
    }
    private void confirmDelete(String id){
        String title=Language.get("remove14");
        AlertDialog confirm=show(dialog(title).setMessage(folder(id)+"\n\n"+Language.get("worlds14"))
            .setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("delete14"),null));
        confirm.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v->{
            if(running!=null||modal!=confirm)return;
            // Reuse the confirmation window. Most empty folders disappear before
            // the delayed progress message, without creating a second window.
            confirm.setCancelable(false);confirm.setCanceledOnTouchOutside(false);
            confirm.getButton(AlertDialog.BUTTON_NEGATIVE).setEnabled(false);
            v.setEnabled(false);
            Job job=running=new Job();
            job.label=confirm.findViewById(android.R.id.message);
            v.postDelayed(()->{
                if(running==job&&modal==confirm)confirm.setMessage(folder(id)+"\n\n"+Language.get("instance_deleting"));
            },150);
            startJob(title,worker->{
                Reports.log(title);
                profiles.delete(id);
                return ()->{
                    profiles.all.remove(id);configs.remove(id);
                    ui.prefs.edit().remove("runtime.v1."+id).apply();
                    if(id.equals(ui.selected)){
                        ui.selected=configs.isEmpty()?null:configs.keySet().iterator().next();
                        ui.persist();ui.refresh();
                    }
                    backToList();
                };
            },job);
        });
    }
    public void homePicker(boolean javaPicker){
        String owner=ui.selected;
        VersionSpec v=configs.get(owner);
        if(v!=null&&(javaPicker||!v.sdl))picker(null,v,javaPicker);
    }
    void picker(LinearLayout list,VersionSpec v,boolean javaPicker){
        // 首页和详情页共用兼容性与下载逻辑。捕获打开时的实例，防止异步回调写入另一实例。
        String owner=list==null?ui.selected:detailId;
        InstanceRuntime current=runtime(owner);
        LinearLayout choices=ui.box(null,false,-1,-2);ui.pad(choices,12,10,12,0);
        ScrollView scroll=new ScrollView(ui);scroll.addView(choices,-1,-2);
        int count=javaPicker?VersionSpec.JAVA.length-1:VersionSpec.RENDER.length;
        for(int i=0;i<count;i++){
            int jdk=javaPicker?VersionSpec.JAVA[i+1]:current.java;
            int renderer=javaPicker?current.renderer:i;
            boolean enabled=v.supports(jdk,renderer);
            boolean recommended=javaPicker?jdk==v.java:renderer==v.renderer;
            boolean active=jdk==current.java&&renderer==current.renderer;
            String name=javaPicker?"Java "+jdk:VersionSpec.RENDER[renderer];
            String note=!enabled?Language.get("msg_requires_at_least_java")+v.java:recommended?Language.get("msg_recommended_277"):null;
            LinearLayout row=ui.option(choices,name,note,active,enabled,()->{
                if(configs.get(owner)!=v||!owner.equals(list==null?ui.selected:detailId)){dismiss();return;}
                current.choose(scoped(owner),jdk,renderer);
                dismiss();ui.refresh();
                if(list!=null)renderDetail(list,owner);
            });
            if(enabled){
                ui.depot.inspect(state->{
                    if(state==null||!state.needs(jdk,renderer,javaPicker))return;
                    String label=Language.get("runtime_download");
                    ui.gap(row,6,0);
                    TextView get=ui.text(row,label,14,48,ui.ACC,true);
                    get.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
                    get.setGravity(Gravity.CENTER);ui.pad(get,12,0,12,0);
                    get.setBackground(ui.ripple(ui.CARD,18));
                    ui.press(get,label+" "+name,()->ui.depot.ask(javaPicker?"java"+jdk:"graphics",()->{
                        toast(Language.get("ready14"));
                        if(configs.get(owner)==v&&(list==null?owner.equals(ui.selected):owner.equals(detailId)&&ui.sheet==3))
                            picker(list,v,javaPicker);
                    }));
                });
            }
        }
        show(dialog(javaPicker?Language.get("msg_select_java_runtime"):Language.get("msg_select_renderer")).setView(scroll).setNegativeButton(Language.get("msg_cancel"),null));
    }
    void browse(boolean force){
        if(!force&&catalog!=null){showCatalog();return;}
        task(Language.get("msg_fetch_game_versions"),job->{
            List<GameStore.Entry> results;boolean offline=false;
            job.show(Language.get("msg_connecting_to_mojang"));
            try{results=store.online(job);}catch(Exception e){
                GameStore.check(job);
                try{results=store.cached();offline=true;}
                catch(Exception none){throw new IOException(Language.get("msg_cannot_fetch_official_versions_check_your_network")+e.getMessage());}
            }
            store.supplement(results);
            final List<GameStore.Entry> entries=results;final boolean saved=offline;
            return ()->{catalog=entries;cached=saved;showCatalog();};
        });
    }
    public void showCatalog(){
        LinearLayout list=ui.open(5,changing==null?Language.get("msg_install_online_283"):Language.get("msg_change_version_and_loaders"));
        LinearLayout head=ui.box(null,false,-1,-2);
        ui.modal.addView(head,ui.modal.indexOfChild(ui.content),new LinearLayout.LayoutParams(-1,-2));
        ui.pad(head,18,0,18,6);
        EditText query=new EditText(ui);query.setSingleLine(true);query.setHint(Language.get("msg_search_versions_e_g_1_20"));
        query.setTextColor(ui.FG);query.setHintTextColor(ui.MUTED);query.setTextSize(15);
        query.setBackground(ui.bg(ui.CARD,22));ui.pad(query,16,0,16,0);head.addView(query,-1,ui.u(48));
        LinearLayout tabs=ui.box(head,true,-1,58);
        TextView[] labels=new TextView[5];String[] names={Language.get("msg_releases"),Language.get("msg_snapshots"),Language.get("old14"),Language.get("extra14"),Language.get("msg_refresh_287")};
        for(int i=0;i<5;i++){
            TextView t=labels[i]=ui.text(tabs,names[i],12,43,ui.FG,true);
            ui.weight(t);t.setGravity(Gravity.CENTER);
        }
        TextView count=ui.text(head,"",13,24,ui.MUTED,false);ui.pad(count,8,0,0,0);
        class Filter implements TextWatcher{
            int tab,limit=24;
            String expanded="";
            void update(boolean reset){
                if(reset){limit=24;if(ui.content!=null)ui.content.scrollTo(0,0);}
                for(int i=0;i<5;i++){
                    labels[i].setTextColor(i==tab?ui.ACC:ui.MUTED);
                    labels[i].setBackground(ui.ripple(i==tab?ui.TINT:0,26));
                }
                String needle=query.getText().toString().trim().toLowerCase(Locale.ROOT);
                int total=0;list.removeAllViews();
                for(GameStore.Entry e:catalog){
                    if(e.tab()!=tab||!(e.id+" "+e.era()).toLowerCase(Locale.ROOT).contains(needle))continue;
                    if(++total>limit)continue;
                    views.game(list,e,()->configure(e));
                }
                if(tab==0&&needle.isEmpty()){
                    list.removeAllViews();Map<String,List<GameStore.Entry>> bySeries=new LinkedHashMap<>();
                    for(GameStore.Entry v:catalog)if(!v.extra&&v.type.equals("release")){
                        String[] numbers=v.id.split("\\.");
                        String key=numbers.length>1?numbers[0]+"."+numbers[1]:v.id;
                        bySeries.computeIfAbsent(key,x->new ArrayList<>()).add(v);
                    }
                    total=bySeries.size();
                    for(Map.Entry<String,List<GameStore.Entry>> group:bySeries.entrySet()){
                        String series=group.getKey();boolean show=expanded.equals(series);
                        List<GameStore.Entry> releases=group.getValue();
                        if(releases.size()==1){GameStore.Entry e=releases.get(0);views.game(list,e,()->configure(e));continue;}
                        LinearLayout line=ui.box(list,true,-1,-2);ui.pad(line,14,10,12,10);views.icon(line,"grass",34);
                        LinearLayout body=ui.box(line,false,-1,-2);ui.weight(body);
                        ui.text(body,series+Language.get("msg_series"),17,25,ui.FG,true);
                        ui.text(body,releases.size()+Language.get("msg_versions_latest")+releases.get(0).id,13,21,ui.MUTED,false);
                        ui.glyph(line,"down",ui.ACC,22).setRotation(show?180:0);
                        line.setBackground(ui.ripple(show?ui.TINT:0,20));
                        ui.press(line,series+Language.get("msg_series"),()->{expanded=show?"":series;update(false);});
                        if(show){
                            LinearLayout nested=ui.box(list,false,-1,-2);ui.pad(nested,16,0,0,0);
                            for(GameStore.Entry v:releases)views.game(nested,v,()->configure(v));
                        }
                    }
                }
                count.setText((tab==3?Language.get("extra14"):cached?Language.get("msg_cached_list"):Language.get("msg_official_list"))+"   ·   "+total+(tab==0&&needle.isEmpty()?Language.get("msg_series_292"):Language.get("msg_versions")));
                if(total==0)ui.pad(ui.text(list,Language.get("msg_no_matching_versions"),15,54,ui.MUTED,false),16,0,0,0);
                if((tab!=0||!needle.isEmpty())&&total>limit)ui.option(list,Language.get("msg_load_more"),null,false,true,()->{limit+=24;update(false);});
            }
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int a,int b,int c){update(true);}
        }
        Filter filter=new Filter();
        for(int i=0;i<4;i++){final int n=i;labels[i].setOnClickListener(v->{filter.tab=n;filter.update(true);});}
        labels[4].setOnClickListener(v->browse(true));query.addTextChangedListener(filter);filter.update(true);
    }
    void configure(GameStore.Entry e){
        ((android.view.inputmethod.InputMethodManager)ui.getSystemService(android.content.Context.INPUT_METHOD_SERVICE))
            .hideSoftInputFromWindow(ui.root.getWindowToken(),0);
        stopPage();installPage=new InstallPage(this,e,changing);installPage.start();
    }
    public void install(GameStore.Entry e,Profiles.Profile old,String name,List<Loaders.Choice> parts){
        String player=ui.playerId();
        task(Language.get("msg_install_293")+e.id,job->{
            String conflict=Loaders.conflict(e.id,parts);if(conflict!=null)throw new IOException(conflict);
            if(old==null)profiles.available(name,Loaders.label(e.id,parts));
            store.install(e,job,job);GameStore.Plan plan=store.plan(e.id);
            Reports.log("Installing "+Loaders.label(e.id,parts));
            String pack=ModPack.install(store,plan,parts,job,job,ProcessorService.runner(ui));
            GameStore.check(job);
            String initial=old==null?SystemLanguages.initial(ui,plan.spec):old.initialLanguage;
            GameStore.check(job);
            Profiles.Profile p=profiles.install(old,name,e.id,pack,parts,initial,player);
            return ()->{
                profiles.all.put(p.key,p);changing=null;
                if(old==null||!old.base.equals(e.id))created(p.key);else load(p.key);
                if(old==null){select(p.key);toast(p.folder+Language.get("msg_installed_and_selected"));}
                else{
                    ui.refresh();detail(p.key,listY);
                    switch(Profiles.change(old,p.base,p.parts)){
                        case SWITCH:suggestFolder(p);break;
                        case UPGRADE:toast(Language.get("loader_upgraded"));break;
                        default:toast(Language.get("version_applied"));break;
                    }
                }
            };
        });
    }
    void suggestFolder(Profiles.Profile p){
        String name;
        try{name=profiles.suggestion(p);}
        catch(IOException ex){toast(Language.get("version_applied")+" · "+ex.getMessage());return;}
        if(p.folder.equalsIgnoreCase(name)){toast(Language.get("version_applied"));return;}
        show(dialog(Language.get("version_applied"))
            .setMessage(Language.get("suggest_folder")+"\n\n"+p.folder+"\n→ "+name)
            .setNegativeButton(Language.get("keep_name"),null)
            .setPositiveButton(Language.get("msg_rename_folder"),(d,i)->{
                try{
                    profiles.rename(p,name);
                    ui.refresh();detail(p.key,listY);
                }catch(Exception ex){toast(ex.getMessage());}
            }));
    }
    public void recover(String id){
        show(dialog(Language.get("msg_metadata_repair_needed")).setMessage(folder(id)+Language.get("msg_has_invalid_version_metadata_download_and_verify"))
            .setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("msg_repair"),(a,b)->task(Language.get("msg_restore")+folder(id),job->{
                store.recover(base(id),job,job);return ()->{load(id);ui.refresh();detail(id,listY);toast(Language.get("msg_repair_complete"));};
            })));
    }
    public void inspect(String id,Runnable launch){
        task((launch==null?Language.get("msg_verify_instance"):Language.get("msg_pre_launch_check"))+folder(id),job->{
            GameStore.Plan plan;
            try{plan=store.plan(base(id));}catch(Exception e){return ()->recover(id);}
            Profiles.Profile p=profile(id);
            try{new ActivePack(store.root,p).verify();}
            catch(Exception err){
                return ()->show(dialog(Language.get("msg_loader_repair_needed")).setMessage(Language.get("msg_reinstall_the_current_components_and_keep_the"))
                    .setNegativeButton(Language.get("msg_cancel"),null).setPositiveButton(Language.get("msg_repair"),(d,i)->task(Language.get("msg_repair_loaders"),j->{
                        String pack=ModPack.install(store,plan,p.parts,j,j,ProcessorService.runner(ui));
                        GameStore.check(j);
                        Profiles.Profile fixed=profiles.commit(p,p.folder,p.base,pack,p.parts);
                        return ()->{profiles.all.put(id,fixed);inspect(id,launch);};
                    })));
            }
            GameStore.Scan scan=store.scan(plan,job,job);
            return ()->{
                if(scan.ok()){
                    if(launch!=null)launch.run();
                    else{
                        AlertDialog.Builder result=dialog(folder(id)+Language.get(scan.complete()?"msg_all_files_verified":"checked_local"))
                            .setMessage(scan.summary()+(scan.complete()?"":Language.get("local_only"))).setPositiveButton(Language.get("msg_done"),null);
                        if(!scan.complete())result.setNeutralButton(Language.get("music_title"),(d,k)->new MusicRepair(this).explain(id));
                        show(result);
                    }
                }
                else warning(id,plan,scan,launch);
            };
        });
    }
    void warning(String id,GameStore.Plan plan,GameStore.Scan scan,Runnable launch){
        Runnable repair=()->task(Language.get("msg_repair_308")+folder(id),job->{
            store.repair(plan,scan,job,job);
            return ()->{ui.refresh();if(launch!=null)launch.run();else inspect(id,null);};
        });
        LinearLayout body=ui.box(null,false,-1,-2);ui.pad(body,24,12,24,0);
        ui.text(body,scan.summary()+(scan.missing+scan.broken>scan.bad.size()?Language.get("local_only"):""),15,36,ui.FG,false);
        ui.pad(ui.text(body,Language.get("msg_example")+scan.bad.get(0).name,13,34,ui.MUTED,false),0,6,0,8);
        AlertDialog.Builder b=dialog(folder(id)+Language.get("msg_missing_files")).setView(DialogScroll.wrap(body)).setNegativeButton(Language.get("msg_cancel"),null)
            .setPositiveButton(launch==null?Language.get("msg_repair_files"):Language.get("msg_repair_and_play"),(d,i)->repair.run());
        if(launch!=null){
            ui.text(body,Language.get("msg_launching_anyway_may_cause_crashes_or_missing"),14,34,ui.ERROR,false);
            b.setNeutralButton(Language.get("msg_play_anyway"),(d,i)->launch.run());
        }
        AlertDialog alert=show(b);alert.setCanceledOnTouchOutside(false);
    }
}
