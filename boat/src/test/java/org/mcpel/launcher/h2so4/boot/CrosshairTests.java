package org.mcpel.launcher.h2so4.boot;


public final class CrosshairTests {
    static abstract class Hit {
        enum Type { MISS, ENTITY, BLOCK }
        public abstract Type a();
    }
    static class Result extends Hit {
        Type value;
        Result(Type v){value=v;}
        public Type a(){return value;}
    }
    static final class Legacy {
        enum Type { BLOCK, MISS, ENTITY }
        public Type t=Type.ENTITY;
    }
    static class OldClient {
        static final OldClient INSTANCE=new OldClient();
        public Legacy result=new Legacy();
    }
    static final class Window implements AutoCloseable {
        private double scale=2;
        int a(int requested,boolean unicode){throw new AssertionError();}
        public void close(){}
    }
    static class Client {
        private static final Client instance=new Client();
        private final Window w=new Window();
        public volatile Hit z;
    }
    static class Widget {
        int width=200,height=18,x=10,y=202;
        boolean hovered,active=true,visible=true,focused;
    }
    static class Editor extends Widget {
        boolean bordered,canLoseFocus,isEditable=true;
        String value="never read";
    }
    static class LegacyEditor {
        int xPosition=10,yPosition=220,width=280,height=16,a,b,c,d,e,f,g;
        boolean background,lose,isFocused=true,isEnabled=true,visible=true;
    }
    interface Listener {}
    static class Container {
        private Listener focus;
        public void setFocused(Listener listener){focus=listener;}
    }
    static class Screen extends Container {}
    static class WorldScreen extends Screen {}
    static void check(boolean value){if(!value)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        check(TextFocus.worldList("net.minecraft.class_526"));
        check(TextFocus.worldList("ezg"));
        check(!TextFocus.worldList("net.minecraft.client.gui.screens.worldselection.CreateWorldScreen"));
        check(!TextFocus.worldList("net.minecraft.client.gui.screens.ChatScreen"));
        WorldScreen world=new WorldScreen();
        Listener search=new Listener(){},other=new Listener(){};
        world.setFocused(other);check(!TextFocus.clearSearch(world,search));
        world.setFocused(search);check(TextFocus.clearSearch(world,search));
        check(!TextFocus.clearSearch(world,search));
        TextFocus.Box box=new TextFocus.Box(Editor.class,false);
        Editor edit=new Editor();check(!box.accepts(edit));edit.focused=true;
        check(box.accepts(edit)&&box.y.getInt(edit)+box.h.getInt(edit)==220);
        edit.isEditable=false;check(!box.accepts(edit));edit.isEditable=true;
        edit.visible=false;check(!box.accepts(edit));edit.visible=true;
        edit.active=false;check(!box.accepts(edit));
        LegacyEditor legacy=new LegacyEditor();
        TextFocus.Box oldBox=new TextFocus.Box(LegacyEditor.class,false);
        check(oldBox.accepts(legacy)&&oldBox.y.getInt(legacy)==220);
        legacy.isFocused=false;check(!oldBox.accepts(legacy));
        check(Crosshair.inspect(String.class)==null);
        check(Crosshair.inspect(OldClient.class).read()==2);
        Crosshair reader=Crosshair.inspect(Client.class);
        check(Crosshair.inspect(OldClient.class).guiScale()==0);
        check(reader.guiScale()==2);
        Client.instance.w.scale=3;check(reader.guiScale()==3);
        Client.instance.w.scale=Double.NaN;check(reader.guiScale()==0);
        check(reader.read()==0);
        Client.instance.z=new Result(Hit.Type.BLOCK);check(reader.read()==1);
        Client.instance.z=new Result(Hit.Type.ENTITY);check(reader.read()==2);
        Client.instance.z=new Result(Hit.Type.MISS);check(reader.read()==3);
        System.out.println("PASS crosshair field and method access");
    }
}
