package org.mcpel.launcher.h2so4.account;

import org.json.*;
import java.util.*;
public class AuthTests {
    static final String ID="12345678-1234-1234-1234-123456789abc";
    static void verify(boolean ok){if(!ok)throw new AssertionError();}
    static class Mock implements AuthFlow.Transport,AuthFlow.Updates {
        final String test;
        int polls;List<Integer> waits=new ArrayList<>();
        Mock(String t){test=t;}
        public void status(String s){verify(!s.contains("mock"));}
        public void code(String s,int sec,String uri){
            verify(s.equals("SAMPLE01")&&uri.equals("https://www.microsoft.com/devicelogin"));
        }
        AuthFlow.Reply reply(int status,String json){return new AuthFlow.Reply(status,new JSONObject(json));}
        public AuthFlow.Reply request(String endpoint,String body,String bearer)throws Exception{
            if(endpoint.endsWith("/devicecode")){
                verify(body.contains("client_id="+ID)&&!body.contains("secret"));
                verify(body.contains("offline_access")==test.equals("remember"));
                if(test.equals("invalid"))return reply(400,"{error:'invalid_client'}");
                return reply(200,"{user_code:'SAMPLE01',device_code:'mock_device',verification_uri:'https://invalid.example',interval:1,expires_in:"+(test.equals("timeout")?1:900)+"}");
            }
            if(endpoint.endsWith("/token")){
                if(body.contains("grant_type=refresh_token")){
                    verify(body.contains("client_id="+ID)&&body.contains("refresh_token=old%2B%2F%3D")&&body.contains("offline_access"));
                    if(test.equals("revoked"))return reply(400,"{error:'invalid_grant'}");
                    if(test.equals("network"))throw new java.net.SocketTimeoutException();
                    if(test.equals("noRotation"))return reply(200,"{access_token:'mock_msa'}");
                    return reply(200,"{access_token:'mock_msa',refresh_token:'rotated'}");
                }
                verify(body.contains("mock_device")&&body.contains("grant_type="));
                if(test.equals("decline"))return reply(400,"{error:'authorization_declined'}");
                polls++;
                if(test.equals("ok")&&polls==1)return reply(400,"{error:'authorization_pending'}");
                if(test.equals("ok")&&polls==2)return reply(400,"{error:'slow_down'}");
                return reply(200,"{access_token:'mock_msa',refresh_token:'first'}");
            }
            if(endpoint.equals(AuthFlow.XBL)){
                verify(body.contains("d=mock_msa"));
                if(test.equals("mismatch"))return reply(200,"{Token:'mock_live',DisplayClaims:{xui:[{uhs:'456'}]}}");
                return reply(200,"{Token:'mock_live'}");
            }
            if(endpoint.equals(AuthFlow.XSTS)){
                verify(body.contains("mock_live"));
                if(test.equals("xbox"))return reply(401,"{XErr:2148916233}");
                return reply(200,"{Token:'mock_xsts',DisplayClaims:{xui:[{uhs:'123',xid:'567'}]}}");
            }
            if(endpoint.endsWith("/login_with_xbox")){
                verify(body.contains("XBL3.0 x=123;mock_xsts"));
                if(test.equals("forbidden"))return reply(403,"{}");
                return reply(200,"{access_token:'mock_mc',expires_in:3600}");
            }
            verify(bearer.equals("mock_mc"));
            if(endpoint.endsWith("/entitlements/mcstore"))
                return reply(200,test.equals("unowned")?"{items:[]}":"{items:[{name:'game_minecraft'}]}");
            verify(endpoint.endsWith("/minecraft/profile"));
            if(test.equals("noProfile"))return reply(404,"{}");
            if(test.equals("changed"))return reply(200,"{id:'1123456789abcdef0123456789abcdef',name:'Changed'}");
            return reply(200,"{id:'0123456789abcdef0123456789abcdef',name:'DemoTest'}");
        }
    }
    public static void main(String[] args)throws Exception {
        verify(!AuthFlow.clientOK("not-a-client")&&!AuthFlow.clientOK("")&&AuthFlow.clientOK(ID));
        String[][] cases={{"ok",""},{"invalid","应用 ID"},{"decline","拒绝授权"},{"timeout","过期"},{"xbox","Xbox 档案"},{"forbidden","审批"},{"unowned","权益"},{"noProfile","角色"},{"cancel",""}};
        for(String[] c:cases){
            Mock mock=new Mock(c[0]);
            AuthFlow a=new AuthFlow(ID,mock,mock);
            if(mock.test.equals("cancel"))a.stopped=true;
            long began=System.nanoTime();
            try{
                AuthFlow.Result s=a.run();
                verify(c[0].equals("ok")&&s.valid()&&s.name.equals("DemoTest")&&s.xuid.equals("567")&&s.access.equals("mock_mc"));
                verify(mock.polls==3&&System.nanoTime()-began>=7900000000L);
                verify(a.renewed==null);
            }catch(AuthFlow.Failure f){verify(!c[1].isEmpty()&&f.getMessage().contains(c[1])&&!f.getMessage().contains("mock"));}
             catch(InterruptedException e){verify(c[0].equals("cancel"));}
            System.out.println("PASS "+c[0]);
        }
        Mock remember=new Mock("remember");
        AuthFlow login=new AuthFlow(ID,remember,remember);
        AuthFlow.Result initial=login.run(true);
        verify(login.renewed.refresh.equals("first")&&login.renewed.id.equals(initial.id));
        System.out.println("PASS remember");
        AuthFlow.Saved saved=new AuthFlow.Saved(ID,initial.id,"old+/=");
        for(String test:new String[]{"rotate","noRotation","revoked","network","mismatch","changed","unowned","otherClient"}){
            Mock mock=new Mock(test);
            AuthFlow a=new AuthFlow(test.equals("otherClient")?"a"+ID.substring(1):ID,mock,mock);
            try{
                AuthFlow.Result now=a.resume(saved);
                verify(now.id.equals(initial.id)&&mock.polls==0);
                verify((test.equals("rotate")&&a.renewed.refresh.equals("rotated"))||
                    (test.equals("noRotation")&&a.renewed.refresh.equals(saved.refresh)));
            }catch(AuthFlow.Reauthorize revoked){verify(test.equals("revoked")||test.equals("otherClient"));}
             catch(java.net.SocketTimeoutException timeout){verify(test.equals("network"));}
             catch(AuthFlow.Failure failure){
                verify(a.renewed==null&&((test.equals("changed")&&failure.getMessage().contains("角色"))||
                   (test.equals("mismatch")&&failure.getMessage().contains("身份"))||
                   (test.equals("unowned")&&failure.getMessage().contains("权益"))));
             }
            System.out.println("PASS "+test);
        }
    }
}
