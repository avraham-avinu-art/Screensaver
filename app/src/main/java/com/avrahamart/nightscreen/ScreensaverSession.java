package com.avrahamart.nightscreen;

/** Main-process visibility, exposed to remote monitors by MonitorSettingsProvider. */
final class ScreensaverSession {
    private static volatile boolean activityVisible;
    private static volatile boolean dreamVisible;
    static void setActivityVisible(boolean visible) { activityVisible = visible; }
    static void setDreamVisible(boolean visible) { dreamVisible = visible; }
    static boolean isVisible() { return activityVisible || dreamVisible; }
}
