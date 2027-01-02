package org.mcpel.launcher.h2so4.boot;

import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.ByteBuffer;
import java.util.*;

/** Detect focused controls without reading their text. */
final class TextFocus {
    private Object screen,last;
    private boolean enteringWorldList;
    private byte openingTap;
    private Crosshair.State state;
    static boolean worldList(String name){
        switch(name){
            case "net.minecraft.client.gui.screens.worldselection.SelectWorldScreen":
            case "net.minecraft.client.gui.screen.world.SelectWorldScreen":
            case "net.minecraft.client.gui.GuiWorldSelection":
            case "net.minecraft.client.gui.GuiSelectWorld":
            case "net.minecraft.class_526":
            case "bdx":case "bok":case "cnb":case "dsj":case "ehs":
            case "ext":case "ezg":case "fti":case "gyf":return true;
            default:return false;
        }
    }
    // Each supported Screen derives from a container with one focused listener.
    // Use its normal setter on the client thread, only for the initial search box.
    static boolean clearSearch(Object screen,Object search)throws ReflectiveOperationException{
        Class<?> container=screen.getClass().getSuperclass().getSuperclass();
        if(container==null)return false;
        for(Field f:container.getDeclaredFields()){
            Class<?> listener=f.getType();
            if(Modifier.isStatic(f.getModifiers())||!listener.isInterface()||!listener.isInstance(search))continue;
            f.setAccessible(true);
            if(f.get(screen)!=search)continue;
            java.lang.reflect.Method setter=null;
            for(java.lang.reflect.Method m:container.getDeclaredMethods()){
                if(Modifier.isStatic(m.getModifiers())||!Modifier.isPublic(m.getModifiers())||
                    m.getReturnType()!=void.class||m.getParameterCount()!=1||m.getParameterTypes()[0]!=listener)continue;
                if(setter!=null)return false;
                setter=m;
            }
            if(setter!=null){setter.invoke(screen,new Object[]{null});return true;}
        }
        return false;
    }
    static void clearInitial(Crosshair.State state,Object screen,Object search,ByteBuffer channel,byte tap){
        if(!(state.client instanceof java.util.concurrent.Executor))return;
        ((java.util.concurrent.Executor)state.client).execute(()->{
            try{if(state.current()==screen&&channel.get(36)==tap)clearSearch(screen,search);}
            catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){}
        });
    }
    private int token;
    private final List<Field> direct=new ArrayList<>(), children=new ArrayList<>();
    private Field height;
    private final Map<Class<?>,Box> types=new HashMap<>();
    private static final Set<String> EDIT=new HashSet<>(Arrays.asList(
        "net.minecraft.client.gui.components.EditBox","net.minecraft.client.gui.widget.TextFieldWidget",
        "net.minecraft.client.gui.GuiTextField",
        "net.minecraft.class_342","bcd","bje","cgy","dlq","eam","eol","epr","fiv","gjn"));
    private static final Set<String> MULTI=new HashSet<>(Arrays.asList(
        "net.minecraft.client.gui.components.MultiLineEditBox","net.minecraft.class_7529","eor","epy","fje","gjx"));
    static List<Field> fields(Class<?> c,Class<?> type){
        List<Field> out=new ArrayList<>();
        for(Field f:c.getDeclaredFields())if(!Modifier.isStatic(f.getModifiers())&&f.getType()==type)out.add(f);
        return out;
    }
    private static Field pick(List<Field> list,int index,String name){
        Field selected=null;
        for(Field f:list)if(f.getName().equals(name)){selected=f;break;}
        if(selected==null)selected=list.get(index);
        selected.setAccessible(true);
        return selected;
    }
    // Vanilla, intermediary and SRG remaps retain the layout of vanilla widget fields.
    static final class Box {
        final Field x,y,w,h,focused,visible,enabled,editable;
        Box(Class<?> edit,boolean multi){
            Class<?> widget=edit.getSuperclass();
            if(multi)while(widget!=null&&fields(widget,boolean.class).size()<4)widget=widget.getSuperclass();
            List<Field> ints=fields(edit,int.class),bits=fields(edit,boolean.class);
            if(!multi&&ints.size()==6&&bits.size()==2){
                // Beta 输入框只有焦点和启用两项状态，坐标和宽高仍是最前面的四个整数。
                x=pick(ints,0,"xPosition");y=pick(ints,1,"yPosition");
                w=pick(ints,2,"width");h=pick(ints,3,"height");
                focused=pick(bits,0,"isFocused");enabled=pick(bits,1,"isEnabled");visible=editable=null;
            }else if(!multi&&ints.size()>=10&&bits.size()>=4){
                int start=ints.size()==11?0:1;
                x=pick(ints,start,"xPosition");y=pick(ints,start+1,"yPosition");
                w=pick(ints,start+2,"width");h=pick(ints,start+3,"height");
                focused=pick(bits,2,"isFocused");visible=bits.size()>4?pick(bits,4,"visible"):null;
                enabled=pick(bits,3,"isEnabled");editable=null;
            }else{
                List<Field> rect=fields(widget,int.class),flags=fields(widget,boolean.class);
                w=pick(rect,0,"width");h=pick(rect,1,"height");x=pick(rect,2,"x");y=pick(rect,3,"y");
                // 1.16 has an extra private hover flag before the public active/visible pair.
                int start=flags.size()>=5&&Modifier.isPublic(flags.get(2).getModifiers())&&
                    Modifier.isPublic(flags.get(3).getModifiers())?2:1;
                enabled=pick(flags,start,"active");visible=pick(flags,start+1,"visible");
                focused=pick(flags,start+2,"focused");editable=multi?null:pick(bits,2,"isEditable");
            }
        }
        boolean accepts(Object o)throws IllegalAccessException{
            return focused.getBoolean(o)&&(visible==null||visible.getBoolean(o))&&enabled.getBoolean(o)
                &&(editable==null||editable.getBoolean(o))&&h.getInt(o)>0&&w.getInt(o)>0;
        }
    }
    // Other obfuscated releases: require both text callbacks and the widget layout.
    private static boolean looksLikeEdit(Class<?> k,String n){
        if(n.indexOf('.')>=0||n.length()>5||k.getSuperclass()==null)return false;
        // 旧版 GuiTextField 的混淆名不稳定。用编辑回调和完整的几何/状态字段组合判断。
        int ints=fields(k,int.class).size(),bits=fields(k,boolean.class).size();
        if(ints==6&&bits==2&&fields(k,String.class).size()==1){
            for(java.lang.reflect.Constructor<?> c:k.getDeclaredConstructors()){
                Class<?>[] p=c.getParameterTypes();
                if(p.length==7&&p[6]==String.class&&p[2]==int.class&&p[3]==int.class&&p[4]==int.class&&p[5]==int.class
                        &&Crosshair.LegacyEscape.base(p[0]))
                    for(java.lang.reflect.Method m:k.getDeclaredMethods())if(Crosshair.LegacyEscape.typed(m))return true;
            }
        }
        if(ints==11&&(bits==5||bits==4)&&fields(k,String.class).size()==1){
            for(java.lang.reflect.Method m:k.getDeclaredMethods())
                if(m.getReturnType()==boolean.class&&Arrays.equals(m.getParameterTypes(),new Class<?>[]{char.class,int.class}))return true;
        }
        return !fields(k,java.util.function.Consumer.class).isEmpty()
            &&!fields(k,java.util.function.Predicate.class).isEmpty()
            &&!fields(k,String.class).isEmpty()&&fields(k,int.class).size()>=5
            &&fields(k,boolean.class).size()>=3&&fields(k.getSuperclass(),int.class).size()>=4;
    }
    private Box type(Class<?> c){
        if(types.containsKey(c))return types.get(c);
        Box b=null;
        for(Class<?> k=c;k!=null&&k!=Object.class;k=k.getSuperclass()){
            String n=k.getName();
            if(EDIT.contains(n)||MULTI.contains(n)||looksLikeEdit(k,n)){
                try{b=new Box(k,MULTI.contains(n));}catch(RuntimeException|LinkageError ignored){}
                break;
            }
        }
        types.put(c,b);return b;
    }
    private void inspect(Object s){
        direct.clear();children.clear();height=null;last=null;screen=s;
        enteringWorldList=s!=null&&worldList(s.getClass().getName());
        if(s==null)return;
        for(Class<?> k=s.getClass();k!=null&&k!=Object.class;k=k.getSuperclass()){
            List<Field> dimensions=new ArrayList<>();
            for(Field f:k.getDeclaredFields()){
                if(Modifier.isStatic(f.getModifiers()))continue;
                Class<?> t=f.getType();
                if(t==int.class&&Modifier.isPublic(f.getModifiers()))dimensions.add(f);
                if(t.isPrimitive())continue;
                if(type(t)!=null){f.setAccessible(true);direct.add(f);}
                else if(List.class.isAssignableFrom(t)||f.getName().equals("focused")||
                        f.getName().equals("field_22780")){f.setAccessible(true);children.add(f);}
            }
            if(dimensions.size()==2)height=pick(dimensions,1,"height");
        }
    }
    private boolean check(Object o,ByteBuffer b)throws IllegalAccessException{
        if(o==null)return false;
        Box box=type(o.getClass());
        if(box==null||!box.accepts(o))return false;
        boolean initial=enteringWorldList;
        int x=box.x.getInt(o),y=box.y.getInt(o),w=box.w.getInt(o),h=box.h.getInt(o);
        int size=height==null?0:height.getInt(screen);
        if(y<0||w<1||w>65535||h>8192||y>65535||(size>0&&y>=size))return false;
        if(o!=last){
            last=o;if(++token==0)++token;
            // Fallback for clients without a known focus setter: wait for a deliberate tap.
            b.put(11,(byte)(initial?1:0));
            if(initial)clearInitial(state,screen,o,b,openingTap);
        }
        b.putInt(16,x);b.putInt(20,y);b.putInt(24,w);b.putInt(28,h);b.putInt(32,size);
        b.putInt(12,token);
        return true;
    }
    void publish(ByteBuffer b,Object s,Crosshair.State state){
        this.state=state;
        // Sequence is odd while writing. Readers must ignore torn snapshots.
        byte seq=b.get(10);b.put(10,(byte)(seq+1));
        try{
            // The search box can be present for several frames before initialization
            // sets focus. No timeout: any subsequent player tap wins immediately.
            // 世界列表的搜索框可能在进入数帧后才自动聚焦。偏移 36 的点击序号一旦变化，就尊重玩家的主动操作。
            if(s!=screen){inspect(s);openingTap=b.get(36);}
            if(b.get(36)!=openingTap)enteringWorldList=false;
            if(s!=null){
                for(Field f:direct)if(check(f.get(s),b))return;
                for(Field f:children){
                    Object item=f.get(s);
                    if(item instanceof List){
                        List<?> list=(List<?>)item;
                        for(int i=0,n=Math.min(128,list.size());i<n;i++)if(check(list.get(i),b))return;
                    }else if(check(item,b))return;
                }
            }
            last=null;b.putInt(12,0);
        }catch(ReflectiveOperationException|RuntimeException|LinkageError ignored){
            last=null;b.putInt(12,0);
        }finally{b.put(10,(byte)(seq+2));}
    }
}
