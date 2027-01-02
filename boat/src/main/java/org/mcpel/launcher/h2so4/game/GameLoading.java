package org.mcpel.launcher.h2so4.game;

import android.graphics.*;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.SystemClock;
import android.util.Log;
import android.view.*;
import java.io.*;
import java.util.Random;
import org.mcpel.launcher.h2so4.app.SkyPhase;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Keep the game surface live underneath until it actually displays content. */
final class GameLoading extends android.widget.FrameLayout {
    private final TouchPad pad;
    private final View display;
    private final String title,tip=get("launch_tip"),mouseTip=get("launch_lmb");
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    private final RectF islandBox=new RectF();
    private final Rect islandCrop=new Rect(24,36,324,337);
    private final float[] stars=new float[144];
    private LinearGradient sky;
    private SkyPhase phase;
    private final Runnable clock=new Runnable(){
        public void run(){updateSky();postDelayed(this,30000);}
    };
    private final long born=SystemClock.uptimeMillis();
    private String status="";
    private Bitmap island;
    private boolean watching;
    private long nextSample;
    private final Bitmap sample=Bitmap.createBitmap(48,27,Bitmap.Config.ARGB_8888);
    private final int[] pixels=new int[48*27];
    private HandlerThread worker;
    private Handler copier;
    private final Runnable fallback=()->reveal("frame check timed out");
    private final Runnable probe=this::probeSurface;

    GameLoading(Menu host,View display,TouchPad pad,String version){
        super(host);this.pad=pad;this.display=display;title="Minecraft "+version;
        setClickable(true);
        // 加载层可能因渲染器黑屏一直等不到首帧，退出入口必须独立于游戏触控层。
        setWillNotDraw(false);
        android.widget.TextView exit=pad.settings.forceButton(host,()->{});
        float density=getResources().getDisplayMetrics().density;
        LayoutParams params=new LayoutParams(Math.round(106*density),Math.round(44*density),Gravity.TOP|Gravity.RIGHT);
        params.topMargin=Math.round(10*density);params.rightMargin=Math.round(18*density);
        android.graphics.drawable.GradientDrawable pill=new android.graphics.drawable.GradientDrawable();
        pill.setColor(new org.mcpel.launcher.h2so4.app.BoatColors(host).CARD);pill.setCornerRadius(22*density);
        exit.setBackground(pill);
        addView(exit,params);
        paint.setTextAlign(Paint.Align.CENTER);
        Random random=new Random(43);
        for(int i=0;i<stars.length;i++)stars[i]=random.nextFloat();
        updateSky();
    }
    @Override protected void onAttachedToWindow(){
        super.onAttachedToWindow();postDelayed(clock,30000);
    }
    private void updateSky(){
        SkyPhase now=SkyPhase.now();
        if(now==phase)return;
        boolean reload=phase==null||!phase.island().equals(now.island());
        phase=now;
        int[] colors;
        switch(now){
            case DAWN:colors=new int[]{0xfff6b99f,0xffffe1be,0xffcae8e7};break;
            case DAY:colors=new int[]{0xffa8ddf5,0xffc6ecf6,0xffe6f6dc};break;
            case DUSK:colors=new int[]{0xff73678f,0xffecab91,0xffffd8aa};break;
            default:colors=new int[]{0xff101b31,0xff24445a};
        }
        sky=new LinearGradient(0,0,0,600,colors,null,Shader.TileMode.CLAMP);
        if(!reload)return;
        try(InputStream in=getContext().getAssets().open(now.island())){
            BitmapFactory.Options opts=new BitmapFactory.Options();opts.inSampleSize=4;
            island=BitmapFactory.decodeStream(in,null,opts);
        }catch(IOException ignored){}
    }
    private void cloud(Canvas c,float x,float y,float scale){
        c.save();c.translate(x,y);c.scale(scale,scale);
        paint.setColor(phase==SkyPhase.DUSK?0x41ffe6d3:0x70ffffff);
        c.drawRect(0,-10,84,0,paint);c.drawRect(13,-19,68,-10,paint);
        c.drawRect(31,-27,56,-19,paint);c.drawRect(17,6,40,9,paint);c.restore();
    }
    private void sunlight(Canvas c,float w){
        boolean dusk=phase==SkyPhase.DUSK;
        float x=w*.81f,y=phase==SkyPhase.DAY?98:158;
        paint.setColor(dusk?0x22ffca85:0x36fffbd5);
        for(int r=68;r>32;r-=12)c.drawCircle(x,y,r,paint);
        paint.setColor(dusk?0xffffbf81:0xfffff1b7);
        c.drawCircle(x,y,32,paint);
        cloud(c,w*.09f,145,1.45f);cloud(c,w*.23f,80,.74f);
        cloud(c,w*.78f,260,1.25f);cloud(c,-15,370,1.8f);
    }
    void status(String text){
        status=text;setContentDescription(title+"  "+text+"  "+tip+"  "+mouseTip);invalidate();
    }
    private float fit(String text,float size,float limit){
        paint.setTextSize(size);
        float width=paint.measureText(text);
        if(width>limit)paint.setTextSize(size*limit/width);
        return Math.min(limit,width);
    }
    @Override protected void onDraw(Canvas c){
        float unit=getHeight()/600f;
        if(unit<=0)return;
        float w=getWidth()/unit,mid=w/2,box=Math.min(400,w*.65f);
        c.save();c.scale(unit,unit);
        paint.setShader(sky);c.drawRect(0,0,w,600,paint);paint.setShader(null);
        boolean night=phase==SkyPhase.NIGHT;
        if(!night)sunlight(c,w);
        else for(int i=0;i<stars.length;i+=2){
            float x=stars[i]*w,y=stars[i+1]*560;
            if(Math.abs(x-mid)<box*.60f&&y>267)continue;
            paint.setColor(i%6==0?0x9bdaefff:0x50daefff);
            c.drawCircle(x,y,i%8==0?1.8f:1.1f,paint);
            if(i%18==0){c.drawRect(x-4,y-.6f,x+4,y+.6f,paint);c.drawRect(x-.6f,y-4,x+.6f,y+4,paint);}
        }
        long elapsed=SystemClock.uptimeMillis()-born;
        paint.setColor(Color.WHITE);
        if(island!=null){
            islandBox.set(mid-121,41,mid+121,283);
            c.drawBitmap(island,islandCrop,islandBox,paint);
        }
        paint.setColor(night?Color.WHITE:0xff182c42);
        paint.setFakeBoldText(true);
        fit(title,34,w*.84f);c.drawText(title,mid,329,paint);
        paint.setFakeBoldText(false);paint.setColor(night?0xffc7dcee:0xff35465b);
        fit(status,21,w*.85f);c.drawText(status,mid,370,paint);
        paint.setColor(night?0x36d9edff:0x30233750);
        c.drawRoundRect(mid-box/2,399,mid+box/2,406,4,4,paint);
        float offset=(float)Math.sin(elapsed*Math.PI/1200)*box*.35f;
        paint.setColor(night?0xffa2e8dc:0xff344f65);
        c.drawRoundRect(mid+offset-box*.15f,399,mid+offset+box*.15f,406,4,4,paint);
        float span=Math.max(fit(tip,21,w*.88f-100),fit(mouseTip,19,w*.88f-100));
        paint.setColor(night?0x52091729:0xc91d3148);
        c.drawRoundRect(mid-span/2-59,457,mid+span/2+59,561,28,28,paint);
        c.save();c.translate(mid-span/2-21,509);c.scale(.87f,.87f);
        pad.settings.drawLaunchIcon(c);c.restore();
        paint.setColor(0xffedf5ff);
        fit(tip,21,span);c.drawText(tip,mid+29,492-(paint.ascent()+paint.descent())/2,paint);
        paint.setColor(0xffc2dae9);fit(mouseTip,19,span);
        c.drawText(mouseTip,mid+29,526-(paint.ascent()+paint.descent())/2,paint);
        c.restore();
        if(isShown())postInvalidateDelayed(33);
    }

    void watch(){
        watching=true;status(get("launch_wait"));
        // Unsupported readback must never leave a working game behind an overlay.
        postDelayed(fallback,90000);
        if(display instanceof SurfaceView){
            worker=new HandlerThread("Boat-FirstFrame");worker.start();
            copier=new Handler(worker.getLooper());
            postDelayed(probe,200);
        }
    }
    private boolean hasContent(){
        sample.getPixels(pixels,0,48,0,0,48,27);
        int bright=0;
        for(int p:pixels){
            if((Color.red(p)>24||Color.green(p)>24||Color.blue(p)>24)&&++bright>=4)return true;
        }
        return false;
    }
    // SDL owns a TextureView. Read only on actual buffer updates and stop after startup.
    void textureUpdated(){
        if(!watching||SystemClock.uptimeMillis()<nextSample)return;
        nextSample=SystemClock.uptimeMillis()+150;
        try{
            if(((TextureView)display).getBitmap(sample)!=null&&hasContent())reveal("texture");
        }catch(RuntimeException e){reveal("texture readback unavailable");}
    }
    private int failures;
    private void probeSurface(){
        if(!watching)return;
        Surface src=((SurfaceView)display).getHolder().getSurface();
        if(!isShown()||!src.isValid()){postDelayed(probe,250);return;}
        // Older PixelCopy implementations can block the calling thread on a GPU fence.
        Handler ui=getHandler();
        copier.post(()->{
            try{
                PixelCopy.request(src,sample,this::sampled,ui);
            }catch(RuntimeException e){ui.post(()->sampled(PixelCopy.ERROR_UNKNOWN));}
        });
    }
    // Surface 创建后可能还没有游戏画面。等采样到内容再撤掉加载页，连续读取失败时也要放行。
    private void sampled(int result){
        if(!watching)return;
        if(result==PixelCopy.SUCCESS&&hasContent()){reveal("surface");return;}
        if(result==PixelCopy.SUCCESS||result==PixelCopy.ERROR_SOURCE_NO_DATA)failures=0;
        else if(++failures>=6){reveal("surface readback unavailable");return;}
        postDelayed(probe,180);
    }
    private void stop(){
        watching=false;removeCallbacks(probe);removeCallbacks(fallback);removeCallbacks(clock);
        if(worker!=null){worker.quitSafely();worker=null;copier=null;}
    }
    private void reveal(String reason){
        if(!watching)return;
        stop();
        Log.i(Menu.TAG,"Game view ready ("+reason+") after "+(SystemClock.uptimeMillis()-born)+"ms");
        pad.setVisibility(VISIBLE);
        animate().alpha(0).setDuration(220).withEndAction(()->{
            setVisibility(GONE);island=null;
            if(getParent() instanceof ViewGroup)((ViewGroup)getParent()).removeView(this);
        }).start();
    }
    @Override protected void onDetachedFromWindow(){stop();super.onDetachedFromWindow();}
}
