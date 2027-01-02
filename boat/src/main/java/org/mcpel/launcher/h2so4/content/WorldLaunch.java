package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

public final class WorldLaunch {
    private WorldLaunch(){}
    public static void append(List<String> args,File game,boolean supported,String folder)throws IOException{
        if(!supported)throw WorldData.bad();
        // 只接受当前账号和实例的 saves 直系目录。检查期间玩家可能移动过存档，启动前再读一次 level.dat。
        File saves=LocalContent.directory(game,"saves");
        File world=LocalContent.target(saves,folder);
        WorldData.read(world);
        for(String arg:args){
            String key=arg.split("=",2)[0].toLowerCase(Locale.ROOT);
            if(key.equals("--quickplaysingleplayer")||key.equals("--quickplaymultiplayer")||key.equals("--quickplayrealms")
                ||key.equals("--server"))throw new IOException(get("world_play_conflict"));
        }
        // 使用文件夹原名作为单个参数，支持空格、中文以及以短横线开头的目录名。
        if(folder.startsWith("-"))args.add("--quickPlaySingleplayer="+folder);
        else Collections.addAll(args,"--quickPlaySingleplayer",folder);
    }
}
