package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.util.*;
import java.util.zip.*;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** 读取全部条目并按实际解压量限流。ZipFile 能打开中央目录，并不表示后面的资源或区块完好。 */
final class ArchiveCheck {
    final byte[] buffer=new byte[65536];
    final long limit;
    final int entries;
    long total;
    ArchiveCheck(boolean world){
        limit=(world?64L:4L)<<30;
        entries=world?1000000:100000;
    }
    IOException limit(){return new IOException(get(limit==(4L<<30)?"local_limit":"world_limit"));}
    static String path(ZipEntry e)throws IOException{
        String name=e.getName();
        if(e.isDirectory())name=name.substring(0,name.length()-1);
        String[] parts=name.split("/",-1);
        if(parts.length>64||name.length()>4096)throw LocalContent.invalid();
        for(String part:parts)LocalContent.segment(part);
        return name;
    }
    void copy(InputStream in,OutputStream out,ZipEntry entry)throws IOException{
        CRC32 crc=entry==null?null:new CRC32();
        long size=0;
        for(int n;(n=in.read(buffer))!=-1;){
            LocalContent.check();
            if((total+=n)>limit)throw limit();
            size+=n;
            if(crc!=null)crc.update(buffer,0,n);
            if(out!=null)out.write(buffer,0,n);
        }
        if(entry!=null&&(entry.getSize()!=size||crc.getValue()!=entry.getCrc()))
            throw new IOException(get("archive_invalid"));
    }
    void verify(ZipFile zip)throws IOException{
        if(zip.size()>entries)throw limit();
        Set<String> seen=new HashSet<>();
        for(Enumeration<? extends ZipEntry> it=zip.entries();it.hasMoreElements();){
            LocalContent.check();
            ZipEntry e=it.nextElement();
            if(!seen.add(path(e))||e.isDirectory()&&e.getSize()!=0)throw new IOException(get("archive_invalid"));
            try(InputStream in=zip.getInputStream(e)){copy(in,null,e);}
        }
    }
    static void resource(File file)throws IOException{
        try(ZipFile z=new ZipFile(file)){new ArchiveCheck(false).verify(z);}
        catch(ZipException|EOFException bad){throw new IOException(get("archive_invalid"),bad);}
    }
}
