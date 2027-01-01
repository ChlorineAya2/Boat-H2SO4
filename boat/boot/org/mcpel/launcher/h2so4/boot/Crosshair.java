package org.mcpel.launcher.h2so4.boot;

import java.io.RandomAccessFile;
import java.lang.reflect.*;
import java.nio.MappedByteBuffer;
import java.nio.channels.FileChannel;
import java.util.Map;

/** Java 8-compatible input bridge. Never initializes a client class. */
final class Crosshair {
    static void start(){
        String path=System.getProperty("boat.touch.channel");
        if(path==null)return;
        Thread observer=new Thread(()->{
            try(RandomAccessFile file=new RandomAccessFile(path,"rw")){
                // Flags, target, target heartbeat, GUI heartbeat, then a float GUI scale.
                // Bytes 8 and 9 carry title/offhand flags and their heartbeat.
                MappedByteBuffer channel=file.getChannel().map(FileChannel.MapMode.READ_WRITE,0,40);
                TextFocus focus=new TextFocus();
                Crosshair reader=null;
                long nextScale=0;
                while(!Thread.interrupted()){
                    // 与安卓端 TouchPad 共用一块映射内存。偏移 0 是请求标志，1、2 是准星目标和心跳，3、4 是缩放序号和缩放值。
                    // 偏移 8、9 记录界面状态和序号，10 起由 TextFocus 和 GameKeyboard 交换输入框信息。两端必须同步修改。
                    int flags=channel.get(0);
                    if(flags==0){channel.put(1,(byte)0);Thread.sleep(100);continue;}
                    try{
                        if(reader==null)reader=find();
                        if(reader!=null){
                            channel.put(8,reader.state.read((flags&4)!=0));
                            focus.publish(channel,(flags&4)!=0?reader.state.current():null,reader.state);
                            channel.put(9,(byte)(channel.get(9)+1));
                        }
                        long now=System.nanoTime();
                        if(reader!=null&&now-nextScale>=0){
                            channel.putFloat(4,reader.guiScale());
                            channel.put(3,(byte)(channel.get(3)+1));
                            nextScale=now+100_000_000L;
                        }
                        if((flags&1)!=0){
                            channel.put(1,reader==null?0:reader.read());
                            channel.put(2,(byte)(channel.get(2)+1));
                        }else channel.put(1,(byte)0);
                    }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
                        reader=null;channel.put(1,(byte)0);channel.putFloat(4,0);
                    }
                    Thread.sleep(reader==null?1000:(flags&1)!=0?32:(flags&4)!=0?60:100);
                }
            }catch(Exception|LinkageError ignored){/* Manual buttons remain available. */}
        },"Boat crosshair");
        observer.setDaemon(true);
        observer.start();
    }

    private final Object client;
    private final Field hit,type;
    private final Method getter;
    private Field window,scale;
    final State state;
    private Crosshair(Object client,Field hit,Field type,Method getter){
        this.client=client;this.hit=hit;this.type=type;this.getter=getter;
        state=new State(client);locateWindow();
    }
    // Mappings are chosen by the actual runtime class (including remapped clients).
    // Unknown screens must never produce a quit confirmation.
    static final class State {
        final Object client;
        Field gui,screen,player;
        Method off,empty;
        String title;
        State(Object c){
            client=c;
            String s="screen",p="player",o="getOffhandItem",e="isEmpty";
            title="net.minecraft.client.gui.screens.TitleScreen";
            switch(c.getClass().getName()){
                case "bao":s="n";title="bee";break;
                case "bib":s="m";title="blr";p="h";o="cp";e="b";break;
                case "cft":s="m";title="cki";p="i";o="cC";e="a";break;
                case "djz":s="y";title="doy";p="s";o="dE";e="a";break;
                case "dyr":s="y";title="eeb";p="s";o="et";e="b";break;
                case "emh":s="z";title="eti";p="t";o="eL";e="b";break;
                case "enn":s="z";title="euw";p="t";o="eP";e="b";break;
                case "fgo":s="y";title="fof";p="s";o="eU";e="e";break;
                case "gfj":s="x";title="gsd";p="s";o="fy";e="f";break;
                case "net.minecraft.class_310":s="field_1755";title="net.minecraft.class_442";
                    p="field_1724";o="method_6079";e="method_7960";break;
                case "net.minecraft.client.Minecraft":
                    try{c.getClass().getField("f_91080_");s="f_91080_";p="f_91074_";o="m_21206_";e="m_41619_";}
                    catch(NoSuchFieldException ignored){
                        try{c.getClass().getField("field_71462_r");s="field_71462_r";title="net.minecraft.client.gui.GuiMainMenu";}
                        catch(NoSuchFieldException old){}
                    }
                    break;
                default:return;
            }
            try{
                try{screen=c.getClass().getDeclaredField(s);}
                catch(NoSuchFieldException moved){
                    gui=c.getClass().getField("gui");
                    screen=gui.getType().getDeclaredField("screen");
                }
                screen.setAccessible(true);
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){screen=null;}
            try{
                player=c.getClass().getField(p);
                off=player.getType().getMethod(o);
                empty=off.getReturnType().getMethod(e);
                if(empty.getReturnType()!=boolean.class)empty=null;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){empty=null;}
        }
        Object current(){
            if(screen==null)return null;
            try{
                Object holder=gui==null?client:gui.get(client);
                return holder==null?null:screen.get(holder);
            }catch(ReflectiveOperationException|RuntimeException ignored){return null;}
        }
        byte read(boolean menu){
            try{
                if(menu&&screen!=null){
                    Object current=current();
                    if(current!=null&&current.getClass().getName().equals(title))return 1;
                }else if(!menu&&empty!=null){
                    Object local=player.get(client);
                    if(local!=null&&Boolean.FALSE.equals(empty.invoke(off.invoke(local))))return 2;
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return 0;
        }
    }
    // Match the vanilla Window by its scale calculation signature, not obfuscated names.
    // Never invoke game code on the observer thread. Ambiguous layouts use options.txt.
    private void locateWindow(){
        for(Field f:client.getClass().getDeclaredFields()){
            Class<?> cls=f.getType();
            if(Modifier.isStatic(f.getModifiers())||!AutoCloseable.class.isAssignableFrom(cls))continue;
            try{
                String name=cls.getName();
                if(name.equals("com.mojang.blaze3d.platform.Window")||name.equals("fyk")){
                    try{
                        Field value=cls.getDeclaredField(name.equals("fyk")?"w":"guiScale");
                        value.setAccessible(true);f.setAccessible(true);
                        window=f;scale=value;return;
                    }catch(NoSuchFieldException ignored){}
                }
                boolean calculates=false;
                for(Method m:cls.getDeclaredMethods()){
                    if(Modifier.isStatic(m.getModifiers())||m.getReturnType()!=int.class||m.getParameterCount()!=2)continue;
                    Class<?>[] p=m.getParameterTypes();
                    if(p[0]==int.class&&p[1]==boolean.class){calculates=true;break;}
                }
                if(!calculates)continue;
                Field candidate=null;
                for(Field value:cls.getDeclaredFields()){
                    if(Modifier.isStatic(value.getModifiers())||value.getType()!=double.class)continue;
                    if(candidate!=null){candidate=null;break;}
                    candidate=value;
                }
                if(candidate==null)continue;
                f.setAccessible(true);candidate.setAccessible(true);
                window=f;scale=candidate;return;
            }catch(RuntimeException|LinkageError ignored){}
        }
    }
    float guiScale(){
        if(window==null)return 0;
        try{
            Object w=window.get(client);
            if(w==null)return 0;
            double value=scale.getDouble(w);
            return value>=1&&value<=64?(float)value:0;
        }catch(ReflectiveOperationException|RuntimeException ignored){return 0;}
    }
    byte read()throws ReflectiveOperationException{
        if(hit==null)return 0;
        Object result=hit.get(client);
        if(result==null)return 0;
        Object value=type==null?getter.invoke(result):type.get(result);
        if(value==null)return 0;
        switch(((Enum<?>)value).name()){
            case "BLOCK":return 1;
            case "ENTITY":return 2;
            case "MISS":return 3;
            default:return 0;
        }
    }
    private static boolean hitKind(Class<?> type){
        if(!type.isEnum())return false;
        // Enum.name survives both obfuscation and loader remapping.
        int mask=0;
        for(Object v:type.getEnumConstants()){
            switch(((Enum<?>)v).name()){
                case "BLOCK":mask|=1;break;
                case "ENTITY":mask|=2;break;
                case "MISS":mask|=4;break;
            }
        }
        return mask==7;
    }
    static Crosshair inspect(Class<?> owner)throws ReflectiveOperationException{
        if(owner.isEnum()||owner.isInterface())return null;
        for(Field singleton:owner.getDeclaredFields()){
            if(singleton.getType()!=owner||!Modifier.isStatic(singleton.getModifiers()))continue;
            singleton.setAccessible(true);
            Object instance=singleton.get(null);
            if(instance==null)continue;
            for(Field field:owner.getFields()){
                if(Modifier.isStatic(field.getModifiers()))continue;
                Class<?> base=field.getType();
                if(base.isPrimitive()||base.isArray()||base.getName().startsWith("java."))continue;
                // Newer HitResult has an abstract type getter. Older MovingObjectPosition exposes a field.
                for(Method m:base.getDeclaredMethods()){
                    if(Modifier.isAbstract(m.getModifiers())&&m.getParameterCount()==0
                            &&m.getReturnType().getDeclaringClass()==base&&hitKind(m.getReturnType())){
                        m.setAccessible(true);field.setAccessible(true);
                        return new Crosshair(instance,field,null,m);
                    }
                }
                for(Field kind:base.getFields()){
                    // 1.7.10 stores the enum as a top-level class, without InnerClasses metadata.
                    boolean standalone=base.getName().equals("azu")&&kind.getType().getName().equals("azv");
                    if(!Modifier.isStatic(kind.getModifiers())&&(standalone||kind.getType().getDeclaringClass()==base)
                            &&hitKind(kind.getType())){
                        kind.setAccessible(true);field.setAccessible(true);
                        return new Crosshair(instance,field,kind,null);
                    }
                }
            }
            // A missing hit-result mapping should not disable GUI focus detection.
            Crosshair guiOnly=new Crosshair(instance,null,null,null);
            if(guiOnly.state.screen!=null)return guiOnly;
        }
        return null;
    }
    private static Crosshair find(){
        // Use the running render loop's own class loader, including Fabric and Forge.
        for(Map.Entry<Thread,StackTraceElement[]> e:Thread.getAllStackTraces().entrySet()){
            Thread t=e.getKey();
            if(!(t.getName().equals("Render thread")||t.getName().equals("Client thread")||t.getName().equals("main")))continue;
            StackTraceElement[] frames=e.getValue();
            for(int i=frames.length-1;i>=0;i--){
                String name=frames[i].getClassName();
                if(name.contains(".")&&!name.startsWith("net.minecraft."))continue;
                try{
                    Crosshair reader=inspect(Class.forName(name,false,t.getContextClassLoader()));
                    if(reader!=null)return reader;
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
        }
        return null;
    }
}
