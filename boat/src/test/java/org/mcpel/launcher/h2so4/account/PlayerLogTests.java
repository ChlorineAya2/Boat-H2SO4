package org.mcpel.launcher.h2so4.account;

import org.mcpel.launcher.h2so4.report.ReportText;

import java.nio.file.*;
public final class PlayerLogTests {
    static void check(boolean flag){if(!flag)throw new AssertionError();}
    public static void main(String[] args)throws Exception{
        Players p=new Players("");
        check(p.name().equals("Player")&&!p.online);
        String a=p.selected;
        p.put(null,"Boat_1201");String b=p.selected;
        check(!a.equals(b)&&p.taken("pLaYer",b));
        try{p.put(b,"PLAYER");throw new AssertionError();}catch(IllegalArgumentException expected){}
        p.put(b,"Alex");
        Players q=new Players(p.encode());
        p.online=true;
        Players restored=new Players(p.encode());
        check(restored.online==Players.MICROSOFT_ENABLED&&restored.selected.equals(b)&&restored.users.equals(q.users));
        check(q.selected.equals(b)&&q.users.size()==2&&q.name().equals("Alex")&&q.users.get(a).equals("Player"));
        int[] external={1,2};
        Players mixed=new Players("",()->external[0],()->external[1]);
        for(int i=1;i<97;i++)mixed.put(null,"Player_"+i);
        check(mixed.count()==100&&!mixed.canAdd());
        String selected=mixed.selected;
        try{mixed.put(null,"TooMany");throw new AssertionError();}catch(IllegalStateException expected){}
        mixed.put(selected,"Updated");
        check(mixed.selected.equals(selected)&&mixed.name().equals("Updated")&&mixed.count()==100);
        external[1]--;check(mixed.canAdd());mixed.put(null,"LastSlot");check(!mixed.canAdd());
        Players legacy=new Players(mixed.encode(),()->5);
        check(legacy.count()==103&&!legacy.canAdd()&&legacy.users.equals(mixed.users));
        Players offline=new Players(mixed.encode());
        offline.put(null,"Local99");offline.put(null,"Local100");
        check(offline.count()==100&&!offline.canAdd());
        try{offline.put(null,"Local101");throw new AssertionError();}catch(IllegalStateException expected){}
        offline.remove(offline.selected,false);check(offline.canAdd()&&offline.count()==99);
        Players deletion=new Players("");
        String first=deletion.selected;
        deletion.put(null,"NewPlayer");String second=deletion.selected;
        deletion.remove(first,true);check(deletion.selected.equals(second));
        deletion=new Players(deletion.encode());
        deletion.put(null,"pLAyer");check(deletion.selected.equals(first));
        deletion.remove(first,true);check(deletion.selected.equals(second));
        String next=deletion.replacement();deletion.remove(second,true);
        check(deletion.count()==1&&deletion.name().equals(next)&&!deletion.selected.equals(second));
        deletion.put(null,"NewPlayer");check(deletion.selected.equals(second));
        System.out.println("PASS offline account deletion, selection, default fallback and directory recovery");
        System.out.println("PASS 100 shared accounts, mixed providers, rename at capacity and legacy retention");
        for(String n:new String[]{"", " t", "aa", "12345678901234567","a..b","ABC!","x\ny"})check(!Players.valid(n));
        String input="normal\n--accessToken secret\nAuthorization: Bearer secret\nXBL3.0 x=secret\npassword=secret\nabc@example.org\nhttps://example.org/path?param=secret\nCaused by: BrokenClass\n";
        String output=ReportText.clean(input);
        check(output.contains("normal")&&!output.contains("secret")&&!output.contains("abc@")&&ReportText.reason("Exception in thread main\n"+output,"").equals("Caused by: BrokenClass"));
        check(ReportText.reason("WARN narration disabled\nCaused by: flite","exit").equals("exit"));
        Path temp=Files.createTempFile("boat-test",".txt");
        try{
            Files.writeString(temp,input);
            check(ReportText.tail(temp.toFile(),30).trim().equals("Caused by: BrokenClass"));
        }finally{Files.delete(temp);}
        System.out.println("PASS accounts, duplicates, stable identity, redaction, log tail, exception cause");
    }
}
