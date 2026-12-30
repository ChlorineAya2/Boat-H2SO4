package org.mcpel.launcher.h2so4.app;


/** All processes read the installed version from AndroidManifest.xml at startup. */
public final class AppVersion {
    public static String name = "";
    public static String label(){return "Boat_H2SO4  "+name;}
    public static String userAgent(){return "Boat_H2SO4/"+name.replace(' ', '-');}
    private AppVersion(){}
}
