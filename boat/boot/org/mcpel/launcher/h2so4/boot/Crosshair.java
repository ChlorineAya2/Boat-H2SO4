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
                LegacyEscape escape=new LegacyEscape();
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
                            Object screen=(flags&4)!=0?reader.state.current():null;
                            escape.observe(reader.state,screen,channel);
                            focus.publish(channel,screen,reader.state);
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
        Thread renderThread;
        Method off,empty;
        String title;
        State(Object c){
            client=c;
            String s="screen",p="player",o="getOffhandItem",e="isEmpty";
            title="net.minecraft.client.gui.screens.TitleScreen";
            switch(c.getClass().getName()){
                case "bao":s="n";title="bee";p="h";break;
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
                        try{c.getClass().getField("field_71462_r");s="field_71462_r";p="field_71439_g";title="net.minecraft.client.gui.GuiMainMenu";}
                        catch(NoSuchFieldException old){
                            if(legacyScreen(c))return;
                        }
                    }
                    break;
                default:
                    legacyScreen(c);
                    return;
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
        // 1.5.2 及更早的主类也叫 Minecraft，但界面字段仍是混淆名。
        private boolean legacyScreen(Object c){
            for(Field f:c.getClass().getFields()){
                if(Modifier.isStatic(f.getModifiers())||!LegacyEscape.base(f.getType()))continue;
                if(screen!=null){screen=null;return false;}
                screen=f;
            }
            // 早期混淆名会跨版本复用，按界面基类与标题页成对识别；未知页面保留普通 Esc。
            if(screen!=null)switch(screen.getType().getName()){
                case "da":title="fu";break;
                case "qr":title="sf";break;
                case "xe":title="eh";break;
                case "vp":title="xt";break;
                case "apn":title="ays";break;
                case "aul":title="bey";break;
                case "axr":title="bkf";break;
                case "awe":title="blt";break;
                case "bcd":title="btj";break;
                case "bcl":title="bct";break;
                case "axu":title="aya";break;
            }
            return screen!=null;
        }
        Object current(){
            if(screen==null)return null;
            try{
                Object holder=gui==null?client:gui.get(client);
                return holder==null?null:screen.get(holder);
            }catch(ReflectiveOperationException|RuntimeException ignored){return null;}
        }
        byte read(boolean menu){
            // 状态位 4 表示客户端存在本地玩家。主菜单的文本框和存档内的聊天框不能只靠焦点区分。
            byte state=0;
            try{
                if(menu&&screen!=null){
                    Object current=current();
                    if(current!=null&&current.getClass().getName().equals(title))return 1;
                }
                if(player==null)return 0;
                Object local=player.get(client);
                if(local==null)return 0;
                state=4;
                if(!menu&&empty!=null&&Boolean.FALSE.equals(empty.invoke(off.invoke(local))))state|=2;
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            return state;
        }
    }
    // 旧版创建/重命名世界和服务器地址表单会吞掉 Esc。先发原键，仍停留在同一页时才走原版取消按钮。
    static final class LegacyEscape {
        private Object previous;
        private byte generation,request,tap;
        private long due;
        static boolean base(Class<?> type){
            if(type.isPrimitive()||type.isArray()||type.getName().startsWith("java."))return false;
            boolean list=false;
            for(Field f:type.getDeclaredFields())if(f.getType()==java.util.List.class)list=true;
            if(list)for(Method m:type.getDeclaredMethods())if(typed(m))return true;
            return false;
        }
        static boolean typed(Method m){
            return !Modifier.isStatic(m.getModifiers())&&m.getReturnType()==void.class&&
                java.util.Arrays.equals(m.getParameterTypes(),new Class<?>[]{char.class,int.class});
        }
        static boolean form(Class<?> type){
            if(!base(type.getSuperclass()))return false;
            boolean override=false;
            for(Method m:type.getDeclaredMethods())if(typed(m))override=true;
            if(!override)return false;
            String name=type.getName();
            if(name.startsWith("net.minecraft.client.gui."))
                return name.matches("net\\.minecraft\\.client\\.gui\\.(GuiCreateWorld|GuiRenameWorld|GuiScreenAddServer|GuiScreenServerList|GuiEditWorld)");
            if(name.indexOf('.')>=0||name.length()>5)return false;
            // 相同混淆名可能属于完全不同的页面。用原版类中的翻译键区分，绝不对普通确认框执行点击。
            try(java.io.InputStream in=type.getResourceAsStream("/"+name+".class")){
                if(in==null)return false;
                byte[] data=new byte[131072];int n=0,len;
                while(n<data.length&&(len=in.read(data,n,data.length-n))>0)n+=len;
                String keys=new String(data,0,n,java.nio.charset.StandardCharsets.ISO_8859_1);
                return keys.contains("gui.cancel")&&(keys.contains("selectWorld.enterName")||
                    keys.contains("selectServer.direct")||keys.contains("addServer.title"));
            }catch(java.io.IOException ignored){return false;}
        }
        void observe(State state,Object current,java.nio.ByteBuffer b){
            // 37 是页面代次，38 是按下 Esc 时的代次，39 是请求序号。换页、点击或超时均作废。
            if(current!=previous){
                previous=current;due=0;b.put(37,++generation);
            }
            if(request!=b.get(39)){
                request=b.get(39);tap=b.get(36);
                due=current!=null&&generation==b.get(38)?System.nanoTime()+180000000L:0;
            }
            if(due==0||System.nanoTime()<due)return;
            long deadline=due+600000000L;due=0;
            final byte click=tap,seq=request,screen=generation;
            try{
                if(b.get(36)!=click||!form(current.getClass()))return;
                Runnable task=()->{
                    if(state.current()==current&&b.get(37)==screen&&b.get(36)==click&&b.get(39)==seq&&System.nanoTime()<deadline)
                        try{cancel(current);}catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
                };
                for(Method m:state.client.getClass().getMethods()){
                    if(m.getParameterCount()!=1||m.getParameterTypes()[0]!=Runnable.class||
                            !java.util.concurrent.Future.class.isAssignableFrom(m.getReturnType())||Modifier.isStatic(m.getModifiers()))continue;
                    // 只能从游戏线程调用按钮，且必须仍然是刚才那张表单。
                    m.invoke(state.client,task);
                    return;
                }
                if(state.renderThread!=null){
                    Class<?> keyboard=Class.forName("org.lwjgl.input.Keyboard",false,current.getClass().getClassLoader());
                    Field input=keyboard.getDeclaredField("implementation");
                    if(input.getType().getName().equals("org.lwjgl.opengl.InputImplementation"))
                        nextPoll(input,state.renderThread,task);
                }
            }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        }
        // 1.7.2 等没有任务队列。只借用 LWJGL 2 下一次键盘轮询，先恢复原实现，再在游戏线程触发取消。
        // 不改键盘数据、不按坐标模拟点击，防止界面变化后误按创建按钮。
        static void nextPoll(Field input,Thread game,Runnable task)throws ReflectiveOperationException{
            input.setAccessible(true);
            Object original=input.get(null);
            if(original==null||Proxy.isProxyClass(original.getClass()))return;
            Class<?> api=input.getType();
            Object once=Proxy.newProxyInstance(api.getClassLoader(),new Class<?>[]{api},(proxy,m,args)->{
                Object result;
                try{result=m.invoke(original,args);}
                catch(InvocationTargetException e){throw e.getCause();}
                if(m.getName().equals("pollKeyboard")&&Thread.currentThread()==game&&input.get(null)==proxy){
                    input.set(null,original);
                    task.run();
                }
                return result;
            });
            if(input.get(null)==original)input.set(null,once);
        }
        static void cancel(Object form)throws ReflectiveOperationException{
            Class<?> base=form.getClass().getSuperclass();
            for(Method action:form.getClass().getDeclaredMethods()){
                if(action.getParameterCount()!=1||action.getReturnType()!=void.class||Modifier.isStatic(action.getModifiers()))continue;
                Class<?> button=action.getParameterTypes()[0];
                if(button.isPrimitive())continue;
                try{base.getDeclaredMethod(action.getName(),button);button.getConstructor(int.class,int.class,int.class,String.class);}
                catch(NoSuchMethodException ex){continue;}
                Field id=null;
                java.util.List<Field> numbers=new java.util.ArrayList<>();
                for(Field f:button.getDeclaredFields()){
                    if(f.getType()!=int.class||Modifier.isStatic(f.getModifiers())||!Modifier.isPublic(f.getModifiers()))continue;
                    numbers.add(f);
                    if(f.getName().equals("id")||f.getName().equals("field_146127_k")||f.getName().equals("k"))id=f;
                }
                // Beta 到 1.6.4 的原版按钮只有三个公开整数字段，依次是 x、y 和 id。
                if(id==null&&numbers.size()==3&&button.getName().indexOf('.')<0)id=numbers.get(2);
                if(id==null)continue;
                Object target=null;
                for(Field f:base.getDeclaredFields()){
                    if(f.getType()!=java.util.List.class||Modifier.isStatic(f.getModifiers()))continue;
                    f.setAccessible(true);java.util.List<?> items=(java.util.List<?>)f.get(form);
                    if(items==null)continue;
                    for(Object item:items)if(button.isInstance(item)&&id.getInt(item)==1){
                        if(target!=null)return;
                        target=item;
                    }
                }
                if(target!=null){action.setAccessible(true);action.invoke(form,target);return;}
            }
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
            if(!(t.getName().equals("Render thread")||t.getName().equals("Client thread")||t.getName().equals("main")
                    ||t.getName().startsWith("Minecraft main thread")))continue;
            StackTraceElement[] frames=e.getValue();
            for(int i=frames.length-1;i>=0;i--){
                String name=frames[i].getClassName();
                if(name.contains(".")&&!name.startsWith("net.minecraft."))continue;
                try{
                    Crosshair reader=inspect(Class.forName(name,false,t.getContextClassLoader()));
                    if(reader!=null){reader.state.renderThread=t;return reader;}
                }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
            }
        }
        return null;
    }
}
