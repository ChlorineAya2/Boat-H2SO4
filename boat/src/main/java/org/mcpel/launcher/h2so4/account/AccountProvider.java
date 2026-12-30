package org.mcpel.launcher.h2so4.account;

import android.content.*;
import android.database.Cursor;
import android.net.Uri;
import android.os.*;

/** Private IPC. No tokens in launch intents, saved state, preferences, or JVM command lines. */
public final class AccountProvider extends ContentProvider {
    public static final Uri URI=Uri.parse("content://org.mcpel.launcher.h2so4.account");
    public static volatile AuthFlow.Result active;
    public static AuthFlow.Result current(){
        AuthFlow.Result s=active;
        return s!=null&&s.valid()?s:null;
    }
    public boolean onCreate(){return true;}
    public Bundle call(String method,String id,Bundle extras){
        if(Binder.getCallingUid()!=android.os.Process.myUid()||!"play".equals(method))throw new SecurityException();
        AuthFlow.Result s=current();
        if(s==null||!s.id.equals(id))return null;
        Bundle b=new Bundle();
        b.putString("name",s.name);b.putString("id",s.id);b.putString("client",s.client);
        b.putString("access",s.access);b.putString("xuid",s.xuid);
        return b;
    }
    public Cursor query(Uri u,String[] p,String f,String[] a,String order){return null;}
    public Uri insert(Uri u,ContentValues v){throw new UnsupportedOperationException();}
    public String getType(Uri u){return null;}
    public int update(Uri u,ContentValues v,String w,String[] a){return 0;}
    public int delete(Uri u,String w,String[] a){return 0;}
}
