package org.mcpel.launcher.h2so4.game;


/** Android launch settings. ALL is only the migration table for 1.6 and earlier. */
public final class VersionSpec {
    public static final String[] RENDER={"GL4ES","LTW","MobileGlues"};
    public static final int[] JAVA={0,8,17,21,25};
    public final String id,index,jna,log;
    public final int java,data,renderer;
    public final boolean legacy,inputQueue,modern,sdl,userType,clientId;
    public final boolean oldLanguage,quickPlay;
    public final String type;
    public VersionSpec(String id,String index,int java,int data,int renderer,String jna,boolean sdl,
                String log,boolean properties,boolean queue,boolean userType,boolean clientId,
                boolean oldLanguage,String type){
        this(id,index,java,data,renderer,jna,sdl,log,properties,queue,userType,clientId,oldLanguage,type,false);
    }
    public VersionSpec(String id,String index,int java,int data,int renderer,String jna,boolean sdl,
                String log,boolean properties,boolean queue,boolean userType,boolean clientId,
                boolean oldLanguage,String type,boolean declaredQuickPlay){
        quickPlay=declaredQuickPlay||supportsWorld(id);
        this.id=id;this.index=index;this.java=java;this.data=data;this.renderer=renderer;
        this.jna=jna;this.sdl=sdl;modern=java==25;this.log=log;legacy=properties;
        this.inputQueue=queue;this.userType=userType;this.clientId=clientId;
        this.oldLanguage=oldLanguage;this.type=type;
    }
    private VersionSpec(String id,String index,int java,int data,int renderer,String jna,boolean sdl){
        quickPlay=supportsWorld(id);
        this.id=id;this.index=index;this.java=java;this.data=data;this.renderer=renderer;
        this.jna=jna;this.sdl=sdl;modern=java==25;
        legacy=id.equals("1.7.10");oldLanguage=legacy;type="release";
        inputQueue=!legacy&&!id.equals("1.12.2");
        clientId=java>=17;userType=java<21||id.equals("1.21.1");
        log=legacy?"client-1.7.xml":userType?"client-1.12.xml":"client-1.21.2.xml";
    }
    // 快照与特殊版本优先读原版参数声明，旧索引缺少声明时只推断已知版本格式。
    static boolean supportsWorld(String id){
        if(id.matches("[0-9]{2}w[0-9]{2}[a-z]"))return id.compareTo("23w14a")>=0;
        if(!id.matches("[0-9]{1,3}\\.[0-9]{1,3}(?:\\.[0-9]+)?(?:-(?:pre|rc)[0-9]+)?"))return false;
        String[] parts=id.split("[.-]");
        int major=Integer.parseInt(parts[0]);
        return major>=26||major==1&&Integer.parseInt(parts[1])>=20;
    }
    // 这里保留早期版本的迁移信息和数据版本号。在线安装可选的版本由 GameStore 读取版本清单决定。
    public static final VersionSpec[] ALL={
        new VersionSpec("1.7.10","1.7.10",8,0,0,"",false),
        new VersionSpec("1.12.2","1.12",8,1343,0,"",false),
        new VersionSpec("1.13.2","1.13.1",8,1631,0,"",false),
        new VersionSpec("1.16.5","1.16",8,2586,0,"",false),
        new VersionSpec("1.18.2","1.18",17,2975,0,"",false),
        new VersionSpec("1.19.4","3",17,3337,0,"",false),
        new VersionSpec("1.20.1","5",17,3465,0,"",false),
        new VersionSpec("1.21.1","17",21,3955,0,"5.14.0",false),
        new VersionSpec("1.21.11","29",21,4671,2,"5.17.0",false),
        new VersionSpec("26.1","30",25,4786,2,"5.17.0",false),
        new VersionSpec("26.2","32",25,4903,2,"5.17.0",false),
        new VersionSpec("26.3","34",25,5023,2,"5.17.0",true),
        new VersionSpec("26.4","36",25,5136,2,"5.19.1",true)
    };
    public static int bounded(int i,int length,int fallback){return i>=0&&i<length?i:fallback;}
    public boolean supports(int jdk,int r){
        return (jdk==8||jdk==17||jdk==21||jdk==25)&&jdk>=java&&r>=0&&r<RENDER.length&&(!sdl||r==renderer);
    }
}
