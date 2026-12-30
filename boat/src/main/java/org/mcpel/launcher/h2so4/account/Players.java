package org.mcpel.launcher.h2so4.account;

import java.util.*;
import org.json.*;

public final class Players {
    // Temporarily disable sign-in without touching the encrypted session vault.
    public static final boolean MICROSOFT_ENABLED=false;
    final LinkedHashMap<String,String> users=new LinkedHashMap<>();
    public String selected;
    public boolean online;
    public Players(String saved){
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
        }catch(Exception ignored){}
        if(users.isEmpty())put(null,"Player");
        if(!users.containsKey(selected))selected=users.keySet().iterator().next();
    }
    public static boolean valid(String s){return s!=null&&s.matches("[A-Za-z0-9_]{3,16}");}
    boolean taken(String name,String except){
        for(Map.Entry<String,String> u:users.entrySet())if(!u.getKey().equals(except)&&u.getValue().equalsIgnoreCase(name))return true;
        return false;
    }
    void put(String key,String name){
        if(!valid(name)||taken(name,key)||key!=null&&!users.containsKey(key))throw new IllegalArgumentException();
        if(key==null)key=UUID.randomUUID().toString().replace("-","");
        users.put(key,name);selected=key;online=false;
    }
    public String name(){return users.get(selected);}
    public String encode(){
        try{
            JSONArray arr=new JSONArray();
            for(String key:users.keySet())arr.put(new JSONObject().put("id",key).put("name",users.get(key)));
            return new JSONObject().put("selected",selected).put("online",online).put("list",arr).toString();
        }catch(JSONException e){throw new IllegalStateException(e);}
    }
}
