package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.game.VersionSpec;


/** Persist only departures from a version's recommended settings. */
public final class InstanceRuntime {
    interface Storage {
        String get(String key);
        void put(String key,String value);
    }
    final VersionSpec spec;
    public final int java,renderer;
    final boolean customJava,customRenderer;
    final String rendererName;
    private InstanceRuntime(VersionSpec spec,int jdk,String driver){
        this.spec=spec;
        // 先校验保存的 Java，再按有效 Java 验证渲染器。切换版本后不再兼容的选项回退到推荐值。
        java=spec.supports(jdk,spec.renderer)?jdk:spec.java;
        int chosen=spec.renderer;
        for(int i=0;i<VersionSpec.RENDER.length;i++){
            if(VersionSpec.RENDER[i].equals(driver)&&spec.supports(java,i))chosen=i;
        }
        renderer=chosen;
        customJava=java!=spec.java;customRenderer=renderer!=spec.renderer;
        rendererName=spec.sdl?"SDL3 / Vulkan":VersionSpec.RENDER[renderer];
    }
    static String note(boolean changed){return changed?Language.get("msg_modified"):Language.get("msg_default");}
    static String runtimeNote(boolean changed){return Language.get(changed?"msg_modified":"msg_recommended_277");}
    public String label(boolean javaPicker){
        return (javaPicker?"Java "+java:rendererName)+Language.get("msg_separator_251")+
            runtimeNote(javaPicker?customJava:customRenderer)+Language.get("msg_separator");
    }
    public String description(){
        return label(true)+" · "+label(false);
    }
    private static String key(String id){return "runtime.v1."+id;}
    static InstanceRuntime read(Storage db,VersionSpec spec){
        String saved=db.get(key(spec.id));
        int jdk=0;String driver="";
        if(saved!=null){
            String[] fields=saved.split("/",-1);
            if(fields.length==2){
                try{jdk=Integer.parseInt(fields[0]);}catch(NumberFormatException ignored){}
                driver=fields[1];
            }
        }
        return new InstanceRuntime(spec,jdk,driver);
    }
    static void initialize(Storage db,String id){db.put(key(id),null);}
    public static void migrate(Storage db,VersionSpec spec,int oldJavaIndex,int oldRenderIndex){
        if(spec==null||db.get(key(spec.id))!=null)return;
        int j=VersionSpec.bounded(oldJavaIndex,VersionSpec.JAVA.length,0);
        int r=VersionSpec.bounded(oldRenderIndex,VersionSpec.RENDER.length+1,0);
        new InstanceRuntime(spec,VersionSpec.JAVA[j],r==0?"":VersionSpec.RENDER[r-1]).save(db);
    }
    void choose(Storage db,int jdk,int driver){
        if(!spec.supports(jdk,driver))throw new IllegalArgumentException(Language.get("msg_unsupported_runtime_combination"));
        new InstanceRuntime(spec,jdk,VersionSpec.RENDER[driver]).save(db);
    }
    private void save(Storage db){
        String value=(customJava?java:0)+"/"+(customRenderer?rendererName:"");
        db.put(key(spec.id),customJava||customRenderer?value:null);
    }
}
