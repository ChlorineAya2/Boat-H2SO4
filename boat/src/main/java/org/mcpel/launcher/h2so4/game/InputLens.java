package org.mcpel.launcher.h2so4.game;

import android.graphics.*;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.*;
import org.mcpel.launcher.h2so4.app.BoatColors;
import static org.mcpel.launcher.h2so4.app.Language.get;

final class InputLens extends View {
    private final TouchPad pad;
    private final View source;
    private final BoatColors colors;
    private final LensBounds box=new LensBounds();
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF content=new RectF();
    private final RectF options=new RectF();
    private float trackStart,trackEnd;
    private boolean expanded,choosing;
    private int savedX,savedY,sideX,sideY,startW,startH;
    private float windowScale,initialScale;
    private final Rect shown=new Rect(),requested=new Rect();
    private final int bar,gap,slop;
    private HandlerThread thread;
    private Handler worker;
    private Bitmap front,back,texture;
    private int field,serial,copySerial,mode,startX,startY;
    private boolean closed,busy,drag,placed,panned;
    private float u,v,du,dv,downX,downY,oldU,oldV;
    private final Runnable sample=this::capture;

    InputLens(TouchPad pad,View source){
        super(pad.getContext());this.pad=pad;this.source=source;
        colors=new BoatColors(getContext());setVisibility(GONE);
        windowScale=pad.settings.lensWindowScale();
        setContentDescription(get("input_lens"));setFocusable(false);
        slop=ViewConfiguration.get(getContext()).getScaledTouchSlop();
        gap=dp(4);bar=dp(32);
        setElevation(dp(4));
    }
    private int dp(int n){return Math.round(n*getResources().getDisplayMetrics().density);}
    void newSession(){closed=false;field=0;}
    void hideLens(){
        if(getVisibility()==GONE)return;
        serial++;mode=0;choosing=false;removeCallbacks(sample);setVisibility(GONE);shown.setEmpty();
    }
    void position(int id,int covered,float l,float t,float r,float b){
        int w=pad.getWidth(),h=pad.getHeight();
        if(closed||w<=0||h<=0||r<=l||b<=t){hideLens();return;}
        box.left=box.top=gap;box.right=w-gap;box.bottom=h-covered-gap;
        WindowInsets insets=pad.getRootWindowInsets();
        DisplayCutout cut=insets==null?null:insets.getDisplayCutout();
        if(cut!=null){box.left+=cut.getSafeInsetLeft();box.right-=cut.getSafeInsetRight();box.top+=cut.getSafeInsetTop();}
        int dy=Math.round(source.getTranslationY());
        box.fieldLeft=(int)(w*l)-gap;box.fieldRight=(int)Math.ceil(w*r)+gap;
        box.fieldTop=(int)(h*t)+dy-gap;box.fieldBottom=(int)Math.ceil(h*b)+dy+gap;
        int baseW=Math.min(dp(254),w/2),baseH=Math.min(dp(106),h/3);
        int windowW=Math.round(baseW*windowScale),windowH=Math.round(baseH*windowScale);
        box.overlap=pad.settings.lensOverlap;
        boolean couldSwitch=box.windowAvailable,wasExpanded=expanded;
        expanded=box.layout(placed?savedX:box.right-windowW,placed?savedY:box.bottom-windowH,
                windowW,windowH,dp(100),bar+gap+1);
        // GUI 缩放或键盘高度变化时，同时撤销已打开的选择弹窗及未抬手的旧手势。
        if(couldSwitch!=box.windowAvailable||wasExpanded!=expanded){
            mode=0;choosing=false;options.setEmpty();invalidate();
        }
        if(box.h<=bar+gap||box.w<dp(100)){hideLens();return;}
        ViewGroup.LayoutParams p=getLayoutParams();
        if(p.width!=box.w||p.height!=box.h){
            p.width=box.w;p.height=box.h;setLayoutParams(p);
            content.set(gap,bar,box.w-gap,box.h-gap);
            trackEnd=box.w-dp(box.w<dp(210)?102:110);
            trackStart=dp(54);
            if(expanded){trackStart=Math.max(dp(20),box.w/2f-dp(100));trackEnd=Math.min(trackEnd,box.w/2f+dp(100));}
            if(mode!=6)field=0;
            serial++;
        }
        setX(box.x);setY(box.y);
        // 取景中心随新焦点变化，同一个输入框内允许玩家自由平移，不在下一帧抢回中心。
        float nextW=LensBounds.span(content.width(),w,pad.settings.lensZoom);
        float nextH=LensBounds.span(content.height(),h,pad.settings.lensZoom);
        if(field!=id||du!=nextW||dv!=nextH){
            // 未平移时对准输入框开头，防止由原大调至放大时截断首字。手动平移后以取景中心为准。
            boolean fresh=field!=id;
            if(fresh)panned=false;
            float centerX=panned?u+du/2:Math.min((l+r)/2,l+nextW*.44f);
            float centerY=panned?v+dv/2:(t+b)/2;
            if(fresh){field=id;shown.setEmpty();mode=0;}
            serial++;du=nextW;dv=nextH;
            u=LensBounds.origin(centerX,du);v=LensBounds.origin(centerY,dv);
        }
        if(getVisibility()!=VISIBLE){setVisibility(VISIBLE);post(sample);}
    }
    void setZoom(int percent){
        pad.settings.lensZoom=LensBounds.zoom(percent);
        pad.keyboard.updateLens();invalidate();
        if(!busy&&getVisibility()==VISIBLE){removeCallbacks(sample);post(sample);}
    }
    private boolean hasTrack(){return trackEnd-trackStart>=dp(32);}
    private void slide(float x){
        setZoom(LensBounds.MIN_ZOOM+Math.round((x-trackStart)/(trackEnd-trackStart)*(LensBounds.MAX_ZOOM-LensBounds.MIN_ZOOM)));
    }
    private Bitmap bitmap(Bitmap old,int w,int h){
        return old!=null&&old.getWidth()==w&&old.getHeight()==h?old:Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
    }
    // 只采游戏渲染层，绝不截取系统键盘、悬浮窗或其他应用。每次只允许一帧在途，关闭即停止采样。
    private void capture(){
        if(busy||getVisibility()!=VISIBLE||!isAttachedToWindow())return;
        if(!hasWindowFocus()||!source.isShown()||mode==6){postDelayed(sample,100);return;}
        int w=pad.inputWidth,h=pad.inputHeight;
        int sw=Math.max(1,Math.round(du*w)),sh=Math.max(1,Math.round(dv*h));
        int x=LensBounds.clip(Math.round(u*w),0,w-sw),y=LensBounds.clip(Math.round(v*h),0,h-sh);
        requested.set(x,y,x+sw,y+sh);copySerial=serial;
        busy=true;
        try{
            back=bitmap(back,(int)content.width(),(int)content.height());
            if(source instanceof TextureView){
                TextureView tv=(TextureView)source;
                texture=bitmap(texture,Math.min(w,pad.getWidth()),Math.min(h,pad.getHeight()));
                if(!tv.isAvailable()||tv.getBitmap(texture)==null){sampled(-1);return;}
                Rect area=new Rect(Math.round(x*texture.getWidth()/(float)w),Math.round(y*texture.getHeight()/(float)h),
                    Math.round((x+sw)*texture.getWidth()/(float)w),Math.round((y+sh)*texture.getHeight()/(float)h));
                new Canvas(back).drawBitmap(texture,area,new Rect(0,0,back.getWidth(),back.getHeight()),null);
                sampled(PixelCopy.SUCCESS);return;
            }
            Surface surface=((SurfaceView)source).getHolder().getSurface();
            if(!surface.isValid()){sampled(-1);return;}
            if(worker==null){
                thread=new HandlerThread("Boat input lens");thread.start();worker=new Handler(thread.getLooper());
            }
            Handler ui=getHandler();Bitmap dest=back;Rect area=new Rect(requested);
            worker.post(()->{
                try{PixelCopy.request(surface,area,dest,this::sampled,ui);}
                catch(RuntimeException e){ui.post(()->sampled(-1));}
            });
        }catch(RuntimeException ex){sampled(-1);}
    }
    private void sampled(int result){
        busy=false;
        if(!isAttachedToWindow()||getVisibility()!=VISIBLE)return;
        if(copySerial==serial&&result==PixelCopy.SUCCESS){
            // OpenGL 的透明通道可能为零，但屏幕上的游戏层实际是不透明的。
            back.setHasAlpha(false);
            Bitmap old=front;front=back;back=old;shown.set(requested);invalidate();
        }
        removeCallbacks(sample);
        postDelayed(sample,result==PixelCopy.SUCCESS?(mode==2?16:75):220);
    }
    @Override protected void onDetachedFromWindow(){
        hideLens();if(thread!=null)thread.quitSafely();super.onDetachedFromWindow();
    }
    @Override protected void onDraw(Canvas c){
        float mid=dp(28),y=bar/2f;
        // 只在边框和工具区域绘制主题色。放大画面没有半透明底色或滤镜。
        paint.setColor(colors.CARD);
        c.drawRoundRect(0,0,box.w,bar,dp(10),dp(10),paint);
        c.drawRect(0,bar/2,box.w,bar,paint);
        c.drawRect(0,bar,gap,box.h,paint);c.drawRect(box.w-gap,bar,box.w,box.h,paint);
        c.drawRect(gap,box.h-gap,box.w-gap,box.h,paint);
        paint.setColor(colors.MUTED);
        if(!expanded)c.drawRoundRect(mid-dp(12),y-dp(2),mid+dp(12),y+dp(2),gap,gap,paint);
        if(hasTrack()){
            float p=(pad.settings.lensZoom-LensBounds.MIN_ZOOM)/(float)(LensBounds.MAX_ZOOM-LensBounds.MIN_ZOOM);
            float thumb=trackStart+(trackEnd-trackStart)*p;
            paint.setStrokeCap(Paint.Cap.ROUND);paint.setStrokeWidth(dp(3));paint.setAlpha(88);
            c.drawLine(trackStart,y,trackEnd,y,paint);
            paint.setColor(colors.ACC);c.drawLine(trackStart,y,thumb,y,paint);
            c.drawCircle(thumb,y,dp(6),paint);
        }
        paint.setColor(colors.FG);paint.setStrokeWidth(dp(2));paint.setStrokeCap(Paint.Cap.ROUND);
        int x=box.w-dp(35),r=dp(5);
        c.drawLine(x-r,y-r,x+r,y+r,paint);c.drawLine(x-r,y+r,x+r,y-r,paint);
        x-=dp(42);r=dp(7);
        if(box.windowAvailable)for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
            c.drawLine(x+a*r,y+b*r,x+a*r*.4f,y+b*r,paint);
            c.drawLine(x+a*r,y+b*r,x+a*r,y+b*r*.4f,paint);
        }
        if(front!=null&&!shown.isEmpty()){
            // 旧版 GL 画面有无效的 alpha，先按不透明游戏表面合成，再统一控制透出背景的程度。
            // 边框、把手、尺寸选项不参与半透明合成，两种模式下都能清晰操作。
            boolean translucent=pad.settings.lensTranslucent;
            int layer=translucent?c.saveLayerAlpha(content,178):-1;
            paint.setColor(Color.BLACK);c.drawRect(content,paint);
            c.drawBitmap(front,null,content,null);
            if(translucent)c.restoreToCount(layer);
        }
        if(mode==7){
            paint.setColor(colors.CARD);c.drawRoundRect(box.w/2f-dp(25),bar,box.w/2f+dp(25),bar+dp(22),gap,gap,paint);
            paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(dp(13));paint.setColor(colors.FG);
            c.drawText(pad.settings.lensZoom+"%",box.w/2f,bar+dp(16),paint);
        }
        if(!expanded){
            paint.setColor(colors.ACC);paint.setStrokeWidth(dp(3));
            for(int a:new int[]{-1,1})for(int b:new int[]{-1,1}){
                float px=a<0?gap/2f:box.w-gap/2f,py=b<0?gap/2f:box.h-gap/2f;
                c.drawLine(px,py,px-a*dp(12),py,paint);
                c.drawLine(px,py,px,py-b*dp(12),paint);
            }
        }
        // 在同一层绘制选择弹窗，避免系统弹窗抢走输入框焦点、收起键盘。
        if(choosing&&box.windowAvailable){
            float edge=box.w-gap*2;
            options.set(Math.max(gap,edge-dp(208)),bar,edge,Math.min(box.h-gap,bar+dp(45)));
            paint.setColor(colors.CARD);c.drawRoundRect(options,dp(13),dp(13),paint);
            float half=options.width()/2;
            paint.setColor(colors.ACC);float l=options.left+(expanded?half:0)+gap;
            c.drawRoundRect(l,options.top+gap,l+half-gap*2,options.bottom-gap,dp(12),dp(12),paint);
            paint.setTextAlign(Paint.Align.CENTER);paint.setTextSize(Math.min(dp(14),options.height()*.45f));
            float baseline=options.centerY()-(paint.ascent()+paint.descent())/2;
            paint.setColor(expanded?colors.FG:colors.ON_ACC);c.drawText(get("lens_normal"),options.left+half/2,baseline,paint);
            paint.setColor(expanded?colors.ON_ACC:colors.FG);c.drawText(get("lens_full"),edge-half/2,baseline,paint);
        }
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        float x=e.getRawX(),y=e.getRawY();
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:
                downX=x;downY=y;startX=box.x;startY=box.y;oldU=u;oldV=v;drag=false;
                sideX=e.getX()<box.w/2?-1:1;sideY=e.getY()<box.h/2?-1:1;
                startW=box.w;startH=box.h;initialScale=windowScale;
                if(!expanded&&!choosing&&Math.min(e.getX(),box.w-e.getX())<dp(18)&&Math.min(e.getY(),box.h-e.getY())<dp(18))mode=6;
                else if(e.getY()<bar){
                    if(e.getX()>box.w-dp(56))mode=3;
                    else if(box.windowAvailable&&e.getX()>box.w-dp(98))mode=4;
                    else if(hasTrack()&&e.getX()>=trackStart-dp(9)&&e.getX()<=trackEnd+dp(9)){
                        choosing=false;mode=7;slide(e.getX());
                    }
                    else mode=expanded?0:1;
                }else mode=choosing?5:2;
                break;
            case MotionEvent.ACTION_POINTER_DOWN:case MotionEvent.ACTION_CANCEL:mode=0;invalidate();break;
            case MotionEvent.ACTION_MOVE:
                float dx=x-downX,dy=y-downY;
                if(mode==7){slide(e.getX());break;}
                if(Math.hypot(dx,dy)>slop)drag=true;
                if(!drag)break;
                if(mode==6){
                    // 对角固定，沿对角线投影手指位移，按当前避让规则限制窗口尺寸。
                    float ratio=1+(sideX*dx*startW+sideY*dy*startH)/(startW*startW+startH*startH);
                    int ax=startX+(sideX<0?startW:0),ay=startY+(sideY<0?startH:0);
                    float target=box.resize(initialScale,ratio,ax,ay,sideX,sideY,
                        Math.min(dp(254),pad.getWidth()/2),Math.min(dp(106),pad.getHeight()/3));
                    if(target>0){
                        windowScale=target;placed=true;savedX=box.x;savedY=box.y;
                        pad.keyboard.updateLens();invalidate();
                    }
                }else if(mode==1&&box.place(startX+Math.round(dx),startY+Math.round(dy))){
                    placed=true;savedX=box.x;savedY=box.y;setX(box.x);setY(box.y);
                }else if(mode==2){
                    panned=true;
                    u=LensBounds.origin(oldU+du/2-dx*du/content.width(),du);
                    v=LensBounds.origin(oldV+dv/2-dy*dv/content.height(),dv);
                    if(!busy){removeCallbacks(sample);post(sample);}
                }
                break;
            case MotionEvent.ACTION_UP:
                if(mode==6&&drag)pad.settings.lensPrefs.edit().putFloat("inputLensScale",windowScale).apply();
                if(mode==7){
                    slide(e.getX());mode=0;
                    pad.settings.lensPrefs.edit().putInt("lensZoom",pad.settings.lensZoom).apply();
                    invalidate();break;
                }
                if(!drag&&Math.hypot(x-downX,y-downY)<=slop){
                    if(mode==3){closed=true;hideLens();}
                    else if(mode==4&&box.windowAvailable){choosing=!choosing;invalidate();}
                    else if(mode==5&&box.windowAvailable&&options.contains(e.getX(),e.getY())){
                        box.chooseFull(e.getX()>options.centerX());choosing=false;
                        pad.keyboard.updateLens();invalidate();
                    }
                    else if(mode==2&&content.contains(e.getX(),e.getY())&&!shown.isEmpty()){
                        // 用用户真正看到的帧回算坐标，避免拖动时误点下一帧中的按钮。
                        float a=shown.left+(e.getX()-content.left)*shown.width()/content.width();
                        float b=shown.top+(e.getY()-content.top)*shown.height()/content.height();
                        pad.lensClick(a/pad.inputWidth,b/pad.inputHeight,field);
                    }
                }
                mode=0;break;
        }
        return true;
    }
}
