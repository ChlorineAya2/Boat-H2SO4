package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.content.LocalContent;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.content.LocalContentTests.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.instance.Profiles.Change.*;

public final class SwitchTests {
    static Loaders.Choice loader(Loaders.Kind k,String v)throws Exception{
        return new Loaders.Choice(k,v,"fixture","","",null);
    }
    static File mods(Profiles db,Profiles.Profile p,String player)throws Exception{
        File folder=new LocalContent(db,p,player,true).dir;
        Files.createDirectories(folder.toPath());
        return folder;
    }
    static void jar(File dir,String name,String range)throws Exception{
        archive(new File(dir,name),"fabric.mod.json","{\"id\":\"example\",\"version\":\"1.0\",\"depends\":{\"fabricloader\":\""+range+"\"}}");
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-switch-").toFile();
        try{
            Profiles db=new Profiles(new GameStore(root,null));db.open();
            String mc="1.20.1";
            GameStore.save(new File(root,"packs/sample/pack.json"),"{}");
            Profiles.Profile plain=db.install(null,"My world",mc,"",List.of(),"",A);
            Profiles.Profile other=db.install(null,"Other",mc,"",List.of(),"",A);
            db.open();
            File a=mods(db,plain,A),b=mods(db,plain,B),untouched=mods(db,other,A);
            jar(a,"leftover.jar","*");jar(b,"second.JAR","*");jar(untouched,"safe.jar","*");
            jar(a,"off.jar.disabled","*");
            Files.writeString(new File(a,"old.litemod").toPath(),"legacy");
            Files.writeString(new File(a,"notes.txt").toPath(),"notes");
            File nested=new File(a,"1.7.10");nested.mkdir();jar(nested,"old.jar","*");
            var initial=List.of(loader(FABRIC,"0.16.9"));
            var newer=List.of(loader(FABRIC,"0.16.10"));
            expect(Profiles.change(plain,mc,initial)==SWITCH);
            File conflict=new File(b,"second.JAR.disabled");
            Files.writeString(conflict.toPath(),"do not overwrite");
            reject(()->db.install(plain,"",mc,"sample",initial,"",A));
            expect(new File(a,"leftover.jar").exists()&&new File(b,"second.JAR").exists());
            expect(!db.get(plain.key).supportsMods()&&Files.readString(conflict.toPath()).equals("do not overwrite"));
            Files.delete(conflict.toPath());
            Profiles.Profile mod=db.install(plain,"",mc,"sample",initial,"",A);
            db.all.put(mod.key,mod);
            expect(mod.supportsMods()&&mod.folder.equals("My world"));
            expect(new File(a,"leftover.jar.disabled").exists()&&new File(b,"second.JAR.disabled").exists());
            expect(new File(a,"old.litemod.disabled").exists()&&new File(nested,"old.jar.disabled").exists());
            expect(new File(a,"notes.txt").exists()&&new File(untouched,"safe.jar").exists());
            expect(Profiles.consequences(mod,mc,List.of()).contains(Language.get("switch_remove")));
            expect(Profiles.consequences(plain,mc,initial).contains(Language.get("switch_add")));
            expect(Profiles.consequences(mod,mc,newer).contains(Language.get("switch_upgrade")));
            expect(Profiles.consequences(mod,mc,List.of(loader(FABRIC,"0.16.8"))).contains(Language.get("switch_loader_version")));
            expect(Profiles.consequences(mod,mc,List.of(loader(QUILT,"0.20.0"))).contains(Language.get("switch_loader")));
            expect(Profiles.consequences(mod,"1.21.1",newer).contains(Language.get("switch_mc")));
            expect(Profiles.consequences(mod,mc,initial).contains(Language.get("switch_same")));
            expect(Profiles.change(mod,mc,initial)==SAME&&Profiles.change(mod,mc,newer)==UPGRADE);
            expect(Profiles.change(mod,mc,List.of(loader(QUILT,"0.20.0")))==SWITCH);
            expect(Profiles.change(mod,"1.21.1",newer)==SWITCH);
            expect(Profiles.change(mod,mc,List.of(loader(FABRIC,"0.16.8")))==SWITCH);
            expect(Profiles.change(mod,mc,List.of(loader(FABRIC,"0.16.10"),loader(API,"1.0")))==SWITCH);
            jar(a,"pinned.jar","<0.16.10");jar(a,"compatible.jar",">=0.15.0");
            jar(b,"secondOn.jar","*");
            Profiles.Profile upgraded=db.install(mod,"",mc,"sample",newer,"",A);
            db.all.put(upgraded.key,upgraded);
            expect(new File(a,"compatible.jar").exists()&&new File(b,"secondOn.jar").exists());
            expect(new File(a,"pinned.jar.disabled").exists()&&new File(a,"off.jar.disabled").exists());
            db.install(upgraded,"",mc,"sample",newer,"",A);
            expect(new File(a,"compatible.jar").exists());
            ActivePack active=new ActivePack(root,plain);
            reject(()->active.stageSwitch(List.of(new LocalContent(db,upgraded,A,true)),plain,SWITCH,
                ()->{throw new IOException("publish failed");}));
            expect(new File(a,"compatible.jar").exists()&&db.get(plain.key).supportsMods());
            Profiles.Profile back=db.install(upgraded,"",mc,"",List.of(),"",A);
            db.all.put(back.key,back);
            expect(!back.supportsMods()&&new File(a,"compatible.jar.disabled").exists());
            expect(new File(b,"secondOn.jar.disabled").exists()&&new File(untouched,"safe.jar").exists());
            db.commit(null,"",mc,"",List.of());db.commit(null,"",mc,"",List.of());
            expect(db.suggestion(back).equals(mc+"-2"));
            Profiles.Profile renamed=db.rename(back,db.suggestion(back));
            expect(db.suggestion(renamed).equals(renamed.folder)&&!a.exists()&&!b.exists());
            expect(new File(mods(db,renamed,A),"compatible.jar.disabled").exists());
            expect(new File(mods(db,renamed,B),"secondOn.jar.disabled").exists());
            System.out.println("PASS switch, rollback, upgrade, isolation and rename: "+checks);
        }finally{ModPack.remove(root);}
    }
}
