package org.mcpel.launcher.h2so4.game;

import static org.mcpel.launcher.h2so4.game.TouchTests.eq;
import static org.mcpel.launcher.h2so4.game.MenuPointer.*;
import static org.mcpel.launcher.h2so4.game.MenuPointer.Action.*;

public final class MenuPointerTests {
    public static void main(String[] args){
        MenuPointer p=new MenuPointer();p.resize(1300);
        eq(650f,p.x);eq(300f,p.y);
        eq("X 640.000  Y 360.000 px",p.coordinates(false,1280,720));
        p.move(325,450,false);
        eq("X 213.500  Y 360.000 px",p.coordinates(false,854,480));
        eq("X 585.000  Y 810.000 px",p.coordinates(false,2340,1080));
        eq("X 427.000  Y 240.000 px",p.coordinates(true,854,480));
        p.viewport(150,250);
        eq("X 320.000  Y 540.000 px",p.coordinates(false,1280,720));
        p.viewport(0,0);p.center();
        eq(50,size(49));eq(100,size(100));eq(500,size(900));
        for(boolean track:new boolean[]{true,false}){
            for(boolean hide:new boolean[]{true,false}){
                eq(track||!hide,visible(false,false,track,hide));
                eq(false,visible(true,false,track,hide));
                eq(false,visible(false,true,track,hide));
            }
            Gesture tap=new Gesture(track,false,100,300);
            eq(false,tap.motion(p,101,301));
            eq(WAIT,tap.decide(LONG_MS-1,false));eq(LEFT,tap.decide(66,true));
            eq(LEFT,tap.decide(LONG_MS,false));
            Gesture hold=new Gesture(track,false,100,100);
            eq(RIGHT,hold.decide(LONG_MS,false));
            eq(true,hold.motion(p,120,115));eq(RIGHT,hold.decide(900,true));
            eq(RIGHT,new Gesture(track,false,30,25).decide(LONG_MS,true));
            Gesture blocked=new Gesture(track,false,30,25);
            eq(EXTERNAL,blocked.decide(LONG_MS,false,true));
            eq(EXTERNAL,blocked.decide(700,true,false));
            eq(EXTERNAL,new Gesture(track,true,30,25).decide(750,true,true));
            Gesture external=new Gesture(track,true,0,0);
            external.motion(p,33,65);eq(EXTERNAL,external.decide(800,true));
        }
        p.center();
        Gesture pad=new Gesture(true,false,87,180);
        pad.motion(p,107,192);eq(670f,p.x);eq(312f,p.y);
        pad.motion(p,112,190);eq(675f,p.x);eq(310f,p.y);
        eq(MOVE,pad.decide(850,true));
        pad.external();eq(EXTERNAL,pad.current());
        Gesture direct=new Gesture(false,false,67,50);
        direct.motion(p,93,140);eq(93f,p.x);eq(140f,p.y);eq(LEFT,direct.decide(620,true));
        p.move(200,490,false);p.viewport(300,300);
        eq(190f,p.y);eq(490f,p.gameY());
        p.move(2000,-900,true);eq(0f,p.y);eq(300f,p.gameY());
        eq(true,p.x<1300&&p.x>1299);
        p.move(-1,400,true);eq(true,p.x<1299);eq(true,p.gameY()<600);
        for(float size:new float[]{.5f,1,5}){
            eq(true,p.flipX(size));eq(true,p.flipY(size));
        }
        p.move(0,0,false);eq(false,p.flipX(5));eq(false,p.flipY(5));
        p.viewport(0,0);p.center();p.resize(1024);eq(512f,p.x);
        System.out.println("PASS pointer modes, visibility, click/hold/drag, external ownership, IME pan and viewport bounds");
    }
}
