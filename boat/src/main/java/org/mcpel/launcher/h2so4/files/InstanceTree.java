package org.mcpel.launcher.h2so4.files;

import java.io.*;
import java.nio.file.Files;
import java.util.*;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.content.LocalContent;

/** One opaque root per visit. Old document IDs cannot follow a change of account or instance. */
final class InstanceTree {
    final String token=UUID.randomUUID().toString();
    final String title;
    private final File home,base;
    private final String player;
    private final Profiles.Profile profile;

    InstanceTree(File home,String player,Profiles.Profile profile)throws IOException{
        this.home=home;
        this.player=player;
        this.profile=profile;
        title=profile.folder;
        base=Profiles.gameDir(home,player,profile);
        Files.createDirectories(base.toPath());
        resolve(token);
    }
    static File child(File parent,String name)throws IOException{
        if(name==null||name.startsWith(".boat-"))throw new FileNotFoundException();
        File f=LocalContent.target(parent,name);
        if(!f.equals(f.getCanonicalFile()))throw new FileNotFoundException();
        return f;
    }
    File resolve(String id)throws IOException{
        if(id==null||(!id.equals(token)&&!id.startsWith(token+"/")))throw new FileNotFoundException();
        File f=Profiles.gameDir(home,player,profile);
        if(!f.equals(base)||!f.isDirectory())throw new FileNotFoundException();
        if(!id.equals(token)){
            for(String name:id.substring(token.length()+1).split("/",-1)){
                if(!f.isDirectory())throw new FileNotFoundException();
                f=child(f,name);
            }
        }
        if(!f.isFile()&&!f.isDirectory())throw new FileNotFoundException();
        return f;
    }
    List<String> path(String parent,String id)throws IOException{
        resolve(id);
        String root=parent==null?token:parent;
        if(!id.equals(root)&&!id.startsWith(root+"/"))throw new FileNotFoundException();
        LinkedList<String> path=new LinkedList<>();
        while(true){
            path.addFirst(id);
            if(id.equals(root))return path;
            id=id.substring(0,id.lastIndexOf('/'));
        }
    }
}
