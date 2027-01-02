package org.mcpel.launcher.h2so4.home;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.app.DialogScroll;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.files.DocumentTypes;
import org.mcpel.launcher.h2so4.loader.Loaders;

import android.app.*;
import android.content.*;
import android.graphics.*;
import android.net.Uri;
import android.view.*;
import android.widget.*;
import java.io.*;
import java.nio.file.*;

public final class Wallpaper {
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
        if(mode>0&&photo.isFile())load(null);
        else mode=0;
    }
    public void settings(LinearLayout group){
        ui.instances.divide(group);
        ui.instances.entry(group,"display",Language.get("wall14"),modes[mode],null,this::show);
    }
    void show(){
        clear();
        LinearLayout list=ui.box(null,false,-1,-2);ui.pad(list,16,8,16,6);
        ui.option(list,modes[0],Language.get("wall_time"),mode==0,true,()->{
            ui.instances.dismiss();save(0,.5f,.5f,1);
        });
        ui.option(list,Language.get("pic14"),null,mode>0,true,()->{
            ui.instances.dismiss();
            try{ui.startActivityForResult(DocumentTypes.image(),84);}
            catch(ActivityNotFoundException|SecurityException ex){ui.instances.toast(Language.get("msg_no_file_picker_found"));}
        });
        ui.pad(ui.text(list,Language.get("wall_note"),13,40,ui.MUTED,false),16,10,16,0);
        ui.instances.show(ui.instances.dialog(Language.get("wall14")).setView(DialogScroll.wrap(list))
            .setNegativeButton(Language.get("msg_cancel"),null));
    }
    void choose(){
        ui.instances.show(ui.instances.dialog(Language.get("wall_fit"))
            .setItems(new String[]{modes[1],modes[2],modes[3]},(d,k)->{
                if(k==2)crop();else save(k+1,.5f,.5f,1);
            }).setNegativeButton(Language.get("msg_cancel"),(d,k)->clear()).setOnCancelListener(d->clear()));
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
                        pending=current;candidate=b;choose();
                    }else if(mode>0&&bitmap==null){bitmap=b;ui.art.redraw();}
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
        if(m>0){
            if(pending==null||candidate==null)return;
            try{Files.move(pending.toPath(),photo.toPath(),StandardCopyOption.ATOMIC_MOVE,StandardCopyOption.REPLACE_EXISTING);}
            catch(IOException ex){clear();ui.instances.toast(Language.get("imgerr14"));return;}
            bitmap=candidate;
        }else bitmap=null;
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
        Bitmap image=candidate;
        if(image==null)return;
        class Crop extends View {
            float a=.5f,b=.5f,z=1;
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
        // 旋转期间保留缩放与取景点，按弹窗实际可用区域重算预览比例，避免平板横屏裁掉两侧。
        FrameLayout frame=new FrameLayout(ui){
            @Override protected void onMeasure(int w,int h){
                int width=Math.max(1,ui.root.getWidth()),height=Math.max(1,ui.root.getHeight());
                float scale=Math.min(.55f,MeasureSpec.getSize(w)/(float)width);
                if(MeasureSpec.getMode(h)!=MeasureSpec.UNSPECIFIED)scale=Math.min(scale,MeasureSpec.getSize(h)/(float)height);
                view.getLayoutParams().width=Math.round(width*scale);
                view.getLayoutParams().height=Math.round(height*scale);
                super.onMeasure(w,h);
            }
        };
        frame.addView(view,new FrameLayout.LayoutParams(-2,-2,Gravity.CENTER));
        ui.instances.show(ui.instances.dialog(Language.get("drag14")).setView(frame)
            .setPositiveButton(Language.get("msg_save"),(d,k)->save(3,view.a,view.b,view.z))
            .setNegativeButton(Language.get("msg_cancel"),(d,k)->clear()).setOnCancelListener(d->clear()));
    }
}
