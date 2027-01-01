package org.mcpel.launcher.h2so4.instance;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.loader.Loaders;

public final class ExternalInstanceTests {
    static void check(boolean ok){if(!ok)throw new AssertionError();}
    static ExternalInstances scan(Profiles db,String player)throws IOException{
        return new ExternalInstances(db.store,new ArrayList<>(db.all.values()),player);
    }
    public static void main(String[] args)throws Exception{
        File root=Files.createTempDirectory("boat-instances").toFile().getCanonicalFile();
        try{
            String player="1234567890abcdef1234567890abcdef";
            GameStore store=new GameStore(root,n->new ByteArrayInputStream(new byte[0]));
            Profiles db=new Profiles(store);db.open();
            File live=new File(root,"players/"+player);
            Profiles.Profile original=db.commit(null,"Original","1.20.1","local",
                Arrays.asList(new Loaders.Choice(Loaders.Kind.FABRIC,"0.16.0","","","0.16.0",null)));
            db.all.put(original.key,original);
            GameStore.save(new File(live,"Original/options.txt"),"version:3465");
            check(scan(db,player).found.isEmpty());
            File copy=new File(live,"Copy");
            copy.mkdirs();
            Files.copy(new File(live,"Original/.boat-instance.json").toPath(),new File(copy,".boat-instance.json").toPath());
            GameStore.save(new File(copy,"saves/World/level.dat"),"preserve");
            GameStore.save(new File(live,"extra/options.txt"),"version:3955\n");
            GameStore.save(new File(live,"unmatched/options.txt"),"version:99999999\n");
            GameStore.save(new File(live,"other/not-an-instance.txt"),"");
            GameStore.save(new File(live,".temporary/options.txt"),"version:3465");
            GameStore.save(new File(root,"instances/Test/version.json"),"{\"id\":\"1.20.1\",\"jvmArgs\":\"-wrong\",\"gameArgs\":\"-bad\"}");
            GameStore.save(new File(root,"instances/Test/saves/world/level.dat"),"keep");
            GameStore.save(new File(live,"foreign/foreign.json"),"{\"id\":\"loader\",\"inheritsFrom\":\"1.20.1\"}");
            GameStore.save(new File(live,"nested/versions/1.20.1/1.20.1.json"),"{\"id\":\"1.20.1\"}");
            ExternalInstances result=scan(db,player);
            check(result.found.size()==5&&result.unknown.equals(Collections.singletonList("unmatched")));
            for(ExternalInstances.Candidate item:result.found){
                check(ExternalInstances.register(db,item,player));
                check(!ExternalInstances.register(db,item,player));
                Profiles.Profile p=db.get(item.profile.key);
                check(p.extras.jvm.isEmpty()&&p.extras.game.isEmpty()&&!p.key.equals(original.key));
                check(p.base.equals(p.folder.equals("extra")?"1.21.1":"1.20.1"));
                check(p.supportsMods()==p.folder.equals("Copy"));
                JSONObject data=new JSONObject(GameStore.read(new File(root,"catalog/touch/"+p.key+".json")));
                for(String kind:new String[]{"game","menu"}){
                    JSONObject scene=data.getJSONObject(kind);
                    check(scene.getInt("active")==1&&scene.getJSONArray("plans").length()==1);
                }
            }
            check(GameStore.read(new File(live,"Test/saves/world/level.dat")).equals("keep"));
            check(GameStore.read(new File(copy,"saves/World/level.dat")).equals("preserve"));
            Profiles reopened=new Profiles(store);reopened.open();
            check(reopened.all.size()==6&&scan(reopened,player).found.isEmpty());
            GameStore.save(new File(live,"broken/version.json"),"[".repeat(20000));
            check(scan(reopened,player).unknown.contains("broken"));
            GameStore.save(new File(live,"unmatched/version.json"),"{\"id\":\"1.16.5\"}");
            check(scan(reopened,player).found.size()==1);
            System.out.println("PASS external instance detection: saved worlds, account folders, version hints, two defaults, no duplicate imports");
        }finally{
            try(java.util.stream.Stream<Path> files=Files.walk(root.toPath())){
                for(Path path:files.sorted(Comparator.reverseOrder()).toArray(Path[]::new))Files.delete(path);
            }
        }
    }
}
