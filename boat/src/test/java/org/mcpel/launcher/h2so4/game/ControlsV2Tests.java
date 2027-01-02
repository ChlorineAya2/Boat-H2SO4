package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.game.LayoutFileTests.*;
import static org.mcpel.launcher.h2so4.game.TouchControls.*;

public final class ControlsV2Tests {
    static ControlLayout layout(TouchLayouts data,TouchLayouts.Plan p){
        Hotbar hot=new Hotbar();hot.layout(1920,1080);
        return new ControlLayout(p,data.handle,1200,hot,true,false,true,false,false,false);
    }
    static void keys(File root)throws Exception{
        TouchLayouts data=new TouchLayouts(root,"layout-v2");
        TouchLayouts.Plan g=data.game.create(),m=data.menu.create();
        Hotbar tablet=new Hotbar();tablet.layout(1920,1200);
        for(boolean left:new boolean[]{true,false})for(boolean offhand:new boolean[]{true,false}){
            ControlLayout preview=new ControlLayout(g,data.handle,960,tablet,true,left,true,false,true,offhand);
            check(!preview.conflicts().contains("move"));
        }
        g.center("move",25,69,false);
        close(new ControlLayout(g,data.handle,960,tablet,true,false,true,false,true,false).moveY,414);
        g.position("move",null);
        g.keys.style("move",new LayoutKeys.Style(120,100,100,0,1205,809));
        close(layout(data,g).moveEdge,GRID_EDGE*1.2f);
        for(boolean grid:new boolean[]{false,true}){
            g.keys.movement(grid);
            JSONObject old=new JSONObject(new String(LayoutFile.export(data,true,g.id,"default",grid),java.nio.charset.StandardCharsets.UTF_8));
            old.getJSONObject("keys").getJSONObject("@controls").getJSONObject("styles").getJSONArray("move").put(1405).put(1000);
            LayoutKeys.Style movement=read(bytes(old),true).plan.keys.get("move","move");
            check(movement.w10==1200&&movement.h10==1200&&movement.encode().length()==4);
        }
        g.keys.style("attack",new LayoutKeys.Style(100,63,40,0x26abcd,1623,677));
        g.center("attack",50,50,false);
        g.keys.follow("attack","attack",false);
        String clone=g.keys.duplicate(g.keys,"attack","attack",true);
        check(!g.keys.follow(clone,"attack"));
        check(g.keys.duplicate(g.keys,"move","move",true)==null);
        check(m.keys.duplicate(g.keys,"move","move",false)==null);
        check(m.keys.duplicate(g.keys,"move","move.stick",false)==null);
        String opposite=m.keys.duplicate(g.keys,"attack","attack",false);
        check(opposite!=null&&m.keys.cross.contains(opposite));
        String back=g.keys.duplicate(m.keys,"lmb","lmb",true);
        check("lmb".equals(g.keys.added.get(back)));g.remove(back);
        ControlLayout view=layout(data,g);
        ControlLayout.Button a=find(view,"attack");
        close(a.w,KEY_RADIUS*1.623f);close(a.h,KEY_RADIUS*.677f);
        check(a.contains(a.x+60,a.y)&&!a.contains(a.x,a.y+40));
        check(view.conflicts().containsAll(Arrays.asList("attack",clone)));
        float[] at=view.snap(clone,a.x+2*a.w+9,a.y+4,false,true,7,10);
        close(at[0],a.x+2*a.w+7);close(at[1],a.y);
        g.center(clone,at[0]/12,at[1]/6,false);
        check(!layout(data,g).conflicts().contains(clone));
        at=view.snap(clone,a.w+5,a.h+10,true,false,6,10);
        close(at[0],a.w+6);close(at[1],a.h+6);
        CustomKey cmd=new CustomKey("cmd",Arrays.asList(65,66,67,68,69),CustomKey.Mode.HOLD,true,2,"测试",true,"day");
        String src=g.keys.addCustom(cmd),copy=m.keys.duplicate(g.keys,src,src,false);
        check(!m.keys.custom.get(copy).repeat&&g.keys.custom.get(src).repeat);
        String text=m.keys.addCustom(new CustomKey("say",List.of(65),CustomKey.Mode.DOUBLE,false,1,"abc",true,""));
        TouchLayouts.Plan restored=read(LayoutFile.export(data,false,m.id,"default",true),false).plan;
        check(restored.keys.cross.contains(opposite));
        check(restored.keys.get(opposite,"attack").w10==1623&&restored.keys.get(opposite,"attack").h10==677);
        check(restored.keys.custom.get(copy).codes.size()==5&&restored.keys.custom.get(copy).commands.equals(List.of("day")));
        check(restored.keys.custom.get(text).ime&&restored.keys.custom.get(text).text.equals("abc"));
        JSONObject bad=new JSONObject(new String(LayoutFile.export(data,false,m.id,"default",true),java.nio.charset.StandardCharsets.UTF_8));
        bad.getJSONObject("keys").getJSONObject("@controls").getJSONObject("added").put(opposite,"move");
        try{read(bytes(bad),false);throw new AssertionError("movement in menu");}catch(IOException expected){}
        List<Runnable> pending=new ArrayList<>();List<String> actions=new ArrayList<>();
        CustomKey.State state=new CustomKey.State((code,on)->{},(ms,work)->pending.add(work),()->true);
        state.extra=k->actions.addAll(k.commands);
        state.down(src,cmd);
        for(int i=0;i<6;i++)pending.remove(0).run();
        check(actions.equals(List.of("day")));state.release();
        for(int i=g.keys.added.size();i<100;i++)check(g.keys.duplicate(g.keys,"attack","attack",true)!=null);
        check(g.keys.duplicate(g.keys,"attack","attack",true)==null);
    }
    static void descriptions(File root)throws Exception{
        check(PlanDescription.count("你好 Boat world！🚤")==6);
        check(PlanDescription.count("é e\u0301 don't 123\n🎉 👩🏽‍🏫 🇨🇳")==7);
        check(PlanDescription.clean(" \n　\t").isEmpty());
        String full="舟".repeat(96)+" Boat test！🚤";
        check(PlanDescription.count(full)==100&&PlanDescription.count(full+"字")==101);
        TouchLayouts a=new TouchLayouts(root,"descA"),b=new TouchLayouts(root,"descB");
        for(boolean game:new boolean[]{false,true}){
            TouchLayouts.Plan p=a.group(game).create();
            check(read(LayoutFile.export(a,game,p.id,"d",true),game).plan.description.isEmpty());
            p.description=full;a.save();
            check(a.reread().group(game).plans.get(p.id).description.equals(full));
            check(b.copyFromAndSave(a,game,p.id,"d").description.equals(full));
            byte[] data=LayoutFile.export(a,game,p.id,"d",true);
            check(b.importAndSave(game,read(data,game)).description.equals(full));
            JSONObject json=new JSONObject(new String(data,java.nio.charset.StandardCharsets.UTF_8));
            for(Object bad:new Object[]{full+"!",false,JSONObject.NULL}){
                try{read(bytes(json.put("description",bad)),game);throw new AssertionError("Invalid description");}
                catch(IOException expected){}
            }
        }
        System.out.println("PASS layout descriptions: mixed count, 100/101, copy, sharing and legacy files");
    }
    static void keyLabels(File root)throws Exception{
        TouchLayouts a=new TouchLayouts(root,"key-font");
        TouchLayouts.Plan p=a.menu.create();
        String text="ABCDEFGHIJ\n一二三四五六七八九十";
        String id=p.keys.addCustom(new CustomKey(text,List.of(65),CustomKey.Mode.HOLD));
        int[] sizes={40,62,63,87,88,112,113,137,138,300};
        int[] expected={50,50,75,75,100,100,125,125,150,150};
        for(int i=0;i<sizes.length;i++)check(LayoutKeys.Style.autoFont(sizes[i])==expected[i]);
        for(int font:new int[]{50,75,100,125,150}){
            p.keys.style(id,new LayoutKeys.Style(300,90,70,123,3000,2999,font));
            byte[] data=LayoutFile.export(a,false,p.id,"template",true);
            TouchLayouts.Plan restored=read(data,false).plan;
            LayoutKeys.Style style=restored.keys.get(id,id);
            check(style.font==font&&style.w10==3000&&style.h10==2999&&style.size==300);
            check(text.equals(restored.keys.custom.get(id).name));
            String dup=restored.keys.duplicate(restored.keys,id,id,false);
            check(restored.keys.get(dup,dup).font==font);
            JSONObject json=new JSONObject(new String(data,java.nio.charset.StandardCharsets.UTF_8));
            JSONArray row=json.getJSONObject("keys").getJSONObject("@controls").getJSONObject("styles").getJSONArray(id);
            row.put(6,119);
            try{read(bytes(json),false);throw new AssertionError("Invalid font");}catch(IOException rejected){}
        }
        TouchLayouts.Plan g=a.game.create();g.keys.style("move",new LayoutKeys.Style(300,100,100,0));
        ControlLayout large=layout(a,g);
        check(large.moveY>=large.moveEdge&&large.moveY+large.moveEdge<=600);
        System.out.println("PASS 20 characters, multiline captions, font steps, 300% dimensions, copy and sharing");
    }
    static void commands()throws Exception{
        for(String id:new String[]{"1.20","1.20.1","1.21.11","23w14a","26.1","1.20-pre1"})check(VersionSpec.supportsWorld(id));
        for(String id:new String[]{"1.7.10","1.19.4","23w13a","23w13a_or_b","b1.8"})check(!VersionSpec.supportsWorld(id));
        List<String> ids=new ArrayList<>();
        for(int i=0;i<20;i++)ids.add("cmd"+i);
        List<Integer> ten=List.of(65,66,67,68,69,70,71,72,73,74);
        CustomKey multi=new CustomKey("test",ten,CustomKey.Mode.HOLD,true,1,"once",true,ids);
        CustomKey read=CustomKey.decode(multi.encode());
        check(read.commands.equals(ids)&&read.codes.equals(ten));
        check(new CustomKey("cmd",List.of(),CustomKey.Mode.HOLD,false,1,"",false,ids).commands.equals(ids));
        try{new CustomKey("empty",List.of(),CustomKey.Mode.HOLD,false,1,"abc",true,"");throw new AssertionError();}catch(IllegalArgumentException ok){}
        List<Runnable> ticks=new ArrayList<>();List<String> once=new ArrayList<>();
        CustomKey.State hold=new CustomKey.State((c,on)->{},(ms,t)->ticks.add(t),()->true);
        hold.extra=k->{once.add(k.text);if(k.ime)once.add("ime");once.addAll(k.commands);};
        hold.down("a",multi);hold.down("a",multi);
        for(int i=0;i<40;i++)ticks.remove(0).run();
        hold.release();check(once.size()==22&&once.subList(2,22).equals(ids));
        ids.add("cmd21");
        try{new CustomKey("bad",ten,CustomKey.Mode.HOLD,false,1,"",false,ids);throw new AssertionError();}catch(IllegalArgumentException ok){}
        check(CommandBook.visible(4,50,true,true,false));
        check(CommandBook.visible(6,50,true,true,false));
        check(CommandBook.visible(4,50,false,false,true));
        check(!CommandBook.visible(4,50,false,false,false));
        check(!CommandBook.visible(0,50,false,false,true));
        check(!CommandBook.visible(1,50,false,false,true));
        check(!CommandBook.visible(4,800,true,true,false));
        check(!CommandBook.visible(4,10,false,true,true));
        CommandBook b=new CommandBook("1.20.1","[]");
        check(b.entries.get("structure").command.equals("/locate structure"));
        check(b.entries.get("biome").command.equals("/locate biome"));
        check(b.entries.get("creative").command.equals("/gamemode creative"));
        check(b.teleport(0,"Alex","","Me").equals("/tp Alex"));
        check(b.teleport(1,"Alex","","Me").equals("/tp Alex @s"));
        check(b.teleport(2,"Alex","Steve","Me").equals("/tp Alex Steve"));
        check(b.teleport(3,"","~ 70 ~","Me").equals("/tp ~ 70 ~"));
        check(b.teleport(3,"","~ 70","Me").isEmpty());
        check(!b.put(null,"","say Test")&&!b.put(null,"x","a\nb"));
        for(int n=b.entries.size();n<200;n++)check(b.put(null,"Test"+n,"/say "+n));
        check(b.full()&&!b.put(null,"One more","time set day"));
        CommandBook mid=new CommandBook("1.16.5",b.save());
        check(mid.full()&&mid.entries.get("biome").command.equals("/locatebiome"));
        CommandBook old=new CommandBook("1.12.2",mid.save());
        check(!old.entries.containsKey("biome")&&old.entries.get("structure").command.equals("/locate"));
        check(old.entries.get("creative").command.equals("/gamemode 1"));
        check(!new CommandBook("1.7.10","[]").entries.containsKey("structure"));
        check(new CommandBook("26.2",old.save()).entries.size()==200);
    }
    public static void main(String[] args)throws Exception{
        // 同一组向右转、向上抬的动作，在四个屏幕朝向下应得到相同的鼠标位移。
        GyroMotion motion=new GyroMotion();
        float[][] rightUp={{2,-1},{-1,-2},{-2,1},{1,2}};
        for(int rotation=0;rotation<4;rotation++)for(int flags=0;flags<4;flags++){
            boolean flipX=(flags&1)!=0,flipY=(flags&2)!=0;
            motion.map(rotation,rightUp[rotation][0],rightUp[rotation][1],3,flipX,flipY);
            close(motion.dx,flipX?-3:3);close(motion.dy,flipY?6:-6);
        }
        motion.map(1,.01f,-.01f,100,false,false);
        check(motion.dx==0&&motion.dy==0);
        check(gyroSensitivity(-5)==1&&gyroSensitivity(0)==1&&gyroSensitivity(1)==1);
        check(gyroSensitivity(100)==100&&gyroSensitivity(150)==150&&gyroSensitivity(400)==150);
        FloatingStick s=new FloatingStick();
        s.land(200,200,100,300,60,true);
        close((float)Math.hypot(s.x-200,s.y-200),60);
        check(directions(200-s.x,200-s.y,false,16)==9);
        s.land(200,200,100,300,60,false);close(s.x,200);close(s.y,200);
        check(directions(0,-24,false,25)==0&&directions(0,-24,false,22)==1);
        check(directions(0,-88,true,120)==1);
        commands();
        Path tmp=Files.createTempDirectory("boat-ctl2-");
        try{keys(tmp.toFile());descriptions(tmp.toFile());keyLabels(tmp.toFile());}finally{
            try(java.util.stream.Stream<Path> files=Files.walk(tmp)){
                for(Path p:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(p);
            }
        }
        System.out.println("PASS controls v2: copy exclusions, scene import, dimensions, snap, repeat, joystick and commands");
    }
}
