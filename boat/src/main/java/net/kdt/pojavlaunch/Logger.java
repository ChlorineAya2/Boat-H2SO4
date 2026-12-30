package net.kdt.pojavlaunch;
public class Logger {
 public interface eventLogListener { void onEventLogged(String text); }
 public static native void begin(String logFilePath);
}
