package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;

import java.util.*;

/** Tokenize directly for the JNI argument array. No shell expansion or command execution. */
public final class LaunchExtras {
    static final LaunchExtras EMPTY=new LaunchExtras("","");
    final String jvm,game;
    LaunchExtras(String j,String g){jvm=j;game=g;}
    boolean empty(){return jvm.trim().isEmpty()&&game.trim().isEmpty();}
    static List<String> tokens(String text){
        if(text.length()>16384)throw new IllegalArgumentException(Language.get("arg_too_long"));
        List<String> words=new ArrayList<>();
        StringBuilder word=new StringBuilder();
        char quote=0;
        boolean started=false;
        for(int i=0;i<text.length();i++){
            char c=text.charAt(i);
            if(c==0)throw new IllegalArgumentException(Language.get("arg_invalid"));
            if(c=='\\'&&i+1<text.length()&&quote!='\''){
                char next=text.charAt(i+1);
                if(next=='"'||next=='\\'||quote==0&&(next=='\''||Character.isWhitespace(next))){
                    word.append(next);i++;started=true;continue;
                }
            }
            if(quote!=0){
                if(c==quote)quote=0;else word.append(c);
            }else if(c=='"'||c=='\''){quote=c;started=true;}
            else if(Character.isWhitespace(c)){
                if(started){words.add(word.toString());word.setLength(0);started=false;}
            }else{word.append(c);started=true;}
        }
        if(quote!=0)throw new IllegalArgumentException(Language.get("arg_unclosed"));
        if(started)words.add(word.toString());
        return words;
    }
    private static final Set<String> JVM_PAIRS=new HashSet<>(Arrays.asList(
        "--add-exports","--add-opens","--add-reads","--add-modules","--limit-modules","--enable-native-access"));
    // 额外参数分 JVM 和游戏两段校验。入口类、类路径、账号和实例目录由启动器管理，避免参数冲突破坏隔离。
    private static final Set<String> ENTRY=new HashSet<>(Arrays.asList(
        "-cp","-classpath","--class-path","-jar","-m","--module","-p","--module-path","--source",
        "-Duser.dir","-Dfabric.addMods","-Dfabric.modsFolder","-Djava.class.path","-Djava.home","-Djava.library.path","-Djava.system.class.loader"));
    private static final Set<String> OWNED=new HashSet<>(Arrays.asList(
        "username","uuid","accesstoken","userproperties","usertype","clientid","xuid","session","version",
        "versiontype","gamedir","moddir","modsdir","resourcepackdir","assetsdir","assetindex","width","height","launchtarget","tweakclass"));
    static String option(String arg){
        int eq=arg.indexOf('=');
        return eq<0?arg:arg.substring(0,eq);
    }
    public List<String> jvmArgs(){
        List<String> args=tokens(jvm);
        for(int i=0;i<args.size();i++){
            String arg=args.get(i),key=option(arg);
            if(ENTRY.contains(key)||key.startsWith("-Dorg.mcpel.launcher.h2so4.boot."))
                throw new IllegalArgumentException(Language.get("arg_reserved")+key);
            if(!arg.startsWith("-")||key.equals("-")||key.equals("--"))
                throw new IllegalArgumentException(Language.get("arg_jvm_flag"));
            if(JVM_PAIRS.contains(arg)){
                if(++i==args.size()||args.get(i).isEmpty()||args.get(i).startsWith("-"))
                    throw new IllegalArgumentException(Language.get("arg_value")+arg);
            }
        }
        return args;
    }
    public List<String> gameArgs(){
        List<String> args=tokens(game);
        for(String arg:args){
            if(arg.startsWith("-")&&OWNED.contains(option(arg).replaceFirst("^-+","").toLowerCase(Locale.ROOT)))
                throw new IllegalArgumentException(Language.get("arg_reserved")+option(arg));
        }
        return args;
    }
    void validate(){jvmArgs();gameArgs();}
}
