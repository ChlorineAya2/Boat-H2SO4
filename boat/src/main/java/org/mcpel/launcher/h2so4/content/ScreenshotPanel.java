package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.home.Home;
import android.app.AlertDialog;
import android.graphics.*;
import android.view.*;
import android.widget.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

final class ScreenshotPanel {
    final ContentPage page;
    final Home ui;
    GridView grid;
    ScreenshotPanel(ContentPage page){this.page=page;ui=page.ui;}
    void load(List<Screenshots.Shot> remove){
        int gen=++page.generation;
        page.body.removeAllViews();
        if(grid!=null){ui.modal.removeView(grid);grid=null;}
        ui.content.setLayoutParams(new LinearLayout.LayoutParams(-1,-2));
        ui.pad(page.body,16,0,16,0);
        page.body.addView(new ProgressBar(ui),-1,ui.u(46));
        page.worker.execute(()->{
            List<Screenshots.Shot> items=new ArrayList<>();
            String problem=null;
            try{
                Screenshots folder=new Screenshots(page.db.profiles,page.profile,page.player);
                if(remove!=null)try{folder.deleteAll(remove);}catch(Exception e){problem=ContentPage.message(e);}
                for(Screenshots.Shot shot:folder.list()){
                    LocalContent.check();
                    BitmapFactory.Options opts=new BitmapFactory.Options();opts.inJustDecodeBounds=true;
                    BitmapFactory.decodeFile(shot.file.getPath(),opts);
                    if(opts.outWidth<1||opts.outHeight<1||opts.outWidth>32768||opts.outHeight>32768)continue;
                    shot.width=opts.outWidth;shot.height=opts.outHeight;
                    items.add(shot);
                }
            }catch(Exception error){problem=ContentPage.message(error);}
            String message=problem;
            ui.runOnUiThread(()->{
                if(!page.active(gen))return;
                page.body.removeAllViews();page.count.setText("  ·  "+items.size());
                if(message!=null)ui.text(page.body,message,14,40,ui.ERROR,false);
                if(items.isEmpty()){
                    ui.text(page.body,get("shots_empty"),15,96,ui.MUTED,false).setGravity(Gravity.CENTER);return;
                }
                BatchDelete.button(page,items,s->s.file.getName(),this::load);
                grid=new GridView(ui);
                grid.setNumColumns(GridView.AUTO_FIT);grid.setColumnWidth(ui.u(148));
                grid.setVerticalSpacing(ui.u(10));grid.setHorizontalSpacing(ui.u(10));
                ui.pad(grid,16,4,16,20);grid.setClipToPadding(false);
                ui.modal.addView(grid,new LinearLayout.LayoutParams(-1,0,1));
                grid.setAdapter(new BaseAdapter(){
                    public int getCount(){return items.size();}
                    public Object getItem(int i){return items.get(i);}
                    public long getItemId(int i){return i;}
                    public View getView(int i,View old,ViewGroup parent){
                        ImageView view=old instanceof ImageView?(ImageView)old:new ImageView(ui);
                        if(old==null){
                            view.setLayoutParams(new AbsListView.LayoutParams(-1,ui.u(102)));
                            view.setScaleType(ImageView.ScaleType.CENTER_CROP);
                            view.setBackgroundColor(ui.CARD);
                            view.setOutlineProvider(new ViewOutlineProvider(){
                                public void getOutline(View tile,Outline outline){
                                    outline.setRoundRect(0,0,tile.getWidth(),tile.getHeight(),ui.u(15));
                                }
                            });
                            view.setClipToOutline(true);
                        }
                        if(!page.active(gen))return view;
                        Screenshots.Shot shot=items.get(i);
                        if(view.getTag()==shot)return view;
                        view.setContentDescription(shot.file.getName());view.setTag(shot);view.setImageDrawable(null);
                        page.worker.execute(()->{
                            if(gen!=page.generation)return;
                            Bitmap bitmap=decode(shot,320);
                            ui.runOnUiThread(()->{if(page.active(gen)&&view.getTag()==shot)view.setImageBitmap(bitmap);});
                        });
                        return view;
                    }
                });
                grid.setOnItemClickListener((v,row,i,id)->preview(items.get(i),gen));
            });
        });
    }
    // 缩略图只解码到展示尺寸，查看原图也限制解码像素，避免高分辨率截图撑爆应用堆。
    Bitmap decode(Screenshots.Shot shot,int edge){
        try{
            Screenshots folder=new Screenshots(page.db.profiles,page.profile,page.player);
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=1;
            long max=edge==320?150000:6000000;
            while(Math.max(shot.width,shot.height)/opts.inSampleSize>edge||
                    (long)shot.width*shot.height/opts.inSampleSize/opts.inSampleSize>max)opts.inSampleSize*=2;
            return BitmapFactory.decodeFile(folder.existing(shot).getPath(),opts);
        }catch(Exception|OutOfMemoryError bad){return null;}
    }
    void preview(Screenshots.Shot shot,int gen){
        Zoom view=new Zoom(ui);
        view.setMinimumHeight(ui.u(180));
        AlertDialog d=page.db.show(page.db.dialog(shot.file.getName()).setView(view)
            .setPositiveButton(get("msg_close"),null));
        Window window=d.getWindow();
        if(window!=null)window.setLayout(-1,-1);
        page.worker.execute(()->{
            Bitmap bitmap=decode(shot,4096);
            ui.runOnUiThread(()->{
                if(!page.active(gen)||!d.isShowing())return;
                if(bitmap==null){d.dismiss();page.db.toast(get("shots_invalid"));return;}
                view.setImageBitmap(bitmap);
            });
        });
    }
    static final class Zoom extends ImageView {
        float zoom=1,dx,dy;
        final ScaleGestureDetector scale;
        final GestureDetector drag;
        Zoom(Home ui){
            super(ui);setScaleType(ScaleType.FIT_CENTER);
            scale=new ScaleGestureDetector(ui,new ScaleGestureDetector.SimpleOnScaleGestureListener(){
                public boolean onScale(ScaleGestureDetector d){
                    float old=zoom;
                    zoom=Math.max(1,Math.min(6,zoom*d.getScaleFactor()));
                    dx=(dx-d.getFocusX()+getWidth()/2f)*zoom/old+d.getFocusX()-getWidth()/2f;
                    dy=(dy-d.getFocusY()+getHeight()/2f)*zoom/old+d.getFocusY()-getHeight()/2f;
                    adjust();return true;
                }
            });
            drag=new GestureDetector(ui,new GestureDetector.SimpleOnGestureListener(){
                public boolean onDown(MotionEvent e){return true;}
                public boolean onDoubleTap(MotionEvent e){
                    zoom=zoom>1?1:2.5f;dx=dy=0;adjust();return true;
                }
                public boolean onScroll(MotionEvent a,MotionEvent b,float x,float y){
                    if(!scale.isInProgress()){dx-=x;dy-=y;adjust();}return true;
                }
            });
        }
        void adjust(){
            float w=getWidth()*(zoom-1)/2,h=getHeight()*(zoom-1)/2;
            dx=Math.max(-w,Math.min(w,dx));dy=Math.max(-h,Math.min(h,dy));invalidate();
        }
        @Override protected void onDraw(Canvas canvas){
            canvas.save();canvas.translate(dx,dy);canvas.scale(zoom,zoom,getWidth()/2f,getHeight()/2f);
            super.onDraw(canvas);canvas.restore();
        }
        @Override public boolean onTouchEvent(MotionEvent e){
            scale.onTouchEvent(e);drag.onTouchEvent(e);return true;
        }
    }
}
