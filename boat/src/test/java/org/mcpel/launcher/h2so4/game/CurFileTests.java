package org.mcpel.launcher.h2so4.game;

import java.io.*;
import java.nio.*;
import java.nio.file.*;
import java.util.*;
import static org.mcpel.launcher.h2so4.game.TouchTests.eq;

public final class CurFileTests {
    static byte[] sample(int bits){
        int palette=bits<=8?1<<bits:0;
        int base=22+40+4*palette;
        int stride=4*((2*bits+31)/32);
        ByteBuffer b=ByteBuffer.allocate(base+stride*2+8).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(0,0x20000).putShort(4,(short)1);
        b.put(6,(byte)2).put(7,(byte)2).putShort(10,(short)1);
        b.putInt(14,b.capacity()-22).putInt(18,22);
        b.putInt(22,40).putInt(26,2).putInt(30,4).putShort(34,(short)1).putShort(36,(short)bits);
        if(palette>0){b.putInt(66,0xff0000);b.put(base+stride,(byte)(1<<(8-bits)));}
        else if(bits==16)b.putShort(base+stride,(short)0x7c00);
        else b.putInt(base+stride,0x00ff0000);
        b.put(base+stride*2,(byte)128);
        return b.array();
    }
    static void reject(byte[] bytes)throws Exception{
        try{CurFile.parse(bytes);throw new AssertionError("Accepted invalid cursor");}catch(IOException expected){}
    }
    static void sizing(){
        eq(true,CurFile.rank(64,64)<CurFile.rank(48,48));
        eq(true,CurFile.rank(64,64)<CurFile.rank(64,48));
        eq(true,CurFile.rank(48,48)<CurFile.rank(32,32));
        eq(true,CurFile.rank(32,32)<CurFile.rank(96,96));
        eq(true,CurFile.rank(96,96)<CurFile.rank(128,128));
        eq(0f,CurFile.drawScale(32,32,new int[32*32]));
        for(int side:new int[]{16,32,48,64,96,128,256}){
            int[] argb=new int[side*side];
            Arrays.fill(argb,0x13000000);
            int span=side/2;
            for(int n=0;n<span;n++)argb[(n+4)*side+4]=0xa0ffffff;
            float factor=CurFile.drawScale(side,side,argb);
            float ratio=side<=64?1:side/64f;
            eq(ratio,CurFile.ratio(side));
            for(float height:new float[]{720,1080,1440}){
                float expected=CurFile.ARROW_SPAN*height/600f*ratio;
                eq(true,Math.abs(expected-span*factor*height/600f)<.001f);
            }
        }
    }
    public static void main(String[] args)throws Exception{
        sizing();
        for(int depth:new int[]{1,4,8,16,24,32}){
            byte[] b=sample(depth);
            CurFile.Frame f=CurFile.parse(b).get(0);
            eq(1,f.x);eq(0,f.y);eq(0xffff0000,f.pixels[0]);eq(0,f.pixels[2]);
            reject(Arrays.copyOf(b,b.length-1));
            b[2]=1;reject(b);
        }
        byte[] b=sample(32);b[73]=(byte)136;
        eq(0x88ff0000,CurFile.parse(b).get(0).pixels[0]);
        b[10]=2;reject(b);reject(new byte[0]);
        b=sample(32);b[21]=(byte)0xff;reject(b);
        for(String path:args){
            List<CurFile.Frame> frames=CurFile.parse(Files.readAllBytes(Paths.get(path)));
            CurFile.Frame preferred=Collections.min(frames,Comparator.comparingInt(CurFile.Frame::rank));
            System.out.println("CUR frames "+frames.size()+" · default "+preferred.displaySize());
            for(CurFile.Frame f:frames)if(f.pixels!=null)
                System.out.println(f.displaySize()+" · scale at 1080p "+CurFile.drawScale(f.w,f.h,f.pixels)*1.8f);
        }
        System.out.println("PASS CUR dimensions, palette, alpha, mask, hotspot, bounds, invalid files, default selection and normalized sizes");
    }
}
