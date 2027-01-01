package org.mcpel.launcher.h2so4.instance;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;
import org.json.*;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.game.TouchLayouts;
import org.mcpel.launcher.h2so4.game.VersionSpec;
import org.mcpel.launcher.h2so4.files.ExternalJson;
import org.mcpel.launcher.h2so4.instance.Profiles.Profile;

/** Recognize copied game directories without importing launch arguments, executable paths or IDs. */
final class ExternalInstances {
    private static final String MARK=".boat-instance.json";
    final List<Candidate> found=new ArrayList<>();
    final List<String> unknown=new ArrayList<>();
    private final Map<String,Profile> folders=new TreeMap<>(String.CASE_INSENSITIVE_ORDER);
    private final Map<String,Profile> builds=new HashMap<>();
    private final Map<Integer,String> versions=new HashMap<>();
    private final Set<String> installed=new HashSet<>();
    static final class Candidate {
        final File folder;
        final Profile profile;
        final boolean missingLoader;
        VersionSpec spec;
        Candidate(File folder,Profile profile,boolean missingLoader){
            this.folder=folder;this.profile=profile;this.missingLoader=missingLoader;
        }
    }
    static boolean directory(File f)throws IOException{
        return Files.isDirectory(f.toPath(),LinkOption.NOFOLLOW_LINKS)&&f.equals(f.getCanonicalFile());
    }
    static boolean regular(File f){return Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS);}
    private static String text(File file,int limit)throws IOException{
        if(!regular(file)||file.length()>limit)throw new IOException();
        byte[] data=new byte[(int)file.length()];
        try(DataInputStream in=new DataInputStream(new FileInputStream(file))){
            in.readFully(data);
            if(in.read()!=-1)throw new IOException();
        }
        return new String(data,StandardCharsets.UTF_8);
    }
    // A portable hint for future copies, even when the user renames the folder.
    static void mark(File folder,Profile p){
        try{
            if(!directory(folder))return;
            File marker=new File(folder,MARK);
            String hint=new JSONObject().put("base",p.base).put("title",p.title()).toString();
            if(Files.exists(marker.toPath(),LinkOption.NOFOLLOW_LINKS)){
                if(!regular(marker)||hint.equals(text(marker,8192)))return;
            }
            GameStore.save(marker,hint);
        }catch(Exception ignored){} // A read-only instance can still be played.
    }
    private void version(int number,String id){
        // options.txt 中的 version 是数据版本号。多个游戏版本共用同一数值时，保留空值表示无法唯一确定。
        if(number>0)versions.merge(number,id,(a,b)->a.equals(b)?a:"");
    }
    ExternalInstances(GameStore store,List<Profile> snapshot,String player)throws IOException{
        File root=store.root.getCanonicalFile();
        for(Profile p:snapshot){folders.put(p.folder,p);builds.put(p.title(),p);}
        for(VersionSpec spec:VersionSpec.ALL)version(spec.data,spec.id);
        for(String id:store.installed()){
            installed.add(id);
            try{
                String receipt=text(store.receipt(id),128*1024);
                if(!receipt.equals("legacy"))version(new JSONObject(receipt).optInt("data"),id);
            }catch(Exception ignored){}
        }
        if(player==null||!player.matches("(?i)[a-f0-9]{32}"))return;
        File account=new File(root,"players/"+player);
        scan(account);
        scan(new File(root,"instances"));
        for(Candidate item:found)try{item.spec=store.plan(item.profile.base).spec;}catch(Exception unavailable){}
    }
    private void scan(File parent)throws IOException{
        if(!directory(parent))return;
        File[] list=parent.listFiles();if(list==null)return;
        for(File folder:list)try{
            String name=folder.getName();
            if(!Profiles.name(name).equals(name)||!directory(folder))continue;
            Profile known=folders.get(name);
            if(known!=null){
                if(known.folder.equals(name)&&!parent.getName().equals("instances"))mark(folder,known);
                continue;
            }
            Candidate match;
            try{match=detect(folder);}
            catch(Exception invalid){unknown.add(name);continue;}
            if(match!=null){found.add(match);folders.put(name,match.profile);}
        }catch(Exception ignored){} // A partially copied directory can be retried on the next resume.
    }
    private boolean plausible(String id){
        return installed.contains(id)||id.matches("(?:[0-9]+(?:[.][0-9]+){1,3}(?:[-_ ](?:pre|rc|snapshot)[a-zA-Z0-9._ -]*)?|[0-9]{2}w[0-9]{2}[a-z]|[abc][0-9][a-zA-Z0-9._-]*)");
    }
    private Candidate detect(File folder)throws Exception{
        String name=folder.getName(),base="",title="";
        File marker=new File(folder,MARK),options=new File(folder,"options.txt");
        boolean evidence=regular(options)||directory(new File(folder,"saves"))||directory(new File(folder,"mods"));
        if(regular(marker)){
            JSONObject hint=ExternalJson.parse(text(marker,8192));
            base=GameStore.safe(hint.getString("base"));title=hint.getString("title");
        }else{
            File versionsDir=new File(folder,"versions"),nested=new File(versionsDir,name);
            List<File> descriptors=new ArrayList<>(Arrays.asList(new File(folder,"version.json"),new File(folder,name+".json")));
            if(directory(nested))descriptors.add(new File(nested,name+".json"));
            else if(directory(versionsDir)){
                File[] choices=versionsDir.listFiles(File::isDirectory);
                if(choices!=null&&choices.length==1&&directory(choices[0]))
                    descriptors.add(new File(choices[0],choices[0].getName()+".json"));
            }
            for(File metadata:descriptors)if(regular(metadata)){
                evidence=true;
                JSONObject json=ExternalJson.parse(text(metadata,1024*1024));
                String id=json.optString("inheritsFrom",json.optString("id",""));
                if(plausible(id)){
                    base=id;title=json.optString("id",id);break;
                }
            }
            if(base.isEmpty()&&!evidence)return null;
            if(base.isEmpty()&&builds.containsKey(name)){title=name;base=builds.get(name).base;}
            if(base.isEmpty()&&plausible(name))base=name;
            if(base.isEmpty()&&regular(options)){
                for(String line:text(options,1024*1024).split("\n")){
                    if(!line.startsWith("version:"))continue;
                    String value=line.substring(8).trim();
                    if(value.matches("[0-9]{1,8}"))base=versions.getOrDefault(Integer.parseInt(value),"");
                    break;
                }
            }
        }
        if(base.isEmpty()){unknown.add(name);return null;}
        // 外部描述文件只用来识别版本。加载器配置只复用本机匹配项，给副本分配新 ID，不继承外部启动参数。
        Profile local=builds.get(title);
        if(local!=null&&!local.base.equals(base))local=null;
        Profile p=new Profile(UUID.randomUUID().toString(),name,base,local==null?"":local.pack,
                local==null?Collections.emptyList():local.parts);
        return new Candidate(folder,p,local==null&&(!title.isEmpty()&&!title.equals(base)||directory(new File(folder,"mods"))));
    }
    static boolean register(Profiles db,Candidate incoming,String player)throws Exception{
        Profile p=incoming.profile;
        for(Profile old:db.all.values())if(old.folder.equalsIgnoreCase(p.folder))return false;
        File src=incoming.folder,dest=Profiles.gameDir(db.store.root,player,p);
        boolean move=!src.equals(dest);
        if(!directory(src)||db.file(p.key).exists())return false;
        if(move&&(!src.equals(new File(db.store.root.getCanonicalFile(),"instances/"+p.folder))||dest.exists()))return false;
        boolean moved=false;
        try{
            // 先创建两套默认布局，再登记实例。失败时撤回本次移动和新建的布局，方便下次重新识别。
            TouchLayouts.initializeDefaults(db.store.root,p.key);
            if(move){
                // The legacy staging folder is never used as a live game directory.
                Files.createDirectories(dest.getParentFile().toPath());
                Files.move(src.toPath(),dest.toPath(),StandardCopyOption.ATOMIC_MOVE);moved=true;
            }
            db.publish(p);
        }catch(Exception ex){
            if(moved)Files.move(dest.toPath(),src.toPath(),StandardCopyOption.ATOMIC_MOVE);
            TouchLayouts.forget(db.store.root,p.key);
            throw ex;
        }
        db.all.put(p.key,p);mark(dest,p);
        return true;
    }
}
