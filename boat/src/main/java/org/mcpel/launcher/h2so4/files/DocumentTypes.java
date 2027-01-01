package org.mcpel.launcher.h2so4.files;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.content.ContentImport;
import org.mcpel.launcher.h2so4.home.Home;
import org.mcpel.launcher.h2so4.loader.LoaderExport;

import android.content.Intent;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import java.util.Locale;

/** SAF filtering is MIME-based. Check the provider's displayed filename before consuming any bytes. */
public final class DocumentTypes {
    static Intent choose(String... types){
        String common=types[0].startsWith("image/")?"image/*":"application/*";
        return new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType(common).putExtra(Intent.EXTRA_MIME_TYPES,types)
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false);
    }
    public static Intent jar(){return choose("application/java-archive","application/x-java-archive","application/x-jar","application/jar");}
    // Many SAF providers use the binary fallback or ZIP for a .litemod archive.
    public static Intent liteMod(){return choose("application/x-litemod","application/octet-stream","application/zip",
        "application/java-archive","application/x-java-archive","application/x-zip-compressed");}
    public static Intent zip(){return choose("application/zip","application/x-zip","application/x-zip-compressed");}
    public static Intent image(){return choose("image/jpeg","image/png","image/webp","image/heic","image/heif","image/avif","image/bmp","image/gif");}

    public static String check(Home ui,int request,Uri uri)throws java.io.IOException{
        String allowed;
        switch(request){
        case org.mcpel.launcher.h2so4.game.LayoutPage.IMPORT:allowed="json";break;
        case ContentImport.LITEMOD:allowed="litemod";break;
        case ContentImport.JAR:case 71:case LoaderExport.REQUEST:allowed="jar";break;
        case ContentImport.ZIP:case 85:allowed="zip";break;
        case 84:allowed="jpg jpeg png webp heic heif avif bmp gif";break;
        default:return null;
        }
        try(Cursor c=ui.getContentResolver().query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c!=null&&c.moveToFirst()){
                String name=c.getString(c.getColumnIndexOrThrow(OpenableColumns.DISPLAY_NAME));
                if(name!=null){
                    String lower=name.toLowerCase(Locale.ROOT);
                    for(String ext:allowed.split(" "))if(lower.length()>ext.length()+1&&lower.endsWith("."+ext))return name;
                }
            }
        }catch(RuntimeException unavailable){/* unnamed and inaccessible files cannot be imported */}
        throw new java.io.IOException(Language.get("file_types")+"."+allowed.replace(" ","  ."));
    }
}
