package org.mcpel.launcher.h2so4.runtime;

import org.mcpel.launcher.h2so4.app.Language;
import org.mcpel.launcher.h2so4.download.GameStore;
import org.mcpel.launcher.h2so4.download.VerifiedFiles;

import java.io.*;
import java.util.*;
import java.util.function.BooleanSupplier;
import java.util.zip.*;
import org.json.*;
import org.tukaani.xz.XZInputStream;

/** Read selected components from pinned upstream archives. No APK is installed. */
final class RemoteFiles {
    interface Fetch {File fetch(String key,String url,String digest)throws Exception;}
    final Map<String,ZipFile> opened=new HashMap<>();
    final GameStore.Assets assets;
    final JSONObject sources;
    final Fetch fetch;
    final BooleanSupplier stop;
    RemoteFiles(JSONObject index,GameStore.Assets assets,Fetch fetch,BooleanSupplier stop)throws Exception{
        this.assets=assets;this.sources=index.getJSONObject("upstream");this.fetch=fetch;this.stop=stop;
    }
    InputStream open(JSONArray pair)throws Exception{
        GameStore.check(stop);
        String key=pair.getString(0),path=pair.getString(1);
        if(key.equals("app"))return assets.open(path);
        ZipFile z=opened.get(key);
        if(z==null){
            JSONObject item=sources.getJSONObject(key);
            z=new ZipFile(fetch.fetch(key,item.getString("url"),item.getString("sha256")));
            opened.put(key,z);
        }
        ZipEntry e=z.getEntry(path);
        if(e==null)throw new IOException(path);
        return z.getInputStream(e);
    }
    void install(File root,String name,JSONObject recipe)throws Exception{
        Map<String,String> want=new LinkedHashMap<>();
        try(BufferedReader in=new BufferedReader(new InputStreamReader(assets.open(name+".sha256"),"UTF-8"))){
            for(String line;(line=in.readLine())!=null;){
                String[] r=line.split("\t");
                if(!VerifiedFiles.valid(VerifiedFiles.child(root,r[0]),r[1]))want.put(r[0],r[1]);
            }
        }
        try{
            JSONObject entries=recipe.getJSONObject("files");
            for(Iterator<String> keys=entries.keys();keys.hasNext();){
                String key=keys.next(),hash=want.remove(key);
                if(hash!=null)try(InputStream in=open(entries.getJSONArray(key))){
                    VerifiedFiles.install(in,VerifiedFiles.child(root,key),hash,stop);
                }
            }
            JSONArray tar=recipe.getJSONArray("tar");
            for(int i=0;i<tar.length()&&!want.isEmpty();i++){
                try(InputStream file=open(tar.getJSONArray(i));XZInputStream xz=new XZInputStream(new BufferedInputStream(file),131072)){
                    unpack(xz,root,want);
                }
            }
            if(!want.isEmpty())throw new IOException(Language.get("msg_missing_java_component")+want.keySet().iterator().next());
        }finally{for(ZipFile z:opened.values())z.close();}
    }
    static String field(byte[] b,int off,int max)throws IOException{
        int n=0;while(n<max&&b[off+n]!=0)n++;return new String(b,off,n,"UTF-8");
    }
    void unpack(InputStream source,File root,Map<String,String> want)throws Exception{
        DataInputStream in=new DataInputStream(source);
        byte[] h=new byte[512],buffer=new byte[65536];
        while(!want.isEmpty()){
            GameStore.check(stop);
            in.readFully(h);
            if(h[0]==0)return;
            String key="jre/"+field(h,0,100).replaceFirst("^\\./","");
            long size=Long.parseLong(field(h,124,12).trim(),8);
            if(size<0||size>536870912)throw new IOException("tar");
            long skip=(512-size%512)%512;
            String hash=want.get(key);
            if(hash!=null&&(h[156]=='0'||h[156]==0)){
                InputStream block=new InputStream(){
                    long left=size;
                    public int read()throws IOException{throw new UnsupportedOperationException();}
                    public int read(byte[] b,int off,int n)throws IOException{
                        if(left==0)return -1;
                        int count=(int)Math.min(n,left);
                        in.readFully(b,off,count);left-=count;return count;
                    }
                };
                VerifiedFiles.install(block,VerifiedFiles.child(root,key),hash,stop);
                want.remove(key);
            }else skip+=size;
            while(skip>0){int n=(int)Math.min(skip,buffer.length);in.readFully(buffer,0,n);skip-=n;}
        }
    }
}
