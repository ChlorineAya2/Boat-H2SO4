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
    String pickerWorld;
    ModDestination.Bookmark bookmark;
    TextView gameButton,loaderButton,sortButton;
    boolean updated;
    final ResourceTranslations translations;
    ResourceTranslations.Query resolved;
    final ExecutorService language=Executors.newFixedThreadPool(4);
    public static void resources(Home ui){
        Instances db=ui.instances;
        LinearLayout body=ui.box(null,false,-1,-2);ui.pad(body,14,12,14,2);
        LinearLayout cards=db.group(body);
        String[] icons={"mods","cube","data"},titles={"online_mods","online_packs","online_data"};
        String[] notes={"hub_mod_note","hub_pack_note","hub_data_note"};
        for(int i=0;i<icons.length;i++){
            int index=i;
            if(i>0)db.divide(cards);
            db.entry(cards,icons[i],get(titles[i]),get(notes[i]),null,()->{
                db.dismiss();
                Profiles.Profile p=db.profile(ui.selected);
                String game=p==null?"1.20.1":p.base;
                if(index!=2){new OnlinePage(ui,new Modrinth(p,index==0,"",game),"");return;}
                if(p!=null&&!DataPacks.supported(game)){
                    db.show(db.dialog(get("online_data")).setMessage("MC "+game+"\n\n"+get("data_unsupported"))
                        .setNegativeButton(get("msg_cancel"),null)
                        .setPositiveButton(get("msg_ok"),(a,b)->new OnlinePage(ui,Modrinth.data(p,"1.20.1",null),"")));
                }else new OnlinePage(ui,Modrinth.data(p,game,null),"");
            });
        }
        db.show(db.dialog(get("resource_hub")).setView(org.mcpel.launcher.h2so4.app.DialogScroll.wrap(body))
            .setNegativeButton(get("msg_cancel"),null));
    }
    static void data(Home ui,Profiles.Profile p,String world){
        if(DataPacks.supported(p.base))new OnlinePage(ui,Modrinth.data(p,null,world),"");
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
        open(ui,key,mods,query,loader,false);
    }
    static void open(Home ui,String key,boolean mods,String query,String loader,boolean updated){
        Profiles.Profile p=ui.instances.profile(key);
        if(p==null){ui.instances.manage();return;}
        if(mods&&!p.supportsMods()){
            ui.instances.detail(key,ui.instances.listY);
            ui.instances.offerModLoader(key);return;
        }
        new OnlinePage(ui,new Modrinth(p,mods,loader),query,updated);
    }
    OnlinePage(Home ui,Modrinth catalog,String initial){
        this(ui,catalog,initial,false);
    }
    OnlinePage(Home ui,Modrinth catalog,String initial,boolean updated){
        this.updated=updated;
        translations=new ResourceTranslations(ui.getCacheDir(),get("ui_language14").startsWith("zh"));
        this.ui=ui;db=ui.instances;this.catalog=catalog;player=ui.playerId();
        String title=get(catalog.mods?"online_mods":catalog.data?"online_data":"online_packs");
        body=ui.open(PAGE,title,header->{
            LinearLayout labels=ui.box(header,false,-1,-2);ui.weight(labels);
            line(ui.text(labels,title,20,28,ui.FG,true));
            if(catalog.profile!=null&&(!catalog.home||!catalog.mods))
                line(ui.text(labels,catalog.profile.folder+(catalog.world==null?"":" / "+catalog.world),13,21,ui.MUTED,false));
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
        field=db.views.edit(search,get(catalog.mods?"online_search_mod":catalog.data?"data_search":"online_search_pack"));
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
        sortButton=filter(strip,get("resource_sort"),()->{
            hideKeyboard();
            org.mcpel.launcher.h2so4.app.BoatDialogs.choices(sortButton,
                Arrays.asList(get("resource_hot"),get("resource_updated")),this.updated?1:0,n->{
                    this.updated=n==1;updateFilters();submit();
                });
        });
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
        sortButton.setText(get(updated?"resource_updated":"resource_hot"));
        ((View)sortButton.getParent()).setContentDescription(get("resource_sort")+" · "+sortButton.getText());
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
            if(catalog.data)versions.removeIf(v->!DataPacks.supported(v));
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
        choices.setAdapter(rows);wrap.addView(choices,new LinearLayout.LayoutParams(-1,ui.u(340),1));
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
        if(catalog.data&&!DataPacks.supported(game)){
            db.show(db.dialog(get("online_data")).setMessage(get("data_filter_hint")).setPositiveButton(get("msg_ok"),null));return;
        }
        catalog=catalog.data?Modrinth.data(catalog.profile,game,null):new Modrinth(catalog.profile,catalog.mods,catalog.loader,game);
        updateFilters();submit();
    }
    static void line(TextView v){v.setSingleLine();v.setEllipsize(TextUtils.TruncateAt.END);}
    void switchLoader(View button){
        hideKeyboard();
        Modrinth current=catalog;
        org.mcpel.launcher.h2so4.app.BoatDialogs.choices(button,current.labels,current.loaders.indexOf(current.loader),n->{
            String loader=current.loaders.get(n);
            if(!loader.equals(current.loader)&&ui.onlinePage==this){
                catalog=new Modrinth(current.profile,true,loader,current.home?current.game:null);
                updateFilters();
                submit();
            }
        });
    }
    public void save(Bundle b){
        b.putBoolean("onlineData",catalog.data);b.putString("onlineWorld",catalog.world);
        b.putBoolean("onlineUpdated",updated);
        b.putString("onlineLoader",catalog.loader);
        b.putBoolean("onlineHome",catalog.home);b.putString("onlineGame",catalog.game);
        if(picking!=null||restoredPicker!=null){
            b.putString("onlinePicking",picking==null?restoredPicker:picking.project.id+"/"+picking.id);
            b.putString("pickerWorld",pickerWorld);
            if(bookmark!=null)b.putString("pickerId",bookmark.id);
        }
        if(catalog.profile!=null)b.putString("contentId",catalog.profile.key);b.putBoolean("mods",catalog.mods);
        b.putString("contentUser",player);b.putInt("listY",db.listY);b.putString("query",query);
    }
    public static void restore(Home ui,Bundle b){
        if(!ui.playerId().equals(b.getString("contentUser")))return;
        ui.instances.listY=b.getInt("listY");
        if(b.getBoolean("onlineData")){
            Profiles.Profile p=ui.instances.profile(b.getString("contentId"));
            boolean home=b.getBoolean("onlineHome");
            if(p==null&&(!home||b.containsKey("contentId"))||!home&&!DataPacks.supported(p.base))return;
            OnlinePage page=new OnlinePage(ui,Modrinth.data(p,home?b.getString("onlineGame","1.20.1"):null,b.getString("onlineWorld")),
                b.getString("query",""),b.getBoolean("onlineUpdated"));
            page.restorePicker(b);return;
        }
        if(b.getBoolean("onlineHome")){
            Profiles.Profile p=ui.instances.profile(b.getString("contentId"));
            if(p==null&&b.containsKey("contentId"))return;
            OnlinePage page=new OnlinePage(ui,new Modrinth(p,b.getBoolean("mods"),b.getString("onlineLoader",""),
                b.getString("onlineGame","1.20.1")),b.getString("query",""),b.getBoolean("onlineUpdated"));
            page.restorePicker(b);
            return;
        }
        open(ui,b.getString("contentId"),b.getBoolean("mods"),b.getString("query",""),b.getString("onlineLoader",""),b.getBoolean("onlineUpdated"));
    }
    void restorePicker(Bundle b){
        restoredPicker=b.getString("onlinePicking");
        if(restoredPicker==null)return;
        pickerWorld=b.getString("pickerWorld");
        if(b.containsKey("pickerId"))bookmark=ModDestination.bookmark(catalog,pickerWorld,b.getString("pickerId"));
        ModDestination.show(ui,bookmark);
    }
    void hideKeyboard(){
        ((InputMethodManager)ui.getSystemService(Home.INPUT_METHOD_SERVICE)).hideSoftInputFromWindow(ui.root.getWindowToken(),0);
        field.clearFocus();
    }
    public void close(){if(picking!=null||restoredPicker!=null)ModDestination.show(ui,null);generation++;requests.shutdownNow();icons.shutdownNow();language.shutdownNow();hideKeyboard();}
    public void back(){
        if(catalog.home){ui.close();return;}
        if(catalog.data)ContentPage.data(ui,catalog.profile.key,catalog.world);
        else ContentPage.open(ui,catalog.profile.key,catalog.mods);
    }
    boolean active(int g){return generation==g&&ui.onlinePage==this&&!ui.isDestroyed()&&!ui.isFinishing();}
    void sources(View anchor){
        hideKeyboard();
        org.mcpel.launcher.h2so4.app.BoatDialogs.choices(anchor,Collections.singletonList("Modrinth"),0,n->submit());
    }
    void submit(){
        hideKeyboard();generation++;
        if(pending!=null)pending.cancel(true);
        parents.clear();thumbnails.clear();query=field.getText().toString().trim();resolved=null;
        body.removeAllViews();results=null;shown.clear();ui.content.scrollTo(0,0);load(0);
    }
    // 每次刷新都更新请求序号。旧搜索即使较晚返回，也不能把结果追加到新的筛选列表。
    void load(int offset){
        int g=generation;
        String term=query;
        boolean recent=updated;
        ResourceTranslations.Query previous=resolved;
        Modrinth request=catalog;
        ProgressBar spinner=new ProgressBar(ui);body.addView(spinner,-1,ui.u(60));
        pending=requests.submit(()->{
            try{
                BooleanSupplier stop=()->generation!=g;
                ResourceTranslations.Query q=previous!=null?previous:translations.resolve(term,request.type,stop);
                Modrinth.Results page=request.search(q,offset,recent,stop);
                ui.runOnUiThread(()->{
                    if(!active(g))return;
                    resolved=q;
                    body.removeView(spinner);
                    Map<String,TextView> captions=new HashMap<>();
                    for(Modrinth.Project p:page.items){
                        if(!shown.add(p.id))continue;
                        if(translations.chinese)p.zh=q.names.getOrDefault(p.id,"");
                        if(results==null)results=db.group(body);else db.divide(results);
                        captions.put(p.id,project(results,p,g));
                    }
                    if(translations.chinese&&!captions.isEmpty())requests.execute(()->{
                        Map<String,String> descriptions=translations.descriptions(page.items,stop);
                        ui.runOnUiThread(()->{
                            if(!active(g))return;
                            descriptions.forEach((id,value)->{if(captions.containsKey(id))captions.get(id).setText(value);});
                        });
                    });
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
    TextView original(LinearLayout labels,Modrinth.Project p){
        TextView note=ui.text(labels,p.title,12,18,ui.MUTED,false);
        note.setMaxLines(2);note.setEllipsize(TextUtils.TruncateAt.END);note.setTooltipText(p.title);
        note.setVisibility(p.display().equals(p.title)?View.GONE:View.VISIBLE);
        return note;
    }
    TextView project(LinearLayout group,Modrinth.Project p,int g){
        LinearLayout row=ui.box(group,true,-1,-2);ui.pad(row,12,11,10,11);
        row.setBackground(ui.ripple(0,20));
        icon(row,p,g);
        ui.gap(row,10,0);
        LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        TextView title=ui.text(labels,p.display(),15,22,ui.FG,true);
        title.setMaxLines(2);title.setEllipsize(TextUtils.TruncateAt.END);
        TextView note=original(labels,p);
        line(ui.text(labels,p.author,12,19,ui.ACC,false));
        TextView caption=ui.text(labels,p.summary,12,18,ui.MUTED,false);
        caption.setMaxLines(2);caption.setEllipsize(TextUtils.TruncateAt.END);
        ui.gap(row,6,0);ui.glyph(row,"next",ui.MUTED,20);
        ui.press(row,p.display()+" · "+p.author+" · "+p.summary,()->choose(p));
        String type=catalog.type;
        if(translations.chinese&&p.zh.isEmpty())language.execute(()->{
            translations.localize(p,type,()->generation!=g);
            ui.runOnUiThread(()->{
                if(!active(g)||p.display().equals(p.title))return;
                title.setText(p.display());note.setVisibility(View.VISIBLE);
                row.setContentDescription(p.display()+" · "+p.title+" · "+p.author+" · "+caption.getText());
            });
        });
        return caption;
    }
    void icon(LinearLayout row,Modrinth.Project p,int g){
        FrameLayout image=new FrameLayout(ui);row.addView(image,ui.u(46),ui.u(46));
        image.setBackground(ui.bg(ui.TINT,12));image.setClipToOutline(true);
        Bitmap cached=thumbnails.get(p.id);
        if(cached!=null){setIcon(image,cached);return;}
        Glyph glyph=new Glyph(ui,catalog.mods?"mods":catalog.data?"data":"cube",ui.ACC);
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
    LinearLayout heading(Modrinth.Project p,String suffix){
        LinearLayout row=ui.box(null,true,-1,-2);ui.pad(row,22,18,18,8);
        icon(row,p,generation);ui.gap(row,12,0);
        LinearLayout labels=ui.box(row,false,-1,-2);ui.weight(labels);
        TextView title=ui.text(labels,p.display()+suffix,18,26,ui.FG,true);title.setMaxLines(3);
        title.setEllipsize(TextUtils.TruncateAt.END);
        original(labels,p);
        ui.text(labels,catalog.filter(),13,22,ui.MUTED,false);
        return row;
    }
    AlertDialog.Builder dialog(Modrinth.Project p,String suffix){
        return org.mcpel.launcher.h2so4.app.BoatDialogs.builder(ui).setCustomTitle(heading(p,suffix));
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
            translations.localize(p,catalog.type,job);
            List<Modrinth.Release> files=catalog.versions(p,job);
            Modrinth.prioritize(files,pin);
            return ()->{
                if(files.isEmpty()){
                    db.show(dialog(p,"").setMessage(get("online_empty"))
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
                            org.mcpel.launcher.h2so4.app.BoatDialogs.builder(ui).setTitle(r.number).setMessage(get("dep_other"))
                                .setNegativeButton(get("msg_cancel"),null)
                                .setPositiveButton(get("dep_continue"),(a,b)->{db.dismiss();review(r);}).show();
                        }else{db.dismiss();review(r);}
                    });
                }
                db.show(dialog(p,"").setView(scroll).setOnCancelListener(a->resumeParent())
                    .setNegativeButton(get("msg_cancel"),(a,b)->resumeParent()));
            };
        });
    }
    void resumeParent(){
        if(!parents.isEmpty()&&ui.onlinePage==this)review(parents.pop());
    }
    void review(Modrinth.Release r){
        if(catalog.data){dataDestination(r);return;}
        if(!catalog.mods){
            confirm(r,Collections.emptyMap());
            return;
        }
        if(r.required.isEmpty()&&r.unresolved.isEmpty()){
            confirm(r,Collections.emptyMap());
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
    // 此处仅在本机比对前置版本。资源管理页的译名匹配独立处理。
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
        ui.text(list,r.installName+"  ·  "+Modrinth.size(r.size),14,34,ui.FG,false);
        if(catalog.profile!=null)ui.text(list,get(!catalog.home?"online_dest":catalog.mods?"dep_scope":"default_location")+"  "+
            catalog.profile.folder+(catalog.mods?"/mods":"/resourcepacks"),13,38,ui.MUTED,false);
        if(!states.isEmpty())ui.text(list,get("dep_title"),14,38,ui.ACC,true);
        for(Map.Entry<String,String> entry:states.entrySet()){
            Modrinth.Project p=r.details.get(entry.getKey());
            String state=entry.getValue();
            LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,8,6,4,6);
            row.setBackground(ui.ripple(ui.CARD,16));
            if(p!=null){icon(row,p,generation);ui.gap(row,10,0);}
            LinearLayout label=ui.box(row,false,-1,-2);ui.weight(label);
            TextView depName=ui.text(label,p==null?get("dep_unknown"):p.display(),15,24,ui.FG,true);
            if(p!=null&&translations.chinese){
                TextView note=original(label,p);int g=generation;
                language.execute(()->{
                    translations.localize(p,"mod",()->generation!=g);
                    ui.runOnUiThread(()->{
                        if(!active(g)||p.display().equals(p.title))return;
                        depName.setText(p.display());note.setVisibility(View.VISIBLE);
                    });
                });
            }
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
        db.show(dialog(r.project," · "+r.number).setView(scroll)
            .setOnCancelListener(a->resumeParent()).setNegativeButton(get("msg_cancel"),(d,i)->resumeParent())
            .setPositiveButton(get(catalog.home?(states.values().stream().anyMatch(s->!"ok".equals(s))?"dep_ignore":"choose_folder"):"online_install"),(d,i)->{
                if(catalog.home)pick(r);else install(r,null);
            }));
    }
    // 通用下载必须由玩家选目录。数据包先确认世界，再定位到该世界的 datapacks。
    void pick(Modrinth.Release r){pick(r,null);}
    void pick(Modrinth.Release r,String world){
        picking=r;pickerWorld=world;
        bookmark=ModDestination.bookmark(catalog,world,"boat-"+UUID.randomUUID());
        try{ui.startActivityForResult(ModDestination.picker(ui,bookmark),PICK);}
        catch(RuntimeException missing){
            picking=null;bookmark=null;pickerWorld=null;ModDestination.show(ui,null);
            db.toast(get("open_failed"));
        }
    }
    public void folderResult(int result,Intent data){
        Modrinth.Release r=picking;picking=null;
        String restored=restoredPicker;restoredPicker=null;
        String world=pickerWorld;pickerWorld=null;
        ModDestination.Bookmark target=bookmark;bookmark=null;
        ModDestination.show(ui,null);
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null){resumeParent();return;}
        Uri uri=data.getData();
        if(!DocumentsContract.isTreeUri(uri)){db.toast(get("open_failed"));return;}
        if(ModDestination.AUTH.equals(uri.getAuthority())&&(target==null||!target.matches(uri))){
            db.toast(get("open_failed"));return;
        }
        if(r!=null){destination(r,uri,target,world);return;}
        if(restored==null||!restored.matches("[A-Za-z0-9]{1,32}/[A-Za-z0-9]{1,32}"))return;
        db.task(get("online_versions"),job->{
            String[] ids=restored.split("/");
            Modrinth.Project p=new Modrinth.Project(new org.json.JSONObject(Sources.text(Modrinth.API+"project/"+ids[0],4194304,job)));
            translations.localize(p,catalog.type,job);
            for(Modrinth.Release file:catalog.versions(p,job))if(file.id.equals(ids[1]))
                return ()->destination(file,uri,target,world);
            throw new IOException(get("online_empty"));
        });
    }
    void destination(Modrinth.Release r,Uri tree,ModDestination.Bookmark target,String world){
        boolean own=target!=null&&target.matches(tree);
        if(!catalog.mods&&!catalog.data){install(r,own?null:tree);return;}
        if(own){
            if(catalog.data)confirmData(r,world);
            else warning(r,null,target.label);
            return;
        }
        db.task(get("choose_folder"),job->{
            String name=ModDestination.label(ui,tree);
            return ()->warning(r,tree,name);
        });
    }
    void warning(Modrinth.Release r,Uri external,String folder){
        String text=r.installName+"\n"+get("online_dest")+"  "+folder+"\n\n"+get(catalog.data?"data_export_note":"manual_check");
        AlertDialog.Builder prompt=dialog(r.project,"").setMessage(text)
            .setNegativeButton(get("msg_cancel"),(d,i)->resumeParent())
            .setOnCancelListener(a->resumeParent())
            .setPositiveButton(get("online_install"),(d,i)->install(r,external));
        db.show(prompt);
    }
    // 通用下载可另存 ZIP。实例入口固定版本，选择目标世界后才允许写入 datapacks。
    void dataDestination(Modrinth.Release r){
        Profiles.Profile p=catalog.profile;
        if(p==null||!DataPacks.supported(p.base)||!catalog.game.equals(p.base)){
            db.show(dialog(r.project,"").setMessage(get(p==null?"data_no_world":!DataPacks.supported(p.base)?"data_unsupported":"data_mismatch"))
                .setNegativeButton(get("msg_cancel"),null).setPositiveButton(get("data_elsewhere"),(d,i)->pick(r)));return;
        }
        if(catalog.world!=null){confirmData(r,catalog.world);return;}
        db.task(get("data_choose"),job->{
            List<WorldStore.Entry> worlds=new WorldStore(db.profiles,p,player).list(false);
            worlds.removeIf(e->e.data==null);
            return ()->{
                AlertDialog.Builder prompt=db.dialog(get("data_choose")).setNegativeButton(get("msg_cancel"),null);
                prompt.setNeutralButton(get("data_elsewhere"),(d,i)->pick(r));
                if(worlds.isEmpty())prompt.setMessage(get("data_no_world"));
                else{
                    LinearLayout list=ui.box(null,false,-1,-2);ui.pad(list,14,4,14,4);
                    int g=generation;
                    WorldRow.choices(ui,list,worlds,0,icons,()->active(g),folder->{
                        db.dismiss();
                        if(catalog.home)pick(r,folder);else confirmData(r,folder);
                    });
                    prompt.setView(org.mcpel.launcher.h2so4.app.DialogScroll.wrap(list));
                }
                db.show(prompt);
            };
        });
    }
    void confirmData(Modrinth.Release r,String world){
        String path=catalog.profile.folder+"/saves/"+world+"/datapacks";
        AlertDialog.Builder prompt=dialog(r.project,"").setMessage(r.installName+"\n"+path+"\n\n"+get("data_hint"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("online_install"),(d,i)->install(r,null,world));
        db.show(prompt);
    }
    void install(Modrinth.Release r,Uri external){install(r,external,null);}
    void install(Modrinth.Release r,Uri external,String world){
        db.task(get("online_install"),job->{
            job.show(r.installName);
            try{
                // 写入实例时走本地安装流程。玩家在系统文件管理器选了其他目录时，按所选位置导出。
                if(external==null)catalog.install(db.profiles,player,r,job,job,()->Sources.open(r.url,false,job),world);
                else ModDestination.export(ui,external,r,job);
            }catch(IOException error){
                String message=ContentPage.message(error);
                if(!message.startsWith(get("online_duplicate"))&&!message.startsWith(get("local_duplicate")))throw error;
                return ()->db.show(db.dialog(get("msg_installed")).setMessage(message)
                    .setPositiveButton(get("msg_close"),(a,b)->resumeParent()).setOnCancelListener(a->resumeParent()));
            }
            return ()->{
                if(catalog.data){
                    db.toast(external!=null?get("data_saved"):get("msg_installed_261")+r.project.display());
                    if(!catalog.home&&world!=null)ContentPage.data(ui,catalog.profile.key,world);
                    return;
                }
                db.toast(catalog.home&&!catalog.mods?get(external==null?"pack_check":"pack_saved"):get("msg_installed_261")+r.project.display());
                if(!parents.isEmpty())resumeParent();else if(!catalog.home)back();
            };
        });
    }
}
