package org.mcpel.launcher.h2so4.game;

/** Visible rounded squares. Hit slop is deliberately excluded from overlap warnings. */
final class ControlBounds {
    final String id;
    final float x,y,r,corner;
    ControlBounds(String id,float x,float y,float r,float corner){
        this.id=id;this.x=x;this.y=y;this.r=r;this.corner=corner;
    }
    boolean overlaps(ControlBounds other){
        float span=r+other.r;
        float dx=Math.abs(x-other.x),dy=Math.abs(y-other.y);
        if(dx>=span||dy>=span)return false;
        float curve=corner+other.corner;
        if(curve==0)return true;
        return Math.hypot(Math.max(0,dx-span+curve),Math.max(0,dy-span+curve))<curve;
    }
}
