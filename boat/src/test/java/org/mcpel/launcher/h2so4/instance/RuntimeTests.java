package org.mcpel.launcher.h2so4.instance;

import org.mcpel.launcher.h2so4.game.VersionSpec;

import java.util.*;
import static org.mcpel.launcher.h2so4.instance.InstanceRuntime.*;
public final class RuntimeTests {
    static class DB implements Storage {
        final Map<String,String> saved=new HashMap<>();
        public String get(String k){return saved.get(k);}
        public void put(String k,String v){if(v==null)saved.remove(k);else saved.put(k,v);}
    }
    static int count;
    static void expect(boolean b){if(!b)throw new AssertionError("case "+(count+1));count++;}
    static void defaults(InstanceRuntime rt){
        expect(rt.java==rt.spec.java&&rt.renderer==rt.spec.renderer);
        expect(!rt.customJava&&!rt.customRenderer);
        expect(rt.description().contains("（默认）")&&!rt.description().contains("修改过"));
    }
    public static void main(String[] args){
        DB db=new DB();
        for(VersionSpec spec:VersionSpec.ALL){
            defaults(read(db,spec));
            for(int jdk:VersionSpec.JAVA)for(int driver=-1;driver<=3;driver++){
                InstanceRuntime old=read(db,spec);
                boolean ok=spec.supports(jdk,driver);
                try{
                    old.choose(db,jdk,driver);expect(ok);
                    InstanceRuntime now=read(db,spec);
                    expect(now.java==jdk&&now.renderer==driver);
                    expect(now.customJava==(jdk!=spec.java)&&now.customRenderer==(driver!=spec.renderer));
                    expect(now.description().contains("修改过")==(now.customJava||now.customRenderer));
                }catch(IllegalArgumentException e){
                    expect(!ok);expect(read(db,spec).description().equals(old.description()));
                }
            }
            initialize(db,spec.id);defaults(read(db,spec));
        }
        VersionSpec first=VersionSpec.ALL[6],second=VersionSpec.ALL[7];
        migrate(db,first,3,2);
        expect(read(db,first).java==21&&read(db,first).renderer==1);
        defaults(read(db,second));
        read(db,second).choose(db,25,2);
        DB restart=new DB();restart.saved.putAll(db.saved);
        expect(read(restart,first).description().equals("Java 21（修改过） · LTW（修改过）"));
        expect(read(restart,second).description().equals("Java 25（修改过） · MobileGlues（修改过）"));
        read(restart,first).choose(restart,17,1);
        expect(read(restart,first).description().equals("Java 17（默认） · LTW（修改过）"));
        read(restart,first).choose(restart,17,0);
        defaults(read(restart,first));expect(restart.saved.size()==1);
        expect(read(restart,second).renderer==2);
        VersionSpec added=new VersionSpec("1.20","5",17,3463,0,"",false,"client-1.12.xml",false,true,true,true,false,"release");
        defaults(read(restart,added));
        read(restart,added).choose(restart,21,1);
        initialize(restart,added.id);defaults(read(restart,added));
        restart.saved.replaceAll((k,v)->"8/Unknown");defaults(read(restart,second));
        migrate(restart,VersionSpec.ALL[12],1,2);defaults(read(restart,VersionSpec.ALL[12]));
        expect(read(restart,VersionSpec.ALL[12]).description().contains("SDL3 / Vulkan"));
        System.out.println("PASS runtime checks="+count);
    }
}
