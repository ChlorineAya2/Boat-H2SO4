package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.files.DocumentTypes;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;

import android.app.Activity;
import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import java.io.*;
import java.util.zip.ZipFile;

/** One pending SAF save, independent of the version picker and its selected loaders. */
public final class LoaderExport {
    public static final int REQUEST=932;
    private final Home ui;
    private Bundle pending;
    public LoaderExport(Home ui){this.ui=ui;}
    public void save(Bundle state){if(pending!=null)state.putBundle("loaderExport",pending);}
    public void restore(Bundle state){pending=state.getBundle("loaderExport");}

    void choose(Loaders.Choice choice,String game){
        String name=choice.file(game).replaceAll("[^A-Za-z0-9_.+-]","_");
        pending=new Bundle();
        pending.putString("url",choice.url);
        pending.putString("hash",choice.hash);
        pending.putString("label",choice.label());
        Intent create=new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("application/java-archive").putExtra(Intent.EXTRA_TITLE,name);
        try{ui.startActivityForResult(create,REQUEST);}
        catch(RuntimeException ex){
            pending=null;ui.instances.toast(Language.get("msg_file_picker_unavailable"));
        }
    }

    public void result(int result,Intent data){
        Bundle request=pending;pending=null;
        if(result!=Activity.RESULT_OK||data==null||data.getData()==null||request==null)return;
        Uri target=data.getData();
        Instances db=ui.instances;
        db.task(Language.get("msg_download")+request.getString("label"),job->{
            String name=DocumentTypes.check(ui,REQUEST,target);
            File file=new Loaders(db.store.root).download(request.getString("url"),request.getString("hash"),job);
            try(ZipFile zip=new ZipFile(file)){
                if(zip.size()==0)throw new IOException(Language.get("msg_invalid_jar"));
            }
            GameStore.check(job);
            try(InputStream in=new FileInputStream(file);OutputStream out=ui.getContentResolver().openOutputStream(target,"wt")){
                if(out==null)throw new IOException(Language.get("msg_cannot_write_file"));
                Loaders.copy(in,out,268435456,job);
            }
            return ()->db.toast(Language.get("msg_jar_saved")+" · "+name);
        });
    }
}
