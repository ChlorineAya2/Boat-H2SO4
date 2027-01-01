package org.mcpel.launcher.h2so4.game;

import java.util.*;

/** US 104-key positions in key widths. Codes are GLFW keys, never text. */
final class Keyboard104 {
    static final float W=24.2f,H=7.9f,X=.6f,Y=1.05f;
    // The vacant strip above the number pad never dispatches a game key.
    static boolean properties(float x,float y){
        return x>=X+19&&x<X+23&&y>=Y&&y<Y+1;
    }
    static final float SLIDER_FROM=4.3f,SLIDER_TO=10.25f;
    static final int MAX_TRANSPARENCY=90;
    static int clampTransparency(int value){return Math.max(0,Math.min(MAX_TRANSPARENCY,value));}
    static int transparency(float u){
        return clampTransparency(Math.round(MAX_TRANSPARENCY*(u-SLIDER_FROM)/(SLIDER_TO-SLIDER_FROM)));
    }
    static final class Key {
        final int code;
        final String label;
        final float x,y,w,h;
        Key(int code,String label,float x,float y,float w,float h){
            this.code=code;this.label=label;this.x=x+X;this.y=y+Y;this.w=w;this.h=h;
        }
    }
    private static final List<Key> keys=new ArrayList<>(104);
    static final List<Key> KEYS=Collections.unmodifiableList(keys);
    private static void key(int code,String label,float x,float y,float w){
        keys.add(new Key(code,label,x,y,w,1));
    }
    private static void row(float x,float y,String chars){
        for(int i=0;i<chars.length();i++)key(chars.charAt(i),chars.substring(i,i+1),x+i,y,1);
    }
    static {
        key(256,"Esc",0,0,1);
        for(int i=0;i<12;i++)key(290+i,"F"+(i+1),2+i+(i/4)*.5f,0,1);
        key(283,"Prt",15.5f,0,1);key(281,"Scr",16.5f,0,1);key(284,"Pause",17.5f,0,1);
        float a=1.25f,b=2.25f,c=3.25f,d=4.25f,e=5.25f;
        key(96,"~",0,a,1);row(1,a,"1234567890-=");key(259,"Back",13,a,2);
        key(258,"Tab",0,b,1.5f);row(1.5f,b,"QWERTYUIOP[]");key(92,"\\",13.5f,b,1.5f);
        key(280,"Caps",0,c,1.75f);row(1.75f,c,"ASDFGHJKL;'");key(257,"Enter",12.75f,c,2.25f);
        key(340,"Shift",0,d,2.25f);row(2.25f,d,"ZXCVBNM,./");key(344,"Shift",12.25f,d,2.75f);
        key(341,"Ctrl",0,e,1.25f);key(343,"Win",1.25f,e,1.25f);key(342,"Alt",2.5f,e,1.25f);
        key(32,"Space",3.75f,e,6.25f);key(346,"Alt",10,e,1.25f);key(347,"Win",11.25f,e,1.25f);
        key(348,"Menu",12.5f,e,1.25f);key(345,"Ctrl",13.75f,e,1.25f);
        key(260,"Ins",15.5f,a,1);key(268,"Home",16.5f,a,1);key(266,"PgUp",17.5f,a,1);
        key(261,"Del",15.5f,b,1);key(269,"End",16.5f,b,1);key(267,"PgDn",17.5f,b,1);
        key(265,"↑",16.5f,d,1);key(263,"←",15.5f,e,1);key(264,"↓",16.5f,e,1);key(262,"→",17.5f,e,1);
        key(282,"Num",19,a,1);key(331,"/",20,a,1);key(332,"*",21,a,1);key(333,"−",22,a,1);
        for(int i=0;i<9;i++)key(321+i,String.valueOf(i+1),19+i%3,d-i/3,1);
        key(320,"0",19,e,2);key(330,".",21,e,1);
        keys.add(new Key(334,"+",22,b,1,2));keys.add(new Key(335,"Enter",22,d,1,2));
    }
    static int hit(float x,float y){
        for(Key k:KEYS)if(x>=k.x&&x<k.x+k.w&&y>=k.y&&y<k.y+k.h)return k.code;
        return -1;
    }

    /** Scale uniformly around the opposite corner. All four grips stay reachable. */
    static final class Frame {
        float x,y,unit,min,max;
        private float width,height,startX,startY,startUnit;
        private int sx,sy;
        private static float clamp(float n,float max){return Math.max(0,Math.min(max,n));}
        void fit(float w,float h){
            if(w<=0||h<=0)return;
            float ratio=max>0?unit/max:.88f;
            float fx=width>unit*W?x/(width-unit*W):.5f;
            float fy=height>unit*H?y/(height-unit*H):.88f;
            width=w;height=h;max=Math.min(w*.96f/W,h*.86f/H);min=max*.68f;
            unit=max*ratio;place(fx*(w-unit*W),fy*(h-unit*H));
        }
        void place(float px,float py){
            x=clamp(px,width-W*unit);y=clamp(py,height-H*unit);
        }
        void begin(int horizontal,int vertical){
            startX=x;startY=y;startUnit=unit;sx=horizontal;sy=vertical;
        }
        void drag(float dx,float dy){
            if(sx==0){place(startX+dx,startY+dy);return;}
            float ax=startX+(sx<0?W*startUnit:0),ay=startY+(sy<0?H*startUnit:0);
            float cap=Math.min(max,Math.min((sx<0?ax:width-ax)/W,(sy<0?ay:height-ay)/H));
            float delta=(dx*sx*W+dy*sy*H)/(W*W+H*H);
            unit=Math.max(min,Math.min(cap,startUnit+delta));
            place(ax-(sx<0?unit*W:0),ay-(sy<0?unit*H:0));
        }
    }
}
