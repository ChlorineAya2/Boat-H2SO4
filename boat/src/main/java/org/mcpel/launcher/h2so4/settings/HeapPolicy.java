package org.mcpel.launcher.h2so4.settings;


/** Heap limits in MiB, matching the JVM's M suffix. Preview and launch share this policy. */
public final class HeapPolicy {
    static final int STEP=128, MIN=512;
    public final int total,available,limit,recommended,headroom;
    final boolean pressure;
    HeapPolicy(int totalMb,int availableMb,int thresholdMb,boolean low,boolean smallDevice,int gameJava){
        total=totalMb>0?totalMb:3072;
        available=Math.max(0,Math.min(total,availableMb));
        // The manual range is stable while other apps start/stop. The recommendation is not.
        limit=Math.max(MIN,down(Math.min(8192,(int)(total*3L/5))));
        int threshold=Math.max(0,Math.min(total,thresholdMb));
        // 推荐堆上限随当前可用内存变化，先给系统和本地库留出空间。手动滑块的上限只按物理内存确定。
        int nativeReserve=gameJava>=21?896:gameJava>=17?768:512;
        int reserve=Math.max(total/8,threshold+nativeReserve);
        headroom=Math.max(0,available-reserve);
        pressure=low||headroom<MIN;
        int target=gameJava>=25?3584:gameJava>=21?3072:gameJava>=17?2560:1536;
        if(smallDevice)target=Math.min(target,1024);
        int budget=Math.min(total/3,Math.min(headroom,(int)(available*2L/3)));
        recommended=pressure?MIN:clamp(Math.min(target,budget));
    }
    private static int down(int n){return n/STEP*STEP;}
    int clamp(int n){return down(Math.max(MIN,Math.min(limit,n)));}
    int maximum(int manualMb){return manualMb>0?clamp(manualMb):recommended;}
    static int initial(int max){return Math.max(128,Math.min(384,max/4));}
    public String[] flags(int manualMb){
        int max=maximum(manualMb);
        return new String[]{"-Xms"+initial(max)+"M","-Xmx"+max+"M"};
    }
}
