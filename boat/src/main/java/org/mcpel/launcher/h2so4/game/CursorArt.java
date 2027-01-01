package org.mcpel.launcher.h2so4.game;

import android.content.*;
import android.database.Cursor;
import android.graphics.*;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.util.AtomicFile;
import android.widget.Toast;
import java.io.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** The imported copy belongs to the app, independent of the instance and editable layouts. */
final class CursorArt {
    static final int REQUEST=318;
    private final TouchPad pad;
    private final Menu host;
    private final AtomicFile source;
    private final SharedPreferences prefs;
    private final Paint filter=new Paint(Paint.FILTER_BITMAP_FLAG);
    private Runnable refresh;
    private boolean busy;
    final PointerArrow arrow=new PointerArrow();
    final List<Image> images=new ArrayList<>();
    Image selected;
    static final class Image {
        final CurFile.Frame entry;
        final Bitmap bitmap;
        final float factor;
        Image(CurFile.Frame f,Bitmap b){
            entry=f;bitmap=b;bitmap.setDensity(Bitmap.DENSITY_NONE);
            int[] pixels=f.pixels;
            if(pixels==null){
                pixels=new int[f.w*f.h];b.getPixels(pixels,0,f.w,0,0,f.w,f.h);
            }
            factor=CurFile.drawScale(f.w,f.h,pixels);
            f.pixels=null;
        }
    }
    CursorArt(TouchPad pad){
        this.pad=pad;host=(Menu)pad.getContext();
        source=new AtomicFile(new File(host.getFilesDir(),"menu-pointer.cur"));
        prefs=host.getSharedPreferences("game-touch",Context.MODE_PRIVATE);
        arrow.tint(prefs.getInt("pointerTint",Color.WHITE));
        if(source.getBaseFile().isFile())load(null);
    }
    void color(int color){
        if(selected!=null)return;
        arrow.tint(color);prefs.edit().putInt("pointerTint",color).apply();pad.invalidate();
    }
    void choose(Image image){
        selected=image;prefs.edit().putString("cursorPixels",image.entry.size()).apply();pad.invalidate();
    }
    void restore(){
        if(busy)return;
        source.delete();selected=null;images.clear();
        prefs.edit().remove("cursorPixels").apply();pad.invalidate();
    }
    void pick(Runnable changed){
        if(busy)return;
        // Android providers disagree on .cur (including image/ico on Samsung).
        Set<String> types=new LinkedHashSet<>(Arrays.asList("image/ico","image/x-ico","image/x-icon",
            "image/vnd.microsoft.icon","image/x-cursor","image/x-win-bitmap","application/x-cursor","application/octet-stream"));
        String deviceType=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension("cur");
        if(deviceType!=null)types.add(deviceType);
        Intent pick=new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
            .setType("*/*").putExtra(Intent.EXTRA_MIME_TYPES,types.toArray(new String[0]))
            .putExtra(Intent.EXTRA_ALLOW_MULTIPLE,false).addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
        refresh=changed;
        try{host.startActivityForResult(pick,REQUEST);}
        catch(ActivityNotFoundException e){refresh=null;error();}
    }
    void result(Uri uri){
        if(uri==null){refresh=null;return;}
        load(uri);
    }
    private byte[] incoming(Uri uri)throws IOException{
        ContentResolver resolver=host.getContentResolver();
        if(!"content".equals(uri.getScheme()))throw new IOException();
        try(Cursor c=resolver.query(uri,new String[]{OpenableColumns.DISPLAY_NAME},null,null,null)){
            if(c==null||!c.moveToFirst())throw new IOException();
            String name=c.getString(0);
            if(name==null||name.length()<=4||!name.toLowerCase(Locale.ROOT).endsWith(".cur"))throw new IOException();
        }
        try(InputStream in=resolver.openInputStream(uri)){return CurFile.read(in);}
    }
    private void store(byte[] raw)throws IOException{
        FileOutputStream out=source.startWrite();
        try{out.write(raw);source.finishWrite(out);}
        catch(IOException|RuntimeException ex){source.failWrite(out);throw ex;}
    }
    private void error(){Toast.makeText(host,get("cursor_error"),Toast.LENGTH_LONG).show();}
    private void load(Uri uri){
        busy=true;
        new Thread(()->{
            List<Image> decoded=new ArrayList<>();
            try{
                byte[] raw;
                if(uri==null){try(InputStream in=source.openRead()){raw=CurFile.read(in);}}
                else raw=incoming(uri);
                for(CurFile.Frame f:CurFile.parse(raw)){
                    Bitmap bitmap=f.pixels!=null?Bitmap.createBitmap(f.pixels,f.w,f.h,Bitmap.Config.ARGB_8888)
                        :BitmapFactory.decodeByteArray(raw,f.offset,f.length);
                    if(bitmap!=null&&bitmap.getWidth()==f.w&&bitmap.getHeight()==f.h){
                        Image image=new Image(f,bitmap);
                        if(image.factor>0)decoded.add(image);
                    }
                }
                if(decoded.isEmpty())throw new IOException();
                if(uri!=null)store(raw);
            }catch(IOException|RuntimeException e){decoded.clear();}
            host.runOnUiThread(()->{
                busy=false;
                Runnable updated=refresh;refresh=null;
                if(host.isFinishing()||host.isDestroyed())return;
                if(decoded.isEmpty()){error();return;}
                images.clear();images.addAll(decoded);
                String last=uri==null?prefs.getString("cursorPixels",""):"";
                Image best=images.get(0);
                for(Image candidate:images){
                    if(last.equals(candidate.entry.size())){best=candidate;break;}
                    if(candidate.entry.rank()<best.entry.rank())best=candidate;
                }
                choose(best);
                if(updated!=null)updated.run();
            });
        },"Boat-Cursor").start();
    }
    void draw(Canvas c,MenuPointer p,int percent){
        if(selected==null){arrow.draw(c,p,percent/100f);return;}
        CurFile.Frame f=selected.entry;
        // Keep the display transform used by the built-in arrow. Scaling around
        // the original hotspot keeps pointer input and the rendered image aligned.
        c.save();c.translate(p.x,p.y);c.scale(selected.factor,selected.factor);
        c.drawBitmap(selected.bitmap,-f.x,-f.y,filter);
        c.restore();
    }
}
