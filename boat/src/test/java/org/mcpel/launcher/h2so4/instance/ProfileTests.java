package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.loader.Loaders;
import org.mcpel.launcher.h2so4.loader.ModPack;

import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;
import static org.mcpel.launcher.h2so4.download.GameStore.*;
import java.util.*;
import java.io.*;
import java.nio.file.*;
import org.json.*;
public class ProfileTests {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    public static Choice choice(Kind kind)throws Exception{return new Choice(kind,"1.0","","","1.0",null);}
    static Profiles.Profile instance(Kind... kinds)throws Exception{
        List<Choice> parts=new ArrayList<>();
        for(Kind k:kinds)parts.add(choice(k));
        return new Profiles.Profile("test","Forge-Fabric","1.12.2",parts.isEmpty()?"":"pack",parts);
    }
    static void modSupport()throws Exception{
        check(!instance().supportsMods());
        for(Kind kind:Kind.values()){
            boolean expected=EnumSet.of(FORGE,NEO,FABRIC,QUILT,LEGACY,LITE).contains(kind);
            Profiles.Profile p=instance(kind);
            check(p.supportsMods()==expected);
            check(Profiles.Profile.decode(p.key,p.encode()).supportsMods()==expected);
        }
        check(instance(OPTI,FORGE).supportsMods()&&instance(FORGE,OPTI).supportsMods());
        check(instance(API,FABRIC).supportsMods()&&instance(OPTI,LITE).supportsMods());
        check(!new Profiles.Profile("none","Forge","1.12.2","",List.of(choice(FORGE))).supportsMods());
        System.out.println("PASS mod management availability: vanilla, standalone, combined loaders and saved profiles");
    }
    public static void main(String[] args)throws Exception{
        modSupport();
        File root=Files.createTempDirectory("craft-profiles").toFile();
        try{
            GameStore store=new GameStore(root,null);
            save(store.receipt("1.20.1"),"legacy");
            Profiles db=new Profiles(store);db.open();
            Profiles.Profile old=db.get("1.20.1");
            check(old.folder.equals("1.20.1"));
            check(db.available("","1.20.1").equals("1.20.1-1"));
            try{db.available("1.20.1","");throw new AssertionError();}catch(IOException expected){}
            for(String s:new String[]{"../x",".","/","a\\b","1:2","a\nb","..","x/yy"})
                try{Profiles.name(s);throw new AssertionError();}catch(IOException expected){}
            File save=new File(root,"instances/1.20.1/saves/world/a");save(save,"test");
            Profiles.Profile renamed=db.rename(old,"我的测试");
            check(read(new File(root,"instances/我的测试/saves/world/a")).equals("test"));
            check(db.get(old.key).folder.equals("我的测试"));
            Profiles.Profile changed=db.commit(renamed,"ignore","1.21.1","pack",Arrays.asList(choice(FABRIC),choice(API)));
            check(changed.folder.equals(renamed.folder)&&changed.key.equals(old.key));
            check(!renamed.supportsMods()&&changed.supportsMods());
            check(db.get(old.key).title().equals("1.21.1-Fabric-1.0-FabricAPI-1.0"));
            for(int i=0;i<4;i++){Profiles.Profile p=db.commit(null,"","1.12.2","",Collections.emptyList());
                check(p.folder.equals(i==0?"1.12.2":"1.12.2-"+i));db.all.put(p.key,p);}
            for(Kind a:Kind.values())for(Kind b:Kind.values()){
                boolean compatible=(a==FORGE&&b==OPTI)||(a==FORGE&&b==LITE)||(a==OPTI&&b==LITE)||(a==FABRIC&&b==API);
                if(a.ordinal()<=b.ordinal())check((conflict("1.12.2",Arrays.asList(choice(a),choice(b)))==null)==compatible);
            }
            for(String mc:new String[]{"1.13","1.16.5","1.20.1","1.21.11","26.4"}){
                check(warning(mc,Arrays.asList(choice(FORGE),choice(OPTI)))!=null);
                check(warning(mc,Arrays.asList(choice(OPTI),choice(FORGE)))!=null);
                check(warning(mc,Arrays.asList(choice(OPTI)))==null);
                check(warning(mc,Arrays.asList(choice(FABRIC),choice(API)))==null);
            }
            check(warning("1.12.2",Arrays.asList(choice(FORGE),choice(OPTI)))==null);
            check(conflict("1.20.1",Arrays.asList(choice(API)))!=null);
            check(conflict("1.20.1",Arrays.asList(choice(FORGE),new Choice(OPTI,"I6","","","47.2.18",null)))!=null);
            System.out.println("PASS profile migration, folder conflicts, rename, save preservation, switching, loader pairs");
            if(args.length==0)return;
            String[] keys={"forge","neo","fab","quilt","of","ll","leg","laby","api"};
            for(Kind k:Kind.values()){
                String base=k==NEO?"1.21.1":k==LEGACY||k==LITE?"1.12.2":"1.20.1";
                List<Choice> versions=Loaders.parse(k,base,read(new File(args[0],keys[k.ordinal()])));
                check(!versions.isEmpty());Choice c=versions.get(0);
                System.out.println(k+" "+versions.size()+" "+new Choice(c.json()).label());
            }
        }finally{ModPack.remove(root);}
    }
}
