package org.mcpel.launcher.h2so4.files;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ModPack;

public final class InstanceTreeTests {
    static void expect(boolean ok){if(!ok)throw new AssertionError();}
    static void reject(InstanceTree t,String id)throws IOException{
        try{t.resolve(id);throw new AssertionError("Unexpected path "+id);}
        catch(IOException expected){}
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory("boat-folder-").toFile();
        try{
            String a="0123456789abcdef0123456789abcdef",b="11111111111111111111111111111111";
            Profiles.Profile p=new Profiles.Profile("first","我的 1.20.1","1.20.1","",Collections.emptyList());
            Profiles.Profile q=new Profiles.Profile("second","Other","1.20.1","",Collections.emptyList());
            InstanceTree t=new InstanceTree(home,a,p);
            File folder=Profiles.gameDir(home,a,p);
            expect(t.resolve(t.token).equals(folder));
            File nested=new File(folder,"mods");
            expect(nested.mkdir());
            File file=new File(nested,"a + b.jar");
            expect(file.createNewFile());
            String child=t.token+"/mods/a + b.jar";
            expect(t.resolve(child).equals(file));
            expect(t.path(null,child).equals(Arrays.asList(t.token,t.token+"/mods",child)));
            expect(t.path(t.token+"/mods",child).size()==2);
            try{t.path(t.token+"/mod",child);throw new AssertionError();}catch(IOException expected){}
            expect(new File(folder,".boat-removed.json").createNewFile());
            for(String name:new String[]{"/","//mods","/../Other","/mods/../mods","/./mods","/.boat-removed.json","/mods\\a + b.jar","/missing"})reject(t,t.token+name);
            reject(new InstanceTree(home,b,p),child);
            reject(new InstanceTree(home,a,q),child);
            reject(new InstanceTree(home,a,p),child);
            try{new InstanceTree(home,"..",p);throw new AssertionError();}catch(IOException expected){}
            Path link=folder.toPath().resolve("link");
            try{Files.createSymbolicLink(link,home.toPath());}
            catch(UnsupportedOperationException|FileSystemException unsupported){System.out.println("SKIP symlink creation unavailable");}
            if(Files.isSymbolicLink(link)){
                try{reject(t,t.token+"/link");}finally{Files.delete(link);}
            }
            expect(folder.renameTo(new File(folder.getParent(),"renamed")));
            reject(t,child);
            System.out.println("PASS instance folder, nested paths, account and session isolation, rename");
        }finally{ModPack.remove(home);}
    }
}
