package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.Sources;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.instance.Instances;

import android.content.*;
import android.database.*;
import android.net.Uri;
import android.os.*;
import android.provider.DocumentsContract;
import android.provider.DocumentsContract.Document;
import android.provider.DocumentsContract.Root;
import android.provider.DocumentsProvider;
import java.io.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/**
 * A transient folder bookmark for DocumentsUI. The picker never gets access to
 * private instance files. Boat resolves its own choice after explicit confirmation.
 */
public final class ModDestination extends DocumentsProvider {
    static final String AUTH="org.mcpel.launcher.h2so4.destination";
    // 系统选择器只看到本次下载的临时目录入口，不开放实例文件。旧选择结果不能复用于其他实例或存档。
    static final class Bookmark {
        final String id,label;
        Bookmark(String id,String label){this.id=id;this.label=label;}
        boolean matches(Uri tree){return AUTH.equals(tree.getAuthority())&&id.equals(DocumentsContract.getTreeDocumentId(tree));}
    }
    static volatile Bookmark current;
    static Bookmark bookmark(Modrinth catalog,String world,String id){
        if(catalog.profile==null||catalog.data&&world==null)return null;
        String path=catalog.data?"saves/"+world+"/datapacks":catalog.mods?"mods":"resourcepacks";
        return new Bookmark(id,catalog.profile.folder+"/"+path);
    }
    static final String[] COLUMNS={Document.COLUMN_DOCUMENT_ID,Document.COLUMN_DISPLAY_NAME,
        Document.COLUMN_MIME_TYPE,Document.COLUMN_FLAGS,Document.COLUMN_SIZE,Document.COLUMN_LAST_MODIFIED};
    static void show(Home ui,Bookmark item){
        current=item;
        ui.getContentResolver().notifyChange(DocumentsContract.buildRootsUri(AUTH),null);
    }
    static Intent picker(Home ui,Bookmark item){
        show(ui,item);
        Intent intent=new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION|Intent.FLAG_GRANT_WRITE_URI_PERMISSION);
        if(item!=null)intent.putExtra(DocumentsContract.EXTRA_INITIAL_URI,DocumentsContract.buildDocumentUri(AUTH,item.id));
        return intent;
    }
    public boolean onCreate(){return true;}
    @Override public Cursor queryRoots(String[] projection){
        MatrixCursor c=new MatrixCursor(projection==null?new String[]{Root.COLUMN_ROOT_ID,Root.COLUMN_DOCUMENT_ID,
            Root.COLUMN_FLAGS,Root.COLUMN_TITLE,Root.COLUMN_SUMMARY,Root.COLUMN_MIME_TYPES,Root.COLUMN_ICON}:projection);
        Bookmark item=current;
        if(item!=null)c.newRow().add(Root.COLUMN_ROOT_ID,item.id).add(Root.COLUMN_DOCUMENT_ID,item.id)
            .add(Root.COLUMN_TITLE,item.label).add(Root.COLUMN_SUMMARY,"Boat_H2SO4")
            .add(Root.COLUMN_FLAGS,Root.FLAG_LOCAL_ONLY|Root.FLAG_SUPPORTS_IS_CHILD|Root.FLAG_SUPPORTS_CREATE)
            .add(Root.COLUMN_ICON,getContext().getApplicationInfo().icon).add(Root.COLUMN_MIME_TYPES,"*/*");
        return c;
    }
    static Bookmark valid(String id)throws FileNotFoundException{
        Bookmark item=current;
        if(item==null||!item.id.equals(id))throw new FileNotFoundException();
        return item;
    }
    @Override public Cursor queryDocument(String id,String[] projection)throws FileNotFoundException{
        Bookmark item=valid(id);
        MatrixCursor c=new MatrixCursor(projection==null?COLUMNS:projection);
        c.newRow().add(Document.COLUMN_DOCUMENT_ID,id).add(Document.COLUMN_DISPLAY_NAME,item.label)
            .add(Document.COLUMN_MIME_TYPE,Document.MIME_TYPE_DIR).add(Document.COLUMN_FLAGS,0);
        return c;
    }
    @Override public DocumentsContract.Path findDocumentPath(String parent,String child)throws FileNotFoundException{
        valid(child);if(parent!=null)valid(parent);
        return new DocumentsContract.Path(parent==null?child:null,Collections.singletonList(child));
    }
    @Override public Cursor queryChildDocuments(String id,String[] projection,String sort)throws FileNotFoundException{
        valid(id);return new MatrixCursor(projection==null?COLUMNS:projection);
    }
    @Override public ParcelFileDescriptor openDocument(String id,String mode,CancellationSignal signal)throws FileNotFoundException{
        throw new FileNotFoundException();
    }
    static Uri directory(Uri tree)throws IOException{
        if(!"content".equals(tree.getScheme())||!DocumentsContract.isTreeUri(tree))throw LocalContent.invalid();
        return DocumentsContract.buildDocumentUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
    }
    static String label(Context context,Uri tree)throws IOException{
        try(Cursor c=context.getContentResolver().query(directory(tree),new String[]{Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()&&!c.isNull(0))return c.getString(0);
        }
        throw LocalContent.invalid();
    }
    static void export(Home ui,Uri tree,Modrinth.Release release,Instances.Job job)throws Exception{
        ContentResolver resolver=ui.getContentResolver();
        Uri parent=directory(tree);
        if(AUTH.equals(tree.getAuthority()))throw LocalContent.invalid();
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(tree,DocumentsContract.getTreeDocumentId(tree));
        try(Cursor c=resolver.query(children,new String[]{Document.COLUMN_DISPLAY_NAME},null,null,null)){
            if(c==null)throw LocalContent.invalid();
            while(c.moveToNext()){
                GameStore.check(job);
                String existing=c.getString(0);
                if(release.installName.equalsIgnoreCase(existing)||(release.installName+LocalContent.OFF).equalsIgnoreCase(existing)||
                   release.filename.equalsIgnoreCase(existing)||(release.filename+LocalContent.OFF).equalsIgnoreCase(existing))
                    throw new IOException(get("local_duplicate")+existing);
            }
        }
        File tmp=File.createTempFile("mod-",".part",ui.getCacheDir());
        Uri created=null;
        try{
            try(InputStream in=Sources.open(release.url,false,job)){Modrinth.transfer(release,in,tmp,job,job);}
            PackMetadata meta=PackMetadata.inspect(tmp,release.owner.mods,release.owner.data);
            if(meta!=null)ArchiveCheck.resource(tmp);
            if(meta==null||release.filename.toLowerCase(Locale.ROOT).endsWith(".litemod")&&!meta.kind.equals("LiteLoader"))
                throw new IOException(get("online_bad_file"));
            GameStore.check(job);
            created=DocumentsContract.createDocument(resolver,parent,!release.owner.mods?"application/zip":release.filename.toLowerCase(Locale.ROOT).endsWith(".jar")?
                "application/java-archive":"application/octet-stream",release.installName);
            if(created==null)throw LocalContent.invalid();
            try(InputStream in=new FileInputStream(tmp);OutputStream out=resolver.openOutputStream(created,"w")){
                if(out==null)throw LocalContent.invalid();
                byte[] buffer=new byte[65536];
                for(int n;(n=in.read(buffer))>=0;){GameStore.check(job);out.write(buffer,0,n);}
            }
            created=null;
        }finally{
            tmp.delete();
            if(created!=null)try{DocumentsContract.deleteDocument(resolver,created);}catch(Exception ignored){}
        }
    }
}
