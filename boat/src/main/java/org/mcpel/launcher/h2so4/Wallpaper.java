package org.mcpel.launcher.h2so4;
import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;

final class Wallpaper {
    final Home ui;
    final File photo;
    final String[] modes={Language.get("daily14"),Language.get("cover14"),Language.get("stretch14"),Language.get("crop14")};
    int mode;
    float x,y,zoom;
    Bitmap bitmap;
    Wallpaper(Home h){
        ui=h;photo=new File(h.getFilesDir(),"wallpaper.img");
        mode=h.prefs.getInt("wall",0);
        x=h.prefs.getFloat("cropX",.5f);y=h.prefs.getFloat("cropY",.5f);zoom=h.prefs.getFloat("zoom",1);
        if(photo.isFile())load(null);
        else mode=0;
    }
    void settings(LinearLayout group){
        ui.instances.divide(group);
        ui.instances.entry(group,"display",Language.get("wall14"),modes[mode],null,this::show);
    }
    void show(){
        clear();
        String[] choices={modes[0],Language.get("pic14"),modes[1],modes[2],modes[3]};
        ui.instances.show(ui.instances.dialog(Language.get("wall14")).setItems(choices,(d,i)->{
            if(i==0){save(0,.5f,.5f,1);return;}
            if(i==1||bitmap==null){
                ui.prefs.edit().putInt("nextWall",i-1).apply();
                try{ui.startActivityForResult(DocumentTypes.image(),84);}
                catch(Exception ex){ui.instances.toast(Language.get("msg_no_file_picker_found"));}
            }else choose(i-1);
        }));
    }
    void choose(int i){
        if(i==3)crop();
        else if(i>0)save(i,.5f,.5f,1);
        else ui.instances.show(ui.instances.dialog(Language.get("wall14")).setItems(new String[]{modes[1],modes[2],modes[3]},(d,k)->choose(k+1)).setOnCancelListener(d->clear()));
    }
    File pending;
    void load(Uri uri){
        new Thread(()->{
            File file=photo;
            try{
                if(uri!=null){
                    DocumentTypes.check(ui,84,uri);
                    file=File.createTempFile("picture",".tmp",ui.getFilesDir());
                    try(InputStream in=ui.getContentResolver().openInputStream(uri);OutputStream out=new FileOutputStream(file)){
                        if(in==null)throw new IOException();
                        Loaders.copy(in,out,64*1024*1024,VerifiedFiles.ACTIVE);
                    }
                }
                Bitmap b=ImageDecoder.decodeBitmap(ImageDecoder.createSource(file),(decoder,info,source)->{
                    int max=Math.max(info.getSize().getWidth(),info.getSize().getHeight());
                    decoder.setAllocator(ImageDecoder.ALLOCATOR_SOFTWARE);
                    if(max>2400)decoder.setTargetSampleSize((max+2399)/2400);
                });
                File current=file;
                ui.runOnUiThread(()->{
                    if(ui.isDestroyed()||ui.isFinishing()){if(uri!=null)current.delete();return;}
                    if(uri!=null){
                        if(pending!=null)pending.delete();
                        pending=current;candidate=b;choose(ui.prefs.getInt("nextWall",0));
                    }else if(pending==null){bitmap=b;ui.art.redraw();}
                });
            }catch(Exception|OutOfMemoryError error){
                if(uri!=null&&!file.equals(photo))file.delete();
                ui.runOnUiThread(()->{if(!ui.isDestroyed())ui.instances.toast(error.getMessage()!=null&&error.getMessage().startsWith(Language.get("file_types"))?error.getMessage():Language.get("imgerr14"));});
            }
        },"HomeImage").start();
    }
    Bitmap candidate;
    void clear(){if(pending!=null)pending.delete();candidate=null;pending=null;}
    void save(int m,float a,float b,float z){
        if(m>0&&pending!=null){
            try{Files.move(pending.toPath(),photo.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(IOException ex){ui.instances.toast(Language.get("imgerr14"));return;}
            bitmap=candidate;
        }
        clear();mode=m;x=a;y=b;zoom=z;
        ui.prefs.edit().putInt("wall",m).putFloat("cropX",a).putFloat("cropY",b).putFloat("zoom",z).apply();
        ui.art.redraw();ui.settings();
    }
    static RectF area(Bitmap b,float w,float h,float x,float y,float z){
        float s=Math.max(w/b.getWidth(),h/b.getHeight())*z;
        float bw=b.getWidth()*s,bh=b.getHeight()*s,left=(w-bw)*x,top=(h-bh)*y;
        return new RectF(left,top,left+bw,top+bh);
    }
    void draw(Canvas canvas,int w,int h,Paint p){
        canvas.drawBitmap(bitmap,null,mode==2?new RectF(0,0,w,h):area(bitmap,w,h,x,y,zoom),p);
    }
    void crop(){
        Bitmap image=candidate!=null?candidate:bitmap;
        if(image==null)return;
        class Crop extends View {
            float a=candidate==null?x:.5f,b=candidate==null?y:.5f,z=candidate==null?zoom:1;
            float px,py;
            final Paint brush=new Paint(Paint.FILTER_BITMAP_FLAG);
            final ScaleGestureDetector pinch=new ScaleGestureDetector(ui,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                public boolean onScale(ScaleGestureDetector d){z=Math.max(1,Math.min(6,z*d.getScaleFactor()));invalidate();return true;}
            });
            Crop(){super(ui);}
            protected void onDraw(Canvas c){c.drawBitmap(image,null,area(image,getWidth(),getHeight(),a,b,z),brush);}
            public boolean onTouchEvent(MotionEvent e){
                pinch.onTouchEvent(e);
                float nx=e.getX(),ny=e.getY();
                if(e.getActionMasked()==MotionEvent.ACTION_MOVE&&e.getPointerCount()==1){
                    RectF r=area(image,getWidth(),getHeight(),a,b,z);
                    a=Math.min(1,Math.max(0,a-(nx-px)/Math.max(1,r.width()-getWidth())));
                    b=Math.min(1,Math.max(0,b-(ny-py)/Math.max(1,r.height()-getHeight())));
                    invalidate();
                }
                px=nx;py=ny;return true;
            }
        }
        Crop view=new Crop();
        int h=Math.round(ui.root.getHeight()*.55f);
        FrameLayout frame=new FrameLayout(ui);
        frame.addView(view,new FrameLayout.LayoutParams(Math.round(ui.root.getWidth()*.55f),h,Gravity.CENTER));
        ui.instances.show(ui.instances.dialog(Language.get("drag14")).setView(frame)
            .setPositiveButton(Language.get("msg_save"),(d,k)->save(3,view.a,view.b,view.z))
            .setNegativeButton(Language.get("msg_cancel"),(d,k)->clear()).setOnCancelListener(d->clear()));
    }
}
