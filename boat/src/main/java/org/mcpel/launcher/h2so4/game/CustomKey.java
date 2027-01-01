package org.mcpel.launcher.h2so4.game;

import java.util.*;
import org.json.*;

/** Fixed physical inputs, separate from the Minecraft action bindings. */
final class CustomKey {
    static final int LIMIT=5;
    enum Mode { HOLD, TOGGLE, DOUBLE }
    static final Map<Integer,Keyboard104.Key> ALLOWED;
    static {
        Map<Integer,Keyboard104.Key> keys=new LinkedHashMap<>();
        for(Keyboard104.Key k:Keyboard104.KEYS)if(k.code!=256)keys.put(k.code,k);
        ALLOWED=Collections.unmodifiableMap(keys);
    }
    final String name;
    final Mode mode;
    final List<Integer> codes;
    private final int[] order;
    static boolean valid(String name){
        return name!=null&&!name.trim().isEmpty()&&name.equals(TouchControls.shortLabel(name))
                &&name.codePoints().noneMatch(Character::isISOControl);
    }
    CustomKey(String name,List<Integer> input,Mode mode){
        if(!valid(name)||mode==null||input.isEmpty()||input.size()>LIMIT||
                !ALLOWED.keySet().containsAll(input)||new HashSet<>(input).size()!=input.size())
            throw new IllegalArgumentException("Invalid custom button");
        this.name=name;this.mode=mode;
        codes=Collections.unmodifiableList(new ArrayList<>(input));
        // Preserve picker order for display, but press modifiers first and release last.
        order=new int[codes.size()];int n=0;
        for(int code:codes)if(modifier(code))order[n++]=code;
        for(int code:codes)if(!modifier(code))order[n++]=code;
    }
    private static boolean modifier(int code){return code>=340&&code<=347;}
    JSONObject encode()throws JSONException{
        return new JSONObject().put("name",name).put("mode",mode.name()).put("codes",new JSONArray(codes));
    }
    static CustomKey decode(JSONObject json)throws JSONException{
        JSONArray list=json.getJSONArray("codes");
        List<Integer> codes=new ArrayList<>();
        if(list.length()>LIMIT)throw new JSONException("Too many keys");
        for(int i=0;i<list.length();i++)codes.add(list.getInt(i));
        try{return new CustomKey(json.getString("name"),codes,Mode.valueOf(json.getString("mode")));}
        catch(IllegalArgumentException bad){throw new JSONException("Invalid custom button");}
    }
    interface Output {void state(int code,boolean pressed);}
    static final class State {
        private final Output output;
        private final Map<String,CustomKey> held=new LinkedHashMap<>();
        private final Map<String,TouchControls.DoubleTap> pairs=new HashMap<>();
        State(Output output){this.output=output;}
        boolean active(String id){return held.containsKey(id);}
        private void set(String id,CustomKey key,boolean on){
            if(on==active(id))return;
            if(on){
                held.put(id,key);
                // 组合键先按修饰键，再按普通键，松开时反序执行。显示顺序仍按玩家的选择保留。
                for(int code:key.order)output.state(code,true);
            }else{
                held.remove(id);
                for(int i=key.order.length-1;i>=0;i--)output.state(key.order[i],false);
            }
        }
        void down(String id,CustomKey key){if(key.mode==Mode.HOLD)set(id,key,true);}
        void up(String id,CustomKey key,long now,boolean tap){
            if(key.mode==Mode.HOLD){set(id,key,false);return;}
            // 切换模式只在有效点击结束时改变状态，拖动视角不计入双击。
            if(!tap){pairs.remove(id);return;}
            if(key.mode==Mode.DOUBLE&&!pairs.computeIfAbsent(id,k->new TouchControls.DoubleTap()).tap(now))return;
            set(id,key,!active(id));
        }
        void release(){
            for(String id:new ArrayList<>(held.keySet()))set(id,held.get(id),false);
            pairs.clear();
        }
    }
}
