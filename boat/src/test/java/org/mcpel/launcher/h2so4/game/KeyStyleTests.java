package org.mcpel.launcher.h2so4.game;

import java.io.*;
import org.json.JSONObject;
import static org.mcpel.launcher.h2so4.game.TouchTests.eq;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

public final class KeyStyleTests {
    public static void main(String[] args)throws Exception{
        TouchLayouts.Plan p=new TouchLayouts.Plan(2);
        p.restore(new JSONObject().put("attack",new org.json.JSONArray().put(.25).put(.5)));
        eq(LayoutKeys.Hand.GAME,p.keys.hand);
        eq(true,p.keys.hand.left(true));eq(false,p.keys.hand.left(false));
        p.keys.hand=LayoutKeys.Hand.LEFT;
        eq(true,p.keys.hand.left(false));eq(false,LayoutKeys.Hand.RIGHT.left(true));
        eq(270f,p.x("attack",0,1000,40,false));
        eq(730f,p.x("attack",0,1000,40,true));
        p.move("use",TouchLayouts.Plan.flip(320,1200,true),220,1200,40);
        eq(320f,p.x("use",0,1200,40,true));
        eq(880f,p.x("use",0,1200,40,false));
        eq(34,p.keys.get("attack","attack").round);
        eq(100,p.keys.get("esc","esc").round);
        p.keys.style("side",new LayoutKeys.Style(165,60,95,0x55aaff));
        eq(165,p.keys.get("side",LayoutKeys.sideAction(true,true)).size);
        eq(165,p.keys.get("side",LayoutKeys.sideAction(true,false)).size);
        eq("jump",LayoutKeys.sideAction(true,false));
        eq("sneak",LayoutKeys.sideAction(true,true));
        eq("jump",LayoutKeys.sideAction(false,true));
        String second=p.keys.add("attack",true,true,false);
        p.keys.style(second,new LayoutKeys.Style(90,66,25,0xf28026));
        p.remove("attack");
        p.remove("move");
        TouchLayouts.Plan reload=new TouchLayouts.Plan(2);
        reload.restore(new JSONObject(p.encode().toString()));
        eq(LayoutKeys.Hand.LEFT,reload.keys.hand);
        eq(false,reload.keys.visible("attack"));eq(false,reload.keys.visible("move"));
        eq("attack",reload.keys.added.get(second));
        LayoutKeys.Style style=reload.keys.get(second,"attack");
        eq(90,style.size);eq(66,style.opacity);eq(25,style.round);eq(0xf28026,style.rgb);
        eq("move",reload.keys.add("move",true,true,false));
        eq(true,reload.keys.visible("move"));
        eq("attack",reload.keys.add("attack",true,true,false));
        reload.remove(second);eq(0,reload.keys.added.size());
        reload.reset();eq(LayoutKeys.Hand.GAME,reload.keys.hand);eq(100,reload.keys.get("side","jump").size);
        for(String key:new String[]{"center","settings","rawKey"}){
            try{p.keys.add(key,true,true,false);throw new AssertionError(key);}
            catch(IllegalArgumentException expected){}
        }
        for(String key:LayoutKeys.palette(true))if(!key.equals("move")&&wheelDirection(key)==0)eq(true,DEFAULTS.containsKey(key));
        eq(true,LayoutKeys.palette(true).containsAll(DEFAULTS.keySet()));
        for(String key:DIRECTIONS){
            LayoutKeys copy=new LayoutKeys();
            String id=copy.add(key,true,true,false);
            LayoutKeys other=new LayoutKeys();other.restore(copy.encode());
            eq(key,other.added.get(id));other.remove(id);eq(true,other.visible("move"));
        }
        for(boolean left:new boolean[]{true,false}){
            Hotbar bar=new Hotbar();
            eq(71,read(new BufferedReader(new StringReader("mainHand:\""+(left?"left":"right")+"\"\nkey_key.attack:key.keyboard.g")),bar).get("attack"));
            eq(left,bar.leftHand);
            eq(true,protectedX(left?900:100,1000,left,35));
            eq(false,protectedX(left?640:360,1000,left,35));
            eq(true,protectedX(500,1000,left,50));
        }
        eq(286f,stickSneakX(1,1));
        for(float scale:new float[]{1.3f,1.6f,2f})
            eq(true,stickSneakX(scale,1)-KEY_RADIUS>130*scale+104*scale);
        eq(true,stickSneakX(1,2)-2*KEY_RADIUS>138+104);
        FloatingStick stick=new FloatingStick();
        stick.start(150,190);stick.follow(175,200,60);eq(150f,stick.x);eq(190f,stick.y);
        stick.follow(390,190,60);eq(330f,stick.x);
        stick.follow(100,190,60);eq(160f,stick.x);
        eq(1,gridCell(0,-STEP));eq(2,gridCell(STEP,-STEP));
        System.out.println("PASS control styles, old layouts, duplicate IDs, reset, removal, hand preview, protected widths, stick tracking and dynamic keys");
    }
}
