package org.mcpel.launcher.h2so4.account;

import java.util.*;
import java.util.function.IntSupplier;
import org.json.*;

public final class Players {
    // Temporarily disable sign-in without touching the encrypted session vault.
    public static final boolean MICROSOFT_ENABLED=false;
    public static final int LIMIT=100;
    private final IntSupplier[] providers;
    final LinkedHashMap<String,String> users=new LinkedHashMap<>();
    // Keep only a lookup from an offline name to the existing local game directory.
    private final Map<String,String> directories=new HashMap<>();
    public String selected;
    public boolean online;
    // Providers count distinct stored accounts, not access tokens or login sessions.
    public Players(String saved,IntSupplier... providers){
        this.providers=providers.clone();
        try{
            JSONObject state=new JSONObject(saved);
            JSONArray list=state.getJSONArray("list");
            for(int i=0;i<list.length();i++){
                JSONObject u=list.getJSONObject(i);
                String id=u.getString("id"),name=u.getString("name");
                if(id.matches("[a-f0-9]{32}")&&valid(name)&&!taken(name,null))users.put(id,name);
            }
            selected=state.optString("selected");
            online=MICROSOFT_ENABLED&&state.optBoolean("online",false);
            JSONObject folders=state.optJSONObject("folders");
            if(folders!=null)for(Iterator<String> it=folders.keys();it.hasNext();){
                String tag=it.next(),id=folders.optString(tag);
                if(tag.matches("[a-f0-9]{32}")&&id.matches("[a-f0-9]{32}")&&!users.containsKey(id))directories.put(tag,id);
            }
        }catch(Exception ignored){}
        if(users.isEmpty()&&canAdd())put(null,"Player");
        if(!users.isEmpty()&&!users.containsKey(selected))selected=users.keySet().iterator().next();
    }
    public int count(){
        int total=users.size();
        for(IntSupplier source:providers)total+=Math.max(0,source.getAsInt());
        return total;
    }
    public boolean canAdd(){return count()<LIMIT;}
    private static String directoryTag(String name){
        return UUID.nameUUIDFromBytes(name.toLowerCase(Locale.ROOT).getBytes(java.nio.charset.StandardCharsets.UTF_8)).toString().replace("-","");
    }
    String replacement(){
        if(users.size()>1)return null;
        String name="Player";
        for(int suffix=2;taken(name,null)||directories.containsKey(directoryTag(name));suffix++)name="Player_"+suffix;
        return name;
    }
    void remove(String id,boolean keepDirectory){
        if(!users.containsKey(id))return;
        String next=replacement();
        String old=users.remove(id);
        // 删除账号时保留已有存档目录的关联。重新创建同名离线账号时可找回原目录，日常改名则沿用原 ID。
        if(keepDirectory)directories.put(directoryTag(old),id);
        if(users.isEmpty()){
            boolean wasOnline=online;
            put(null,next);online=wasOnline;
        }else if(id.equals(selected))selected=users.keySet().iterator().next();
    }
    public static boolean valid(String s){return s!=null&&s.matches("[A-Za-z0-9_]{3,16}");}
    boolean taken(String name,String except){
        for(Map.Entry<String,String> u:users.entrySet())if(!u.getKey().equals(except)&&u.getValue().equalsIgnoreCase(name))return true;
        return false;
    }
    void put(String key,String name){
        if(!valid(name)||taken(name,key)||key!=null&&!users.containsKey(key))throw new IllegalArgumentException();
        if(key==null){
            if(!canAdd())throw new IllegalStateException("Account limit reached");
            key=directories.remove(directoryTag(name));
            if(key==null||users.containsKey(key))key=UUID.randomUUID().toString().replace("-","");
        }
        users.put(key,name);selected=key;online=false;
    }
    public String name(){return users.get(selected);}
    public String encode(){
        try{
            JSONArray arr=new JSONArray();
            for(String key:users.keySet())arr.put(new JSONObject().put("id",key).put("name",users.get(key)));
            return new JSONObject().put("selected",selected).put("online",online).put("list",arr)
                    .put("folders",new JSONObject(directories)).toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
}
