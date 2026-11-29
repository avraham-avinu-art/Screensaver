package com.avrahamart.nightscreen;
import android.content.SharedPreferences;
import java.util.Map;
import org.json.JSONObject;

/** Three explicit local visual presets; never restores permissions, service state or auto-start flags. */
final class DisplayProfiles {
    private static final String[] KEYS = {"screenBackgroundColor","backgroundStyle","screenBrightness","fontFamily",
        "fontColor","fontWeight","fontSize","clockDateSize","clockDisplayMode","clockDialStyle",
        "clockDatePosition","clockTextAlignment","clockHorizontalOffset","timeFormat",
        "showGregorian","showHebrew","dateDisplayMode","gregorianDateFormat","hebrewDateFormat",
        "playerSize","playerPosition","playerTextAlignment","playerHorizontalOffset","showDetails",
        "frameEnabled","frameUseAlbumArt","frameColor","frameWidth","frameRadius","chargingBatteryDisplayMode",
        "nightModeEnabled","nightModeStartHour","nightModeEndHour"};
    static boolean includes(String candidate) {
        for (String key : KEYS) if (key.equals(candidate)) return true;
        return false;
    }
    static boolean exists(SharedPreferences prefs, int slot) { return prefs.contains("displayProfile_" + slot); }
    static boolean save(SharedPreferences prefs, int slot) {
        try {
            JSONObject json = new JSONObject();
            Map<String, ?> all = prefs.getAll();
            for (String key : KEYS) if (all.containsKey(key)) json.put(key, all.get(key));
            return prefs.edit().putString("displayProfile_" + slot, json.toString()).commit();
        } catch (Exception ignored) { return false; }
    }
    static boolean load(SharedPreferences prefs, int slot) {
        try {
            String raw = prefs.getString("displayProfile_" + slot, null);
            if (raw == null) return false;
            JSONObject json = new JSONObject(raw);
            SharedPreferences.Editor edit = prefs.edit();
            for (String key : KEYS) {
                if (!json.has(key)) { edit.remove(key); continue; }
                Object value = json.get(key);
                if (value instanceof Boolean) edit.putBoolean(key, (Boolean)value);
                else if (value instanceof Integer) edit.putInt(key, (Integer)value);
                else if (value instanceof String) edit.putString(key, (String)value);
                else return false;
            }
            return edit.commit();
        } catch (Exception ignored) { return false; }
    }
}
