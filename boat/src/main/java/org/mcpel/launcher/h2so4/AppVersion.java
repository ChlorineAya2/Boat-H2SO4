package org.mcpel.launcher.h2so4;

/** All processes read the installed version from AndroidManifest.xml at startup. */
final class AppVersion {
    static String name = "";
    static String label(){return "Boat_H2SO4  "+name;}
    static String userAgent(){return "Boat_H2SO4/"+name.replace(' ', '-');}
    private AppVersion(){}
}
