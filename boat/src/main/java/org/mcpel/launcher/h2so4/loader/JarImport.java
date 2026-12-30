package org.mcpel.launcher.h2so4.loader;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;

import java.io.*;
import java.util.*;
import java.nio.file.*;
import java.util.regex.*;
import java.util.jar.*;
import java.util.zip.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.*;
import static org.mcpel.launcher.h2so4.loader.Loaders.Kind.*;

/** Identify without executing any code from a document URI. */
final class JarImport {
    final Kind kind;final String mc,version;
    JarImport(Kind k,String base,String v){kind=k;mc=base;version=v;}
    static JarImport identify(File jar)throws Exception{
        try(JarFile z=new JarFile(jar,false)){
            if(z.getEntry("install_profile.json")!=null){
                JSONObject p=ModPack.json(z,"install_profile.json"),old=p.optJSONObject("install");
                if(old!=null)return new JarImport(FORGE,old.getString("minecraft"),old.getString("path").split(":")[2].substring(old.getString("minecraft").length()+1));
                String base=p.getString("minecraft"),s=p.getString("version");
                if(s.startsWith("neoforge-"))return new JarImport(NEO,base,s.substring(9));
                boolean neo=p.toString().contains("net.neoforged:");
                return new JarImport(neo?NEO:FORGE,base,s.replaceFirst("^"+Pattern.quote(base)+"-(?:neo)?forge-?",""));
            }
            if(z.getEntry("optifine/OptiFineTweaker.class")!=null||z.getEntry("optifine/Installer.class")!=null){
                for(String path:new String[]{"Config.class","net/optifine/Config.class","notch/net/optifine/Config.class","srg/net/optifine/Config.class"}){
                    ZipEntry entry=z.getEntry(path);if(entry==null)continue;
                    ByteArrayOutputStream bytes=new ByteArrayOutputStream();
                    try(InputStream in=z.getInputStream(entry)){copy(in,bytes,4194304,()->false);}
                    Matcher m=Pattern.compile("OptiFine_([\\w.]+?)_(HD_[\\w.]+)").matcher(bytes.toString("ISO-8859-1"));
                    if(m.find())return new JarImport(OPTI,m.group(1),m.group(2));
                }
            }
            if(z.getEntry("quilt.mod.json")!=null){
                JSONObject q=ModPack.json(z,"quilt.mod.json").getJSONObject("quilt_loader");
                if("quilt_loader".equals(q.optString("id")))return new JarImport(QUILT,"",q.getString("version"));
            }
            if(z.getEntry("fabric.mod.json")!=null){
                JSONObject m=ModPack.json(z,"fabric.mod.json");
                if("fabricloader".equals(m.optString("id")))return new JarImport(FABRIC,"",m.getString("version"));
                if("fabric-api".equals(m.optString("id"))||"fabric".equals(m.optString("id")))return new JarImport(API,"",m.getString("version"));
            }
            if(z.getEntry("com/mumfrey/liteloader/launch/LiteLoaderTweaker.class")!=null)return new JarImport(LITE,"","");
            Manifest manifest=z.getManifest();String main=manifest==null?"":String.valueOf(manifest.getMainAttributes().getValue("Main-Class"));
            if(main.startsWith("net.fabricmc.installer."))return new JarImport(FABRIC,"","installer");
            if(main.startsWith("org.quiltmc.installer."))return new JarImport(QUILT,"","installer");
            if(main.toLowerCase(Locale.ROOT).contains("labymod"))return new JarImport(LABY,"","installer");
            for(Enumeration<JarEntry> it=z.entries();it.hasMoreElements();)if(it.nextElement().getName().startsWith("net/labymod/"))return new JarImport(LABY,"","");
        }
        throw new IOException(Language.get("msg_unrecognized_jar_select_a_supported_loader_or"));
    }
    static boolean verified(Choice c,File input,Loaders net,java.util.function.BooleanSupplier stop)throws Exception{
        if(!c.hash.isEmpty()&&c.hash.length()>=40)return matches(input,c.hash);
        if(c.k==FORGE||c.k==NEO||c.k==FABRIC||c.k==LEGACY||c.k==QUILT){
            try{
                String hash=net.data(c.url+".sha1",stop).trim().split("\\s+")[0];
                if(hash.matches("(?i)[a-f0-9]{40}"))return matches(input,hash);
            }catch(IOException ignored){GameStore.check(stop);}
        }
        return digest(input,"SHA-256").equals(digest(net.download(c.url,c.hash,stop),"SHA-256"));
    }
}
