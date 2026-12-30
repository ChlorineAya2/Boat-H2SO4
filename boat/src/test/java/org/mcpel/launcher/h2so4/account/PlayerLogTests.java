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
