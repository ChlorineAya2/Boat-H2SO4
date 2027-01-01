package org.mcpel.launcher.h2so4.app;

import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.instance.Profiles;

import android.content.Context;
import java.io.File;

public final class SystemLanguages {
    public static String initial(Context context,VersionSpec spec){
        String tags=Language.get("ui_language14");
        File client=spec.oldLanguage?new File(context.getFilesDir(),"versions/"+spec.id+"/"+spec.id+".jar"):null;
        return GameLanguage.choose(new File(context.getFilesDir(),"assets/indexes/"+spec.index+".json"),tags,client);
    }
    public static String forFirstWrite(Context context,Profiles.Profile p,VersionSpec spec,File file){
        // 新实例首次写入配置时采用创建时的语言。已有 options.txt 的玩家可以独立修改游戏语言。
        if(file.exists()||!p.initialLanguage.isEmpty())return p.initialLanguage;
        // Older profiles created before language snapshots only need this for new players.
        return initial(context,spec);
    }
}
