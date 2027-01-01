package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.game.TouchLayouts.*;
import static org.mcpel.launcher.h2so4.game.TouchTests.eq;

public final class LayoutTests {
    private static void crossInstanceCopies(File root)throws Exception{
        TouchLayouts from=new TouchLayouts(root,"from"),to=new TouchLayouts(root,"to");
        from.game.defaultGrid=false;to.game.defaultGrid=true;
        Plan game=from.game.create(),menu=from.menu.create();
        eq(game.id,menu.id);
        from.game.rename(game.id,"建造");from.menu.rename(menu.id,"背包");
        game.center("jump",65,46,false);menu.remove("lmb");
        Plan existing=to.game.create();to.game.rename(existing.id,"建造");to.game.select(existing.id);
        eq(game.id,existing.id);
        while(!from.game.full())from.game.create();
        from.save();to.save();
        byte[] before=Files.readAllBytes(new File(root,"catalog/touch/from.json").toPath());
        Plan copy=to.copyFromAndSave(from,true,game.id,"默认方案");
        eq("建造（1）",copy.customName);eq(true,copy.moved("jump"));eq(0,to.menu.customCount());
        eq(false,to.game.current().moved("jump"));eq(2,to.game.active);
        eq("建造（2）",to.copyFromAndSave(from,true,game.id,"默认方案").customName);
        Plan template=to.copyFromAndSave(from,true,DEFAULT,"默认方案");
        eq(false,template.keys.grid(true));eq(true,to.game.defaultGrid);
        to=to.reread();eq(2,to.game.active);eq(DEFAULT,to.menu.active);
        eq(false,to.game.plans.get(template.id).keys.grid(true));
        while(!to.game.full())to.game.create();
        to.save();
        eq(true,to.copyFromAndSave(from,true,game.id,"默认方案")==null);
        eq(true,to.copyFromAndSave(from,true,DEFAULT,"默认方案")==null);
        Plan bag=to.copyFromAndSave(from,false,menu.id,"默认方案");
        eq("背包",bag.customName);eq(false,bag.keys.visible("lmb"));eq(false,bag.moved("jump"));
        bag.reset();to.save();
        eq(false,from.reread().menu.plans.get(menu.id).keys.visible("lmb"));
        eq(100,to.reread().game.customCount());eq(1,to.reread().menu.customCount());
        eq(true,Arrays.equals(before,Files.readAllBytes(new File(root,"catalog/touch/from.json").toPath())));
        System.out.println("PASS cross-instance copy: same scene only, target limits and names, template settings, unchanged source");
    }
    private static void copies(File root)throws Exception{
        TouchLayouts data=new TouchLayouts(root,"copies");
        Group game=data.game;
        game.defaultGrid=false;
        Plan source=game.create();
        game.select(source.id);
        source.keys.hand=LayoutKeys.Hand.LEFT;
        source.keys.movement(true);source.remove("drop");
        String id=source.keys.addCustom(new CustomKey("Build",Arrays.asList(341,66),CustomKey.Mode.DOUBLE));
        source.keys.follow(id,id,true);
        source.keys.style(id,new LayoutKeys.Style(120,55,32,0x334455));
        source.center(id,27.456f,33.333f,false);
        Plan template=data.copyAndSave(true,DEFAULT,"默认方案");
        eq("默认方案（1）",template.customName);eq(false,template.keys.grid(true));
        template.remove("esc");eq(true,game.plans.get(DEFAULT).keys.visible("esc"));
        eq("默认方案（2）",data.copyAndSave(true,DEFAULT,"默认方案").customName);
        Plan automatic=data.copyAndSave(true,source.id,"默认方案");
        eq("1（1）",automatic.nameSuffix);eq("",automatic.customName);
        eq("1（2）",data.copyAndSave(true,source.id,"默认方案").nameSuffix);
        game.rename(source.id,"建造");
        Plan named=data.copyAndSave(true,source.id,"默认方案");
        eq("建造（1）",named.customName);
        eq("建造（2）",data.copyAndSave(true,source.id,"默认方案").customName);
        eq(source.id,game.active);eq(0,data.menu.customCount());
        eq("默认方案（1）",data.copyAndSave(false,DEFAULT,"默认方案").customName);
        data=data.reread();game=data.game;
        eq(DEFAULT,data.menu.active);eq(source.id,game.active);
        Plan saved=game.plans.get(named.id);
        eq("建造（1）",saved.customName);eq(LayoutKeys.Hand.LEFT,saved.keys.hand);
        eq(true,saved.keys.grid(false));eq(false,saved.keys.visible("drop"));
        eq(Arrays.asList(341,66),saved.keys.custom.get(id).codes);
        eq(CustomKey.Mode.DOUBLE,saved.keys.custom.get(id).mode);
        eq(true,saved.keys.follow(id,id));eq(55,saved.keys.get(id,id).opacity);
        eq("27.456",Plan.percent(saved.axis(id,0,0,1300,30),1300));
        saved.remove(id);saved.reset();data.save();
        eq(true,data.reread().game.current().keys.custom.containsKey(id));
        eq(true,data.reread().game.current().moved(id));
        eq(0,new TouchLayouts(root,"otherCopies").game.customCount());
        while(!game.full())game.create();
        int next=game.next;
        eq(true,data.copyAndSave(true,DEFAULT,"默认方案")==null);
        eq(true,data.copyAndSave(true,source.id,"默认方案")==null);
        eq(next,game.next);eq(100,game.customCount());
        System.out.println("PASS independent layout copies: read-only template, generated and manual names, control state, active selection and capacity");
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-layout").toFile();
        try{
            copies(root);
            crossInstanceCopies(root);
            TouchLayouts first=new TouchLayouts(root,"one");
            eq(true,first.ready());
            eq(1,first.game.plans.size());eq(1,first.menu.plans.size());
            first.game.remove(DEFAULT);
            first.game.current().move("esc",600,222,1200,33);
            eq(48f,first.game.current().axis("esc",0,48,1200,33));
            Plan a=first.game.create();
            first.game.select(a.id);
            a.move("esc",600,222,1200,33);
            a.center("attack",32.123f,44.776f,true);
            a.center("jump",50f,70.001f,false);
            eq(31.211f,Plan.parsePercent("31,211"));
            eq(.125f,Plan.parsePercent(".125"));
            for(String invalid:new String[]{"","-1","100.001","1.2222","0.0.0","4e1","NaN","Infinity"})
                eq(true,Float.isNaN(Plan.parsePercent(invalid)));
            a.move("move",-500,900,1200,132);
            eq(132f,a.axis("move",0,0,1200,132));
            eq(468f,a.axis("move",1,0,600,132));
            eq(48f,first.menu.current().axis("esc",0,48,1200,33));
            Plan other=first.game.create();
            eq(48f,other.axis("esc",0,48,1200,33));
            eq(2,first.game.active);
            first.game.select(other.id);
            first.save();
            TouchLayouts loaded=new TouchLayouts(root,"one");
            eq(3,loaded.game.active);
            Plan precise=loaded.game.plans.get(2);
            for(float width:new float[]{850,1300,2400}){
                eq("32.123",Plan.percent(precise.x("attack",0,width,44,true),width));
                eq("67.877",Plan.percent(precise.x("attack",0,width,44,false),width));
                eq("44.776",Plan.percent(precise.axis("attack",1,0,600,44),600));
                eq("70.001",Plan.percent(precise.axis("jump",1,0,600,44),600));
            }
            eq(336f,precise.axis("jump",1,0,600,264));
            eq(DEFAULT,loaded.game.plans.keySet().iterator().next());
            eq(400f,loaded.game.plans.get(2).axis("esc",0,48,800,33));
            eq(222f,loaded.game.plans.get(2).axis("esc",1,48,600,33));
            eq(48f,new TouchLayouts(root,"two").game.current().axis("esc",0,48,800,33));
            loaded.game.plans.get(2).reset();
            eq(48f,loaded.game.plans.get(2).axis("esc",0,48,1200,33));
            eq(400f,new TouchLayouts(root,"one").game.plans.get(2).axis("esc",0,48,800,33));
            loaded.game.remove(3);
            loaded.save();
            eq(false,new TouchLayouts(root,"one").ready());
            loaded.game.select(1);
            loaded.menu.select(loaded.menu.create().id);loaded.menu.remove(2);loaded.save();
            eq(false,new TouchLayouts(root,"one").ready());
            loaded.game.select(2);loaded.game.remove(2);loaded.save();
            TouchLayouts empty=new TouchLayouts(root,"one");
            eq(1,empty.game.plans.size());eq(1,empty.menu.plans.size());
            empty.game.create();eq(false,empty.ready());
            empty.menu.create();eq(true,empty.ready());
            empty.save();
            first.moveHandle(200,200,1200);
            first.saveHandle();
            eq(4,new TouchLayouts(root,"one").game.active);
            eq(200f,new TouchLayouts(root,"two").handle.axis("settings",0,0,1200,30));
            empty.moveHandle(600,200,1200);empty.saveHandle();
            eq(600f,new TouchLayouts(root,"one").handle.axis("settings",0,0,1200,30));
            empty.moveHandle(1171,40,1200);empty.saveHandle();
            Plan docked=new TouchLayouts(root,"two").handle;
            eq(770f,docked.axis("settings",0,0,800,30));eq(30f,docked.axis("settings",1,0,600,30));
            TouchLayouts fresh=new TouchLayouts(root,"fresh");
            eq(false,fresh.needsRecovery());fresh.initialize();
            File f=new File(root,"catalog/touch/fresh.json");
            TouchLayouts limit=new TouchLayouts(root,"limit");
            for(Group group:new Group[]{limit.game,limit.menu}){
                for(int n=0;n<100;n++)eq(n+2,group.create().id);
                eq(true,group.full());eq(true,group.create()==null);
            }
            limit.game.defaultGrid=false;
            Plan custom=limit.game.plans.get(2);
            custom.move("move",420,300,1300,132);
            eq("move",custom.keys.add(LayoutKeys.GRID,true,false,false));
            eq("move",custom.keys.add(LayoutKeys.STICK,true,true,false));
            eq(0,custom.keys.added.size());
            eq(true,custom.moved("move"));eq(false,custom.keys.grid(true));
            custom.remove("move");eq(false,custom.keys.visible("move"));eq(false,custom.moved("move"));
            custom.keys.add(LayoutKeys.GRID,true,false,false);
            eq(true,custom.keys.visible("move"));eq(true,custom.keys.grid(false));
            limit.save();TouchLayouts checked=limit.reread();
            eq(false,checked.game.grid(checked.game.current(),true));
            eq(true,checked.game.grid(checked.game.plans.get(2),false));
            for(Group group:new Group[]{checked.game,checked.menu}){
                eq(101,group.plans.size());eq(true,group.create()==null);
                group.remove(4);eq(102,group.create().id);eq(true,group.full());
            }
            eq(false,checked.game.plans.get(102).keys.grid(true));
            for(Group group:new Group[]{checked.game,checked.menu}){
                eq("100（1）",group.plans.get(102).nameSuffix);eq("4",group.plans.get(5).nameSuffix);
                group.select(102);
                for(int n=0;n<250;n++){
                    group.remove(group.plans.keySet().stream().filter(k->k!=DEFAULT&&k!=102).findFirst().get());
                    group.create();
                    Set<String> names=new HashSet<>();
                    for(Plan plan:group.plans.values())eq(true,names.add(plan.nameSuffix));
                    eq(100,group.customCount());eq(true,group.create()==null);
                }
                eq(102,group.active);eq("100（1）",group.current().nameSuffix);
            }
            checked.save();checked=checked.reread();
            for(Group group:new Group[]{checked.game,checked.menu}){
                eq(102,group.active);eq("100（1）",group.current().nameSuffix);
                for(int id:new ArrayList<>(group.plans.keySet()))group.remove(id);
                eq(0,group.customCount());eq("",group.plans.get(DEFAULT).nameSuffix);
                Plan one=group.create(),two=group.create(),three=group.create();
                eq("1",one.nameSuffix);eq("2",two.nameSuffix);eq("3",three.nameSuffix);
                group.select(three.id);group.remove(two.id);
                eq("3",group.current().nameSuffix);eq("3（1）",group.create().nameSuffix);
                group.remove(one.id);eq("3（2）",group.create().nameSuffix);
                group.current().reset();eq("3",group.current().nameSuffix);
            }
            checked.save();checked=checked.reread();
            for(Group group:new Group[]{checked.game,checked.menu}){
                List<String> names=new ArrayList<>();
                for(Plan plan:group.plans.values())names.add(plan.nameSuffix);
                eq(Arrays.asList("","3","3（1）","3（2）"),names);
                org.json.JSONObject legacy=group.encode();
                org.json.JSONArray rows=legacy.getJSONArray("plans");
                for(int n=0;n<rows.length();n++)rows.getJSONObject(n).remove("nameSuffix");
                Group migrated=new Group();migrated.read(legacy);
                eq("1",migrated.current().nameSuffix);
                migrated.remove(migrated.active);eq("3（1）",migrated.create().nameSuffix);
            }
            System.out.println("PASS stable preset names, legacy migration, duplicate suffixes, 250 replacements per scene, reset and reload");
            TouchLayouts named=new TouchLayouts(root,"named");
            for(Group group:new Group[]{named.game,named.menu}){
                Plan a1=group.create(),a2=group.create(),a3=group.create();
                eq("建造",group.rename(a1.id," 建造 "));
                eq("建造",group.rename(a1.id,"建造"));
                eq("建造（1）",group.rename(a2.id,"建造"));
                eq("建造（2）",group.rename(a3.id,"建造"));
                group.remove(a2.id);eq("建造（2）",a3.customName);
                eq("建造（1）",group.rename(group.create().id,"建造"));
                eq("方案4",group.rename(a1.id,"方案4"));
                Plan copy=group.create();eq("4（1）",copy.nameSuffix);
                eq("方案 4（2）",group.rename(a3.id,"方案 4"));
                eq("默认方案（1）",group.rename(group.create().id,"默认方案"));
                group.select(a3.id);
            }
            named.save();named=named.reread();
            eq("方案 4（2）",named.game.current().customName);
            eq("方案 4（2）",named.menu.current().customName);
            eq("4（1）",named.game.plans.get(6).nameSuffix);
            System.out.println("PASS custom names, self-rename, collisions with generated and locked names, independent scene lists");
            eq(true,fresh.game.grid(fresh.game.current(),true));
            // Pin each key independently, by drag and by precise coordinates. Check both axes
            // after switching buffers, GUI scale, offhand state, style and reloading a plan.
            for(String id:new String[]{"inventory","drop"}){
                Plan pinned=new Plan(2);
                boolean bag=id.equals("inventory");
                if(bag)pinned.move(id,910,300,1300,29);
                else pinned.center(id,30,50,false);
                float initialX=pinned.x(id,0,1300,29,false);
                eq(bag?"70.000":"30.000",Plan.percent(initialX,1300));
                Plan reloaded=new Plan(2);reloaded.restore(pinned.encode());
                reloaded.keys.style(id,null);
                eq(false,reloaded.moved(bag?"drop":"inventory"));
                TouchControls.Hotbar bar=new TouchControls.Hotbar();
                for(int[] size:new int[][]{{2340,1080,3},{854,480,2},{1170,540,1},{1920,1080,4}}){
                    bar.layout(size[0],size[1],size[2]);
                    for(boolean offhand:new boolean[]{false,true}){
                        float base=bar.side(1300,bag,offhand,27);
                        eq(initialX,reloaded.x(id,base,1300,29,false));
                        eq(300f,reloaded.axis(id,1,600*(1-bar.height/2),600,29));
                    }
                }
                reloaded.position(id,null);eq(false,reloaded.moved(id));
                for(boolean offhand:new boolean[]{false,true}){
                    float base=bar.side(1300,bag,offhand,27);
                    eq(base,reloaded.x(id,base,1300,29,false));
                }
            }
            System.out.println("PASS inventory and drop pinned independently across 4 buffers, reset restores automatic placement");
            System.out.println("PASS 100 custom layouts per scene + locked default, exclusive movement controls, plan and instance isolation");
            Files.delete(f.toPath());
            TouchLayouts missing=new TouchLayouts(root,"fresh");
            eq(true,missing.needsRecovery());eq(false,missing.ready());
            missing.recover();eq(true,missing.reread().ready());
            Files.write(f.toPath(),new byte[]{123});
            TouchLayouts broken=missing.reread();
            eq(true,broken.needsRecovery());broken.recover();eq(true,broken.reread().ready());
            broken.menu.select(broken.menu.create().id);broken.save();
            org.json.JSONObject json=new org.json.JSONObject(org.mcpel.launcher.h2so4.download.GameStore.read(f));
            json.getJSONObject("game").put("active",99);
            org.mcpel.launcher.h2so4.download.GameStore.save(f,json.toString());
            TouchLayouts partial=broken.reread();eq(true,partial.needsRecovery());partial.recover();
            eq(DEFAULT,partial.reread().game.active);eq(2,partial.reread().menu.active);
            partial.menu.remove(2);partial.save();
            eq(false,partial.reread().needsRecovery());eq(false,partial.reread().ready());
            Plan blank=partial.menu.create();
            for(String id:LayoutKeys.palette(false))blank.remove(id);
            partial.save();eq(true,partial.reread().needsLaunchRecovery());
            partial.recover();eq(DEFAULT,partial.reread().menu.active);
            eq(true,partial.reread().menu.plans.containsKey(blank.id));
            TouchLayouts.forget(root,"one");
            eq(1,new TouchLayouts(root,"one").game.active);
            System.out.println("PASS layouts: defaults, plan isolation, bounds, resizing, locked templates, reset, unselected plans, launch gate and handle persistence");
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(root.toPath())){
                files.sorted(Comparator.reverseOrder()).forEach(p->p.toFile().delete());
            }
        }
    }
}
