package com.avrahamart.nightscreen;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.SharedPreferences;
import android.os.BatteryManager;

/** Optional battery actions. Existing installs default to dimming only. */
final class BatteryProtection {
    static boolean low(Context context, int threshold) {
        try {
            Intent state = context.registerReceiver(null, new IntentFilter(Intent.ACTION_BATTERY_CHANGED));
            if (state == null || state.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0) return false;
            int level = state.getIntExtra(BatteryManager.EXTRA_LEVEL, -1);
            int scale = state.getIntExtra(BatteryManager.EXTRA_SCALE, -1);
            return level >= 0 && scale > 0 && Math.round(level * 100f / scale) <= Math.max(1, Math.min(50, threshold));
        } catch (RuntimeException ignored) { return false; }
    }
    static boolean blocks(Context c, boolean enabled, String action, int threshold) {
        return blocksForLevel(enabled, action, lowIfNeeded(c, enabled, action, threshold));
    }
    private static boolean lowIfNeeded(Context c, boolean enabled, String action, int threshold) {
        return enabled && ("block".equals(action) || "close".equals(action)) && low(c, threshold);
    }
    static boolean blocksForLevel(boolean enabled, String action, boolean low) {
        return enabled && low && ("block".equals(action) || "close".equals(action));
    }
    static boolean shouldClose(Context c, SharedPreferences prefs) {
        return prefs != null && prefs.getBoolean("batteryProtectionEnabled", false)
                && "close".equals(prefs.getString("batteryProtectionAction", "dim"))
                && low(c, prefs.getInt("batteryProtectionThreshold", 20));
    }
}
