package com.avrahamart.nightscreen;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;

/** Optional battery actions. Existing installs default to dimming only. */
final class BatteryProtection {
    static final String ACTIONS_KEY = "batteryProtectionActions";
    static final int DIM = 1;
    static final int BLOCK = 2;
    static final int CLOSE = 4;
    static final int ALL = DIM | BLOCK | CLOSE;

    // Older builds stored one action. Preserve that choice on upgrade;
    // a fresh installation still defaults to dimming only.
    static int legacyActions(String action) {
        if ("block".equals(action)) return BLOCK;
        if ("close".equals(action)) return CLOSE;
        return DIM;
    }
    static int actions(SharedPreferences prefs) {
        return prefs.getInt(ACTIONS_KEY, legacyActions(prefs.getString("batteryProtectionAction", "dim"))) & ALL;
    }
    static boolean includes(int actions, int action) {
        return (actions & action) != 0;
    }
    static int withAction(int actions, int action, boolean checked) {
        return (checked ? actions | action : actions & ~action) & ALL;
    }
    static boolean low(Context context, int threshold) {
        try {
            Intent state = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (state == null || state.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) return false;
            int level = state.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = state.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            return level >= 0 && scale > 0 && Math.round(level * 100f / scale) <= Math.max(1, Math.min(50, threshold));
        } catch (RuntimeException ignored) { return false; }
    }
    static boolean blocks(Context c, boolean enabled, int actions, int threshold) {
        return enabled && includes(actions, BLOCK | CLOSE) && low(c, threshold);
    }
    // Closing also prevents immediate automatic relaunch at the same low
    // battery level, preserving the previous close-mode behavior.
    static boolean blocksForLevel(boolean enabled, int actions, boolean low) {
        return enabled && low && includes(actions, BLOCK | CLOSE);
    }
    static boolean dimsForLevel(boolean enabled, int actions, boolean low) {
        return enabled && low && includes(actions, DIM);
    }
    static boolean closesForLevel(boolean enabled, int actions, boolean low) {
        return enabled && low && includes(actions, CLOSE);
    }
    static boolean shouldClose(Context c, SharedPreferences prefs) {
        return prefs != null && prefs.getBoolean("batteryProtectionEnabled", false)
                && includes(actions(prefs), CLOSE)
                && low(c, prefs.getInt("batteryProtectionThreshold", 20));
    }
}
