package org.mcpel.launcher.h2so4.download;

import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;

import android.app.AlertDialog;
import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import java.io.*;
import java.util.*;
import static android.provider.DocumentsContract.Document.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

public final class MusicRepair {
    public static final int PICK=89;
    private final Instances rows;
    private final Home ui;
    public MusicRepair(Instances rows){this.rows=rows;ui=rows.ui;}

    public void explain(String id){
        rows.show(rows.dialog(get("music_title")).setMessage(rows.folder(id)+"\n\n"+get("music_why")+"\n\n"+get("music_intro"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("music_check"),(d,k)->run(id,null)));
    }
    public void run(String id,Uri tree){
        if(id==null||rows.profile(id)==null)return;
        rows.task(get(tree==null?"music_check":"music_copy"),job->{
            GameStore.Plan plan;
            try{
                plan=rows.store.plan(rows.base(id));
                if(plan.index==null||!VerifiedFiles.valid(rows.store.file(plan.index),plan.index.hash))return ()->indexNeeded(id);
            }catch(Exception invalid){return ()->indexNeeded(id);}
            MusicAssets.Library library=null;
            if(tree!=null){
                try{library=new Folder(ui.getContentResolver(),tree);}
                catch(IOException|RuntimeException unavailable){return ()->wrongFolder(id);}
            }
            try{
                MusicAssets result=MusicAssets.check(rows.store,plan,library,job,job);
                return ()->report(id,result,tree!=null);
            }catch(SecurityException denied){return ()->wrongFolder(id);}
        });
    }
    private void indexNeeded(String id){
        rows.show(rows.dialog(get("music_title")).setMessage(get("music_index"))
            .setNegativeButton(get("msg_cancel"),null)
            .setPositiveButton(get("msg_verify_game_files"),(d,k)->rows.inspect(id,null)));
    }
    private void pick(String id){
        rows.detailId=id;
        try{
            ui.startActivityForResult(new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION),PICK);
        }catch(ActivityNotFoundException|SecurityException ex){rows.toast(get("msg_no_file_picker_found"));}
    }
    private void wrongFolder(String id){
        rows.show(rows.dialog(get("music_title")).setMessage(get("music_wrong")+"\n\n"+get("music_how"))
            .setNegativeButton(get("msg_cancel"),null).setPositiveButton(get("music_pick"),(d,k)->pick(id)));
    }
    private void report(String id,MusicAssets info,boolean copied){
        String body=rows.folder(id)+"\n\n";
        if(info.total==0)body+=get("music_none");
        else{
            body+=String.format(Locale.getDefault(),get("music_counts"),info.total,info.missing,info.damaged);
            if(copied)body+="\n"+String.format(Locale.getDefault(),get("music_restored"),info.restored,info.remaining());
            if(info.unreadable>0)body+="\n"+get("music_unreadable");
            body+="\n\n"+get(info.remaining()==0?"music_ok":copied?"music_partial":"music_how");
        }
        AlertDialog.Builder dialog=rows.dialog(get("music_title")).setMessage(body);
        if(info.remaining()>0)dialog.setPositiveButton(get("msg_repair_files"),(d,k)->rows.inspect(id,null))
            .setNeutralButton(get("music_pick"),(d,k)->pick(id)).setNegativeButton(get("msg_close"),null);
        else dialog.setPositiveButton(get("msg_done"),null);
        rows.show(dialog);
    }
    // Only query the selected objects directory and the hash buckets the version needs.
    static final class Folder implements MusicAssets.Library {
        final ContentResolver resolver;
        final Uri tree;
        final Map<String,String> buckets;
        String last="";
        Map<String,String> names;
        Folder(ContentResolver resolver,Uri tree)throws IOException{
            this.resolver=resolver;this.tree=tree;
            if(!"content".equals(tree.getScheme())||!DocumentsContract.isTreeUri(tree))throw new IOException();
            String root=DocumentsContract.getTreeDocumentId(tree);
            Map<String,String> folders=children(root,true);
            if(folders.containsKey("objects"))folders=children(folders.get("objects"),true);
            buckets=folders;
            if(buckets.keySet().stream().noneMatch(k->k.matches("[0-9a-f]{2}")))throw new IOException();
        }
        Map<String,String> children(String id,boolean dirs)throws IOException{
            Map<String,String> results=new HashMap<>();
            Uri query=DocumentsContract.buildChildDocumentsUriUsingTree(tree,id);
            try(Cursor c=resolver.query(query,new String[]{COLUMN_DISPLAY_NAME,COLUMN_DOCUMENT_ID,COLUMN_MIME_TYPE},null,null,null)){
                if(c==null||c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING))throw new IOException();
                while(c.moveToNext()){
                    String name=c.getString(0);
                    if(dirs!=MIME_TYPE_DIR.equals(c.getString(2))||name==null)continue;
                    if(dirs?(name.equals("objects")||name.length()==2):name.length()==40)results.put(name,c.getString(1));
                }
            }
            return results;
        }
        public InputStream open(String hash)throws IOException{
            String prefix=hash.substring(0,2);
            if(!buckets.containsKey(prefix))return null;
            if(!last.equals(prefix)){
                names=children(buckets.get(prefix),false);last=prefix;
            }
            String id=names.get(hash);
            return id==null?null:resolver.openInputStream(DocumentsContract.buildDocumentUriUsingTree(tree,id));
        }
    }
}
