package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.files.DocumentTypes;
import org.mcpel.launcher.h2so4.home.Home;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.DocumentsContract;
import static android.provider.DocumentsContract.Document.*;
import java.io.*;
import java.nio.file.Files;
import java.util.*;

/** Copy only the document or tree selected in Android's picker, using its temporary read grant. */
public final class ContentImport {
    public static final int JAR=86,ZIP=87,TREE=88,LITEMOD=918;
    private final ContentResolver resolver;
    private final Uri uri;
    private final Set<String> visited=new HashSet<>();
    private final ArchiveCheck check;
    private final boolean world,data;
    File installed;
    private int count;
    ContentImport(Home ui,LocalContent content,int request,Uri uri)throws Exception{
        this(ui,content,null,request,uri);
    }
    ContentImport(Home ui,LocalContent content,WorldStore store,int request,Uri uri)throws Exception{
        resolver=ui.getContentResolver();this.uri=uri;
        world=store!=null;data=content!=null&&content.data;check=new ArchiveCheck(world);
        if(!"content".equals(uri.getScheme())||(world?request!=ZIP&&request!=TREE:
            content.mods!=(request==JAR||request==LITEMOD)||request==LITEMOD&&!content.lite))throw LocalContent.invalid();
        if(request!=TREE){
            String name=DocumentTypes.check(ui,request,uri);
            if(world)installed=store.add(name,false,f->copy(uri,f));
            else content.add(name,false,f->copy(uri,f));
            return;
        }
        if(!DocumentsContract.isTreeUri(uri))throw LocalContent.invalid();
        String root=DocumentsContract.getTreeDocumentId(uri);
        Uri doc=DocumentsContract.buildDocumentUriUsingTree(uri,root);
        String name;
        try(Cursor c=resolver.query(doc,new String[]{COLUMN_DISPLAY_NAME,COLUMN_MIME_TYPE},null,null,null)){
            if(c==null||!c.moveToFirst()||!MIME_TYPE_DIR.equals(c.getString(1)))throw LocalContent.invalid();
            name=c.getString(0);
        }
        if(world)installed=store.add(name,true,f->folder(root,f,0));
        else content.add(name,true,f->folder(root,f,0));
    }
    private void copy(Uri doc,File dest)throws IOException{
        try(InputStream in=resolver.openInputStream(doc);OutputStream out=Files.newOutputStream(dest.toPath())){
            if(in==null)throw LocalContent.invalid();
            check.copy(in,out,null);
        }
    }
    private void folder(String id,File dir,int depth)throws Exception{
        if(depth>64||!visited.add(id))throw check.limit();
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(uri,id);
        String[] cols={COLUMN_DOCUMENT_ID,COLUMN_DISPLAY_NAME,COLUMN_MIME_TYPE};
        Map<File,String> dirs=new LinkedHashMap<>(),files=new LinkedHashMap<>();
        try(Cursor c=resolver.query(children,cols,null,null,null)){
            if(c==null||c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING)||
                c.getExtras().getString(DocumentsContract.EXTRA_ERROR)!=null)throw LocalContent.invalid();
            while(c.moveToNext()){
                LocalContent.check();if(++count>check.entries)throw check.limit();
                File dest=LocalContent.target(dir,c.getString(1));
                if(files.containsKey(dest)||dirs.containsKey(dest))throw LocalContent.invalid();
                (MIME_TYPE_DIR.equals(c.getString(2))?dirs:files).put(dest,c.getString(0));
            }
        }
        if(depth==0){
            File meta=new File(dir,world?"level.dat":"pack.mcmeta");
            if(!files.containsKey(meta))throw new IOException(Language.get(world?"world_invalid":data?"data_invalid":"local_bad_pack"));
            copy(DocumentsContract.buildDocumentUriUsingTree(uri,files.remove(meta)),meta);
            if(world){
                WorldData.read(dir);
                files.remove(new File(dir,"session.lock"));
            }
            else if(!data&&PackMetadata.inspect(dir,false)==null)throw new IOException(Language.get("local_bad_pack"));
        }
        for(Map.Entry<File,String> e:files.entrySet()){
            LocalContent.check();
            if(e.getKey().exists())throw LocalContent.invalid();
            copy(DocumentsContract.buildDocumentUriUsingTree(uri,e.getValue()),e.getKey());
        }
        for(Map.Entry<File,String> e:dirs.entrySet()){
            LocalContent.check();
            Files.createDirectory(e.getKey().toPath());folder(e.getValue(),e.getKey(),depth+1);
        }
    }
}
