package org.mcpel.launcher.h2so4.account;

import org.mcpel.launcher.h2so4.app.AppVersion;
import org.mcpel.launcher.h2so4.app.Language;

import java.io.*;
import java.net.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import javax.net.ssl.HttpsURLConnection;
import org.json.*;

/** Microsoft personal accounts. Device grant and optional rotation, as in FCL's OAuth and MicrosoftService. */
public final class AuthFlow {
    static final String MS="https://login.microsoftonline.com/consumers/oauth2/v2.0/";
    static final String XBL="https://user.auth.xboxlive.com/user/authenticate";
    static final String XSTS="https://xsts.auth.xboxlive.com/xsts/authorize";
    static final String MC="https://api.minecraftservices.com";
    static final String VERIFY="https://www.microsoft.com/link";
    static final String GRANT="urn:ietf:params:oauth:grant-type:device_code";
    public static final class Result {
        public final String name,id,access,client,xuid;
        final long until;
        Result(String n,String i,String a,String c,String x,long t){
            name=n;id=i;access=a;client=c;xuid=x;until=t;
        }
        boolean valid(){return System.currentTimeMillis()+90000<until;}
    }
    static class Failure extends Exception {Failure(String s){super(s);}}
    static final class Reauthorize extends Failure {Reauthorize(){super(Language.get("msg_authorization_expired_sign_in_again"));}}
    static final class Saved {
        final String client,id,refresh;
        Saved(String client,String id,String refresh)throws Failure {
            if(!clientOK(client)||id==null||!id.matches("(?i)[0-9a-f]{32}")||refresh==null||refresh.isEmpty()||refresh.length()>32768)
                throw new Failure(Language.get("msg_incomplete_sign_in_data_sign_in_again"));
            this.client=client;this.id=id;this.refresh=refresh;
        }
    }
    interface Updates {
        void status(String step);
        void code(String code,int seconds,String uri);
    }
    static final class Reply {
        final int http;
        final JSONObject body;
        Reply(int h,JSONObject b){http=h;body=b;}
        boolean ok(){return http>=200 && http<300;}
    }
    interface Transport {Reply request(String endpoint,String body,String bearer)throws Exception;}
    static class Http implements Transport {
        public Reply request(String url,String body,String bearer)throws Exception {
            HttpsURLConnection conn=(HttpsURLConnection)new URL(url).openConnection();
            try{
                conn.setUseCaches(false);conn.setInstanceFollowRedirects(false);
                conn.setConnectTimeout(12000);conn.setReadTimeout(18000);
                conn.setRequestProperty("Accept","application/json");
                conn.setRequestProperty("User-Agent",AppVersion.userAgent()+" (Android)");
                if(bearer!=null)conn.setRequestProperty("Authorization","Bearer "+bearer);
                if(body!=null){
                    conn.setDoOutput(true);conn.setRequestMethod("POST");
                    conn.setRequestProperty("Content-Type",url.startsWith(MS)?"application/x-www-form-urlencoded":"application/json");
                    if(url.equals(XBL)||url.equals(XSTS))conn.setRequestProperty("x-xbl-contract-version","1");
                    byte[] bytes=body.getBytes(StandardCharsets.UTF_8);
                    conn.setFixedLengthStreamingMode(bytes.length);
                    try(OutputStream os=conn.getOutputStream()){os.write(bytes);}
                }
                int h=conn.getResponseCode();
                if(h>=300&&h<400)throw new Failure(Language.get("msg_unexpected_redirect_check_the_network"));
                try(InputStream s=h>=400?conn.getErrorStream():conn.getInputStream()){
                    if(s==null)return new Reply(h,new JSONObject());
                    ByteArrayOutputStream buf=new ByteArrayOutputStream();
                    byte[] tmp=new byte[8192];int n;
                    while((n=s.read(tmp))!=-1){
                        if(buf.size()+n>1048576)throw new IOException();
                        buf.write(tmp,0,n);
                    }
                    try{return new Reply(h,new JSONObject(buf.toString("UTF-8")));}
                    catch(JSONException e){if(h>=400)return new Reply(h,new JSONObject());throw e;}
                }
            }finally{conn.disconnect();}
        }
    }
    final Transport transport;
    final Updates display;
    final String client;
    String step=Language.get("msg_microsoft_authorization");
    volatile boolean stopped;
    Saved renewed;
    AuthFlow(String client,Transport http,Updates updates){
        this.client=client;transport=http;display=updates;
    }
    static boolean clientOK(String s){
        return s!=null&&s.matches("(?i)[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}")&&!s.replace("-","").matches("0+");
    }
    void check()throws InterruptedException{if(stopped||Thread.interrupted())throw new InterruptedException();}
    void stage(String s)throws InterruptedException{check();step=s;display.status(s);}
    Reply call(String url,String body,String bearer)throws Exception{
        check();
        Reply r=transport.request(url,body,bearer);
        check();return r;
    }
    JSONObject required(Reply r)throws Failure{
        if(r.ok())return r.body;
        String err=r.body.optString("error","");
        if("invalid_grant".equals(err)||"interaction_required".equals(err)||"login_required".equals(err))throw new Reauthorize();
        long x=r.body.optLong("XErr",0);
        if(x==2148916233L)throw new Failure(Language.get("msg_create_an_xbox_profile_on_the_xbox"));
        if(x==2148916238L||x==2148916237L)throw new Failure(Language.get("msg_complete_the_family_or_age_check_on"));
        if(x==2148916235L)throw new Failure(Language.get("msg_xbox_services_are_unavailable_in_this_region"));
        if("authorization_declined".equals(err)||"access_denied".equals(err))throw new Failure(Language.get("msg_authorization_declined_try_again"));
        if("expired_token".equals(err)||"code_expired".equals(err))throw new Failure(Language.get("msg_device_code_expired_start_over"));
        if("invalid_client".equals(err)||"unauthorized_client".equals(err)||"invalid_request".equals(err))
            throw new Failure(Language.get("msg_check_the_app_id_personal_account_support"));
        if("invalid_scope".equals(err))throw new Failure(Language.get("msg_this_app_cannot_request_xboxlive_signin_check"));
        if(r.http==429)throw new Failure(Language.get("msg_too_many_requests_try_again_later"));
        if(r.http==403&&step.startsWith("Minecraft"))throw new Failure(Language.get("msg_minecraft_denied_access_check_api_approval_and"));
        if(r.http==404&&step.contains(Language.get("msg_profile")))throw new Failure(Language.get("msg_set_up_your_java_edition_profile_on"));
        throw new Failure(step+Language.get("msg_failed_http")+r.http+(x==0?"":Language.get("msg_xbox")+x)+Language.get("msg_separator"));
    }
    static String text(JSONObject o,String key)throws Exception{
        String s=o.getString(key);
        if(s.isEmpty()||s.equals("null")||s.contains("\r")||s.contains("\n"))throw new Failure(Language.get("msg_incomplete_sign_in_response"));
        return s;
    }
    static JSONObject xbox(JSONObject props,String rp)throws Exception{
        return new JSONObject().put("Properties",props).put("RelyingParty",rp).put("TokenType","JWT");
    }
    static JSONObject claim(JSONObject obj)throws Exception{
        return obj.getJSONObject("DisplayClaims").getJSONArray("xui").getJSONObject(0);
    }
    static String url(String value)throws Exception{return URLEncoder.encode(value,"UTF-8");}
    void waitSeconds(int sec)throws InterruptedException{Thread.sleep(sec*1000L);}
    Result run()throws Exception{return run(false);}
    Result run(boolean remember)throws Exception{
        if(!clientOK(client))throw new Failure(Language.get("msg_enter_the_microsoft_entra_application_id_guid"));
        stage(Language.get("msg_requesting_device_code"));
        JSONObject device=required(call(MS+"devicecode","client_id="+client+"&scope="+url(remember?"XboxLive.signin offline_access":"XboxLive.signin"),null));
        int life=Math.min(1800,device.getInt("expires_in")),delay=Math.max(1,device.optInt("interval",5));
        String dc=text(device,"device_code"),uc=text(device,"user_code");
        if(!uc.matches("[A-Za-z0-9-]{4,24}"))throw new Failure(Language.get("msg_invalid_microsoft_device_code_response"));
        String uri=device.optString("verification_uri","");
        if(!Arrays.asList("https://microsoft.com/devicelogin","https://www.microsoft.com/devicelogin","https://aka.ms/devicelogin",VERIFY,"https://microsoft.com/link").contains(uri))
            uri="https://www.microsoft.com/devicelogin";
        long deadline=System.nanoTime()+life*1000000000L;
        stage(Language.get("msg_waiting_for_microsoft_authorization"));display.code(uc,life,uri);
        String msa,refresh;
        while(true){
            if(System.nanoTime()+delay*1000000000L>=deadline)throw new Failure(Language.get("msg_device_code_expired_start_over"));
            waitSeconds(delay);
            if(System.nanoTime()>=deadline)throw new Failure(Language.get("msg_device_code_expired_start_over"));
            Reply token=call(MS+"token","grant_type="+url(GRANT)+"&client_id="+client+"&device_code="+url(dc),null);
            String err=token.body.optString("error","");
            if(!token.ok()&&err.equals("authorization_pending"))continue;
            if(!token.ok()&&err.equals("slow_down")){delay+=5;continue;}
            msa=text(required(token),"access_token");
            refresh=remember&&!token.body.isNull("refresh_token")?token.body.optString("refresh_token",""):"";
            break;
        }
        Result result=complete(msa);
        if(!refresh.isEmpty())renewed=new Saved(client,result.id,refresh);
        return result;
    }
    Result resume(Saved old)throws Exception{
        if(!client.equalsIgnoreCase(old.client))throw new Reauthorize();
        stage(Language.get("msg_refreshing_microsoft_authorization"));
        JSONObject ms=required(call(MS+"token","client_id="+client+"&grant_type=refresh_token&refresh_token="+url(old.refresh)
                +"&scope="+url("XboxLive.signin offline_access"),null));
        String access=text(ms,"access_token");
        String next=ms.isNull("refresh_token")?old.refresh:text(ms,"refresh_token");
        Result result=complete(access);
        if(!old.id.equalsIgnoreCase(result.id))throw new Failure(Language.get("msg_the_account_changed_sign_out_and_sign"));
        renewed=new Saved(client,result.id,next);
        return result;
    }
    private Result complete(String msa)throws Exception{
        stage(Language.get("msg_xbox_live_authentication"));
        JSONObject props=new JSONObject().put("AuthMethod","RPS").put("SiteName","user.auth.xboxlive.com").put("RpsTicket","d="+msa);
        JSONObject live=required(call(XBL,xbox(props,"http://auth.xboxlive.com").toString(),null));
        stage(Language.get("msg_xbox_xsts_authentication"));
        props=new JSONObject().put("SandboxId","RETAIL").put("UserTokens",new JSONArray().put(text(live,"Token")));
        JSONObject x=required(call(XSTS,xbox(props,"rp://api.minecraftservices.com/").toString(),null));
        JSONObject info=claim(x);
        String hash=text(info,"uhs"),xuid=info.optString("xid","");
        if(live.has("DisplayClaims")&&!hash.equals(text(claim(live),"uhs")))
            throw new Failure(Language.get("msg_xbox_identity_mismatch_sign_in_again"));
        if(!xuid.matches("[0-9]{1,20}"))xuid="";
        stage(Language.get("msg_minecraft_sign_in"));
        JSONObject auth=new JSONObject().put("identityToken","XBL3.0 x="+hash+";"+text(x,"Token"));
        JSONObject mc=required(call(MC+"/authentication/login_with_xbox",auth.toString(),null));
        String access=text(mc,"access_token");
        long until=System.currentTimeMillis()+Math.min(86400L,mc.getLong("expires_in"))*1000L;
        stage(Language.get("msg_minecraft_ownership"));
        JSONArray items=required(call(MC+"/entitlements/mcstore",null,access)).getJSONArray("items");
        boolean owned=false;
        for(int i=0;i<items.length();i++){
            String n=items.getJSONObject(i).optString("name","");
            if(n.equals("game_minecraft")||n.equals("product_minecraft"))owned=true;
        }
        if(!owned)throw new Failure(Language.get("msg_java_edition_ownership_could_not_be_verified"));
        stage(Language.get("msg_minecraft_profile"));
        JSONObject profile=required(call(MC+"/minecraft/profile",null,access));
        String name=text(profile,"name"),id=text(profile,"id").replace("-","");
        if(!name.matches("[a-zA-Z0-9_]{1,16}")||!id.matches("(?i)[0-9a-f]{32}"))throw new Failure(Language.get("msg_invalid_player_profile"));
        if(xuid.isEmpty()){
            try{
                String[] parts=access.split("\\.");
                if(parts.length==3){
                    JSONObject payload=new JSONObject(new String(Base64.getUrlDecoder().decode(parts[1]),StandardCharsets.UTF_8));
                    String val=payload.optString("xuid","");
                    if(val.matches("[0-9]{1,20}"))xuid=val;
                }
            }catch(Exception ignored){}
        }
        check();
        Result result=new Result(name,id,access,client,xuid,until);
        if(!result.valid())throw new Failure(Language.get("msg_session_expires_soon_sign_in_again"));
        return result;
    }
}
