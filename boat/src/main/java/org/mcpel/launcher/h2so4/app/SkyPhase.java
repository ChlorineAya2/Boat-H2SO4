package org.mcpel.launcher.h2so4.app;

import java.util.Calendar;

/** Shared local-time schedule for the built-in artwork, independent of wallpaper preferences. */
public enum SkyPhase {
    NIGHT, DAWN, DAY, DUSK;

    public static SkyPhase at(int hour){
        if(hour<5||hour>=20)return NIGHT;
        if(hour<8)return DAWN;
        return hour<17?DAY:DUSK;
    }
    public static SkyPhase now(){return at(Calendar.getInstance().get(Calendar.HOUR_OF_DAY));}
    public String island(){return this==NIGHT?"grove-night.png":"grove.png";}
}
