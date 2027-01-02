package org.mcpel.launcher.h2so4.game;

/** 所有边界使用手机像素，取景和点击使用相对于完整游戏画面的坐标。 */
final class LensBounds {
    static final int MIN_ZOOM=100,MAX_ZOOM=250;
    static int zoom(int percent){return clip(percent,MIN_ZOOM,MAX_ZOOM);}
    static float span(float pixels,int screen,int percent){return Math.min(1f,pixels*100f/(screen*zoom(percent)));}
    boolean overlap;
    int x,y,w,h,left,top,right,bottom,fieldLeft,fieldTop,fieldRight,fieldBottom;
    private float distance;
    // 玩家选择只保留在本次游戏里。每次都用原窗口尺寸重新判断，强制全屏不覆盖玩家选择。
    private boolean preferFull;
    boolean windowAvailable;
    void chooseFull(boolean full){if(windowAvailable)preferFull=full;}
    boolean layout(int px,int py,int width,int height,int minWidth,int minHeight){
        w=width;h=height;
        // 允许覆盖时只在可见区域内临时缩小窗口，不改玩家保存的尺寸，也不挤进输入法。
        if(overlap){
            w=Math.min(w,right-left);h=Math.min(h,bottom-top);
        }
        windowAvailable=w>=minWidth&&h>=minHeight&&place(px,py);
        if(windowAvailable&&!preferFull)return false;
        x=left;y=top;w=right-left;h=bottom-top;
        return true;
    }
    static int clip(int n,int low,int high){return Math.max(low,Math.min(n,high));}
    boolean place(int px,int py){
        distance=Float.POSITIVE_INFINITY;
        if(overlap){
            fit(px,py,left,top,right,bottom);
            return distance<Float.POSITIVE_INFINITY;
        }
        // 避让模式在输入框四周的可用区域里取离手指最近的点。
        fit(px,py,left,top,right,Math.min(bottom,fieldTop));
        fit(px,py,left,Math.max(top,fieldBottom),right,bottom);
        fit(px,py,left,top,Math.min(right,fieldLeft),bottom);
        fit(px,py,Math.max(left,fieldRight),top,right,bottom);
        return distance<Float.POSITIVE_INFINITY;
    }
    private void fit(int px,int py,int l,int t,int r,int b){
        if(r-l<w||b-t<h)return;
        int a=clip(px,l,r-w),c=clip(py,t,b-h);
        float d=(float)(a-px)*(a-px)+(float)(c-py)*(c-py);
        if(d<distance){x=a;y=c;distance=d;}
    }
    static float origin(float center,float span){return Math.max(0,Math.min(1-span,center-span/2));}
    float resize(float initial,float ratio,int ax,int ay,int sx,int sy,int baseW,int baseH){
        float limit=Math.min((float)(sx<0?ax-left:right-ax)/baseW,(float)(sy<0?ay-top:bottom-ay)/baseH);
        int horizontal=sx<0?ax-fieldRight:fieldLeft-ax;
        int vertical=sy<0?ay-fieldBottom:fieldTop-ay;
        if(!overlap&&!(sx<0?ax<=fieldLeft:ax>=fieldRight)&&!(sy<0?ay<=fieldTop:ay>=fieldBottom))
            limit=Math.min(limit,Math.max((float)horizontal/baseW,(float)vertical/baseH));
        if(limit<.75f)return 0;
        float value=Math.max(.75f,Math.min(Math.min(2f,limit),initial*ratio));
        x=sx<0?ax-Math.round(value*baseW):ax;
        y=sy<0?ay-Math.round(value*baseH):ay;
        return value;
    }
}
