package org.mcpel.launcher.h2so4.files;

import android.content.*;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import android.webkit.MimeTypeMap;
import java.io.*;
import java.util.Locale;
import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Profiles;

/** Expose the selected game directory only for the current Files visit. */
public final class InstanceDocuments extends DocumentsProvider {
    private static final String AUTH="org.mcpel.launcher.h2so4.files";
    private static final String[] COLUMNS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
    private static volatile InstanceTree active;

    public static void close(Home ui){
        if(active==null)return;
        active=null;
        ui.getContentResolver().notifyChange(DocumentsContract.buildRootsUri(AUTH),null);
    }
    public static void open(Home ui,Profiles.Profile profile){
        if(profile==null)return;
        try{
            // 每次访问只公开当前账号的一个实例目录。返回首页后关闭这次访问，旧文档 ID 不能跟随账号切换。
            InstanceTree tree=new InstanceTree(ui.getFilesDir(),ui.playerId(),profile);
            Uri folder=DocumentsContract.buildDocumentUri(AUTH,tree.token);
            active=tree;
            ui.getContentResolver().notifyChange(DocumentsContract.buildRootsUri(AUTH),null);
            // Prefer the system DocumentsUI package, never a generic content handler.
            Intent picker=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
                .putExtra(DocumentsContract.EXTRA_INITIAL_URI,folder);
            PackageManager pm=ui.getPackageManager();
            for(ResolveInfo r:pm.queryIntentActivities(picker,PackageManager.MATCH_SYSTEM_ONLY)){
                String pkg=r.activityInfo.packageName;
                Intent files=new Intent(Intent.ACTION_VIEW).setPackage(pkg)
                    .setDataAndType(folder,Document.MIME_TYPE_DIR)
                    .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                try{ui.startActivity(files);return;}
                catch(ActivityNotFoundException|SecurityException ignored){}
            }
            ui.startActivity(picker);
        }catch(IOException|RuntimeException e){
            close(ui);ui.instances.toast(Language.get("instance_files_fail"));
        }
    }
    @Override public boolean onCreate(){return true;}
    private static InstanceTree tree()throws FileNotFoundException{
        InstanceTree tree=active;
        if(tree==null)throw new FileNotFoundException();
        return tree;
    }
    private static File resolve(InstanceTree t,String id)throws FileNotFoundException{
        try{return t.resolve(id);}catch(IOException e){throw new FileNotFoundException();}
    }
    @Override public Cursor queryRoots(String[] projection){
        MatrixCursor c=new MatrixCursor(projection==null?new String[]{Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_TITLE,Root.COLUMN_SUMMARY,Root.COLUMN_FLAGS,Root.COLUMN_ICON,Root.COLUMN_MIME_TYPES}:projection);
        InstanceTree t=active;
        if(t!=null)c.newRow().add(Root.COLUMN_ROOT_ID,t.token).add(Root.COLUMN_DOCUMENT_ID,t.token)
            .add(Root.COLUMN_TITLE,t.title).add(Root.COLUMN_SUMMARY,"Boat_H2SO4")
            .add(Root.COLUMN_FLAGS,Root.FLAG_LOCAL_ONLY|Root.FLAG_SUPPORTS_IS_CHILD|Root.FLAG_SUPPORTS_CREATE)
            .add(Root.COLUMN_ICON,getContext().getApplicationInfo().icon).add(Root.COLUMN_MIME_TYPES,"*/*");
        return c;
    }
    private static String mime(File f){
        if(f.isDirectory())return Document.MIME_TYPE_DIR;
        String name=f.getName();
        int dot=name.lastIndexOf('.');
        String type=dot<0?null:MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substring(dot+1).toLowerCase(Locale.ROOT));
        return type==null?"application/octet-stream":type;
    }
    private static void row(MatrixCursor c,String id,File f){
        boolean dir=f.isDirectory();
        int flags=dir?Document.FLAG_DIR_SUPPORTS_CREATE:Document.FLAG_SUPPORTS_WRITE|Document.FLAG_SUPPORTS_DELETE|Document.FLAG_SUPPORTS_RENAME;
        c.newRow().add(Document.COLUMN_DOCUMENT_ID,id).add(Document.COLUMN_DISPLAY_NAME,f.getName())
            .add(Document.COLUMN_MIME_TYPE,mime(f)).add(Document.COLUMN_FLAGS,flags)
            .add(Document.COLUMN_SIZE,dir?null:f.length()).add(Document.COLUMN_LAST_MODIFIED,f.lastModified());
    }
    @Override public Cursor queryDocument(String id,String[] projection)throws FileNotFoundException{
        MatrixCursor c=new MatrixCursor(projection==null?COLUMNS:projection);
        row(c,id,resolve(tree(),id));return c;
    }
    @Override public Cursor queryChildDocuments(String id,String[] projection,String sort)throws FileNotFoundException{
        InstanceTree t=tree();
        File parent=resolve(t,id);
        String[] names=parent.list();
        if(names==null)throw new FileNotFoundException();
        MatrixCursor c=new MatrixCursor(projection==null?COLUMNS:projection);
        for(String name:names){
            try{
                File f=InstanceTree.child(parent,name);
                if(f.isFile()||f.isDirectory())row(c,id+"/"+name,f);
            }catch(IOException ignored){/* Omit links, private markers and invalid names. */}
        }
        c.setNotificationUri(getContext().getContentResolver(),DocumentsContract.buildChildDocumentsUri(AUTH,id));
        return c;
    }
    @Override public DocumentsContract.Path findDocumentPath(String parent,String child)throws FileNotFoundException{
        InstanceTree t=tree();
        try{return new DocumentsContract.Path(parent==null?t.token:null,t.path(parent,child));}
        catch(IOException e){throw new FileNotFoundException();}
    }
    @Override public boolean isChildDocument(String parent,String child){
        try{return tree().path(parent,child).size()>1;}catch(IOException e){return false;}
    }
    @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal)throws FileNotFoundException{
        if(signal!=null)signal.throwIfCanceled();
        File f=resolve(tree(),id);
        if(!f.isFile())throw new FileNotFoundException();
        return ParcelFileDescriptor.open(f,ParcelFileDescriptor.parseMode(mode)&~ParcelFileDescriptor.MODE_CREATE);
    }
    private void changed(String parent){
        getContext().getContentResolver().notifyChange(DocumentsContract.buildChildDocumentsUri(AUTH,parent),null);
    }
    @Override public String createDocument(String parent,String type,String name)throws FileNotFoundException{
        File dir=resolve(tree(),parent);
        if(!dir.isDirectory())throw new FileNotFoundException();
        try{
            File f=InstanceTree.child(dir,name);
            if(!(Document.MIME_TYPE_DIR.equals(type)?f.mkdir():f.createNewFile()))throw new FileNotFoundException();
            changed(parent);return parent+"/"+name;
        }catch(IOException e){throw new FileNotFoundException();}
    }
    @Override public String renameDocument(String id,String name)throws FileNotFoundException{
        File f=resolve(tree(),id);
        if(!f.isFile())throw new FileNotFoundException();
        try{java.nio.file.Files.move(f.toPath(),InstanceTree.child(f.getParentFile(),name).toPath());}
        catch(IOException e){throw new FileNotFoundException();}
        String parent=id.substring(0,id.lastIndexOf('/'));changed(parent);return parent+"/"+name;
    }
    @Override public void deleteDocument(String id)throws FileNotFoundException{
        File f=resolve(tree(),id);
        if(!f.isFile()||!f.delete())throw new FileNotFoundException();
        changed(id.substring(0,id.lastIndexOf('/')));
    }
}
