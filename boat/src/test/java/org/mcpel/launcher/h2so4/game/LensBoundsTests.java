package org.mcpel.launcher.h2so4.game;

public final class LensBoundsTests {
    public static void main(String[] args){
        LensBounds b=new LensBounds();
        b.left=12;b.top=4;b.bottom=180;b.right=988;
        b.fieldLeft=400;b.fieldRight=600;b.fieldTop=30;b.fieldBottom=130;
        if(b.layout(700,40,260,108,100,34)||!b.windowAvailable)throw new AssertionError("initial window");
        b.fieldLeft=90;b.fieldRight=910;
        if(!b.layout(700,40,260,108,100,34)||b.windowAvailable||b.w!=976)throw new AssertionError("forced full");
        b.overlap=true;
        if(b.layout(400,20,260,108,100,34)||!b.windowAvailable||b.x!=400||b.y!=20)throw new AssertionError("allow overlap");
        if(b.layout(700,40,260,208,100,34)||b.y!=4||b.h!=176||!b.windowAvailable)throw new AssertionError("avoid IME");
        if(b.resize(1,2,400,10,1,1,260,108)<=1)throw new AssertionError("resize across field");
        b.overlap=false;
        if(!b.layout(700,40,260,108,100,34)||b.windowAvailable)throw new AssertionError("restore avoidance");
        if(LensBounds.span(200,1000,100)!=.2f||LensBounds.span(200,1000,250)!=.08f||
                LensBounds.zoom(0)!=100||LensBounds.zoom(300)!=250)throw new AssertionError("zoom");
        b.chooseFull(true);
        b.fieldRight=600;
        if(b.layout(700,40,260,108,100,34)||b.w!=260)throw new AssertionError("restore window");
        b.chooseFull(true);
        b.bottom=95;
        if(!b.layout(700,40,260,108,100,34)||b.windowAvailable)throw new AssertionError("always recheck");
        b.bottom=180;
        if(!b.layout(700,40,260,108,100,34)||!b.windowAvailable)throw new AssertionError("restore full");
        MenuPointer.Gesture tap=MenuPointer.lensTap(187,19);
        if(tap.trackpad||tap.decide(1000,true,false)!=MenuPointer.Action.LEFT)throw new AssertionError("absolute tap");
        b.w=260;b.h=108;b.left=42;b.top=5;b.right=992;
        int count=0;
        for(int bottom:new int[]{88,140,186,300,465})
            for(int width:new int[]{180,461,990})
                for(int y=-20;y<bottom;y+=23){
                    b.bottom=bottom;b.fieldLeft=(1000-width)/2;b.fieldRight=b.fieldLeft+width;
                    b.fieldTop=y;b.fieldBottom=y+35;
                    boolean room=bottom-b.top>=b.h&&(b.fieldTop-b.top>=b.h||bottom-b.fieldBottom>=b.h||
                        b.fieldLeft-b.left>=b.w||b.right-b.fieldRight>=b.w);
                    for(int px=-300;px<1400;px+=53)for(int py=-100;py<580;py+=59){
                        if(room!=b.place(px,py))throw new AssertionError("space");
                        if(!room)continue;
                        if(b.x<b.left||b.y<b.top||b.x+b.w>b.right||b.y+b.h>b.bottom||
                                b.x<b.fieldRight&&b.x+b.w>b.fieldLeft&&b.y<b.fieldBottom&&b.y+b.h>b.fieldTop)
                            throw new AssertionError("overlap");
                        count++;
                    }
                }
        if(LensBounds.origin(-1,.2f)!=0||LensBounds.origin(1,.2f)!=.8f)throw new AssertionError("clamp");
        b.fieldLeft=410;b.fieldRight=590;b.fieldTop=45;b.fieldBottom=70;b.bottom=185;
        for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
            int ax=sx<0?970:650,ay=sy<0?175:45;
            float scale=b.resize(1,3,ax,ay,sx,sy,260,108);
            int w=Math.round(260*scale),h=Math.round(108*scale);
            if(scale<1||scale>2||b.x<590||b.y<5||b.x+w>b.right||b.y+h>b.bottom||
                  (sx<0?b.x+w:b.x)!=ax||(sy<0?b.y+h:b.y)!=ay)throw new AssertionError("resize");
        }
        System.out.println("PASS input lens: cutout, IME, field avoidance and unavailable space, placements="+count);
    }
}
