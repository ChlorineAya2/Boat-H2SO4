package org.mcpel.launcher.h2so4.game;

import android.graphics.*;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

/** 编辑器和游戏共用相同的字形测量结果。移动控件时只平移缓存，不逐帧重新排版。 */
final class KeyCaption {
    private final String name;
    private final float w,h,base;
    private final int font,round;
    private final boolean custom;
    private final Path clip=new Path();
    private final String[] lines;
    private final float[] xs,ys;
    private final float scale;
    private final Rect ink=new Rect();

    boolean matches(String text,float width,float height,float radius,LayoutKeys.Style style,boolean user){
        return name.equals(text)&&w==width&&h==height&&base==radius&&font==style.font&&round==style.round&&custom==user;
    }
    KeyCaption(Paint p,String text,float width,float height,float radius,LayoutKeys.Style style,boolean user){
        name=text;w=width;h=height;base=radius;font=style.font;round=style.round;custom=user;
        // 默认键保留原版标签的基准字形，自定义键使用统一基准，不再随字数缩小。
        float em=18;
        if(!user){
            p.getTextBounds(text,0,text.length(),ink);
            em=LABEL_EM*base*labelScale(text.codePointCount(0,text.length()),ink.width(),ink.height());
        }
        scale=em*font/100f/LABEL_EM;
        float corner=Math.min(w,h)*round/100f;
        clip.addRoundRect(-w+1,-h+1,w-1,h-1,Math.max(0,corner-1),Math.max(0,corner-1),Path.Direction.CW);
        float step=LABEL_EM*scale*1.18f;
        int max=Math.max(1,(int)((2*h-4)/step));
        String[] raw=text.split("\n",max+1);
        int n=Math.min(max,raw.length);
        lines=new String[n];xs=new float[n];ys=new float[n];
        for(int i=0;i<n;i++){
            float mid=(i-(n-1)*.5f)*step;
            // 逐行扣除圆角占用的宽度。横向溢出或纵向还有隐藏行，都在该行末尾显示省略号。
            lines[i]=KeyLabel.fit(raw[i],i==n-1&&raw.length>n,s->fits(p,s,mid,corner));
            p.getTextBounds(lines[i],0,lines[i].length(),ink);
            xs[i]=-ink.exactCenterX();ys[i]=mid/scale-ink.exactCenterY();
        }
    }
    private boolean fits(Paint p,String line,float mid,float corner){
        p.getTextBounds(line,0,line.length(),ink);
        float y=Math.abs(mid)+ink.height()*.5f*scale+1.5f;
        if(y>h)return false;
        float dy=Math.max(0,y-h+corner);
        float room=w-corner+(float)Math.sqrt(Math.max(0,corner*corner-dy*dy));
        return ink.width()*.5f*scale+1.5f<=room;
    }
    void draw(Canvas canvas,Paint paint,float x,float y){
        canvas.save();canvas.translate(x,y);canvas.clipPath(clip);canvas.scale(scale,scale);
        for(int i=0;i<lines.length;i++){
            if(lines[i].equals("…")&&w*2-3<scale*LABEL_EM){
                // 极窄按键只剩省略号时也必须看清三个点，正常文字仍使用玩家选定的固定字号。
                float d=(w*2-3)/scale/6;
                float cy=(i-(lines.length-1)*.5f)*LABEL_EM*1.18f;
                for(int j=-1;j<=1;j++)canvas.drawCircle(j*2*d,cy,d*.55f,paint);
            }else canvas.drawText(lines[i],xs[i],ys[i],paint);
        }
        canvas.restore();
    }
}
