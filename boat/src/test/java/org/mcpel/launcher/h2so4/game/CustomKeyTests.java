package org.mcpel.launcher.h2so4.game;

import java.util.*;
import org.json.JSONObject;
import static org.mcpel.launcher.h2so4.game.TouchTests.eq;
import static org.mcpel.launcher.h2so4.game.CustomKey.Mode.*;

public final class CustomKeyTests {
    static void reject(String name,Integer... codes){
        try{new CustomKey(name,Arrays.asList(codes),HOLD);throw new AssertionError(name);}
        catch(IllegalArgumentException expected){}
    }
    public static void main(String[] args)throws Exception{
        eq(103,CustomKey.ALLOWED.size());eq(false,CustomKey.ALLOWED.containsKey(256));
        reject(" ");reject("A",256);reject("A",81,81);reject("A",8);reject("A",65,66,67,68,69,70,71,72,73,74,75);
        reject("X",-1);reject("X",402);
        for(int i=0;i<8;i++)eq(true,CustomKey.allowed(i));
        reject("1234567890abcdefghij!",65);reject("字".repeat(21),65);reject("A");reject("a\tb",66);
        String label="一二三四五六七八九十\nABCDEF123🚤";
        eq(20,KeyLabel.count(label));
        eq(label,CustomKey.decode(new CustomKey(label,Arrays.asList(65),HOLD).encode()).name);
        eq(20,KeyLabel.count("a".repeat(10)+"\n\n"+"b".repeat(10)));
        for(int code:CustomKey.ALLOWED.keySet()){
            CustomKey key=new CustomKey("测试Ω文5",Arrays.asList(code),HOLD);
            eq(key.name,CustomKey.decode(key.encode()).name);
        }
        TouchLayouts.Plan p=new TouchLayouts.Plan(2);
        LayoutKeys k=p.keys;
        for(String action:LayoutKeys.palette(true))
            eq(Arrays.asList("attack","jump","pickItem","use","sneak").contains(action),k.canFollow(action,action));
        CustomKey chord=new CustomKey("组合",Arrays.asList(65,341,342,66,67),HOLD);
        String id=k.addCustom(chord);
        eq(true,k.canFollow(id,id));k.follow(id,id,true);k.follow("attack","attack",false);
        k.follow("esc","esc",true);eq(false,k.follow("esc","esc"));
        p.center("attack",10,20,false);
        float[] point=p.position("attack");p.position("attack",null);eq(false,p.moved("attack"));
        p.position("attack",point);eq(true,p.moved("attack"));
        TouchLayouts.Plan saved=new TouchLayouts.Plan(2);
        saved.restore(new JSONObject(p.encode().toString()));
        eq(id,saved.keys.added.get(id));eq(chord.codes,saved.keys.custom.get(id).codes);
        eq(true,saved.keys.follow(id,id));eq(false,saved.keys.follow("attack","attack"));
        eq(100,saved.keys.get(id,id).round);
        for(int i=1;i<100;i++)eq(true,k.addCustom(chord)!=null);
        eq(true,k.addCustom(chord)==null);p.remove(id);
        eq(false,k.custom.containsKey(id));eq(true,k.addCustom(chord)!=null);
        List<Integer> events=new ArrayList<>();
        Queue<Runnable> pending=new ArrayDeque<>();
        List<Long> delays=new ArrayList<>();
        boolean[] playing={true};
        CustomKey.State state=new CustomKey.State((code,on)->events.add(on?code:-code),
                (ms,task)->{delays.add(ms);pending.add(task);},()->playing[0]);
        state.down(id,chord);state.up(id,chord,1,false);
        eq(Arrays.asList(341,342,65,66,67,-67,-66,-65,-342,-341),events);
        CustomKey toggle=new CustomKey("F1",Arrays.asList(290),TOGGLE);
        CustomKey pair=new CustomKey("F2",Arrays.asList(291),DOUBLE);
        events.clear();state.up(id,toggle,10,true);state.up(id,toggle,15,false);
        eq(true,state.active(id));state.up(id,toggle,40,true);eq(false,state.active(id));
        state.up("pair",pair,100,true);state.up("pair",pair,600,true);eq(false,state.active("pair"));
        state.up("pair",pair,710,true);eq(true,state.active("pair"));
        state.up("pair",pair,900,true);state.up("pair",pair,950,true);eq(false,state.active("pair"));
        state.up("pair",pair,1000,true);state.up(id,toggle,1100,true);state.release();
        state.up("pair",pair,1110,true);
        eq(Arrays.asList(290,-290,291,-291,290,-290),events);
        events.clear();
        CustomKey repeat=new CustomKey("连点",Arrays.asList(65,341),HOLD,true,1);
        eq(true,CustomKey.decode(repeat.encode()).repeat);
        playing[0]=false;
        state.down(id,repeat);state.up(id,repeat,1200,true);
        eq(true,events.isEmpty()&&pending.isEmpty());
        playing[0]=true;
        state.down(id,repeat);state.down(id,repeat);
        pending.remove().run();pending.remove().run();
        eq(Arrays.asList(25L,25L,25L),delays);
        state.up(id,repeat,1351,false);
        eq(Arrays.asList(341,65,-65,-341,341,65,-65,-341),events);
        events.clear();state.down(id,repeat);
        pending.remove().run();eq(true,state.active(id));
        state.release();pending.remove().run();
        eq(Arrays.asList(341,65,-65,-341),events);eq(true,pending.isEmpty());
        events.clear();state.down(id,repeat);pending.remove().run();
        state.up(id,repeat,1500,true);pending.remove().run();
        eq(Arrays.asList(341,65,-65,-341),events);eq(true,pending.isEmpty());
        events.clear();delays.clear();
        state.down(id,repeat);
        long time=0;
        while((time+=delays.get(delays.size()-1))<1000)pending.remove().run();
        eq(1000L,time);eq(20,Collections.frequency(events,65));eq(20,Collections.frequency(events,-65));
        state.release();pending.remove().run();eq(true,pending.isEmpty());
        eq(1,CustomKey.decode(repeat.encode()).ticks);
        for(int ticks=1;ticks<=5;ticks++){
            CustomKey speed=new CustomKey("K",Arrays.asList(75),HOLD,true,ticks);
            eq(ticks,CustomKey.decode(speed.encode()).ticks);
            delays.clear();events.clear();state.down(id,speed);
            pending.remove().run();eq(Arrays.asList(25L,ticks*50L-25L),delays);
            state.up(id,speed,0,true);pending.remove().run();eq(Arrays.asList(75,-75),events);
        }
        for(int bad:new int[]{0,6})try{
            CustomKey.decode(repeat.encode().put("ticks",bad));throw new AssertionError();
        }catch(org.json.JSONException expected){}
        System.out.println("PASS hold to repeat: gameplay only, press order, cadence, rapid re-press and cancellation");
        for(CustomKey.Mode trigger:new CustomKey.Mode[]{TOGGLE,DOUBLE}){
            events.clear();
            CustomKey mixed=new CustomKey("Mix",Arrays.asList(400,7,340),trigger,true,2);
            mixed=CustomKey.decode(mixed.encode());
            eq(trigger,mixed.mode);eq(true,mixed.repeat);eq(2,mixed.ticks);
            state.down(id,mixed);state.up(id,mixed,100,false);eq(false,state.active(id));
            if(trigger==DOUBLE){state.up(id,mixed,300,true);eq(false,state.active(id));}
            state.up(id,mixed,400,true);eq(true,state.active(id));
            pending.remove().run();eq(true,state.active(id));
            eq(Arrays.asList(340,7,400,-7,-340),events);
            if(trigger==DOUBLE){state.up(id,mixed,900,true);eq(true,state.active(id));}
            state.up(id,mixed,1000,true);eq(false,state.active(id));
            pending.remove().run();eq(true,pending.isEmpty());
            state.up(id,mixed,1400,true);
            if(trigger==DOUBLE)state.up(id,mixed,1500,true);
            playing[0]=false;pending.remove().run();eq(false,state.active(id));
            eq(true,pending.isEmpty());state.release();playing[0]=true;
        }
        events.clear();
        CustomKey scroll=new CustomKey("Whl",Arrays.asList(401),HOLD);
        state.down(id,scroll);state.up(id,scroll,0,true);eq(Arrays.asList(401),events);
        eq(-1,CustomKey.wheel(401));eq(1,CustomKey.wheel(400));
        System.out.println("PASS repeat switch: toggle, double tap, stop between pulses, mouse chord and wheel edges");
        ControlBounds circle=new ControlBounds("a",0,0,31,31);
        eq(true,circle.overlaps(new ControlBounds("b",61,0,31,31)));
        eq(false,circle.overlaps(new ControlBounds("b",62,0,31,31)));
        eq(false,circle.overlaps(new ControlBounds("b",49,49,31,31)));
        eq(true,circle.overlaps(new ControlBounds("box",49,49,31,0)));
        System.out.println("PASS 103 key picker, 10-key chords, names, triggers, cleanup, layout persistence, overlap and limits");
    }
}
