package org.mcpel.launcher.h2so4.settings;


public final class HeapTests {
    private static int count;
    private static void expect(boolean ok){if(!ok)throw new AssertionError("heap case "+count);count++;}
    static HeapPolicy high(int java){return new HeapPolicy(12288,7400,384,false,false,java);}
    public static void main(String[] args){
        expect(high(8).recommended==1536);
        expect(high(17).recommended==2560);
        expect(high(21).recommended==3072);
        expect(high(25).recommended==3584);
        expect(new HeapPolicy(8192,4096,256,true,false,17).recommended==512);
        expect(new HeapPolicy(8192,4096,256,false,true,17).recommended==1024);
        expect(new HeapPolicy(8192,2400,1024,false,false,17).recommended<new HeapPolicy(8192,2400,128,false,false,17).recommended);
        expect(high(17).flags(2048)[1].equals("-Xmx2048M"));
        expect(high(17).flags(0)[1].equals("-Xmx2560M"));
        expect(high(17).flags(512)[0].equals("-Xms128M"));
        expect(high(17).flags(4096)[0].equals("-Xms384M"));
        expect(high(17).maximum(-1)==high(17).recommended);
        for(int ram:new int[]{1024,2048,3072,4096,6144,8192,12288,16384,24576}){
            for(int version:new int[]{8,17,21,25}){
                int last=0;
                for(int free=0;free<=ram;free+=128){
                    HeapPolicy p=new HeapPolicy(ram,free,384,false,false,version);
                    expect(p.maximum(0)>=last);
                    expect(p.recommended>=512&&p.recommended<=p.limit);
                    expect(p.limit<=8192&&p.limit<=ram*3/5);
                    expect(p.recommended%128==0&&p.limit%128==0);
                    expect(p.maximum(1024)==Math.min(1024,p.limit));
                    expect(p.maximum(Integer.MAX_VALUE)==p.limit);
                    expect(p.maximum(1)==512);
                    expect(p.maximum(0)==p.recommended);
                    expect(p.pressure||p.recommended<=p.headroom);
                    for(int mb:new int[]{0,512,1536,4096,8192}){
                        int max=p.maximum(mb),ms=HeapPolicy.initial(max);
                        expect(ms<=max&&ms>=128&&ms<=384);
                    }
                    last=p.recommended;
                }
            }
        }
        System.out.println("PASS heap checks="+count);
    }
}
