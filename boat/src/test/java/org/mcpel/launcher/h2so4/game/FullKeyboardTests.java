package org.mcpel.launcher.h2so4.game;

import java.util.*;
import static org.mcpel.launcher.h2so4.game.Keyboard104.*;
import static org.mcpel.launcher.h2so4.game.TouchTests.eq;

public final class FullKeyboardTests {
    static void near(float expected,float actual){
        if(Math.abs(expected-actual)>.01f)throw new AssertionError(expected+" != "+actual);
    }
    static void inside(Frame f,float width){
        eq(true,f.unit>=f.min-.001f&&f.unit<=f.max+.001f);
        eq(true,f.x>=0&&f.y>=0&&f.x+W*f.unit<=width+.01f&&f.y+H*f.unit<=600.01f);
    }
    public static void main(String[] args){
        eq(104,KEYS.size());
        eq(true,properties(X+21,Y+.5f));eq(-1,hit(X+21,Y+.5f));
        eq(false,properties(X+20,Y+1.25f));
        eq(0,transparency(-1));eq(90,transparency(W));eq(90,clampTransparency(100));
        for(int value=0;value<=MAX_TRANSPARENCY;value++)
            eq(value,transparency(SLIDER_FROM+(SLIDER_TO-SLIDER_FROM)*value/MAX_TRANSPARENCY));
        Frame original=new Frame();original.fit(1300,600);
        float defaultScale=original.unit;
        original.begin(-1,-1);original.drag(300,100);
        eq(true,original.unit<defaultScale);
        Frame reopened=new Frame();reopened.fit(1300,600);near(defaultScale,reopened.unit);
        Set<Integer> codes=new HashSet<>();
        for(Key k:KEYS){
            eq(true,codes.add(k.code));
            eq(false,properties(k.x+k.w/2,k.y+k.h/2));
            eq(true,k.x+k.w<W&&k.y+k.h<H);
            for(float x:new float[]{.01f,.5f,.99f})for(float y:new float[]{.01f,.5f,.99f})
                eq(k.code,hit(k.x+x*k.w,k.y+y*k.h));
        }
        for(int i=65;i<=90;i++)eq(true,codes.contains(i));
        for(int[] span:new int[][]{{48,57},{256,269},{280,284},{290,301},{320,335},{340,348}})
            for(int i=span[0];i<=span[1];i++)eq(true,codes.contains(i));
        eq(-1,hit(12,.4f));eq(-1,hit(0,H));
        for(float width:new float[]{800,1067,1300,1800}){
            for(int sx:new int[]{-1,1})for(int sy:new int[]{-1,1}){
                Frame f=new Frame();f.fit(width,600);inside(f,width);
                float ax=f.x+(sx<0?W*f.unit:0),ay=f.y+(sy<0?H*f.unit:0);
                f.begin(sx,sy);
                for(float delta:new float[]{-5000,5,5000,0}){
                    f.drag(sx*delta,sy*delta);inside(f,width);
                    near(ax,f.x+(sx<0?W*f.unit:0));near(ay,f.y+(sy<0?H*f.unit:0));
                    if(delta<0)near(f.min,f.unit);
                }
                f.begin(0,0);f.drag(8000,-9000);inside(f,width);near(0,f.y);
                f.fit(1000,600);inside(f,1000);
            }
        }
        TouchLayouts.Group g=new TouchLayouts.Group();
        LayoutKeys keys=new LayoutKeys();
        String first="";
        for(int i=0;i<100;i++){
            eq(true,g.create()!=null);
            String id=keys.add("attack",true,true,false);
            eq(true,id!=null);if(i==0)first=id;
        }
        eq(true,g.create()==null);eq(101,g.plans.size());
        eq(true,keys.add("attack",true,true,false)==null);eq(100,keys.added.size());
        keys.remove("attack");eq("attack",keys.add("attack",true,true,false));
        keys.remove(first);eq(true,keys.add("attack",true,true,false)!=null);
        g.remove(2);eq(true,g.create()!=null);eq(true,g.full());
        System.out.println("PASS all 104 signals, key hit regions, four resize grips, bounds, custom limits and re-add");
    }
}
