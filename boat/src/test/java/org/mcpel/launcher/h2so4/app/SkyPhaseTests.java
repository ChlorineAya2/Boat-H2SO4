package org.mcpel.launcher.h2so4.app;

public final class SkyPhaseTests {
    public static void main(String[] args){
        for(int h=0;h<24;h++){
            SkyPhase value=SkyPhase.at(h);
            String expected=h>=5&&h<8?"DAWN":h>=8&&h<17?"DAY":h>=17&&h<20?"DUSK":"NIGHT";
            if(!value.name().equals(expected))throw new AssertionError(h);
            String asset=h>=5&&h<20?"grove.png":"grove-night.png";
            if(!asset.equals(value.island()))throw new AssertionError(value);
        }
        System.out.println("PASS all 24 local hours and default island assets");
    }
}
