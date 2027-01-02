package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

public final class TouchTests {
    private static int checks;
    static void eq(Object expected,Object actual){
        if(!Objects.equals(expected,actual))throw new AssertionError(expected+" != "+actual);
        checks++;
    }
    public static void main(String[] args)throws Exception{
        eq(0,keyboardLift(1440,720,.25f));
        eq(0,keyboardLift(1440,0,1));
        eq(360,keyboardLift(1440,720,.75f));
        eq(720,keyboardLift(1440,720,1));
        eq(720,keyboardLift(1440,720,1.2f));
        eq(0,keyboardLift(0,700,1));
        for(boolean queued:new boolean[]{false,true}){
            Cursor c=new Cursor(3120,1440,queued);
            eq(true,c.menu(1754,418));
            c.grabbed=true;
            eq(false,c.menu(1780,430)); // old menu finger during grab
            c.sync();
            eq(false,c.look(0,0));
            eq(true,c.look(3,-2));
            eq(queued?1563f:1757f,c.x);eq(queued?718f:416f,c.y);
            c.grabbed=false;
            eq(false,c.look(200,300));
            c.sync();c.grabbed=true;c.sync(); // Esc twice, no cursor motion
            eq(true,c.look(-2,1));
            eq(queued?1558f:1755f,c.x);eq(queued?721f:417f,c.y);
        }
        eq(84,DEFAULTS.get("chat"));eq(47,DEFAULTS.get("command"));
        Map<String,Integer> mapped=read(new BufferedReader(new StringReader(
            "key_key.chat:key.keyboard.y\nkey_key.command:key.mouse.4\n")));
        eq(89,mapped.get("chat"));eq(3,mapped.get("command"));
        eq(-1,read(new BufferedReader(new StringReader("key_key.command:key.keyboard.unknown"))).get("command"));
        eq("Inve…",KeyLabel.fit("Inventory",false,s->s.length()<=5));
        eq("输入",KeyLabel.fit("输入",false,s->s.length()<=2));
        eq("1234😀…",KeyLabel.fit("1234😀56",false,s->s.length()<=7));
        eq("测试…",KeyLabel.fit("测试",true,s->s.length()<=3));
        eq("…",KeyLabel.fit("ABCDEFG",false,s->false));
        float previous=Float.POSITIVE_INFINITY;
        for(int n=1;n<=5;n++){
            float factor=labelScale(n,22,33);
            eq(true,factor>0&&factor<previous);previous=factor;
            for(float radius:new float[]{5.5f,16,27,31,40,65})
                for(int w:new int[]{1,32,80,192,320,512})for(int h:new int[]{8,64,115}){
                    float scale=labelScale(n,w,h)*radius;
                    double corner=scale*Math.hypot(w/2f+LABEL_PAD,h/2f+LABEL_PAD);
                    eq(true,scale>0&&corner<=radius*.891);
                }
        }
        int[] masks={3,1,9,2,0,8,6,4,12};
        for(int i=0;i<9;i++){
            int x=(i%3-1)*STEP,y=(i/3-1)*STEP;
            eq(masks[i],directions(x,y,true));
            for(int a:new int[]{-KEY_RADIUS,KEY_RADIUS})for(int b:new int[]{-KEY_RADIUS,KEY_RADIUS}){
                eq(i,gridCell(x+a,y+b));eq(masks[i],directions(x+a,y+b,true));
            }
        }
        eq(0,directions(GRID_EDGE+1,0,true));eq(0,directions(10,10,false));
        eq(9,directions(50,-50,false));eq(8,directions(140,24,false));
        for(String id:DEFAULTS.keySet())eq(Arrays.asList("jump","attack","use","pickItem").contains(id),follows(id));
        eq(false,follows("center"));eq(false,follows("custom"));
        DoubleTap tap=new DoubleTap();
        eq(false,tap.tap(100));eq(true,tap.tap(350));eq(false,tap.tap(451));
        eq(false,tap.tap(752));tap.clear();eq(false,tap.tap(820));
        for(int mask:new int[]{1,2,4,8,3,6,9,12}){
            Motion motion=new Motion();
            eq(0,motion.update(0,true,true));
            eq(mask,motion.update(mask,false,true));
            eq(mask,motion.update(0,true,true));
            eq(mask,motion.update(0,true,true));
            eq(false,motion.cancelledSprint);
            eq(2,motion.update(2,false,true));eq(1,motion.update(1,false,true));
            eq((mask&1)!=0,motion.cancelledSprint);
            eq(0,motion.update(0,false,true));
            Motion stop=new Motion();
            eq(mask,stop.update(mask,false,false));
            eq(0,stop.update(0,true,false));
            eq(0,stop.update(0,true,false));
        }
        String[] shown={"","0","02","2","06","","28","6","68","8"};
        for(int pressed=-1;pressed<9;pressed++){
            for(int i=0;i<9;i++)eq(i==4||(i&1)!=0||shown[pressed+1].contains(""+i),gridVisible(i,pressed));
        }
        for(String id:new String[]{"attack","use","jump","sneak"})eq(true,square(id));
        eq(false,square("sprint"));eq(false,square("inventory"));
        for(int w:new int[]{800,1067,1300}){
            for(int i=0;i<4;i++){
                eq(true,topZone(rowCenter(i,w),w));eq(true,topZone(w-rowCenter(i,w),w));
                if(i>0)eq(true,rowCenter(i,w)-rowCenter(i-1,w)>62);
            }
        }
        for(String id:DEFAULTS.keySet()){
            if(Arrays.asList("esc","lmb","rmb").contains(id))continue;
            String entry="key_key."+(id.equals("debug")?"debug.overlay":id)+":key.keyboard.";
            eq(90,read(new BufferedReader(new StringReader(entry+"z"))).get(id));
            eq(-1,read(new BufferedReader(new StringReader(entry+"unknown"))).get(id));
            eq(71,read(new BufferedReader(new StringReader(entry+"g"))).get(id));
            String mouse=entry.substring(0,entry.indexOf(':')+1)+"key.mouse.right";
            eq(1,read(new BufferedReader(new StringReader(mouse))).get(id));
        }
        System.out.println("PASS "+(DEFAULTS.size()-3)+" rebindable actions: keyboard, unbound, reassigned keyboard, mouse");
        eq(71,read(new BufferedReader(new StringReader("key_key.swapHands:34"))).get("swapOffhand"));
        eq(86,read(new BufferedReader(new StringReader("key_key.togglePerspective:key.keyboard.v"))).get("togglePerspective"));
        eq(70,DEFAULTS.get("swapOffhand"));eq(294,DEFAULTS.get("togglePerspective"));
        Hotbar hand=new Hotbar();
        String custom="mainHand:\"left\"\ntoggleCrouch:true\nkey_key.debug.overlay:key.keyboard.j\nkey_key.inventory:key.keyboard.i\nkey_key.drop:key.keyboard.k\n";
        Map<String,Integer> keys=read(new BufferedReader(new StringReader(custom)),hand);
        eq(74,keys.get("debug"));eq(73,keys.get("inventory"));eq(75,keys.get("drop"));
        eq(true,hand.leftHand);eq(true,hand.toggleCrouch);
        hand.layout(2340,1080,3);
        eq(true,hand.side(1300,true,false,27)<650);
        eq(true,hand.side(1300,false,true,27)>hand.side(1300,false,false,27));
        hand.leftHand=false;
        eq(true,hand.side(1300,true,false,27)>650);
        eq(true,hand.side(1300,false,true,27)<hand.side(1300,false,false,27));
        eq("attack",gesture(ENTITY,false));eq("use",gesture(ENTITY,true));
        EntityTap entityTap=new EntityTap();
        eq(true,entityTap.begin(127,0));eq(false,entityTap.confirm(127,ENTITY,8));
        eq(false,entityTap.begin(127,12));eq(true,entityTap.confirm(-128,ENTITY,22));
        eq(false,entityTap.confirm(-127,ENTITY,23));eq(false,entityTap.begin(-127,40));
        eq(false,entityTap.begin(-126,100));eq(false,entityTap.begin(-125,171));
        eq(true,entityTap.begin(-124,172));entityTap.clear();
        for(int changed:new int[]{BLOCK,MISS,UNKNOWN}){
            eq(true,entityTap.begin(6,100));eq(false,entityTap.confirm(7,changed,115));
            eq(false,entityTap.confirm(8,ENTITY,132));eq(false,entityTap.waiting);
        }
        eq(true,entityTap.begin(9,160));eq(false,entityTap.confirm(10,ENTITY,241));eq(false,entityTap.waiting);
        eq(true,entityTap.begin(11,250));entityTap.clear();eq(false,entityTap.confirm(12,ENTITY,280));
        eq("use",gesture(BLOCK,false));eq("attack",gesture(BLOCK,true));
        eq("use",gesture(MISS,false));eq(null,gesture(UNKNOWN,true));eq(null,gesture(UNKNOWN,false));
        String config="key_key.forward:key.keyboard.i\nkey_key.sprint:key.keyboard.right.control\n"
            +"key_key.jump:key.mouse.right\nkey_key.drop:key.keyboard.unknown\nkey_key.attack:key.mouse.4\n"
            +"key_key.pickItem:key.keyboard.keypad.5\nkey_key.hotbar.9:key.keyboard.f12\n"
            +"key_key.left:30\nkey_key.use:-100\nkey_key.sneak:42\nkey_key.inventory:23\n"
            +"key_key.back:key.keyboard.down:NONE\nkey_key.esc:key.keyboard.q\n";
        Map<String,Integer> m=read(new BufferedReader(new StringReader(config)));
        eq(73,m.get("forward"));eq(345,m.get("sprint"));eq(1,m.get("jump"));eq(-1,m.get("drop"));
        eq(3,m.get("attack"));eq(325,m.get("pickItem"));eq(301,m.get("hotbar.9"));
        eq(65,m.get("left"));eq(0,m.get("use"));eq(340,m.get("sneak"));eq(73,m.get("inventory"));
        eq(264,m.get("back"));eq(256,m.get("esc"));eq(0,m.get("lmb"));eq(1,m.get("rmb"));
        eq(2,decode("-98"));eq(2,decode("key.mouse.middle"));eq(-1,decode("0"));eq(-1,decode("bad"));
        eq(87,DEFAULTS.get("forward"));eq(32,DEFAULTS.get("jump"));
        Hotbar bar=new Hotbar();
        read(new BufferedReader(new StringReader("guiScale:2\nforceUnicodeFont:false\n")),bar);
        bar.layout(2340,1080);
        eq(false,bar.usable(2340,1080,3));
        eq(true,bar.usable(2340,1080,2));
        eq(true,bar.usable(4680,2160,3));
        eq(false,bar.usable(1000,1080,3));
        eq(1,wheelDirection(WHEEL_UP));eq(-1,wheelDirection(WHEEL_DOWN));eq(0,wheelDirection("attack"));
        for(int i=0;i<9;i++)eq(i,bar.slot((1010+40*i)/2340f,1058/1080f));
        eq(-1,bar.slot(950/2340f,.99f));eq(-1,bar.slot(.5f,.94f));
        bar.layout(1170,540);
        eq(0,bar.slot(850/2340f,.96f));eq(8,bar.slot(1490/2340f,.96f));
        read(new BufferedReader(new StringReader("guiScale:0\n")),bar);
        bar.layout(2340,1080);eq(8,bar.slot(1490/2340f,.96f));
        bar.layout(2340,1080,1f);eq(false,bar.usable(2340,1080,3));
        bar.layout(2340,1080,3f);eq(true,bar.usable(2340,1080,3));
        eq(0,bar.slot(930/2340f,.96f));eq(8,bar.slot(1410/2340f,.96f));
        bar.layout(2340,1080,2.5f);eq(4,bar.slot(.5f,.97f));eq(false,bar.usable(2340,1080,3));
        read(new BufferedReader(new StringReader("guiScale:3\nforceUnicodeFont:true\n")),bar);
        bar.layout(2340,1080);eq(8,bar.slot(1490/2340f,.96f));
        System.out.println("PASS touch controls "+checks);
    }
}
