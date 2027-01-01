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
        reject(" ");reject("A",256);reject("A",81,81);reject("A",1);reject("A",65,66,67,68,69,70);
        reject("ABCDEF",65);reject("一二三四五六",65);reject("A");reject("a\nb",66);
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
        CustomKey.State state=new CustomKey.State((code,on)->events.add(on?code:-code));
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
        ControlBounds circle=new ControlBounds("a",0,0,31,31);
        eq(true,circle.overlaps(new ControlBounds("b",61,0,31,31)));
        eq(false,circle.overlaps(new ControlBounds("b",62,0,31,31)));
        eq(false,circle.overlaps(new ControlBounds("b",49,49,31,31)));
        eq(true,circle.overlaps(new ControlBounds("box",49,49,31,0)));
        System.out.println("PASS 103 key picker, 5-key chords, names, triggers, cleanup, layout persistence, overlap and limits");
    }
}
