package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.settings.Resolution;

public final class LayoutFileTests {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static LayoutFile read(byte[] bytes,boolean game)throws IOException{
        return LayoutFile.read(new ByteArrayInputStream(bytes),game);
    }
    static void invalid(byte[] bytes)throws Exception{
        try{read(bytes,true);throw new AssertionError("Accepted bad input");}catch(IOException expected){}
    }
    static byte[] bytes(Object value){return value.toString().getBytes(StandardCharsets.UTF_8);}
    static ControlLayout.Button find(ControlLayout layout,String id){
        return layout.buttons.stream().filter(b->id.equals(b.id)).findFirst().orElseThrow();
    }
    static void close(float actual,float expected){check(Math.abs(actual-expected)<.001f);}
    static void screens(File root)throws Exception{
        TouchLayouts source=new TouchLayouts(root,"screen-source"),dest=new TouchLayouts(root,"screen-target");
        TouchLayouts.Plan menu=source.menu.create(),game=source.game.create();
        menu.center("lmb",46.5f,50,false);menu.center("rmb",53.5f,50,false);
        menu.move("debug",370,194,1333,33);
        game.keys.movement(true);
        game.center("attack",54.125f,45.75f,false);
        game.center("use",99.9f,.1f,false);
        game.keys.style("use",new LayoutKeys.Style(150,100,34,0));
        game.remove("drop");
        TouchLayouts.Plan m=dest.importAndSave(false,read(LayoutFile.export(source,false,menu.id,"default",true),false));
        TouchLayouts.Plan g=dest.importAndSave(true,read(LayoutFile.export(source,true,game.id,"default",true),true));
        File options=new File(root,"test-options.txt");
        int count=0;
        for(int[] pixels:new int[][]{{1280,720},{1920,1080},{2560,1440},{2160,1080},{2340,1080},{2400,1080},
                {3200,1440},{2520,1080},{1920,1200},{2048,1536},{1800,1800}}){
            Resolution screen=new Resolution(pixels[0],pixels[1]);
            float w=ControlLayout.width(screen.w,screen.h);
            for(boolean left:new boolean[]{false,true})for(int percent:new int[]{50,75,100}){
                Files.writeString(options.toPath(),"mainHand:"+(left?"left":"right")+"\noverrideWidth:1280\noverrideHeight:720\nguiScale:2\n");
                TouchControls.Hotbar bar=ControlLayout.previewBar(options,screen,percent);
                ControlLayout view=ControlLayout.imported(dest,m,false,bar,screen,2.5f,true,false,false);
                close(find(view,"lmb").x,w*(left?.535f:.465f));
                close(find(view,"debug").x,m.x("debug",0,w,33,left));
                check(view.conflicts().equals(w*.07f<80?Set.of("lmb","rmb"):Collections.emptySet()));
                ControlLayout play=ControlLayout.imported(dest,g,true,bar,screen,2.5f,false,true,true);
                close(find(play,"attack").x,w*(left?.45875f:.54125f));
                close(find(play,"attack").y,274.5f);
                ControlLayout.Button use=find(play,"use");
                close(use.x,left?use.edge:w-use.edge);close(use.y,use.edge);
                check(play.conflicts().contains("use"));
                check(play.hasMove&&play.buttons.stream().noneMatch(b->b.id.equals("drop")));
                for(ControlLayout.Button b:play.buttons)
                    check(b.x>=b.r&&b.x<=w-b.r&&b.y>=b.r&&b.y<=600-b.r);
                count++;
            }
        }
        // Do not persist clamped positions or activate a layout merely because it was previewed.
        check(dest.game.active==1&&dest.menu.active==1);
        close(g.position("use")[0],.999f);
        m.keys.hand=LayoutKeys.Hand.RIGHT;
        Resolution phone=new Resolution(2340,1080);
        TouchControls.Hotbar bar=ControlLayout.previewBar(options,phone,100);
        dest.handle.center("settings",46.5f,50,false);
        ControlLayout fixed=ControlLayout.imported(dest,m,false,bar,phone,3,true,false,false);
        check(fixed.conflicts().equals(Set.of("lmb","settings")));
        g.keys.movement(false);
        g.center("attack",90,70,false);
        ControlLayout stick=ControlLayout.imported(dest,g,true,bar,phone,3,true,false,false);
        check(!stick.conflicts().isEmpty()&&find(stick,"sneak")!=null);
        System.out.println("PASS imported layout geometry: "+count+" combinations of screens, hand and render scale; edge clipping, overlap and selection");
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-sharing").toFile();
        try{
            screens(root);
            TouchLayouts source=new TouchLayouts(root,"private-id"),target=new TouchLayouts(root,"target");
            TouchLayouts.Plan p=source.game.create();
            p.keys.bar.width=60;p.keys.bar.x=.271234f;p.keys.bar.y=1;
            String id=p.keys.addCustom(new CustomKey("连招",Arrays.asList(340,65),CustomKey.Mode.DOUBLE));
            p.keys.style(id,new LayoutKeys.Style(125,60,35,0x11ff44));
            p.keys.follow(id,id,true);p.keys.hand=LayoutKeys.Hand.LEFT;
            p.center(id,12.345f,75,false);p.move("settings",41,60,1200,30);p.keys.movement(false);
            p.remove("drop");p.keys.add("attack",true,true,false);
            byte[] game=LayoutFile.export(source,true,p.id,"默认方案",true);
            String text=new String(game,StandardCharsets.UTF_8);
            check(!text.contains("private-id")&&!text.contains("settings")&&!text.contains("active"));
            byte[] menu=LayoutFile.export(source,false,1,"默认方案",true);
            for(boolean scene:new boolean[]{true,false}){
                try{read(scene?menu:game,scene);throw new AssertionError();}catch(LayoutFile.WrongScene ok){}
            }
            LayoutFile imported=read(game,true);
            try{target.importAndSave(false,imported);throw new AssertionError();}catch(IOException ok){}
            check(target.menu.customCount()==0);
            target.game.create();
            TouchLayouts.Plan copy=target.importAndSave(true,imported);
            check(copy.keys.bar.width==60);
            close(copy.keys.bar.x,.271234f);close(copy.keys.bar.y,1);
            check(copy.keys.bar.scalePercent(false)==85&&copy.keys.bar.scalePercent(true)==95);
            copy.keys.bar.width=78;copy.keys.bar.scale=72;target.save();
            LayoutKeys.Bar reopened=target.reread().game.plans.get(copy.id).keys.bar;
            check(reopened.width==78&&reopened.scalePercent(true)==72);
            check(read(LayoutFile.export(target,true,copy.id,"Default",false),true).plan.keys.bar.scale==72);
            check(imported.plan.keys.bar.width==60&&target.menu.current().keys.bar.width==100);
            JSONObject badBar=new JSONObject(text);
            badBar.getJSONObject("keys").getJSONObject("@controls").getJSONArray("bar").put(0,0);
            invalid(bytes(badBar));
            for(int scale:new int[]{69,121}){
                badBar=new JSONObject(text);
                badBar.getJSONObject("keys").getJSONObject("@controls").getJSONArray("bar").put(scale);
                invalid(bytes(badBar));
            }
            JSONObject rapid=new JSONObject(text);
            JSONObject controls=rapid.getJSONObject("keys").getJSONObject("@controls");
            controls.getJSONObject("custom").getJSONObject(id).put("mode","REPEAT");
            CustomKey migrated=read(bytes(rapid),true).plan.keys.custom.get(id);
            check(migrated.mode==CustomKey.Mode.HOLD&&migrated.repeat);
            controls.getJSONObject("custom").put(id,new CustomKey("Pri",Arrays.asList(0,401),CustomKey.Mode.DOUBLE,true,5).encode());
            CustomKey mouse=read(bytes(rapid),true).plan.keys.custom.get(id);
            check(mouse.repeat&&mouse.mode==CustomKey.Mode.DOUBLE&&mouse.ticks==5&&mouse.codes.equals(Arrays.asList(0,401)));
            JSONObject menuRepeat=new JSONObject(new String(menu,StandardCharsets.UTF_8));
            menuRepeat.getJSONObject("keys").getJSONObject("@controls").put("custom",controls.getJSONObject("custom"));
            try{read(bytes(menuRepeat),false);throw new AssertionError("Menu repeat");}catch(IOException expected){}
            check(copy.nameSuffix.equals("1（1）")&&copy.id!=1&&target.game.active==1);
            check(copy.keys.custom.get(id).mode==CustomKey.Mode.DOUBLE&&copy.keys.follow(id,id));
            check(copy.keys.get(id,id).opacity==60&&!copy.keys.grid(true)&&!copy.keys.visible("drop"));
            check(copy.keys.hand==LayoutKeys.Hand.LEFT&&Math.abs(copy.position(id)[0]-.12345f)<.00001f);
            source.game.rename(p.id,"共享");
            LayoutFile manual=read(LayoutFile.export(source,true,p.id,"默认方案",false),true);
            check(target.importAndSave(true,manual).customName.equals("共享"));
            check(target.importAndSave(true,manual).customName.equals("共享（1）"));
            TouchLayouts.Plan unlocked=target.importAndSave(false,read(menu,false));
            check(unlocked.id!=1&&unlocked.customName.equals("默认方案（1）"));
            target=target.reread();
            check(target.ready()&&target.game.customCount()==4&&target.menu.customCount()==1);
            for(int i=4;i<100;i++)check(target.game.create()!=null);
            target.save();
            check(target.importAndSave(true,imported)==null&&target.reread().game.customCount()==100);
            check(target.importAndSave(false,read(menu,false))!=null);
            invalid(new byte[LayoutFile.MAX_BYTES+1]);invalid(bytes(text+"{}"));
            invalid(bytes("[".repeat(15000)));invalid(bytes(text.replace("340","256")));
            JSONObject obj=new JSONObject(text);
            obj.getJSONObject("keys").put("attack",new JSONArray().put(2).put(0));invalid(bytes(obj));
            obj=new JSONObject(text);
            JSONObject added=obj.getJSONObject("keys").getJSONObject("@controls").getJSONObject("added");
            for(int i=0;i<100;i++)added.put("+extra"+i,"attack");
            invalid(bytes(obj));
            JSONObject fakeMenu=new JSONObject(new String(menu,StandardCharsets.UTF_8));
            fakeMenu.getJSONObject("keys").getJSONObject("@controls").getJSONObject("added").put("+a","attack");
            try{read(bytes(fakeMenu),false);throw new AssertionError();}catch(IOException expected){}
            System.out.println("PASS portable layouts: isolated types, custom keys, default, duplicate names, 100 cap, invalid files");
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(root.toPath())){
                for(Path path:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(path);
            }
        }
    }
}
