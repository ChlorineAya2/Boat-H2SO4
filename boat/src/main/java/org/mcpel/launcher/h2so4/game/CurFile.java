package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.*;
import java.util.*;

/** Static Windows cursor directory. Each entry has its own pixel dimensions and hotspot. */
final class CurFile {
    static final int LIMIT=8*1024*1024;
    static final int BASE=64;
    // The built-in arrow spans 26.6 units plus a 2.3-unit outline on the 600-high overlay.
    static final float ARROW_SPAN=28.9f;
    static float ratio(int side){return Math.max(BASE,side)/(float)BASE;}
    static int rank(int width,int height){
        int side=Math.max(width,height);
        // Prefer the highest-detail 100% image. Only go larger if there is no such entry.
        return (side<=BASE?BASE-side:side)*512+Math.abs(width-height);
    }
    static float drawScale(int w,int h,int[] argb){
        // Ignore transparent padding and faint shadows. Use relative alpha for translucent cursors.
        int peak=0;
        for(int pixel:argb)peak=Math.max(peak,pixel>>>24);
        if(peak==0)return 0;
        int left=w,right=-1,top=h,bottom=-1;
        for(int i=0;i<argb.length;i++){
            if((argb[i]>>>24)*2<peak)continue;
            int x=i%w,y=i/w;
            left=Math.min(left,x);right=Math.max(right,x);
            top=Math.min(top,y);bottom=Math.max(bottom,y);
        }
        // 以光标可见部分计算缩放，避免透明留白让指针显得过小。64 像素及以下按基准大小显示。
        return ARROW_SPAN*ratio(Math.max(w,h))/Math.max(right-left+1,bottom-top+1);
    }
    static final class Frame {
        final int w,h,x,y,offset,length;
        int[] pixels;
        int depth;
        Frame(ByteBuffer b,int at)throws IOException{
            w=1+((b.get(at)-1)&255);h=1+((b.get(at+1)-1)&255);
            x=b.getShort(at+4)&65535;y=b.getShort(at+6)&65535;
            length=b.getInt(at+8);offset=b.getInt(at+12);
            check(x<w&&y<h&&length>=24&&offset>=0&&offset<=b.limit()-length);
        }
        String size(){return w+" × "+h;}
        int rank(){return CurFile.rank(w,h);}
        String percent(){return Math.round(100*ratio(Math.max(w,h)))+"%";}
        String displaySize(){return size()+" px · "+percent();}
        void decode(ByteBuffer data)throws IOException{
            ByteBuffer b=ByteBuffer.wrap(data.array(),offset,length).slice().order(ByteOrder.LITTLE_ENDIAN);
            if(b.getLong(0)==0x0a1a0a0d474e5089L){
                b.order(ByteOrder.BIG_ENDIAN);
                check(b.getInt(8)==13&&b.getInt(12)==0x49484452&&b.getInt(16)==w&&b.getInt(20)==h);
                depth=32;return; // BitmapFactory decodes only these bounded PNG entries.
            }
            int header=b.getInt(0);
            check(header>=40&&header<=length&&b.getInt(4)==w&&b.getInt(8)==h*2
                &&b.getShort(12)==1&&b.getInt(16)==0);
            depth=b.getShort(14);
            check(depth==1||depth==4||depth==8||depth==16||depth==24||depth==32);
            int count=b.getInt(32);
            if(count==0&&depth<=8)count=1<<depth;
            check(count>=0&&count<=256);
            int base=header+4*count,stride=((w*depth+31)/32)*4;
            int mask=base+stride*h,maskStride=((w+31)/32)*4;
            check(mask<=length);
            pixels=new int[w*h];
            boolean alpha=false;
            for(int row=0;row<h;row++)for(int col=0;col<w;col++){
                int at=base+row*stride+col*depth/8;
                int c;
                if(depth<=8){
                    int index=(b.get(at) >>> (8-depth-col*depth%8))&((1<<depth)-1);
                    check(index<count);c=b.getInt(header+index*4)&0xffffff;
                }else if(depth==16){
                    int n=b.getShort(at)&65535;
                    c=(((n>>10)&31)*255/31<<16)|(((n>>5)&31)*255/31<<8)|(n&31)*255/31;
                }else if(depth==24)c=(b.get(at)&255)|((b.get(at+1)&255)<<8)|((b.get(at+2)&255)<<16);
                else{c=b.getInt(at);alpha|=(c>>>24)!=0;}
                pixels[(h-row-1)*w+col]=c;
            }
            if(!alpha){
                check(mask+maskStride*h<=length);
                for(int row=0;row<h;row++)for(int col=0;col<w;col++){
                    int i=(h-row-1)*w+col;
                    boolean transparent=(b.get(mask+row*maskStride+col/8)&(128>>(col%8)))!=0;
                    pixels[i]=transparent?0:pixels[i]|0xff000000;
                }
            }
        }
    }
    static byte[] read(InputStream in)throws IOException{
        if(in==null)throw new IOException("Unreadable cursor");
        ByteArrayOutputStream bytes=new ByteArrayOutputStream();byte[] part=new byte[8192];
        for(int n;(n=in.read(part))!=-1;){
            check(n>0&&bytes.size()+n<=LIMIT);bytes.write(part,0,n);
        }
        return bytes.toByteArray();
    }
    private static void check(boolean ok)throws IOException{if(!ok)throw new IOException("Invalid CUR");}
    static List<Frame> parse(byte[] bytes)throws IOException{
        check(bytes.length>=22&&bytes.length<=LIMIT);
        ByteBuffer b=ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        int count=b.getShort(4)&65535;
        check(b.getInt(0)==0x00020000&&count>0&&count<=256&&6+count*16<=bytes.length);
        Map<Integer,Frame> unique=new TreeMap<>();int total=0;
        for(int i=0;i<count;i++){
            Frame f=new Frame(b,6+16*i);
            check(f.offset>=6+16*count);
            total+=f.w*f.h;check(total<=1024*1024);
            try{f.decode(b);}catch(IOException unsupported){continue;}
            int key=f.w*512+f.h;
            Frame old=unique.get(key);
            if(old==null||old.depth<f.depth)unique.put(key,f);
        }
        check(!unique.isEmpty());return new ArrayList<>(unique.values());
    }
}
