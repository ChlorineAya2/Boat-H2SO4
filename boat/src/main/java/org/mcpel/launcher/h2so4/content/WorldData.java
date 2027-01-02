package org.mcpel.launcher.h2so4.content;

import java.io.*;
import java.nio.file.*;
import java.util.zip.GZIPInputStream;
import static org.mcpel.launcher.h2so4.app.Language.get;

/** 流式校验 Java 版 level.dat 的完整 NBT 结构。只保留列表需要的字段，不根据外部数组长度分配内存。 */
final class WorldData {
    String name="",version="";
    long played;
    private boolean data,world;
    private int nodes;
    private final byte[] scratch=new byte[8192];
    private final DataInputStream in;
    private WorldData(DataInputStream in){this.in=in;}
    static IOException bad(){return new IOException(get("world_invalid"));}
    static WorldData read(File dir)throws IOException{
        File f=LocalContent.target(dir,"level.dat");
        if(!Files.isRegularFile(f.toPath(),LinkOption.NOFOLLOW_LINKS))throw bad();
        return read(Files.newInputStream(f.toPath()));
    }
    static WorldData read(InputStream source)throws IOException{
        try(InputStream raw=source;DataInputStream in=new DataInputStream(new BufferedInputStream(
            new FilterInputStream(new GZIPInputStream(raw,8192)){
                int left=64<<20;
                @Override public int read(byte[] b,int off,int n)throws IOException{
                    LocalContent.check();
                    int size=super.read(b,off,n);
                    if(size>0&&(left-=size)<0)throw bad();
                    return size;
                }
            },32768))){
            WorldData result=new WorldData(in);
            if(in.readUnsignedByte()!=10)throw bad();
            in.readUTF();
            result.compound(0,1);
            if(!result.data||!result.world||in.read()!=-1)throw bad();
            return result;
        }catch(InterruptedIOException stop){throw stop;}
        catch(IOException error){throw bad();}
    }
    private static String label(String s){return s.length()>256?"":s.replaceAll("\\p{Cntrl}"," ").trim();}
    // 仅识别根节点下的 Data 及其 Version，避免读取模组嵌套的同名字段。
    private void compound(int depth,int scope)throws IOException{
        if(depth>128)throw bad();
        for(int tag;(tag=in.readUnsignedByte())!=0;){
            if(++nodes>2000000)throw bad();
            String key=in.readUTF();
            if(scope==1&&key.equals("Data")){
                if(tag!=10||data)throw bad();
                data=true;compound(depth+1,2);
            }else if(scope==2&&key.equals("LevelName")&&tag==8){
                name=label(in.readUTF());world=true;
            }else if(scope==2&&key.equals("LastPlayed")&&tag==4)played=in.readLong();
            else if(scope==2&&key.equals("Version")&&tag==10)compound(depth+1,3);
            else if(scope==3&&key.equals("Name")&&tag==8)version=label(in.readUTF());
            else{
                if(scope==2&&(key.equals("RandomSeed")&&tag==4||key.equals("WorldGenSettings")&&tag==10))world=true;
                payload(tag,depth+1);
            }
        }
    }
    private void payload(int tag,int depth)throws IOException{
        if(depth>128)throw bad();
        switch(tag){
        case 1:in.readByte();break;
        case 2:in.readShort();break;
        case 3:case 5:in.readInt();break;
        case 4:case 6:in.readLong();break;
        case 8:in.readUTF();break;
        case 9:
            int type=in.readUnsignedByte(),count=in.readInt();
            if(count<0||type>12||type==0&&count!=0||count>2000000-nodes)throw bad();
            nodes+=count;
            for(int i=0;i<count;i++)payload(type,depth+1);
            break;
        case 10:compound(depth,0);break;
        case 7:case 11:case 12:
            long bytes=(long)in.readInt()*(tag==7?1:tag==11?4:8);
            if(bytes<0||bytes>64L<<20)throw bad();
            while(bytes>0){
                int n=(int)Math.min(scratch.length,bytes);
                in.readFully(scratch,0,n);
                bytes-=n;
            }
            break;
        default:throw bad();
        }
    }
}
