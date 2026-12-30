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
    private final byte[] buffer=new byte[65536];
    private int count;
    private long bytes;
    ContentImport(Home ui,LocalContent content,int request,Uri uri)throws Exception{
        resolver=ui.getContentResolver();this.uri=uri;
        if(!"content".equals(uri.getScheme())||content.mods!=(request==JAR||request==LITEMOD)||request==LITEMOD&&!content.lite)throw LocalContent.invalid();
        if(request!=TREE){
            String name=DocumentTypes.check(ui,request,uri);
            content.add(name,false,f->copy(uri,f));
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
        content.add(name,true,f->folder(root,f,0));
    }
    private static IOException limit(){return new IOException(Language.get("local_limit"));}
    private void copy(Uri doc,File dest)throws IOException{
        try(InputStream in=resolver.openInputStream(doc);OutputStream out=Files.newOutputStream(dest.toPath())){
            if(in==null)throw LocalContent.invalid();
            for(int n;(n=in.read(buffer))!=-1;){
                LocalContent.check();
                if((bytes+=n)>4L*1024*1024*1024)throw limit();
                out.write(buffer,0,n);
            }
        }
    }
    private void folder(String id,File dir,int depth)throws Exception{
        if(depth>64||!visited.add(id))throw limit();
        Uri children=DocumentsContract.buildChildDocumentsUriUsingTree(uri,id);
        String[] cols={COLUMN_DOCUMENT_ID,COLUMN_DISPLAY_NAME,COLUMN_MIME_TYPE};
        Map<File,String> dirs=new LinkedHashMap<>(),files=new LinkedHashMap<>();
        try(Cursor c=resolver.query(children,cols,null,null,null)){
            if(c==null||c.getExtras().getBoolean(DocumentsContract.EXTRA_LOADING))throw LocalContent.invalid();
            while(c.moveToNext()){
                LocalContent.check();if(++count>100000)throw limit();
                File dest=LocalContent.target(dir,c.getString(1));
                if(files.containsKey(dest)||dirs.containsKey(dest))throw LocalContent.invalid();
                (MIME_TYPE_DIR.equals(c.getString(2))?dirs:files).put(dest,c.getString(0));
            }
        }
        if(depth==0){
            File meta=new File(dir,"pack.mcmeta");
            if(!files.containsKey(meta))throw new IOException(Language.get("local_bad_pack"));
            copy(DocumentsContract.buildDocumentUriUsingTree(uri,files.remove(meta)),meta);
            if(PackMetadata.inspect(dir,false)==null)throw new IOException(Language.get("local_bad_pack"));
        }
        for(Map.Entry<File,String> e:files.entrySet()){
            LocalContent.check();
            copy(DocumentsContract.buildDocumentUriUsingTree(uri,e.getValue()),e.getKey());
        }
        for(Map.Entry<File,String> e:dirs.entrySet()){
            LocalContent.check();
            Files.createDirectory(e.getKey().toPath());folder(e.getValue(),e.getKey(),depth+1);
        }
    }
}
