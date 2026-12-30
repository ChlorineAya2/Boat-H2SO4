package org.mcpel.launcher.h2so4;

import android.app.*;
import android.content.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import android.text.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;
import static org.mcpel.launcher.h2so4.Loaders.*;
import static org.mcpel.launcher.h2so4.Loaders.Kind.*;

final class InstallPage {
    final Instances o;final Home ui;final InstanceViews views;
    final GameStore.Entry e;final Profiles.Profile old;final Loaders net;
    final EnumMap<Kind,List<Choice>> rows=new EnumMap<>(Kind.class);
    final EnumMap<Kind,Choice> picked=new EnumMap<>(Kind.class);
    final Set<Kind> failed=EnumSet.noneOf(Kind.class),pending=EnumSet.noneOf(Kind.class);
    final ExecutorService pool=Executors.newFixedThreadPool(5);
    volatile boolean closed;
    EditText folder;TextView hint,submit,preview;LinearLayout components;
    InstallPage(Instances owner,GameStore.Entry entry,Profiles.Profile original){
        o=owner;ui=o.ui;views=o.views;e=entry;old=original;net=new Loaders(o.store.root);
        if(old!=null&&old.base.equals(e.id))for(Choice c:o.visibleParts(old))picked.put(c.k,c);
    }
    void close(){closed=true;pool.shutdownNow();}
    void start(){
        LinearLayout list=ui.open(9,old==null?Language.get("msg_create_instance"):Language.get("msg_change_version_and_loaders"));
        ui.pad(list,18,4,18,20);
        LinearLayout title=ui.box(list,true,-1,-2);ui.pad(title,6,8,6,8);
        views.icon(title,InstanceViews.gameIcon(e.type),42);
        LinearLayout info=ui.box(title,false,-1,-2);ui.weight(info);
        ui.text(info,"Minecraft "+e.id,21,31,ui.FG,true);
        preview=ui.text(info,"",13,23,ui.MUTED,false);
        TextView change=ui.text(title,Language.get("msg_change"),14,48,ui.ACC,true);change.setGravity(Gravity.CENTER);
        change.setLayoutParams(new LinearLayout.LayoutParams(ui.u(60),-2));change.setBackground(ui.ripple(0,22));
        ui.press(change,Language.get("msg_change_game_version"),o::showCatalog);
        if(old==null){
            ui.text(list,Language.get("msg_instance_folder_name"),14,36,ui.FG,true);folder=views.edit(list,Language.get("msg_leave_blank_to_name_automatically"));
            folder.addTextChangedListener(new TextWatcher(){
                public void afterTextChanged(Editable x){validate();}
                public void onTextChanged(CharSequence s,int a,int b,int c){}
                public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            });
        }else ui.text(list,Language.get("msg_keep_folder")+old.folder,14,36,ui.FG,true);
        hint=ui.text(list,"",13,33,ui.MUTED,false);
        LinearLayout head=ui.box(list,true,-1,-2);
        ui.weight(ui.text(head,Language.get("msg_mod_loaders"),17,52,ui.FG,true));
        TextView jar=ui.text(head,Language.get("msg_import_jar"),14,46,ui.ACC,true);
        jar.setGravity(Gravity.CENTER);jar.setLayoutParams(new LinearLayout.LayoutParams(ui.u(98),-2));
        jar.setBackground(ui.ripple(ui.TINT,24));ui.press(jar,Language.get("msg_import_loader_jar"),()->{
            Intent file=DocumentTypes.jar();
            try{ui.startActivityForResult(file,71);}catch(Exception ex){o.toast(Language.get("msg_file_picker_unavailable"));}
        });
        ui.pad(ui.text(list,Language.get("msg_leave_loaders_empty_for_vanilla_tap_the"),13,42,ui.MUTED,false),0,6,0,10);
        components=ui.box(list,false,-1,-2);
        LinearLayout bar=ui.box(ui.modal,false,-1,-2);ui.pad(bar,18,8,18,14);
        submit=ui.text(bar,"",16,54,ui.ON_ACC,true);submit.setGravity(Gravity.CENTER);
        submit.setBackground(ui.ripple(ui.ACC,28));submit.setOnClickListener(v->confirm());
        for(Kind k:Kind.values())if(k!=API||picked.containsKey(FABRIC))load(k);
        render();
    }
    void load(Kind k){
        if(closed||!pending.add(k))return;
        failed.remove(k);rows.remove(k);
        pool.execute(()->{
            List<Choice> result=null;
            try{result=net.list(k,e.id,()->closed);}
            catch(Exception ex){android.util.Log.w("CraftLoader",k+" "+ex.getClass().getSimpleName());}
            List<Choice> data=result;
            ui.runOnUiThread(()->{
                if(closed)return;
                pending.remove(k);if(data==null)failed.add(k);else rows.put(k,data);
                render();
            });
        });
    }
    String input(){return folder==null?old.folder:folder.getText().toString().trim();}
    String issue(){
        String problem=conflict(e.id,picked.values());if(problem!=null)return problem;
        try{if(old==null)o.profiles.available(input(),label(e.id,picked.values()));}
        catch(Exception ex){return ex.getMessage();}
        return null;
    }
    void validate(){
        String why=issue();boolean ok=why==null;
        String name=label(e.id,picked.values());
        preview.setText(picked.isEmpty()?Language.get("msg_vanilla_199"):name);
        String tip=Language.get("msg_changes_apply_after_confirmation_back_up_your");
        if(ok&&old==null)try{tip=input().isEmpty()?Language.get("msg_automatic_201")+o.profiles.available("",name):Language.get("msg_a_separate_game_folder_will_be_created");}catch(IOException ignored){}
        String risk=warning(e.id,picked.values());
        hint.setText(ok?(risk==null?tip:risk+"\n"+tip):why);hint.setTextColor(ok&&risk==null?ui.MUTED:ui.ERROR);
        submit.setEnabled(ok);submit.setAlpha(ok?1f:.45f);
        submit.setText(old!=null?Language.get("msg_apply_changes"):picked.isEmpty()?Language.get("msg_install_vanilla"):Language.get("msg_install_instance"));
    }
    void render(){
        if(closed)return;
        validate();components.removeAllViews();
        LinearLayout group=null;
        List<Kind> rest=new ArrayList<>();
        List<Kind> order=new ArrayList<>(Arrays.asList(Kind.values()));order.remove(API);if(picked.containsKey(FABRIC))order.add(order.indexOf(FABRIC)+1,API);
        for(Kind k:order){
            List<Choice> list=rows.get(k);Choice selected=picked.get(k);
            if(selected==null&&(list==null||list.isEmpty())&&k!=API){rest.add(k);continue;}
            if(group==null)group=o.group(components);else o.divide(group);
            LinearLayout row=ui.box(group,true,-1,-2);ui.pad(row,k==API?28:14,8,6,8);
            views.icon(row,k.icon(),k==API?24:30);
            LinearLayout body=ui.box(row,false,-1,-2);ui.weight(body);
            ui.text(body,k.title+(k==API?Language.get("msg_optional"):""),16,24,ui.FG,true);
            String status=list==null?(failed.contains(k)?Language.get("msg_tap_to_retry"):Language.get("msg_checking")):list.isEmpty()?Language.get("msg_unavailable_for_this_version"):list.size()+Language.get("msg_versions");
            boolean mod=asMod(k,picked.values());
            if(list!=null&&!list.isEmpty()&&selected==null){
                if((k==OPTI&&picked.containsKey(FORGE))||(k==FORGE&&picked.containsKey(OPTI))){
                    int count=0;
                    for(Choice c:list)if(conflict(e.id,with(c).values())==null)count++;
                    status=count+Language.get("compatible_versions");
                }
                if(mod)status+=Language.get("msg_mod");
            }
            ui.text(body,selected==null?status:selected.ver+(mod?Language.get("msg_mod"):""),13,22,selected==null?ui.MUTED:ui.ACC,selected!=null);
            row.setBackground(ui.ripple(0,18));row.setOnClickListener(v->{if(failed.contains(k)){load(k);render();}else if(list!=null&&!list.isEmpty())picker(k);});
            if(selected!=null){
                Glyph x=ui.glyph(row,"close",ui.ACC,46);x.setBackground(ui.ripple(0,23));ui.press(x,Language.get("msg_remove")+k.title,()->clear(k));
            }else if(list!=null&&!list.isEmpty()){ui.glyph(row,"next",ui.MUTED,20);ui.gap(row,12,0);}
        }
        if(!rest.isEmpty()){
            ui.text(components,Language.get("msg_other_loaders"),13,40,ui.MUTED,true);
            for(Kind k:rest){
                LinearLayout row=ui.box(components,true,-1,-2);ui.pad(row,6,0,6,0);views.icon(row,k.icon(),20);
                ui.weight(ui.text(row,k.title,13,failed.contains(k)?46:34,ui.MUTED,false));
                TextView status=ui.text(row,pending.contains(k)?Language.get("msg_checking_215"):failed.contains(k)?Language.get("msg_failed_retry"):Language.get("msg_no_versions_available"),12,32,failed.contains(k)?ui.ACC:ui.MUTED,false);
                status.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
                if(failed.contains(k)){row.setBackground(ui.ripple(0,16));ui.press(row,Language.get("msg_retry")+k.title,()->{load(k);render();});}
            }
        }
    }
    void clear(Kind k){
        picked.remove(k);if(k==FABRIC)picked.remove(API);render();
    }
    EnumMap<Kind,Choice> with(Choice c){
        EnumMap<Kind,Choice> trial=new EnumMap<>(picked);trial.put(c.k,c);return trial;
    }
    void pick(Choice c){
        EnumMap<Kind,Choice> trial=with(c);
        String why=conflict(e.id,trial.values());
        String risk=warning(e.id,trial.values());
        if(why!=null){o.toast(why);return;}
        if(risk!=null)o.toast(risk);
        picked.put(c.k,c);o.dismiss();
        if(c.k==FABRIC&&!rows.containsKey(API))load(API);
        render();
    }
    void picker(Kind k){
        LinearLayout body=ui.box(null,false,-1,-2);ui.pad(body,12,8,12,0);
        EditText search=views.edit(body,Language.get("msg_search")+k.title+Language.get("msg_versions_221"));
        ScrollView scroll=new ScrollView(ui);body.addView(scroll,new LinearLayout.LayoutParams(-1,ui.u(386)));
        LinearLayout list=ui.box(null,false,-1,-2);scroll.addView(list,-1,-2);
        // Keep the source order within each group, including after clearing the other loader.
        List<Choice> ordered=new ArrayList<>(),blocked=new ArrayList<>();
        Map<Choice,String> issues=new HashMap<>();
        for(Choice c:rows.get(k)){
            String reason=conflict(e.id,with(c).values());
            if(reason==null)ordered.add(c);
            else{blocked.add(c);issues.put(c,reason);}
        }
        ordered.addAll(blocked);
        class Filter implements TextWatcher {
            int max=22;
            void update(){
                String q=search.getText().toString().toLowerCase(Locale.ROOT).trim();
                list.removeAllViews();int count=0;
                for(Choice c:ordered){
                    if(!c.ver.toLowerCase(Locale.ROOT).contains(q)&&!c.forge.contains(q))continue;
                    if(++count>max)break;
                    LinearLayout row=ui.box(list,true,-1,-2);ui.pad(row,10,4,2,4);
                    boolean active=picked.containsKey(k)&&picked.get(k).ver.equals(c.ver);
                    row.setBackground(ui.ripple(active?ui.TINT:0,18));
                    views.icon(row,k.icon(),25);
                    LinearLayout label=ui.box(row,false,-1,-2);ui.weight(label);
                    EnumMap<Kind,Choice> trial=with(c);
                    String why=issues.get(c);
                    boolean mod=asMod(k,trial.values());
                    ui.text(label,c.ver,15,27,why==null?ui.FG:ui.MUTED,true);
                    if(why!=null)ui.text(label,why,12,22,ui.ERROR,false);
                    else{
                        List<String> notes=new ArrayList<>();
                        if(mod)notes.add(Language.get("msg_install_as_a_mod"));
                        if(!c.forge.isEmpty())notes.add(Language.get("msg_requires_forge")+c.forge);
                        if(!notes.isEmpty())ui.text(label,String.join(" · ",notes),12,22,ui.MUTED,false);
                        if(warning(e.id,trial.values())!=null)ui.text(label,Language.get("msg_combination_not_recommended"),12,22,ui.ERROR,false);
                        row.setOnClickListener(v->pick(c));
                    }
                    if(active)ui.glyph(row,"check",ui.ACC,18);
                    Glyph download=ui.glyph(row,"download",ui.ACC,48);download.setBackground(ui.ripple(0,24));
                    if(mod&&why==null)ui.press(download,Language.get("mod_download_options")+c.label(),()->modDownload(c));
                    else ui.press(download,Language.get("msg_download")+c.label(),()->export(c));
                }
                if(count>max)ui.option(list,Language.get("msg_load_more"),null,false,true,()->{max+=32;update();});
                if(count==0)ui.text(list,Language.get("msg_no_matching_versions"),14,50,ui.MUTED,false);
            }
            public void onTextChanged(CharSequence s,int a,int b,int c){max=22;scroll.scrollTo(0,0);update();}
            public void beforeTextChanged(CharSequence s,int a,int b,int c){}
            public void afterTextChanged(Editable e){}
        }
        Filter filter=new Filter();search.addTextChangedListener(filter);filter.update();
        o.show(o.dialog(k.title+"  ·  "+e.id).setView(body).setNegativeButton(Language.get("msg_cancel"),null));
    }
    void modDownload(Choice c){
        o.show(o.dialog(c.label()).setMessage(Language.get("mod_install_info"))
            .setPositiveButton(Language.get("mod_with_instance"),(d,i)->pick(c))
            .setNeutralButton(Language.get("mod_jar_only"),(d,i)->export(c))
            .setNegativeButton(Language.get("msg_cancel"),null));
    }
    void confirm(){
        if(issue()!=null){validate();return;}
        List<Choice> parts=new ArrayList<>(picked.values());String name=input();
        String folderName=old==null?name:old.folder;
        try{if(old==null)folderName=o.profiles.available(name,label(e.id,parts));}catch(Exception ex){o.toast(ex.getMessage());return;}
        String risk=warning(e.id,parts);
        String text=(risk==null?"":risk+"\n\n")+Language.get("msg_folder")+folderName;
        if(!folderName.equals(label(e.id,parts)))text+="\n\n"+(parts.isEmpty()?e.id+Language.get("msg_vanilla"):label(e.id,parts));
        for(Choice c:parts)if(asMod(c.k,parts))text+="\n\n"+Language.get("msg_install_as_a_mod")+"\nmods/"+c.file(e.id);
        if(old!=null)text+=Language.get("msg_n_nthe_folder_name_stays_the_same");
        if(e.extra)text+="\n\n"+Language.get("unlisted14");
        if(!parts.isEmpty())text+=Language.get("msg_n_nloaders_run_third_party_code_install");
        o.show(o.dialog(risk!=null?Language.get("msg_compatibility_warning"):old==null?Language.get("msg_confirm_installation"):Language.get("msg_confirm_changes")).setMessage(text).setNegativeButton(Language.get("msg_cancel"),(d,i)->{if(old!=null)ui.onBackPressed();})
            .setPositiveButton(risk!=null?Language.get("msg_install_anyway"):old==null?Language.get("msg_install"):Language.get("msg_apply_changes"),(d,i)->o.install(e,old,name,parts)));
    }
    void export(Choice c){
        o.task(Language.get("msg_download")+c.label(),job->{
            File f=net.download(c.url,c.hash,job);
            try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(f)){if(zip.size()==0)throw new IOException(Language.get("msg_invalid_jar"));}
            String name=c.file(e.id).replaceAll("[^A-Za-z0-9_.+-]","_");
            String path="Download/Boat/"+name;
            if(android.os.Build.VERSION.SDK_INT>=29){
                android.content.ContentResolver resolver=ui.getContentResolver();
                android.content.ContentValues values=new android.content.ContentValues();
                values.put("_display_name",name);values.put("mime_type","application/java-archive");
                values.put("relative_path","Download/Boat/");values.put("is_pending",1);
                Uri target=resolver.insert(android.provider.MediaStore.Downloads.EXTERNAL_CONTENT_URI,values);
                if(target==null)throw new IOException(Language.get("msg_cannot_write_file"));
                try{
                    try(InputStream in=new FileInputStream(f);OutputStream out=resolver.openOutputStream(target,"w")){
                        if(out==null)throw new IOException(Language.get("msg_cannot_write_file"));
                        copy(in,out,268435456,job);
                    }
                    values.clear();values.put("is_pending",0);
                    if(resolver.update(target,values,null,null)!=1)throw new IOException(Language.get("msg_cannot_write_file"));
                }catch(Exception ex){resolver.delete(target,null,null);throw ex;}
            }else{
                File dir=ui.getExternalFilesDir(android.os.Environment.DIRECTORY_DOWNLOADS);
                if(dir==null)throw new IOException(Language.get("msg_cannot_write_file"));
                File target=new File(dir,name);
                for(int i=1;target.exists();i++)target=new File(dir,i+"-"+name);
                java.nio.file.Files.copy(f.toPath(),target.toPath());path=target.toString();
            }
            String saved=path;
            return ()->o.toast(Language.get("msg_jar_saved")+" · "+saved);
        });
    }
    void document(int request,Uri uri){
        if(request==71)o.task(Language.get("msg_identify_jar"),job->{
            DocumentTypes.check(ui,71,uri);
            File tmp=File.createTempFile("import-",".jar",ui.getCacheDir());
            try{
                try(InputStream in=ui.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(tmp)){
                    if(in==null)throw new IOException(Language.get("msg_cannot_open_file"));copy(in,out,268435456,job);
                }
                JarImport jar=JarImport.identify(tmp);
                if(!jar.mc.isEmpty()&&!e.id.equals(jar.mc))throw new IOException(Language.get("msg_this_jar_requires_minecraft")+jar.mc+Language.get("msg_change_the_game_version_first"));
                Kind k=jar.kind;
                if(k==FABRIC&&e.id.matches("1\\.(?:[0-9]|1[0-2])(?:\\..*)?")&&!net.list(LEGACY,e.id,job).isEmpty())k=LEGACY;
                if(k==FABRIC&&net.list(FABRIC,e.id,job).isEmpty())k=LEGACY;
                if(k==API&&!picked.containsKey(FABRIC))throw new IOException(Language.get("msg_select_fabric_first"));
                List<Choice> options=net.list(k,e.id,job);
                if(options.isEmpty())throw new IOException(Language.get("msg_loader_unavailable_for_this_version"));
                final Kind kind=k;
                if(jar.version.equals("installer"))return ()->{rows.put(kind,options);o.toast(Language.get("msg_generic_installer_choose_a_version_to_install"));picker(kind);};
                for(Choice c:options)if(jar.version.isEmpty()||jar.version.equals(c.ver)){
                    job.show(Language.get("msg_checking_246")+c.label()+Language.get("msg_against_published_files"));
                    if(!JarImport.verified(c,tmp,net,job))continue;
                    File dest=new File(net.cache,key(c.url)+".bin");
                    Files.createDirectories(net.cache.toPath());Files.move(tmp.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);
                    return ()->{rows.put(kind,options);pick(c);};
                }
                throw new IOException(Language.get("msg_jar_does_not_match_a_published_release"));
            }finally{tmp.delete();}
        });
    }
}
