package org.mcpel.launcher.h2so4.game;

import java.util.*;
import org.json.*;

/** Fixed physical inputs, separate from the Minecraft action bindings. */
final class CustomKey {
    static final int LIMIT=10,COMMAND_LIMIT=20;
    static final int TICK_MS=50,MAX_TICKS=5;
    enum Mode { HOLD, TOGGLE, DOUBLE }
    // 0–7 对应 GLFW 原生鼠标键。滚轮是瞬时事件，使用键盘范围外的内部编号。
    static final int SCROLL_UP=400,SCROLL_DOWN=401;
    static boolean mouse(int code){return code>=0&&code<8;}
    static int wheel(int code){return code==SCROLL_UP?1:code==SCROLL_DOWN?-1:0;}
    static boolean allowed(int code){return mouse(code)||wheel(code)!=0||ALLOWED.containsKey(code);}
    static final Map<Integer,Keyboard104.Key> ALLOWED;
    static {
        Map<Integer,Keyboard104.Key> keys=new LinkedHashMap<>();
        for(Keyboard104.Key k:Keyboard104.KEYS)if(k.code!=256)keys.put(k.code,k);
        ALLOWED=Collections.unmodifiableMap(keys);
    }
    final String name;
    final Mode mode;
    final boolean repeat;
    final int ticks;
    final List<Integer> codes;
    final String text;
    final List<String> commands;
    final boolean ime;
    private final int[] order;
    static boolean valid(String name){
        return name!=null&&!PlanDescription.clean(name).isEmpty()&&KeyLabel.count(name)<=KeyLabel.LIMIT
                &&name.codePoints().noneMatch(c->c!='\n'&&Character.isISOControl(c));
    }
    CustomKey(String name,List<Integer> input,Mode mode){
        this(name,input,mode,false,1);
    }
    CustomKey(String name,List<Integer> input,Mode mode,boolean repeat,int ticks){
        this(name,input,mode,repeat,ticks,"",false,"");
    }
    // 文本、输入法和快捷命令只随一次激活触发，独立于物理键数量和连点定时器。
    CustomKey(String name,List<Integer> input,Mode mode,boolean repeat,int ticks,String text,boolean ime,String command){
        this(name,input,mode,repeat,ticks,text,ime,command.isEmpty()?Collections.emptyList():Collections.singletonList(command));
    }
    CustomKey(String name,List<Integer> input,Mode mode,boolean repeat,int ticks,String text,boolean ime,List<String> commands){
        this(name,input,mode,repeat,ticks,text,ime,commands,false);
    }
    static CustomKey draft(String name,List<Integer> input){
        return new CustomKey(name,input,Mode.HOLD,false,1,"",false,Collections.emptyList(),true);
    }
    private CustomKey(String name,List<Integer> input,Mode mode,boolean repeat,int ticks,String text,boolean ime,List<String> commands,boolean legacyOrDraft){
        if(!valid(name)||mode==null||ticks<1||ticks>MAX_TICKS||input.size()>LIMIT||
                input.isEmpty()&&(repeat||commands.isEmpty()&&!legacyOrDraft)||
                text.length()>256||text.codePoints().anyMatch(Character::isISOControl)||
                commands.size()>COMMAND_LIMIT||commands.stream().anyMatch(c->c==null||!c.matches("[a-zA-Z0-9_.-]{1,64}"))||
                input.stream().anyMatch(k->k==null||!allowed(k))||new HashSet<>(input).size()!=input.size())
            throw new IllegalArgumentException("Invalid custom button");
        this.name=name;this.mode=mode;this.repeat=repeat;this.ticks=repeat?ticks:1;
        this.text=text;this.ime=ime;this.commands=Collections.unmodifiableList(new ArrayList<>(commands));
        codes=Collections.unmodifiableList(new ArrayList<>(input));
        // Preserve picker order for display, but press modifiers first and release last.
        order=new int[codes.size()];int n=0;
        for(int code:codes)if(modifier(code))order[n++]=code;
        for(int code:codes)if(!modifier(code)&&wheel(code)==0)order[n++]=code;
        for(int code:codes)if(wheel(code)!=0)order[n++]=code;
    }
    CustomKey withoutRepeat(){return new CustomKey(name,codes,mode,false,1,text,ime,commands);}
    private static boolean modifier(int code){return code>=340&&code<=347;}
    JSONObject encode()throws JSONException{
        JSONObject data=new JSONObject().put("name",name).put("mode",mode.name()).put("codes",new JSONArray(codes));
        if(repeat)data.put("repeat",true);
        if(ime)data.put("ime",true);
        if(!text.isEmpty())data.put("text",text);
        if(commands.size()==1)data.put("command",commands.get(0));
        if(commands.size()>1)data.put("commands",new JSONArray(commands));
        if(ticks!=1)data.put("ticks",ticks);
        return data;
    }
    static CustomKey decode(JSONObject json)throws JSONException{
        JSONArray list=json.getJSONArray("codes");
        List<Integer> codes=new ArrayList<>();
        if(list.length()>LIMIT)throw new JSONException("Too many keys");
        for(int i=0;i<list.length();i++)codes.add(list.getInt(i));
        // 早期的 REPEAT 既表示按住又表示连点，迁移时保留原触发方式和间隔。
        String mode=json.getString("mode");
        boolean legacy="REPEAT".equals(mode);
        // 旧版单命令按一条读取。旧的纯文本键仍可使用，新建和编辑提交时必须有物理键或命令。
        List<String> commands=new ArrayList<>();
        if(json.has("commands")){
            JSONArray ids=json.getJSONArray("commands");
            if(json.has("command")||ids.length()>COMMAND_LIMIT)throw new JSONException("Invalid command list");
            for(int i=0;i<ids.length();i++)commands.add(ids.getString(i));
        }else if(json.has("command"))commands.add(json.getString("command"));
        String text=json.optString("text","");
        boolean ime=json.optBoolean("ime",false);
        try{return new CustomKey(json.getString("name"),codes,legacy?Mode.HOLD:Mode.valueOf(mode),
                legacy||json.optBoolean("repeat",false),json.has("ticks")?json.getInt("ticks"):1,
                text,ime,commands,ime||!text.isEmpty());}
        catch(IllegalArgumentException bad){throw new JSONException("Invalid custom button");}
    }
    interface Output {void state(int code,boolean pressed);}
    interface Timer {void later(long ms,Runnable task);}
    static final class State {
        private final Output output;
        private final Timer timer;
        private final java.util.function.BooleanSupplier playing;
        java.util.function.Consumer<CustomKey> extra=k->{};
        private final Map<String,CustomKey> held=new LinkedHashMap<>();
        private final Map<String,Runnable> repeating=new HashMap<>();
        private final Map<String,TouchControls.DoubleTap> pairs=new HashMap<>();
        State(Output output,Timer timer,java.util.function.BooleanSupplier playing){
            this.output=output;this.timer=timer;this.playing=playing;
        }
        boolean active(String id){return repeating.containsKey(id)||held.containsKey(id);}
        private void set(String id,CustomKey key,boolean on){
            if(on==held.containsKey(id))return;
            if(on){
                held.put(id,key);
                // 组合键先按修饰键，再按普通键，松开时反序执行。显示顺序仍按玩家的选择保留。
                for(int code:key.order)output.state(code,true);
            }else{
                held.remove(id);
                for(int i=key.order.length-1;i>=0;i--)if(wheel(key.order[i])==0)output.state(key.order[i],false);
            }
        }
        // 触发方式负责决定何时启停。连点器只改变启用期间的输出，不改变切换手势。
        private void activate(String id,CustomKey key,boolean on){
            if(!on){repeating.remove(id);set(id,key,false);return;}
            // 文本、输入法和命令序列只在首次激活时触发一次，连点计时器只驱动物理键。
            if(active(id))return;
            extra.accept(key);
            if(!key.repeat){set(id,key,true);return;}
            if(!playing.getAsBoolean()||repeating.containsKey(id))return;
            // 每次按住都有独立任务。松手后即使立刻重按，旧回调也不能释放新一轮组合键。
            Runnable pulse=new Runnable(){
                public void run(){
                    if(repeating.get(id)!=this)return;
                    if(!playing.getAsBoolean()){activate(id,key,false);return;}
                    boolean press=!held.containsKey(id);
                    set(id,key,press);
                    // 以标准 20 TPS 换算间隔。低频档只延长松开时间，避免一次点击变成长按。
                    int hold=TICK_MS/2;
                    if(repeating.get(id)==this)timer.later(press?hold:key.ticks*TICK_MS-hold,this);
                }
            };
            repeating.put(id,pulse);pulse.run();
        }
        void down(String id,CustomKey key){
            if(key.mode==Mode.HOLD)activate(id,key,true);
        }
        void up(String id,CustomKey key,long now,boolean tap){
            if(key.mode==Mode.HOLD){activate(id,key,false);return;}
            // 切换模式只在有效点击结束时改变状态，拖动视角不计入双击。
            if(!tap){pairs.remove(id);return;}
            if(key.mode==Mode.DOUBLE&&!pairs.computeIfAbsent(id,k->new TouchControls.DoubleTap()).tap(now))return;
            activate(id,key,!active(id));
        }
        void release(){
            repeating.clear();
            for(String id:new ArrayList<>(held.keySet()))set(id,held.get(id),false);
            pairs.clear();
        }
    }
}
