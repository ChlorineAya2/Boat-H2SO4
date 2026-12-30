package org.mcpel.launcher.h2so4.runtime;

import org.mcpel.launcher.h2so4.download.VerifiedFiles;
import org.mcpel.launcher.h2so4.loader.ModPack;

import java.io.*;
import java.nio.file.*;
import org.json.*;
import java.util.zip.*;
public class RemoteTest14{
 public static void main(String[] a)throws Exception{
  JSONObject index=new JSONObject(Files.readString(Path.of("components.json")));
  try(ZipFile apk=new ZipFile("Boat_H2SO4.apk");ZipFile seeds=new ZipFile(a.length>0?a[0]:"verify-seeds.zip")){
   for(String key:new String[]{"graphics","java17","java21","java25"}){
    File root=Files.createTempDirectory("depot14").toFile();
    try{
     RemoteFiles f=new RemoteFiles(index,n->{
      ZipFile z=n.startsWith("seeds/")?seeds:apk;
      return z.getInputStream(z.getEntry("assets/"+n));
     },(k,url,digest)->{
      File file=new File(k.equals("fcl")?"fcl.apk":"pj.apk");
      if(!VerifiedFiles.valid(file,digest))throw new IOException("upstream hash");
      return file;
     },VerifiedFiles.ACTIVE);
     f.install(root,key,index.getJSONObject("packages").getJSONObject(key));
     VerifiedFiles.runtime(root,apk.getInputStream(apk.getEntry("assets/"+key+".sha256")),()->{throw new IOException("incomplete");});
     System.out.println("PASS "+key);
    }finally{ModPack.remove(root);}
   }
  }
 }
}
