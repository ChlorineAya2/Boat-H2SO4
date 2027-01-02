package org.mcpel.launcher.h2so4.home;

import android.graphics.*;
import android.view.View;
import org.mcpel.launcher.h2so4.app.SkyPhase;
import java.io.*;
import java.util.Random;

final class SkyView extends View {
    // Both grove sprites have the same non-transparent bounds and uneven padding.
    private static final Rect ISLAND = new Rect(94,142,1297,1348);
    private final RectF islandFrame = new RectF();
    boolean dark;
    SkyPhase phase;
    Bitmap blur;
    final Home home;
    final Paint p=new Paint(Paint.ANTI_ALIAS_FLAG|Paint.FILTER_BITMAP_FLAG);
    Bitmap art;
    SkyView(Home home){
        super(home);this.home=home;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        update();
    }
    void update(){
        SkyPhase now=SkyPhase.now();
        if(now==phase)return;
        phase=now;dark=now==SkyPhase.NIGHT;
        try(InputStream in=home.getAssets().open(phase.island())){
            art=BitmapFactory.decodeStream(in);
        }catch(IOException ignored){}
        redraw();
    }
    final Runnable timer=new Runnable(){public void run(){update();postDelayed(this,30000);}};
    protected void onAttachedToWindow(){super.onAttachedToWindow();post(timer);}
    protected void onDetachedFromWindow(){removeCallbacks(timer);super.onDetachedFromWindow();}
    protected void onSizeChanged(int w,int h,int oldW,int oldH){redraw();}
    void sampleColors(){
        if(getWidth()==0||getHeight()==0||home.eye==null)return;
        Bitmap b=blurred();
        int split=Math.max(1,Math.min(b.getHeight()-1,home.inset*b.getHeight()/getHeight()));
        int bottom=Math.min(b.getHeight(),split+Math.max(1,home.u(64)*b.getHeight()/getHeight()));
        home.contrast(bright(b,0,split),bright(b,split,bottom));
    }
    boolean bright(Bitmap b,int from,int to){
        double total=0;int n=0;
        for(int y=from;y<to;y+=2)for(int x=0;x<b.getWidth();x+=2){
            total+=Color.luminance(b.getPixel(x,y));n++;
        }
        return total>n*.2;
    }
    void redraw(){blur=null;post(this::sampleColors);invalidate();if(home.glass!=null)home.glass.invalidate();}
    // Separable Gaussian kernel over a small preview, including on Android 9–11.
    Bitmap blurred(){
        if(blur!=null)return blur;
        int w=Math.max(1,getWidth()/10),h=Math.max(1,getHeight()/10);
        Bitmap b=Bitmap.createBitmap(w,h,Bitmap.Config.ARGB_8888);
        Canvas c=new Canvas(b);c.scale(.1f,.1f);draw(c);
        int[] src=new int[w*h],dst=new int[w*h],k={1,8,28,56,70,56,28,8,1};
        b.getPixels(src,0,w,0,0,w,h);
        for(int pass=0;pass<4;pass++){
            for(int y=0;y<h;y++)for(int x=0;x<w;x++){
                int r=0,g=0,blue=0;
                for(int i=-4;i<=4;i++){
                    int index=pass%2==0?y*w+Math.max(0,Math.min(w-1,x+i)):Math.max(0,Math.min(h-1,y+i))*w+x;
                    int color=src[index],weight=k[i+4];
                    r+=Color.red(color)*weight;g+=Color.green(color)*weight;blue+=Color.blue(color)*weight;
                }
                dst[y*w+x]=Color.rgb(r>>8,g>>8,blue>>8);
            }
            int[] tmp=src;src=dst;dst=tmp;
        }
        b.setPixels(src,0,w,0,0,w,h);return blur=b;
    }
    View glass(){
        return new View(home){
            final Paint paint=new Paint(Paint.FILTER_BITMAP_FLAG|Paint.ANTI_ALIAS_FLAG);
            protected void onDraw(Canvas c){
                if(home.art.getWidth()==0)return;
                int[] pos=new int[2],root=new int[2];getLocationInWindow(pos);home.art.getLocationInWindow(root);
                int left=root[0]-pos[0],top=root[1]-pos[1],w=getWidth(),h=getHeight();
                Path path=new Path();float r=home.u(30);
                path.addRoundRect(new RectF(0,0,w,home.tablet?h:h+r),r,r,Path.Direction.CW);c.clipPath(path);
                // 平板上卡片只是壁纸的一块裁剪区域，模糊层与原图共用同一套窗口坐标。
                c.drawBitmap(blurred(),null,new RectF(left,top,left+home.art.getWidth(),top+home.art.getHeight()),paint);
                c.drawColor((home.BG&0xffffff)|0xb9000000);
            }
        };
    }
    void cloud(Canvas c,float x,float y,float s){
        c.save();c.translate(x,y);c.scale(s,s);
        p.setColor(dark?0x203ea3be:0x9cffffff);
        Path path=new Path();
        path.moveTo(0,0);path.lineTo(0,-7);path.lineTo(14,-7);path.lineTo(14,-15);
        path.lineTo(27,-15);path.lineTo(27,-21);path.lineTo(48,-21);path.lineTo(48,-11);
        path.lineTo(63,-11);path.lineTo(63,-6);path.lineTo(75,-6);path.lineTo(75,0);
        path.close();c.drawPath(path,p);c.drawRect(18,5,42,8,p);c.restore();
    }
    private void drawOrb(Canvas c,float y){
        c.save();c.translate(301,y);
        float size=Math.min(1f,(y-.5f)/56f);
        c.scale(size,size);
        for(int i=3;i>0;i--){
            p.setColor(dark?0x0affffff:phase==SkyPhase.DUSK?0x17ffcb89:0x26ffffee);
            c.drawCircle(0,0,26+10*i,p);
        }
        p.setColor(dark?0xfff7efd1:phase==SkyPhase.DUSK?0xffffc28b:0xfffff5be);
        if(dark){
            // Subtract from the moon alone, leaving the sky and all three halo rings visible.
            Path moon=new Path(),cut=new Path();
            moon.addCircle(0,0,27,Path.Direction.CW);
            cut.addCircle(10,-8,23,Path.Direction.CW);
            moon.op(cut,Path.Op.DIFFERENCE);
            c.drawPath(moon,p);
        }else c.drawCircle(0,0,27,p);
        c.restore();
    }
    float islandCenterY(){return getHeight()*(home.wide?.53f:home.tablet?.39f:.5f);}
    @Override protected void onDraw(Canvas c){
        float w=getWidth(),h=getHeight();
        if(w<1||h<1)return;
        int full=getHeight();
        Wallpaper wall=home.wall;
        if(wall!=null&&wall.mode>0&&wall.bitmap!=null){
            c.drawColor(home.BG);wall.draw(c,getWidth(),full,pWithFullAlpha());return;
        }
        // Fixed horizon and artwork placement, even when all controls are hidden.
        c.drawColor(dark?0xff336e6c:0xff99d4bb);
        p.setShader(new LinearGradient(0,0,0,h,new int[]{dark?0xff142539:0xffd0f0fb,dark?0xff203f57:0xffbce8f3,dark?0xff27565b:0xffe6f6dc},null,Shader.TileMode.CLAMP));
        c.drawRect(0,0,w,h,p);p.setShader(null);
        float scale=w/390f;
        c.save();c.scale(scale,scale);float height=h/scale;
        float sunY=height*.145f;
        if(dark){
            Random r=new Random(43);
            for(int i=0;i<64;i++){
                p.setColor(i%3==0?0xaaffffff:0x60ffffff);
                float x=r.nextFloat()*390,y=r.nextFloat()*height*.84f;
                c.drawCircle(x,y,i%5==0?1.3f:.8f,p);
                if(i%7==0){c.drawRect(x-3,y-.6f,x+3,y+.6f,p);c.drawRect(x-.6f,y-3,x+.6f,y+3,p);}
            }
        }
        if(phase!=SkyPhase.DUSK)drawOrb(c,sunY);
        cloud(c,16,height*.29f,1.08f);cloud(c,103,height*.12f,.48f);
        cloud(c,314,height*.47f,1.45f);cloud(c,-32,height*.57f,1.2f);
        for(int k=0;k<3;k++){
            p.setColor(dark?new int[]{0x4034848a,0x594ea2a1,0x70408c85}[k]:new int[]{0x508cc9be,0x7092cfb5,0x9568bfa3}[k]);
            for(int i=0;i<40;i++){
                double edge=Math.abs(i-19.5)/19.5;
                float top=height*(float)(.88+.064*k-.235*edge+.048*Math.sin(i*.58+k*2)+.018*Math.cos(i*1.67));
                c.drawRect(i*10,Math.round(top/6)*6,(i+1)*10+.4f,height,p);
            }
        }
        c.restore();
        if(art!=null){
            // 平板横屏为启动卡片预留右侧，竖屏为底部抽屉留白。拖动和隐藏控件不移动岛屿。
            float span=home.wide?w-home.sheetWidth-home.sideSpace:w;
            float centerY=islandCenterY();
            float pixelScale=Math.min(span*(home.wide?.90f:1.04f),h*(home.wide?.81f:home.tablet?.54f:.60f))/art.getWidth();
            float halfW=ISLAND.width()*pixelScale/2,halfH=ISLAND.height()*pixelScale/2;
            islandFrame.set(span/2-halfW,centerY-halfH,span/2+halfW,centerY+halfH);
            c.drawBitmap(art,ISLAND,islandFrame,pWithFullAlpha());
        }
        if(phase==SkyPhase.DAWN||phase==SkyPhase.DUSK){
            p.setShader(new LinearGradient(0,0,0,h,phase==SkyPhase.DAWN?new int[]{0x72f9a89e,0x62fff0b3,0x08ffeece}:new int[]{0xb445386c,0x9af17d43,0x80391e58},null,Shader.TileMode.CLAMP));
            c.drawRect(0,0,w,full,p);p.setShader(null);
            // Paint the amber sun above the dusk tint so it stays distinct from the sky.
            if(phase==SkyPhase.DUSK){c.save();c.scale(scale,scale);drawOrb(c,sunY);c.restore();}
        }
    }
    Paint pWithFullAlpha(){p.setAlpha(255);return p;}
}
