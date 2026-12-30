package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.Sources;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.home.Glyph;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.Loaders;

import android.graphics.Bitmap;
import android.content.Intent;
import android.net.Uri;
import android.provider.DocumentsContract;
import android.app.Activity;
import android.app.AlertDialog;
import android.os.Bundle;
import android.text.*;
import android.view.*;
import android.view.inputmethod.*;
import android.widget.*;
import java.io.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.function.BooleanSupplier;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Search scoped to an instance or to the home download filters. */
public final class OnlinePage {
    public static final int PAGE=31,PICK=931;
    final Deque<Modrinth.Release> parents=new ArrayDeque<>();
    final Map<String,Bitmap> thumbnails=new LinkedHashMap<>();
    Modrinth.Release picking;
    String restoredPicker;
    TextView gameButton,loaderButton;
    public static void resources(Home ui){
        Instances db=ui.instances;
        db.show(db.dialog(get("resource_hub")).setItems(new String[]{get("online_mods"),get("online_packs")},(a,index)->{
            Profiles.Profile p=db.profile(ui.selected);
            if(index==1&&p==null){db.toast(get("msg_install_a_game_in_instances"));return;}
            new OnlinePage(ui,new Modrinth(p,index==0,"",p==null?"1.20.1":p.base),"");
        }));
    }
    final Home ui;
    final Instances db;
    Modrinth catalog;
    final String player;
    final LinearLayout body;
    LinearLayout results;
    final EditText field;
    final ExecutorService requests=Executors.newFixedThreadPool(2);
    final ExecutorService icons=Executors.newFixedThreadPool(3);
    final Set<String> shown=new HashSet<>();
    volatile int generation;
    String query;
    Future<?> pending;

    static void open(Home ui,String key,boolean mods,String query){
        open(ui,key,mods,query,"");
    }
    static void open(Home ui,String key,boolean mods,String query,String loader){
        Profiles.Profile p=ui.instances.profile(key);
        if(p==null){ui.instances.manage();return;}
        if(mods&&!p.supportsMods()){
            ui.instances.detail(key,ui.instances.listY);
            ui.instances.offerModLoader(key);return;
        }
        new OnlinePage(ui,new Modrinth(p,mods,loader),query);
    }
    OnlinePage(Home ui,Modrinth catalog,String initial){
        this.ui=ui;db=ui.instances;this.catalog=catalog;player=ui.playerId();
        String title=get(catalog.mods?"online_mods":"online_packs");
        body=ui.open(PAGE,title,header->{
            LinearLayout labels=ui.box(header,false,-1,-2);ui.weight(labels);
            line(ui.text(labels,title,20,28,ui.FG,true));
            if(!catalog.home||!catalog.mods)line(ui.text(labels,catalog.profile.folder,13,21,ui.MUTED,false));
            LinearLayout source=ui.box(header,true,-2,48);ui.pad(source,10,0,4,0);
            ui.text(source,"Modrinth",14,48,ui.ACC,true).setLayoutParams(new LinearLayout.LayoutParams(-2,-1));
            ui.gap(source,3,0);ui.glyph(source,"down",ui.ACC,17);
            source.setBackground(ui.ripple(0,22));source.setTooltipText(get("sources14"));
            ui.press(source,get("sources14")+" · Modrinth",()->sources(source));
        });
        ui.onlinePage=this;ui.pad(body,16,0,16,24);
        LinearLayout head=ui.box(null,false,-1,-2);ui.pad(head,16,4,16,12);
        ui.modal.addView(head,ui.modal.indexOfChild(ui.content),new LinearLayout.LayoutParams(-1,-2));
        LinearLayout search=ui.box(head,true,-1,48);
        field=db.views.edit(search,get(catalog.mods?"online_search_mod":"online_search_pack"));
        field.setLayoutParams(new LinearLayout.LayoutParams(0,ui.u(48),1));
        field.setFilters(new InputFilter[]{new InputFilter.LengthFilter(128)});
        field.setText(initial);field.setSelection(field.length());
        field.setImeOptions(EditorInfo.IME_ACTION_SEARCH);
        field.setOnEditorActionListener((v,action,e)->{
            if(action==EditorInfo.IME_ACTION_SEARCH||action==EditorInfo.IME_ACTION_DONE||
               e!=null&&e.getKeyCode()==KeyEvent.KEYCODE_ENTER&&e.getAction()==KeyEvent.ACTION_DOWN){
                submit();return true;
            }
            return false;
        });
        ui.gap(search,8,0);
        TextView go=ui.text(search,get("msg_search").trim(),15,48,ui.ACC,true);
        go.setLayoutParams(new LinearLayout.LayoutParams(ui.u(72),ui.u(48)));
        go.setGravity(Gravity.CENTER);go.setBackground(ui.ripple(ui.TINT,20));
        ui.press(go,go.getText().toString(),this::submit);
        ui.pad(head,16,4,16,2);
        LinearLayout strip=ui.box(head,true,-1,48);
        ui.pad(strip,4,0,0,0);ui.glyph(strip,"tune",ui.MUTED,19);ui.gap(strip,4,0);
        HorizontalScrollView scroll=new HorizontalScrollView(ui);
        scroll.setHorizontalScrollBarEnabled(false);
        scroll.setHorizontalFadingEdgeEnabled(true);scroll.setFadingEdgeLength(ui.u(10));
        strip.addView(scroll,new LinearLayout.LayoutParams(0,-1,1));
        LinearLayout filters=ui.box(null,true,-2,48);scroll.addView(filters,-2,-1);
        gameButton=filter(filters,get("filter_mc"),catalog.home?this::versions:null);
        if(catalog.mods){
            View sep=new View(ui);sep.setBackgroundColor(ui.MUTED);sep.setAlpha(.35f);
            filters.addView(sep,ui.u(1),ui.u(14));
            loaderButton=filter(filters,get("online_switch_loader"),catalog.loaders.size()>1?()->switchLoader(loaderButton):null);
        }
        updateFilters();
        submit();
    }
    TextView filter(LinearLayout parent,String hint,Runnable action){
        LinearLayout control=ui.box(parent,true,-2,48);ui.pad(control,10,0,action==null?10:6,0);
        TextView button=ui.text(control,"",14,48,action==null?ui.MUTED:ui.ACC,action!=null);
        line(button);button.setLayoutParams(new LinearLayout.LayoutParams(-2,-1));
        if(action!=null){
            ui.gap(control,3,0);ui.glyph(control,"down",ui.ACC,17);
            control.setBackground(ui.ripple(0,20));control.setTooltipText(hint);ui.press(control,hint,action);
        }
        return button;
    }
    void updateFilters(){
        gameButton.setText("MC "+catalog.game);
        if(catalog.home)((View)gameButton.getParent()).setContentDescription(get("filter_mc")+" "+catalog.game);
        if(!catalog.mods)return;
        loaderButton.setText(catalog.labels.get(catalog.loaders.indexOf(catalog.loader)));
        if(catalog.loaders.size()>1)((View)loaderButton.getParent()).setContentDescription(get("online_switch_loader")+" "+loaderButton.getText());
    }
    void versions(){
        hideKeyboard();
        db.task(get("filter_mc"),job->{
            Set<String> versions=new LinkedHashSet<>();
            versions.add(catalog.game);
            try{
                List<GameStore.Entry> list;
                if(db.catalog!=null)list=db.catalog;
                else try{list=db.store.cached();}catch(Exception unavailable){list=db.store.online(job);}
                for(int i=0;i<2;i++)for(GameStore.Entry entry:list)if((entry.tab()==0)==(i==0))versions.add(entry.id);
            }catch(Exception offline){GameStore.check(job);}
            for(Profiles.Profile p:db.profiles.all.values())versions.add(p.base);
            for(VersionSpec s:VersionSpec.ALL)versions.add(s.id);
            return ()->selectVersion(new ArrayList<>(versions));
        });
    }
    void selectVersion(List<String> versions){
        LinearLayout wrap=ui.box(null,false,-1,-2);ui.pad(wrap,18,10,18,0);
        EditText input=db.views.edit(wrap,get("msg_search_versions_e_g_1_20"));
        ListView choices=new ListView(ui);
        ArrayAdapter<String> rows=new ArrayAdapter<>(ui,android.R.layout.simple_list_item_1,new ArrayList<>(versions)){
            @Override public View getView(int position,View convert,ViewGroup parent){
                TextView v=(TextView)super.getView(position,convert,parent);
                v.setTextColor(catalog.game.equals(getItem(position))?ui.ACC:ui.FG);return v;
            }
        };
        choices.setAdapter(rows);wrap.addView(choices,-1,ui.u(340));
        input.addTextChangedListener(new TextWatcher(){
            public void beforeTextChanged(CharSequence s,int start,int count,int after){}
            public void afterTextChanged(Editable s){}
            public void onTextChanged(CharSequence s,int start,int before,int count){
                String term=s.toString().trim().toLowerCase(Locale.ROOT);
                rows.setNotifyOnChange(false);rows.clear();
                for(String value:versions)if(value.toLowerCase(Locale.ROOT).contains(term))rows.add(value);
                rows.notifyDataSetChanged();choices.setSelection(0);
            }
        });
        choices.setOnItemClickListener((p,v,i,id)->{db.dismiss();changeGame(rows.getItem(i));});
        db.show(db.dialog(get("filter_mc")).setView(wrap)
            .setPositiveButton(get("msg_done"),(a,b)->changeGame(input.getText().toString().trim()))
            .setNegativeButton(get("msg_cancel"),null));
    }
    void changeGame(String game){
        if(game.isEmpty())return;
        try{GameStore.safe(game);}catch(IOException bad){db.toast(bad.getMessage());return;}
        catalog=new Modrinth(catalog.profile,catalog.mods,catalog.loader,game);updateFilters();submit();
    }
    static void line(TextView v){v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);}
    void switchLoader(View button){
        hideKeyboard();
        PopupMenu menu=new PopupMenu(ui,button,Gravity.END);
        Modrinth current=catalog;
        for(int i=0;i<current.loaders.size();i++){
            menu.getMenu().add(1,i+1,i,current.labels.get(i)).setCheckable(true)
                .setChecked(current.loader.equals(current.loaders.get(i)));
        }
        menu.getMenu().setGroupCheckable(1,true,true);
        menu.setOnMenuItemClickListener(item->{
            String loader=current.loaders.get(item.getItemId()-1);
            if(!loader.equals(current.loader)&&ui.onlinePage==this){
                catalog=new Modrinth(current.profile,true,loader,current.home?current.game:null);
                updateFilters();
                submit();
            }
            return true;
        });
        menu.show();
    }
    public void save(Bundle b){
        b.putString("onlineLoader",catalog.loader);
        b.putBoolean("onlineHome",catalog.home);b.putString("onlineGame",catalog.game);
        if(picking!=null)b.putString("onlinePicking",picking.project.id+"/"+picking.id);
        if(catalog.profile!=null)b.putString("contentId",catalog.profile.key);b.putBoolean("mods",catalog.mods);
        b.putString("contentUser",player);b.putInt("listY",db.listY);b.putString("query",query);
    }
    public static void restore(Home ui,Bundle b){
        if(!ui.playerId().equals(b.getString("contentUser")))return;
        ui.instances.listY=b.getInt("listY");
        if(b.getBoolean("onlineHome")){
            Profiles.Profile p=ui.instances.profile(b.getString("contentId"));
            if(p==null&&(!b.getBoolean("mods")||b.containsKey("contentId")))return;
            OnlinePage page=new OnlinePage(ui,new Modrinth(p,b.getBoolean("mods"),b.getString("onlineLoader",""),
                b.getString("onlineGame","1.20.1")),b.getString("query",""));
            page.restoredPicker=b.getString("onlinePicking");
            if(page.restoredPicker!=null&&p!=null)ModDestination.show(ui,p.folder);
            return;
        }
        open(ui,b.getString("contentId"),b.getBoolean("mods"),b.getString("query",""),b.getString("onlineLoader",""));
    }
    void hideKeyboard(){
        ((InputMethodManager)ui.getSystemService(Home.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(ui.root.getWindowToken(),0);
        field.clearFocus();
    }
    public void close(){if(picking!=null||restoredPicker!=null)ModDestination.show(ui,null);generation++;requests.shutdownNow();icons.shutdownNow();hideKeyboard();}
    public void back(){if(catalog.home){ui.close();return;}ContentPage.open(ui,catalog.profile.key,catalog.mods);}
    boolean active(int g){return generation==g&&ui.onlinePage==this&&!ui.isDestroyed()&&!ui.isFinishing();}
    void sources(View anchor){
        hideKeyboard();
        PopupMenu menu=new PopupMenu(ui,anchor,Gravity.END);
        menu.getMenu().add("Modrinth").setCheckable(true).setChecked(true);
        menu.setOnMenuItemClickListener(item->{submit();return true;});
        menu.show();
    }
    void submit(){
        hideKeyboard();generation++;
        if(pending!=null)pending.cancel(true);
        parents.clear();thumbnails.clear();query=field.getText().toString().trim();
        body.removeAllViews();results=null;shown.clear();ui.content.scrollTo(0,0);load(0);
    }
    void load(int offset){
        int g=generation;
        String term=query;
        Modrinth request=catalog;
        ProgressBar spinner=new ProgressBar(ui);body.addView(spinner,-1,ui.u(60));
        pending=requests.submit(()->{
            try{
                Modrinth.Results page=request.search(term,offset,()->generation!=g);
                ui.runOnUiThread(()->{
                    if(!active(g))return;
                    body.removeView(spinner);
                    for(Modrinth.Project p:page.items){
                        if(!shown.add(p.id))continue;
                        if(results==null)results=db.group(body);else db.divide(results);
                        project(results,p,g);
                    }
                    if(page.next>=0)more(get("msg_load_more"),page.next);
                    else if(shown.isEmpty())ui.text(body,get("online_none"),15,64,ui.MUTED,false).setGravity(Gravity.CENTER);
                });
            }catch(Exception problem){
                ui.runOnUiThread(()->{
                    if(!active(g))return;
                    body.removeView(spinner);more(get("online_error")+"\n"+get("msg_retry_258"),offset);
                });
            }
        });
    }
    void more(String label,int offset){
        TextView button=ui.text(body,label,15,60,ui.ACC,true);
        button.setGravity(Gravity.CENTER);button.setBackground(ui.ripple(0,16));
        ui.press(button,label,()->{body.removeView(button);load(offset);});
    }
    void project(LinearLayout group,Modrinth.Project p,int g){
        LinearLayout row=ui.box(group,true,-1,-2);ui.pad(row,12,11,10,11);
        row.setBackground(ui.ripple(0,20));
        icon(row,p,g);
        ui.gap(row,10,0);
        LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        TextView title=ui.text(labels,p.title,15,22,ui.FG,true);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        line(ui.text(labels,p.author,12,19,ui.ACC,false));
        TextView caption=ui.text(labels,p.summary,12,18,ui.MUTED,false);
        caption.setMaxLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);
        ui.gap(row,6,0);ui.glyph(row,"next",ui.MUTED,20);
        ui.press(row,p.title+" · "+p.author+" · "+p.summary,()->choose(p));
    }
    void icon(LinearLayout row,Modrinth.Project p,int g){
        FrameLayout image=new FrameLayout(ui);row.addView(image,ui.u(46),ui.u(46));
        image.setBackground(ui.bg(ui.TINT,12));image.setClipToOutline(true);
        Bitmap cached=thumbnails.get(p.id);
        if(cached!=null){setIcon(image,cached);return;}
        Glyph glyph=new Glyph(ui,catalog.mods?"mods":"cube",ui.ACC);
        image.addView(glyph,new FrameLayout.LayoutParams(ui.u(26),ui.u(26),Gravity.CENTER));
        if(p.icon.startsWith(Modrinth.CDN))icons.execute(()->{
            BooleanSupplier stop=()->generation!=g;
            if(stop.getAsBoolean())return;
            try(InputStream in=Sources.open(p.icon,false,stop)){
                ByteArrayOutputStream data=new ByteArrayOutputStream();
                Loaders.copy(in,data,1048576,stop);
                Bitmap bitmap=ContentPage.decode(data.toByteArray());
                if(bitmap!=null)ui.runOnUiThread(()->{
                    if(!active(g))return;
                    if(thumbnails.size()>=32)thumbnails.remove(thumbnails.keySet().iterator().next());
                    thumbnails.put(p.id,bitmap);setIcon(image,bitmap);
                });
            }catch(Exception ignored){/* Keep the built-in placeholder. */}
        });
    }
    void setIcon(FrameLayout frame,Bitmap bitmap){
        ImageView image=new ImageView(ui);image.setImageBitmap(bitmap);
        frame.removeAllViews();frame.addView(image,-1,-1);
    }
    LinearLayout heading(Modrinth.Project p,String name){
        LinearLayout row=ui.box(null,true,-1,-2);ui.pad(row,22,18,18,8);
        icon(row,p,generation);ui.gap(row,12,0);
        LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        TextView title=ui.text(labels,name,18,26,ui.FG,true);title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        ui.text(labels,catalog.filter(),13,22,ui.MUTED,false);
        return row;
    }
    AlertDialog.Builder dialog(Modrinth.Project p,String name){
        return new AlertDialog.Builder(ui).setCustomTitle(heading(p,name));
    }
    static void dependency(Home ui,Profiles.Profile profile,ModCheck.Info info,ModCheck.Need need){
        String preferred="";
        for(Loaders.Choice part:profile.parts)if(info.loaders.contains(part.k.modrinth())){preferred=part.k.modrinth();break;}
        Modrinth scope=new Modrinth(profile,true,preferred);
        OnlinePage page=new OnlinePage(ui,scope,need.name);
        page.dependency=need;
        if(!need.project.isEmpty()){
            ui.instances.task(get("dep_check"),job->{
                Modrinth.Project p=new Modrinth.Project(new org.json.JSONObject(
                    Sources.text(Modrinth.API+"project/"+need.project,4194304,job)));
                if(!need.project.equals(p.id))throw LocalContent.invalid();
                return ()->{if(ui.onlinePage==page)page.choose(p,need.pin,need.range);};
            });
        }
    }
    ModCheck.Need dependency;
    void choose(Modrinth.Project p){
        parents.clear();
        if(dependency!=null&&(dependency.project.equals(p.id)||dependency.project.isEmpty()&&query.equals(dependency.name)))
            choose(p,dependency.pin,dependency.range);
        else choose(p,"");
    }
    void choose(Modrinth.Project p,String pin){choose(p,pin,"");}
    void choose(Modrinth.Project p,String pin,String constraint){
        hideKeyboard();
        db.task(get("online_versions"),job->{
            List<Modrinth.Release> files=catalog.versions(p,job);
            Modrinth.prioritize(files,pin);
            return ()->{
                if(files.isEmpty()){
                    db.show(dialog(p,p.title).setMessage(get("online_empty"))
                        .setNegativeButton(get("msg_close"),(a,b)->resumeParent()).setOnCancelListener(a->resumeParent()));return;
                }
                ScrollView scroll=new ScrollView(ui);
                LinearLayout list=ui.box(null,false,-1,-2);scroll.addView(list,-1,-2);
                ui.pad(list,12,6,12,0);
                if(!pin.isEmpty())ui.pad(ui.text(list,get("dep_pin_hint"),13,36,ui.MUTED,false),12,4,12,6);
                if(!constraint.isEmpty()&&!constraint.equals("*"))ui.pad(ui.text(list,get("dep_constraint")+constraint,13,32,ui.ACC,true),12,4,12,6);
                for(Modrinth.Release r:files){
                    LinearLayout row=ui.box(list,false,-1,-2);ui.pad(row,12,9,12,9);
                    boolean pinned=pin.equals(r.id);
                    row.setBackground(ui.ripple(pinned?ui.TINT:0,16));
                    if(pinned)ui.text(row,get("dep_pinned"),12,19,ui.ACC,true);
                    TextView version=ui.text(row,r.number,15,23,ui.FG,true);
                    version.setMaxLines(3);version.setEllipsize(TextUtils.TruncateAt.END);
                    String detail=get("online_"+r.channel)+"  ·  "+r.date.substring(0,Math.min(10,r.date.length()))+"  ·  "+Modrinth.size(r.size);
                    ui.text(row,detail,13,22,ui.MUTED,false);
                    ui.press(row,(pinned?get("dep_pinned")+" · ":"")+r.number+" · "+detail,()->{
                        if(!pin.isEmpty()&&!pinned){
                            new AlertDialog.Builder(ui).setTitle(r.number).setMessage(get("dep_other"))
                                .setNegativeButton(get("msg_cancel"),null)
                                .setPositiveButton(get("dep_continue"),(a,b)->{db.dismiss();review(r);}).show();
                        }else{db.dismiss();review(r);}
                    });
                }
                db.show(dialog(p,p.title).setView(scroll).setOnCancelListener(a->resumeParent())
                    .setNegativeButton(get("msg_cancel"),(a,b)->resumeParent()));
            };
        });
    }
    void resumeParent(){
        if(!parents.isEmpty()&&ui.onlinePage==this)review(parents.pop());
    }
    void review(Modrinth.Release r){
        if(!catalog.mods){
            if(catalog.home)install(r,null);else confirm(r,Collections.emptyMap());
            return;
        }
        if(r.required.isEmpty()&&r.unresolved.isEmpty()){
            if(catalog.home)pick(r);else confirm(r,Collections.emptyMap());
            return;
        }
        db.task(get("dep_check"),job->{
            if(r.details.isEmpty())catalog.dependencies(r,job);
            Map<String,String> states=new LinkedHashMap<>();
            ModCheck local=null;
            if(catalog.profile!=null)try{local=ModCheck.scan(db.profiles,catalog.profile,player);}
            catch(Exception failure){GameStore.check(job);}
            for(String id:r.required){
                Modrinth.Project dep=r.details.get(id);
                String state=local==null||dep==null?"unknown":local.status(r,dep);
                if(local!=null&&dep!=null&&(state.equals("unknown")||state.equals("missing")))
                    state=verifyLocal(local,r,dep,state,job);
                states.put(id,state);
            }
            return ()->confirm(r,states);
        });
    }
    // Check imported/renamed archives against the dependency's published hashes.
    // No local filenames or hashes leave the device.
    String verifyLocal(ModCheck local,Modrinth.Release parent,Modrinth.Project dep,String fallback,Instances.Job job)throws Exception{
        if(local.mods.stream().noneMatch(info->info.origin==null))return fallback;
        try{
            List<Modrinth.Release> options=catalog.versions(dep,job);
            String pin=parent.pins.getOrDefault(dep.id,"");
            for(ModCheck.Info info:local.mods){
                File f=info.item.file;
                if(info.origin!=null)continue;
                for(Modrinth.Release version:options){
                    if(version.size!=f.length()||!pin.isEmpty()&&!pin.equals(version.id))continue;
                    GameStore.check(job);
                    if(version.hash.equalsIgnoreCase(Loaders.digest(f,"SHA-512"))){
                        GameStore.check(job);
                        LocalContent content=new LocalContent(db.profiles,catalog.profile,player,true);
                        if(version.required.isEmpty()&&version.unresolved.isEmpty())ModCheck.remember(content,version);
                        return info.item.disabled?"off":"ok";
                    }
                }
            }
        }catch(Exception ignored){GameStore.check(job);return "unknown";}
        return fallback;
    }
    void confirm(Modrinth.Release r,Map<String,String> states){
        ScrollView scroll=new ScrollView(ui);
        LinearLayout list=ui.box(null,false,-1,-2);scroll.addView(list,-1,-2);ui.pad(list,22,4,22,0);
        ui.text(list,r.filename+"  ·  "+Modrinth.size(r.size),14,34,ui.FG,false);
        if(catalog.profile!=null)ui.text(list,get(catalog.home?"dep_scope":"online_dest")+"  "+
            catalog.profile.folder+(catalog.mods?"/mods":"/resourcepacks"),13,38,ui.MUTED,false);
        if(!states.isEmpty())ui.text(list,get("dep_title"),14,38,ui.ACC,true);
        for(Map.Entry<String,String> entry:states.entrySet()){
            Modrinth.Project p=r.details.get(entry.getKey());
            String state=entry.getValue();
            LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,8,6,4,6);
            row.setBackground(ui.ripple(ui.CARD,16));
            if(p!=null){icon(row,p,generation);ui.gap(row,10,0);}
            LinearLayout label=ui.box(row,false,-1,-2);ui.weight(label);
            ui.text(label,p==null?get("dep_unknown"):p.title,15,24,ui.FG,true);
            ui.text(label,get("dep_"+state),13,21,state.equals("ok")?ui.ACC:ui.ERROR,false);
            if(p!=null){
                ui.glyph(row,"next",ui.MUTED,22);
                ui.press(row,p.title+" · "+get("dep_"+state),()->{
                    if(r.project.id.equals(p.id)||parents.stream().anyMatch(x->x.project.id.equals(p.id))){
                        db.toast(get("dep_cycle"));return;
                    }
                    parents.push(r);choose(p,r.pins.getOrDefault(p.id,""));
                });
            }
            ui.gap(list,0,6);
        }
        if(!catalog.home)ui.pad(ui.text(list,get(catalog.mods?"local_trust":"local_select"),13,32,ui.MUTED,false),0,8,0,0);
        db.show(dialog(r.project,r.project.title+" · "+r.number).setView(scroll)
            .setOnCancelListener(a->resumeParent()).setNegativeButton(get("msg_cancel"),(d,i)->resumeParent())
            .setPositiveButton(get(catalog.home?"choose_folder":"online_install"),(d,i)->{
                if(catalog.home)pick(r);else install(r,null);
            }));
    }
    void pick(Modrinth.Release r){
        picking=r;
        try{ui.startActivityForResult(ModDestination.picker(ui,catalog.profile==null?null:catalog.profile.folder),PICK);}
        catch(RuntimeException missing){
            picking=null;ModDestination.show(ui,null);
            if(catalog.profile!=null)destination(r,null);else db.toast(get("open_failed"));
        }
    }
    public void folderResult(int result,Intent data){
        Modrinth.Release r=picking;picking=null;
        String restored=restoredPicker;restoredPicker=null;
        ModDestination.show(ui,null);
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){resumeParent();return;}
        Uri uri=data.getData();
        if(!DocumentsContract.isTreeUri(uri)){db.toast(get("open_failed"));return;}
        if(r!=null){destination(r,uri);return;}
        if(restored==null||!restored.matches("[A-Za-z0-9]{1,32}/[A-Za-z0-9]{1,32}"))return;
        db.task(get("online_versions"),job->{
            String[] ids=restored.split("/");
            Modrinth.Project p=new Modrinth.Project(new org.json.JSONObject(Sources.text(Modrinth.API+"project/"+ids[0],4194304,job)));
            for(Modrinth.Release file:catalog.versions(p,job))if(file.id.equals(ids[1]))
                return ()->destination(file,uri);
            throw new IOException(get("online_empty"));
        });
    }
    void destination(Modrinth.Release r,Uri tree){
        boolean own=tree==null||ModDestination.internal(tree);
        if(own&&catalog.profile==null){db.toast(get("open_failed"));return;}
        if(own){warning(r,null,catalog.profile.folder+"/mods");return;}
        db.task(get("choose_folder"),job->{
            String name=ModDestination.label(ui,tree);
            return ()->warning(r,tree,name);
        });
    }
    void warning(Modrinth.Release r,Uri external,String folder){
        String text=r.filename+"\n"+get("online_dest")+"  "+folder+"\n\n"+get("manual_check");
        AlertDialog.Builder prompt=dialog(r.project,r.project.title).setMessage(text)
            .setNegativeButton(get("msg_cancel"),(d,i)->resumeParent())
            .setOnCancelListener(a->resumeParent())
            .setPositiveButton(get("online_install"),(d,i)->install(r,external));
        if(external!=null&&catalog.profile!=null)
            prompt.setNeutralButton(get("use_instance"),(d,i)->destination(r,null));
        db.show(prompt);
    }
    void install(Modrinth.Release r,Uri external){
        db.task(get("online_install"),job->{
            job.show(r.filename);
            try{
                if(external==null)catalog.install(db.profiles,player,r,job,job);
                else ModDestination.export(ui,external,r,job);
            }catch(IOException error){
                String message=ContentPage.message(error);
                if(!message.startsWith(get("online_duplicate"))&&!message.startsWith(get("local_duplicate")))throw error;
                return ()->db.show(db.dialog(get("msg_installed")).setMessage(message)
                    .setPositiveButton(get("msg_close"),(a,b)->resumeParent()).setOnCancelListener(a->resumeParent()));
            }
            return ()->{
                db.toast(catalog.home&&!catalog.mods?get("pack_check"):get("msg_installed_261")+r.project.title);
                if(!parents.isEmpty())resumeParent();else if(!catalog.home)back();
            };
        });
    }
}
