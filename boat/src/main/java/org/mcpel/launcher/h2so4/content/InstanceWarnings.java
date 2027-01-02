package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.Loaders;
import java.io.*;
import java.util.*;

/** 首页非阻断警告统一在这里汇总。后续检查各追加一条消息，共用一个图标和可滚动弹窗。 */
public final class InstanceWarnings {
    public final List<String> messages;
    public final boolean hasOptimizationMods;
    private InstanceWarnings(List<String> messages,boolean hasOptimizationMods){
        this.messages=Collections.unmodifiableList(messages);
        this.hasOptimizationMods=hasOptimizationMods;
    }
    public static InstanceWarnings collect(File game,Profiles.Profile profile)throws IOException{
        List<String> warnings=new ArrayList<>();
        List<String> mods=optimizations(game,profile);
        if(!mods.isEmpty()){
            String separator=Language.get("ui_language14").startsWith("zh")?"、":", ";
            warnings.add(String.format(Locale.ROOT,Language.get("optimization_warning"),String.join(separator,mods)));
        }
        return new InstanceWarnings(warnings,!mods.isEmpty());
    }

    // 使用包内 ID，避免中文文件名、相似名称或自定义标题导致误报。未识别的 ID 保持安静。
    private static final Map<String,String> known=new LinkedHashMap<>();
    static {
        known.put("sodium","Sodium");
        known.put("optifine","OptiFine");
        known.put("lithium","Lithium");
        known.put("embeddium","Embeddium");
        known.put("rubidium","Rubidium");
        known.put("sodium-extra","Sodium Extra");
        known.put("vulkanmod","VulkanMod");
        known.put("immediatelyfast","ImmediatelyFast");
        known.put("entityculling","Entity Culling");
        known.put("moreculling","More Culling");
        known.put("modernfix","ModernFix");
        known.put("ferritecore","FerriteCore");
        known.put("starlight","Starlight");
        known.put("phosphor","Phosphor");
        known.put("c2me","C2ME");
        known.put("canary","Canary");
        known.put("noisium","Noisium");
        known.put("krypton","Krypton");
        known.put("dynamic_fps","Dynamic FPS");
        known.put("memoryleakfix","Memory Leak Fix");
        known.put("betterfps","BetterFps");
        known.put("foamfix","FoamFix");
        known.put("neodymium","Neodymium");
    }
    static List<String> optimizations(File game,Profiles.Profile profile)throws IOException{
        Set<String> ids=new HashSet<>();
        // 独立 OptiFine 从加载器配置识别。与 Forge 共存时按 mods 中实际启用的文件判断。
        boolean forge=false,optifine=false;
        for(Loaders.Choice part:profile.parts){
            if(part.k==Loaders.Kind.FORGE)forge=true;
            if(part.k==Loaders.Kind.OPTI)optifine=true;
        }
        if(optifine&&!forge&&!profile.pack.isEmpty())ids.add("optifine");
        if(profile.supportsMods()){
            File dir=LocalContent.directory(game,"mods");
            File[] jars=dir.listFiles((folder,name)->!name.startsWith(".")&&name.toLowerCase(Locale.ROOT).endsWith(".jar"));
            if(jars!=null)for(File jar:jars){
                LocalContent.check();
                PackMetadata meta=PackMetadata.inspect(jar,true);
                if(meta==null)continue;
                ids.add(meta.kind.equals("OptiFine")?"optifine":meta.modId.toLowerCase(Locale.ROOT));
            }
        }
        List<String> names=new ArrayList<>();
        for(Map.Entry<String,String> entry:known.entrySet())if(ids.contains(entry.getKey()))names.add(entry.getValue());
        return names;
    }
}
