package org.mcpel.launcher.h2so4.report;

import org.mcpel.launcher.h2so4.download.GameStore;

import android.content.*;
import android.database.*;
import android.os.ParcelFileDescriptor;
import android.provider.OpenableColumns;
import android.net.Uri;
import java.io.*;
import java.util.*;

public final class ReportProvider extends ContentProvider {
    static Uri publish(Context c,String name,String text)throws IOException{
        File base=new File(c.getCacheDir(),"shares");
        File[] old=base.listFiles();
        if(old!=null)for(File item:old)if(System.currentTimeMillis()-item.lastModified()>86400000L)item.delete();
        String key=UUID.randomUUID().toString()+"-"+name;
        GameStore.save(new File(base,key),text);
        return new Uri.Builder().scheme("content").authority(c.getPackageName()+".reports").appendPath(key).build();
    }
    File resolve(Uri uri){
        String n=uri.getLastPathSegment();
        if(n==null||!n.matches("[a-f0-9-]{36}-[a-z0-9-]+\\.txt"))throw new SecurityException();
        return new File(new File(getContext().getCacheDir(),"shares"),n);
    }
    public boolean onCreate(){return true;}
    public ParcelFileDescriptor openFile(Uri uri,String mode)throws FileNotFoundException{
        if(!"r".equals(mode))throw new FileNotFoundException();
        return ParcelFileDescriptor.open(resolve(uri),ParcelFileDescriptor.MODE_READ_ONLY);
    }
    public Cursor query(Uri u,String[] projection,String selection,String[] args,String sort){
        File f=resolve(u);
        String[] cols=projection==null?new String[]{OpenableColumns.DISPLAY_NAME,OpenableColumns.SIZE}:projection;
        MatrixCursor c=new MatrixCursor(cols);MatrixCursor.RowBuilder r=c.newRow();
        for(String col:cols)if(OpenableColumns.DISPLAY_NAME.equals(col))r.add(f.getName().substring(37));else if(OpenableColumns.SIZE.equals(col))r.add(f.length());else r.add(null);
        return c;
    }
    public String getType(Uri uri){return "text/plain";}
    public Uri insert(Uri uri,ContentValues values){throw new UnsupportedOperationException();}
    public int delete(Uri uri,String where,String[] args){throw new UnsupportedOperationException();}
    public int update(Uri uri,ContentValues values,String where,String[] args){throw new UnsupportedOperationException();}
}
