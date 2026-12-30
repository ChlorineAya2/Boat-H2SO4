package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.GameLanguage;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.loader.ModPack;
import org.mcpel.launcher.h2so4.settings.Resolution;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import org.json.*;

public final class LaunchTests {
    static int checks;
    static void check(boolean v){if(!v)throw new AssertionError("Launch test "+(checks+1));checks++;}
    static void bad(String vm,String game){
        try{new LaunchExtras(vm,game).validate();throw new AssertionError("Accepted invalid option");}
        catch(IllegalArgumentException ok){checks++;}
    }
    public static void main(String[] args)throws Exception{
        File home=Files.createTempDirectory("launch-test").toFile();
        try{
            JSONObject obj=new JSONObject();
            for(String code:new String[]{"de_de","fr_ca","fr_fr","es_mx","pt_br","pt_pt","en_gb","zh_hk","zh_tw","zh_cn","id_id","he_il","ja_jp"})
                obj.put("minecraft/lang/"+code+".json",new JSONObject());
            obj.put("other/lang/zz_zz.json",new JSONObject());
            File index=new File(home,"index.json");
            GameStore.save(index,new JSONObject().put("objects",obj).toString());
            String[][] cases={{"zh-Hant-HK","zh_hk"},{"zh-Hant","zh_tw"},{"zh-MO","zh_hk"},{"zh-TW","zh_tw"},
                {"zh-Hans-SG","zh_cn"},{"en-IN","en_us"},{"en-GB","en_gb"},{"pt-PT","pt_pt"},{"pt-BR","pt_br"},
                {"fr-CA","fr_ca"},{"fr-BE","fr_fr"},{"zz-ZZ,ja-JP","ja_jp"},{"zz-ZZ","en_us"},{"de-AT","de_de"},
                {"iw-IL","he_il"},{"in-ID","id_id"},{"es-419","es_mx"},{"","en_us"}};
            for(String[] pair:cases)check(GameLanguage.choose(index,pair[0]).equals(pair[1]));
            check(GameLanguage.format("ja_jp",true).equals("ja_JP"));
            check(GameLanguage.format("en_us",false).equals("en_us"));
            for(VersionSpec spec:VersionSpec.ALL){
                File real=new File("MC Test/assets/indexes/"+spec.index+".json");
                if(!real.exists())continue;
                for(String[] pair:new String[][]{{"zh-CN","zh_cn"},{"ja-JP","ja_jp"},{"en-GB","en_gb"},{"de-DE","de_de"}})
                    check(GameLanguage.choose(real,pair[0]).equals(pair[1]));
                if(spec.oldLanguage)check(GameLanguage.choose(real,"zh-Hant-HK").equals("zh_tw"));
            }
            GameStore store=new GameStore(home,null);
            Profiles db=new Profiles(store);db.open();
            Profiles.Profile p=db.commit(null,"example","1.20.1","",Collections.emptyList(),GameLanguage.choose(index,"fr-CA"));
            db.all.put(p.key,p);
            File options=new File(home,"players/local/example/options.txt");
            Resolution.write(options,VersionSpec.ALL[6],new Resolution(1280,720),p.initialLanguage);
            check(Resolution.text(options).contains("lang:fr_ca\n"));
            Resolution.write(options,VersionSpec.ALL[6],null,GameLanguage.choose(index,"ja-JP"));
            check(Resolution.text(options).contains("lang:fr_ca\n"));
            Files.writeString(options.toPath(),"lang:de_de\n");
            Resolution.write(options,VersionSpec.ALL[6],new Resolution(1920,1080),p.initialLanguage);
            check(Resolution.text(options).startsWith("lang:de_de\n"));
            LaunchExtras extra=new LaunchExtras("-Dtest=\"hello world\"\n-Xss2M --add-opens java.base/java.lang=ALL-UNNAMED","--server 'local host' --flag --label \"\" --nested \"a\\\"b\"");
            check(extra.jvmArgs().equals(Arrays.asList("-Dtest=hello world","-Xss2M","--add-opens","java.base/java.lang=ALL-UNNAMED")));
            check(extra.gameArgs().equals(Arrays.asList("--server","local host","--flag","--label","","--nested","a\"b")));
            check(LaunchExtras.tokens("a\\ b C:\\mod\\path").equals(Arrays.asList("a b","C:\\mod\\path")));
            check(LaunchExtras.EMPTY.jvmArgs().isEmpty()&&LaunchExtras.EMPTY.gameArgs().isEmpty());
            bad("-Dtest=\"oops","");bad("main.Class","");bad("-cp test","");bad("--add-opens","");
            bad("-Dorg.mcpel.launcher.h2so4.boot.entry=Bad","");bad("","--accessToken=bad");bad("","--gameDir ../");
            bad("","--width 4");bad("","--username duplicate");bad("","--str 'one");bad("","--bad\u0000key");
            db.configure(p.key,extra);
            Profiles.Profile updated=db.get(p.key);
            check(updated.extras.jvm.equals(extra.jvm)&&updated.extras.game.equals(extra.game));
            Profiles.Profile second=db.commit(null,"example2","1.20.1","",Collections.emptyList(),"en_us");
            check(second.extras.empty());
            updated=db.rename(updated,"renamed");
            updated=db.commit(updated,"ignore","1.21.1","",Collections.emptyList());
            check(db.get(updated.key).extras.game.equals(extra.game)&&updated.initialLanguage.equals("fr_ca"));
            db.configure(p.key,LaunchExtras.EMPTY);check(db.get(p.key).extras.empty());
            JSONObject legacy=p.encode();legacy.remove("initialLanguage");legacy.remove("jvmArgs");legacy.remove("gameArgs");
            check(Profiles.Profile.decode(p.key,legacy).extras.empty());
            System.out.println("PASS language selection, first write, argument parsing, instance persistence checks="+checks);
        }finally{ModPack.remove(home);}
    }
}
