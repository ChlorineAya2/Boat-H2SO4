package org.mcpel.launcher.h2so4.game;

/** Visible rounded rectangles, excluding hit slop. */
final class ControlBounds {
    final String id;
    final float x,y,w,h,corner;
    ControlBounds(String id,float x,float y,float r,float corner){
        this(id,x,y,r,r,corner);
    }
    ControlBounds(String id,float x,float y,float w,float h,float corner){
        this.id=id;this.x=x;this.y=y;this.w=w;this.h=h;this.corner=corner;
    }
    boolean overlaps(ControlBounds other){
        float sx=w+other.w,sy=h+other.h;
        float dx=Math.abs(x-other.x),dy=Math.abs(y-other.y);
        if(dx>=sx||dy>=sy)return false;
        float curve=corner+other.corner;
        if(curve==0)return true;
        return Math.hypot(Math.max(0,dx-sx+curve),Math.max(0,dy-sy+curve))<curve;
    }
}
