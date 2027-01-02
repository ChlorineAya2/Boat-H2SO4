package org.mcpel.launcher.h2so4.content;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.instance.Profiles;
import org.mcpel.launcher.h2so4.loader.ActivePack;
import org.mcpel.launcher.h2so4.loader.Loaders;

import java.io.*;
import java.util.*;
import java.util.regex.*;
import java.util.zip.*;
import org.json.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** Offline diagnostics. Read declarations only, never execute code from a mod. */
public final class ModCheck {
    static final String INDEX=".boat-modrinth.json";
    static List<String> keys(JSONObject object){
        List<String> result=new ArrayList<>();
        for(Iterator<String> it=object.keys();it.hasNext();)result.add(it.next());
        return result;
    }
    static JSONObject index(LocalContent c){
        try{
            File f=LocalContent.target(c.game,INDEX);
            if(f.isFile()&&f.length()<=4194304)return new JSONObject(GameStore.read(f));
        }catch(Exception ignored){}
        return new JSONObject();
    }
    static void remember(LocalContent c,Modrinth.Release r){
        try{
            JSONObject all=index(c),deps=new JSONObject();
            for(String id:r.required){
                Modrinth.Project p=r.details.get(id);
                if(!id.equals("?"))deps.put(id,new JSONObject().put("name",p==null?id:p.title)
                    .put("slug",p==null?"":p.slug).put("pin",r.pins.getOrDefault(id,"")));
            }
            JSONObject entry=new JSONObject().put("project",r.project.id).put("version",r.id)
                .put("type",r.owner.type).put("zh",r.zh).put("title",r.project.title)
                .put("size",r.size).put("number",r.number).put("games",r.games)
                .put("tags",r.tags).put("deps",deps);
            // Filename, title and timestamps are not identities. Bind the release to verified bytes.
            for(String key:keys(all))if(!key.matches("[0-9a-f]{128}"))all.remove(key);
            all.put(r.hash.toLowerCase(Locale.ROOT),entry);
            GameStore.save(LocalContent.target(c.game,INDEX),all.toString());
        }catch(Exception ignored){/* Installed files remain usable with embedded metadata alone. */}
    }
    static void forget(LocalContent c,File file){
        try{
            JSONObject all=index(c);
            if(all.length()==0)return;
            String hash=Loaders.digest(file,"SHA-512");
            if(all.remove(hash)!=null)GameStore.save(LocalContent.target(c.game,INDEX),all.toString());
        }catch(Exception ignored){}
    }
    static String clean(String s){return s.toLowerCase(Locale.ROOT).replace('_','-');}
    static final class Need {
        final String name,project,pin,range;
        Need(String name,String project,String pin,String range){
            this.name=name;this.project=project;this.pin=pin;this.range=range;
        }
        String label(){return name+(range.isEmpty()||range.equals("*")?"":" · "+range);}
    }
    public static final class Info {
        public final LocalContent.Entry item;
        final Map<String,String> ids=new LinkedHashMap<>(),requires=new LinkedHashMap<>();
        final Set<String> loaders=new LinkedHashSet<>();
        JSONObject origin;
        public boolean incompatible;
        final Map<String,Need> missing=new LinkedHashMap<>();
        String manifestVersion="";
        Info(LocalContent.Entry e){item=e;e.info=this;}
        void missing(String id,String constraint,JSONObject deps){
            String project="",pin="",name=display(id,deps);
            if(deps!=null)for(String key:keys(deps)){
                JSONObject d=deps.optJSONObject(key);
                if(d==null||!key.matches("[a-zA-Z0-9]{1,32}"))continue;
                if(sameId(id,d.optString("slug",""))){
                    project=key;pin=d.optString("pin","");break;
                }
            }
            missing.put(project.isEmpty()?clean(name):project,new Need(name,project,pin,constraint));
        }
        String game(){
            String spec=requires.getOrDefault("minecraft","");
            if(origin!=null){
                JSONArray games=origin.optJSONArray("games");
                if(games!=null&&games.length()>0){
                    List<String> names=new ArrayList<>();
                    for(int j=0;j<games.length();j++){
                        String v=games.optString(j);
                        if(v.matches("[0-9]+(\\.[0-9]+)+"))names.add(v);
                    }
                    if(names.size()==1)return names.get(0);
                    if(!names.isEmpty()&&(spec.isEmpty()||spec.equals("*"))){
                        names.sort(Loaders::compare);
                        if(names.size()<=3)return String.join(" / ",names);
                        return names.get(names.size()-1)+" … "+names.get(0);
                    }
                    if(names.isEmpty()&&games.length()==1)return games.optString(0);
                }
            }
            return spec.equals("*")?Language.get("mc_any"):spec.isEmpty()?Language.get("version_unknown"):spec;
        }
        String version(){
            String v=ids.getOrDefault(item.meta.modId,"");
            if(v.isEmpty()&&!ids.isEmpty())v=ids.values().iterator().next();
            if(v.isEmpty()||v.contains("${"))v=manifestVersion;
            if(v.isEmpty()&&origin!=null)v=origin.optString("number","");
            return v.isEmpty()||v.contains("${")?Language.get("version_unknown"):v;
        }
        String loader(){
            List<String> labels=new ArrayList<>();
            for(Loaders.Kind kind:Loaders.Kind.values())if(kind.modrinth()!=null&&loaders.contains(kind.modrinth()))labels.add(kind.title);
            return labels.isEmpty()?item.meta.kind:String.join(" / ",labels);
        }
        void need(String id,String range){
            if(id==null||id.isEmpty()||id.length()>128)return;
            requires.put(id,range.length()>180?"*":range);
        }
    }
    public final List<Info> mods=new ArrayList<>();
    final Map<String,String> enabled=new HashMap<>(),platform=new HashMap<>();
    final Set<String> disabled=new HashSet<>(),kinds=new HashSet<>();
    final Map<String,String> projectVersions=new HashMap<>();
    final Set<String> offProjects=new HashSet<>();
    final Map<String,JSONObject> enabledProjects=new HashMap<>();
    final String base;
    public ModCheck(Profiles.Profile p,LocalContent local,List<LocalContent.Entry> items)throws IOException{
        base=p.base;platform.put("minecraft",base);platform.put("java","");
        for(Loaders.Choice part:p.parts){
            String k=part.k.modrinth();if(k==null)continue;
            kinds.add(k);
            if(!k.equals("fabric")&&!k.equals("legacy-fabric")&&!k.equals("quilt"))platform.put(k,part.ver);
            if(k.equals("fabric")||k.equals("legacy-fabric")||k.equals("quilt")){
                platform.put("fabricloader",k.equals("quilt")?"":part.ver);
                if(k.equals("quilt"))platform.put("quilt_loader",part.ver);
            }
            if(k.equals("neoforge")&&base.equals("1.20.1"))platform.put("forge","");
        }
        JSONObject all=index(local);
        Set<Long> recordedSizes=new HashSet<>();
        for(String key:keys(all)){
            JSONObject entry=all.optJSONObject(key);
            if(entry!=null&&key.length()==128)recordedSizes.add(entry.optLong("size"));
        }
        for(LocalContent.Entry e:items){
            LocalContent.check();Info info=new Info(e);mods.add(info);
            
            JSONObject x=null;
            // 先按大小减少不必要的读取，再用文件摘要匹配下载记录。重命名或禁用模组不应丢失来源信息。
            if(recordedSizes.contains(e.file.length()))try{x=all.optJSONObject(Loaders.digest(e.file,"SHA-512"));}
            catch(Exception unavailable){LocalContent.check();}
            if(x!=null&&x.optLong("size")==e.file.length()){
                info.origin=x;
                if(e.disabled)offProjects.add(x.optString("project"));
                else{
                    projectVersions.put(x.optString("project"),x.optString("version"));
                    enabledProjects.put(x.optString("project"),x);
                }
            }
            try(ZipFile z=new ZipFile(e.file)){
                parse(info,z);
                if(info.ids.isEmpty()||info.ids.values().stream().anyMatch(v->v.isEmpty()||v.contains("${"))){
                    byte[] raw=PackMetadata.read(e.file,z,"META-INF/MANIFEST.MF",65536);
                    if(raw!=null){
                        String v=new java.util.jar.Manifest(new ByteArrayInputStream(raw)).getMainAttributes().getValue("Implementation-Version");
                        if(v!=null&&!v.contains("${")&&v.length()<=128){
                            info.manifestVersion=v;
                            for(Map.Entry<String,String> id:info.ids.entrySet())
                                if(id.getValue().isEmpty()||id.getValue().contains("${"))id.setValue(v);
                        }
                    }
                }
            }
            catch(Exception ignored){/* An unknown declaration is not proof of incompatibility. */}
            if(info.ids.isEmpty()&&!e.meta.modId.isEmpty())info.ids.put(e.meta.modId,"");
            for(Map.Entry<String,String> id:info.ids.entrySet()){
                if(e.disabled)disabled.add(id.getKey());
                else enabled.put(id.getKey(),id.getValue());
            }
        }
        enabled.putAll(platform);
        for(Info i:mods)i.item.warning=warning(i);
    }
    public static ModCheck scan(Profiles db,Profiles.Profile p,String player)throws Exception{
        LocalContent c=new LocalContent(db,p,player,true);
        if(p.supportsMods())new ActivePack(db.store.root,p).stageMods(c.game);
        return new ModCheck(p,c,c.list());
    }
    public String problems(){return problems(0);}
    // 复用启动前的扫描结果。只认启用中的 Sodium 本体，不能按中文文件名、展示名或依赖别名判断。
    public boolean hasSodium(){
        for(Info info:mods)if(!info.item.disabled&&"sodium".equals(info.item.meta.modId))return true;
        return false;
    }
    public String problems(int javaLevel){
        StringBuilder out=new StringBuilder();
        for(Info info:mods){
            LocalContent.Entry e=info.item;
            if(e.disabled)continue;
            String warning=e.warning;
            // 启动前只汇总已启用模组的问题。实际 Java 版本已知时再检查其版本约束。
            String java=info.requires.get("java");
            if(javaLevel>0&&java!=null&&!matches(Integer.toString(javaLevel),java))
                warning+=(warning.isEmpty()?"":"\n")+get("check_version")+"Java "+java+" (Java "+javaLevel+")";
            if(warning.isEmpty())continue;
            if(out.length()>12000){out.append("\n…");break;}
            if(out.length()>0)out.append("\n\n");
            out.append(e.meta.label.isEmpty()?e.name:e.meta.label).append("\n").append(warning);
        }
        return out.toString();
    }
    // Only metadata from an enabled mod can satisfy a dependency.
    String state(String project,String slug,String title,String pin){
        if(projectVersions.containsKey(project))
            return pin.isEmpty()||pin.equals(projectVersions.get(project))?"ok":"version";
        if(offProjects.contains(project))return "off";
        // A project slug is not guaranteed to equal a local mod id.
        for(Info i:mods)if(i.origin==null&&!slug.isEmpty())
            for(String id:i.ids.keySet())if(sameId(id,slug))return "unknown";
        return "missing";
    }
    String status(Modrinth.Release r,Modrinth.Project dep){
        String current=state(dep.id,dep.slug,dep.title,r.pins.getOrDefault(dep.id,""));
        JSONObject installed=enabledProjects.get(dep.id);
        if(installed!=null&&(!Modrinth.has(installed.optJSONArray("games"),r.owner.game)||
            !Modrinth.has(installed.optJSONArray("tags"),r.loader)))return "version";
        return current;
    }
    static boolean sameId(String key,String slug){
        return clean(key).equals(clean(slug))||key.equals("fabric")&&slug.equals("fabric-api");
    }
    static String display(String key,JSONObject deps){
        if(deps!=null)for(String id:keys(deps)){
            JSONObject d=deps.optJSONObject(id);
            if(d!=null&&sameId(key,d.optString("slug")))return d.optString("name",key);
        }
        return key.equals("fabric")||key.equals("fabric-api")?"Fabric API":key;
    }
    String warning(Info i){
        Set<String> reasons=new LinkedHashSet<>();
        boolean loaderOk=i.loaders.isEmpty()||!Collections.disjoint(i.loaders,kinds);
        if(i.loaders.contains("fabric")&&(kinds.contains("legacy-fabric")||kinds.contains("quilt")))loaderOk=true;
        if(i.loaders.contains("forge")&&kinds.contains("neoforge")&&!i.loaders.contains("neoforge")&&
           (base.startsWith("1.20.")&&!base.matches("1\\.20\\.[56]")))loaderOk=true;
        JSONObject origin=i.origin;
        if(origin!=null){
            JSONArray tags=origin.optJSONArray("tags");
            if(tags!=null){
                loaderOk=false;
                for(String k:kinds)if(Modrinth.has(tags,k))loaderOk=true;
            }
            if(!Modrinth.has(origin.optJSONArray("games"),base))reasons.add(get("check_game")+base);
        }
        if(!loaderOk)reasons.add(get("check_loader")+i.item.meta.kind);
        // Missing ordinary dependencies generate warnings but do not prove a loader mismatch.
        i.incompatible=!reasons.isEmpty();
        JSONObject declarations=origin==null?null:origin.optJSONObject("deps");
        for(Map.Entry<String,String> req:i.requires.entrySet()){
            String id=req.getKey(),range=req.getValue();
            if(id.equals("java")||id.startsWith("java:")||id.equals("forge")&&kinds.contains("neoforge")&&loaderOk)continue;
            if(!enabled.containsKey(id)){
                if(id.equals("fabricloader")||id.equals("quilt_loader")||id.equals("neoforge")||id.equals("forge")||id.equals("liteloader")){
                    if(loaderOk)reasons.add(get("check_loader")+id);
                    i.incompatible=true;
                    continue;
                }
                if(i.ids.containsKey(id))continue;
                if(!disabled.contains(id))i.missing(id,range,declarations);
                reasons.add(get(disabled.contains(id)?"check_off":"check_missing")+display(id,declarations));
            }else if(!matches(enabled.get(id),range)){
                if(platform.containsKey(id))i.incompatible=true;
                if(id.equals("minecraft")){reasons.remove(get("check_game")+base);reasons.add(get("check_game")+base+" · "+range);}
                else reasons.add(get("check_version")+display(id,declarations)+" "+range);
            }
        }
        JSONObject deps=declarations;
        if(deps!=null)for(String id:keys(deps)){
            JSONObject dep=deps.optJSONObject(id);if(dep==null)continue;
            String name=dep.optString("name",id),slug=dep.optString("slug","");
            String status=state(id,slug,name,dep.optString("pin",""));
            if(status.equals("ok")||status.equals("unknown"))continue;
            boolean duplicate=false;
            for(String key:i.requires.keySet())if(sameId(key,slug)&&(!enabled.containsKey(key)||status.equals("missing")))duplicate=true;
            if(!duplicate&&status.equals("missing")&&id.matches("[a-zA-Z0-9]{1,32}"))
                i.missing.putIfAbsent(id,new Need(name,id,dep.optString("pin",""),""));
            if(!duplicate)reasons.add(get(status.equals("version")?"check_version":status.equals("off")?"check_off":"check_missing")+name);
        }
        return String.join("\n",reasons);
    }
    public static String alternatives(Object value){
        if(value instanceof JSONArray){
            JSONArray array=(JSONArray)value;List<String> out=new ArrayList<>();
            for(int j=0;j<array.length();j++)out.add(array.optString(j));
            return String.join(" || ",out);
        }
        return value instanceof String?(String)value:"*";
    }
    static void provides(Info info,JSONObject mod){
        String id=mod.optString("id",""),version=mod.optString("version","");
        if(!id.isEmpty())info.ids.put(id,version);
        JSONArray aliases=mod.optJSONArray("provides");
        if(aliases!=null)for(int j=0;j<aliases.length();j++){
            JSONObject o=aliases.optJSONObject(j);
            String alias=o==null?aliases.optString(j):o.optString("id");
            if(!alias.isEmpty())info.ids.put(alias,version);
        }
        if(id.equals("fabric-api"))info.ids.put("fabric",version);
        if(id.equals("fabric"))info.ids.put("fabric-api",version);
    }
    static void bundled(Info i,ZipFile z,JSONArray jars)throws IOException{
        if(jars==null)return;
        long budget=16*1024*1024;
        for(int n=0;n<Math.min(jars.length(),192);n++){
            JSONObject entry=jars.optJSONObject(n);
            String path=entry==null?jars.optString(n):entry.optString("file");
            ZipEntry nested=z.getEntry(path);
            if(nested==null||nested.getSize()<0||nested.getSize()>budget)continue;
            budget-=nested.getSize();
            try(ZipInputStream in=new ZipInputStream(z.getInputStream(nested))){
                byte[] buf=new byte[8192];int left=2*1024*1024;
                for(ZipEntry e;left>0&&(e=in.getNextEntry())!=null;){
                    boolean metadata="fabric.mod.json".equals(e.getName());
                    ByteArrayOutputStream data=metadata?new ByteArrayOutputStream():null;
                    for(int count;left>0&&(count=in.read(buf))!=-1;){
                        left-=count;if(metadata)data.write(buf,0,count);
                    }
                    if(metadata){provides(i,new JSONObject(data.toString("UTF-8")));break;}
                }
            }catch(Exception ignored){}
        }
    }
    void parse(Info i,ZipFile z)throws Exception{
        File f=i.item.file;
        // Universal jars may have different required libraries for each platform.
        boolean fabric=z.getEntry("fabric.mod.json")!=null,quilt=z.getEntry("quilt.mod.json")!=null;
        boolean forge=z.getEntry("META-INF/mods.toml")!=null,neo=z.getEntry("META-INF/neoforge.mods.toml")!=null;
        boolean hasLite=z.getEntry("litemod.json")!=null;
        boolean useQuilt=quilt&&kinds.contains("quilt");
        boolean useFabric=fabric&&!useQuilt&&(kinds.contains("fabric")||kinds.contains("legacy-fabric")||kinds.contains("quilt"));
        boolean useForge=forge&&(kinds.contains("forge")||!neo&&kinds.contains("neoforge"));
        boolean useNeo=neo&&kinds.contains("neoforge");
        boolean useLite=hasLite&&kinds.contains("liteloader");
        boolean unknown=!(useQuilt||useFabric||useForge||useNeo||useLite);
        if(fabric&&(unknown||useFabric)){
            i.loaders.add("fabric");
            JSONObject mod=new JSONObject(PackMetadata.text(f,z,"fabric.mod.json"));
            provides(i,mod);
            JSONObject deps=mod.optJSONObject("depends");
            if(deps!=null)for(String key:keys(deps))i.need(key,alternatives(deps.opt(key)));
            bundled(i,z,mod.optJSONArray("jars"));
        }
        if(quilt&&(unknown||useQuilt)){
            i.loaders.add("quilt");
            JSONObject q=new JSONObject(PackMetadata.text(f,z,"quilt.mod.json")).getJSONObject("quilt_loader");
            provides(i,q);
            JSONArray deps=q.optJSONArray("depends");
            if(deps!=null)for(int j=0;j<deps.length();j++){
                JSONObject d=deps.optJSONObject(j);
                if(d!=null&&!d.optBoolean("optional")&&!d.has("unless"))i.need(d.optString("id"),alternatives(d.opt("versions")));
                else if(deps.opt(j) instanceof String)i.need(deps.optString(j),"*");
            }
        }
        if(hasLite&&(unknown||useLite)){
            i.loaders.add("liteloader");
            JSONObject lite=new JSONObject(PackMetadata.text(f,z,"litemod.json"));
            i.need("minecraft",lite.optString("mcversion"));
            i.ids.put(lite.optString("name"),lite.optString("version",""));
            JSONArray deps=lite.optJSONArray("dependsOn");
            if(deps!=null)for(int j=0;j<deps.length();j++)i.need(deps.optString(j),"*");
        }
        for(String type:new String[]{"forge","neoforge"}){
            String path="META-INF/"+(type.equals("forge")?"":"neoforge.")+"mods.toml";
            if(z.getEntry(path)==null||!unknown&&!(type.equals("forge")?useForge:useNeo))continue;
            i.loaders.add(type);
            String toml=PackMetadata.text(f,z,path);
            for(String section:toml.split("(?m)^\\s*\\[\\[")){
                String id=field(section,"modId");
                if(section.startsWith("mods]")&&!id.isEmpty())i.ids.put(id,field(section,"version"));
                if(!section.startsWith("dependencies.")||field(section,"side").equalsIgnoreCase("SERVER"))continue;
                String kind=field(section,"type");
                if(kind.equals("required")||kind.isEmpty()&&!field(section,"mandatory").equalsIgnoreCase("false"))
                    i.need(id,field(section,"versionRange"));
            }
            String jij="META-INF/jarjar/metadata.json";
            if(z.getEntry(jij)!=null){
                JSONArray jars=new JSONObject(PackMetadata.text(f,z,jij)).optJSONArray("jars");
                if(jars!=null)for(int j=0;j<jars.length();j++){
                    JSONObject row=jars.optJSONObject(j);
                    if(row!=null&&row.optJSONObject("identifier")!=null)i.ids.put(row.getJSONObject("identifier").optString("artifact"),"");
                }
            }
        }
        if(i.loaders.isEmpty()&&z.getEntry("mcmod.info")!=null){
            i.loaders.add("forge");
            Object meta=new JSONTokener(PackMetadata.text(f,z,"mcmod.info")).nextValue();
            if(meta instanceof JSONObject&&((JSONObject)meta).has("modList"))meta=((JSONObject)meta).getJSONArray("modList");
            JSONObject o=meta instanceof JSONArray?((JSONArray)meta).getJSONObject(0):(JSONObject)meta;
            if(!o.optString("modid").isEmpty())i.ids.put(o.optString("modid"),o.optString("version",""));
            i.need("minecraft",o.optString("mcversion",""));
            JSONArray deps=o.optJSONArray("requiredMods");
            if(deps!=null)for(int j=0;j<deps.length();j++){
                String[] parts=deps.optString(j).replaceFirst("^required-(?:after|before):","").split("@",2);
                i.need(parts[0],parts.length==2?parts[1]:"*");
            }
        }
    }
    static String field(String s,String key){
        Matcher m=Pattern.compile("(?m)^[ \\t]*"+key+"[ \\t]*=[ \\t]*[\"']?([^\"'#\\r\\n]+)").matcher(s);
        return m.find()?m.group(1).trim():"";
    }
    public static int cmp(String a,String b){
        String[] x=a.split("\\."),y=b.split("\\.");
        for(int j=0;j<Math.max(x.length,y.length);j++){
            int c=Integer.compare(j<x.length?Integer.parseInt(x[j]):0,j<y.length?Integer.parseInt(y[j]):0);
            if(c!=0)return c;
        }
        return 0;
    }
    // Unknown syntax is inconclusive, not evidence that the file is incompatible.
    public static boolean matches(String value,String spec){
        if(value==null||value.isEmpty()||spec==null||spec.isEmpty()||spec.equals("*"))return true;
        if(spec.equals(value))return true;
        String v=value.split("[+-]",2)[0];
        if(!v.matches("\\d+(\\.\\d+)*"))return true;
        try{
            for(String alternative:spec.split("\\|\\||(?<=[\\])]),(?=[\\[(])")){
                String s=alternative.trim().replaceAll("([<>~=^])\\s+","$1");
                if(s.startsWith("[")||s.startsWith("(")){
                    String[] b=s.substring(1,s.length()-1).split(",",-1);
                    if(b.length==1){if(cmp(v,b[0])==0)return true;continue;}
                    int lo=b[0].trim().isEmpty()?1:cmp(v,b[0].trim()),hi=b[1].trim().isEmpty()?-1:cmp(v,b[1].trim());
                    if((lo>0||lo==0&&s.startsWith("["))&&(hi<0||hi==0&&s.endsWith("]")))return true;
                    continue;
                }
                boolean ok=true;
                for(String token:s.split("\\s+")){
                    if(token.equals("*"))continue;
                    Matcher m=Pattern.compile("^(>=|<=|>|<|=|~|\\^)?(\\d+(?:\\.\\d+)*)(\\.[xX*])?(?:[-+].*)?$").matcher(token);
                    if(!m.matches())return true;
                    String target=m.group(2),op=m.group(1);int order=cmp(v,target);
                    if(m.group(3)!=null&&op==null)ok&=v.equals(target)||v.startsWith(target+".");
                    else if(op==null||op.equals("="))ok&=order==0;
                    else if(op.equals(">"))ok&=order>0;
                    else if(op.equals("<"))ok&=order<0;
                    else if(op.equals(">="))ok&=order>=0;
                    else if(op.equals("<="))ok&=order<=0;
                    else{
                        String[] nums=target.split("\\.");int last=0;
                        if(op.equals("~"))last=Math.min(1,nums.length-1);
                        else while(last+1<nums.length&&nums[last].equals("0"))last++;
                        String prefix=String.join(".",Arrays.copyOf(nums,last+1));
                        ok&=order>=0&&(v.equals(prefix)||v.startsWith(prefix+"."));
                    }
                }
                if(ok)return true;
            }
            return false;
        }catch(RuntimeException unknown){return true;}
    }
}
