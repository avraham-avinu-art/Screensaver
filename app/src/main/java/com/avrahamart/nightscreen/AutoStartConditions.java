package com.avrahamart.nightscreen;

import android.app.AppOpsManager;
import android.app.KeyguardManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.os.Build;
import android.os.SystemClock;

import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;

/** Shared gate for every automatic activation entry point. */
final class AutoStartConditions {
    private static final long USAGE_LOOKBACK_MS = 24L * 60L * 60L * 1000L;
    private static final Map<String, Set<String>> resumedCache = new HashMap<>();
    private static long cacheWall, cacheElapsed;
    private static final long CACHE_OVERLAP_MS = 1000L;

    private AutoStartConditions() { }

    static boolean canActivate(Context context, MonitorSettingsSnapshot settings) {
        if (settings == null || settings.screensaverVisible || BatteryProtection.blocks(context, settings.batteryProtectionEnabled,
                settings.batteryProtectionAction, settings.batteryProtectionThreshold)) return false;
        return shouldAllowAutomaticActivation(settings.autoStartPaused,
                () -> canActivate(
                        context,
                        settings.autoStartOnlyWhenLocked,
                        settings.preventAutoStartDuringUse,
                        settings.preventAutoStartForSelectedApps,
                        settings.excludedForegroundPackages,
                        settings.accessibilityDetection, settings.accessibilityReady,
                        settings.accessibilityForegroundPackages));
    }

    static boolean canActivate(Context context, SharedPreferences prefs) {
        if (ScreensaverSession.isVisible()) return false;
        if (prefs == null) return true;
        if (BatteryProtection.blocks(context, prefs.getBoolean("batteryProtectionEnabled", false),
                prefs.getString("batteryProtectionAction", "dim"), prefs.getInt("batteryProtectionThreshold", 20))) return false;
        return shouldAllowAutomaticActivation(
                prefs.getBoolean("autoStartPaused", false),
                () -> {
                    Set<String> selectedApps = prefs.getStringSet(
                            "excludedForegroundPackages", Collections.emptySet());
                    boolean accessibilityMode = prefs.getBoolean("accessibilityDetection", false);
                    MonitorSettingsSnapshot snapshot = accessibilityMode ? MonitorSettingsSnapshot.read(context) : null;
                    return canActivate(
                            context,
                            prefs.getBoolean("autoStartOnlyWhenLocked", false),
                            prefs.getBoolean("preventAutoStartDuringUse", false),
                            prefs.getBoolean("pauseWhenExcludedAppActive", false),
                            selectedApps == null ? Collections.emptySet() : selectedApps,
                            accessibilityMode,
                            snapshot != null && snapshot.accessibilityReady,
                            snapshot == null ? null : snapshot.accessibilityForegroundPackages);
                });
    }

    @FunctionalInterface
    interface ExistingActivationConditions {
        boolean areSatisfied();
    }

    /** Evaluates the existing activation rules only while global auto-start is not paused. */
    static boolean shouldAllowAutomaticActivation(
            boolean autoStartPaused, ExistingActivationConditions existingConditions) {
        return !autoStartPaused
                && existingConditions != null
                && existingConditions.areSatisfied();
    }

    /** A successfully re-enabled automatic-start setting clears the temporary pause. */
    static boolean shouldResumeAfterAutoStartSettingEnabled(
            boolean isAutoStartSetting, boolean settingEnabled) {
        return isAutoStartSetting && settingEnabled;
    }

    private static boolean canActivate(
            Context context,
            boolean onlyWhenLocked,
            boolean blockDuringAnyAppUse,
            boolean blockForSelectedApps,
            Set<String> selectedApps, boolean accessibilityMode,
            boolean accessibilityReady, Set<String> accessibilityPackages) {
        if (onlyWhenLocked && !isDeviceLocked(context)) return false;

        boolean selectedFilterActive =
                blockForSelectedApps && selectedApps != null && !selectedApps.isEmpty();
        if (!blockDuringAnyAppUse && !selectedFilterActive) return true;

        // Both protections are evaluated before launch. The all-apps option blocks
        // any non-launcher app; the selected-apps option blocks only package names
        // explicitly chosen by the user. No Activity is closed after launch.
        if (accessibilityMode && blockDuringAnyAppUse) {
            if (shouldBlockForAccessibility(accessibilityReady, accessibilityPackages,
                    context.getPackageName(), getHomePackage(context))) return false;
            // The separately configured selected-apps filter retains its existing source.
            if (!selectedFilterActive) return true;
            blockDuringAnyAppUse = false;
        }
        Set<String> foregroundPackages = getForegroundPackages(context);
        if (foregroundPackages == null) {
            // Fail closed when Usage Access cannot reliably identify the foreground app.
            return false;
        }

        return !shouldBlockForForegroundApps(
                foregroundPackages,
                context.getPackageName(),
                getHomePackage(context),
                blockDuringAnyAppUse,
                blockForSelectedApps,
                selectedApps);
    }

    /**
     * Pure decision helper shared with regression tests. A true result means
     * that the pending automatic activation must be rejected.
     */
    static boolean shouldBlockForAccessibility(boolean ready, Set<String> packages,
            String appPackage, String launcherPackage) {
        return !ready || packages == null || packages.isEmpty()
                || shouldBlockForForegroundApps(packages, appPackage, launcherPackage,
                true, false, Collections.emptySet());
    }

    static boolean shouldBlockForForegroundApps(
            Set<String> foregroundPackages,
            String appPackage,
            String launcherPackage,
            boolean blockDuringAnyAppUse,
            boolean blockForSelectedApps,
            Set<String> selectedApps) {
        boolean selectedFilterActive =
                blockForSelectedApps && selectedApps != null && !selectedApps.isEmpty();
        if (!blockDuringAnyAppUse && !selectedFilterActive) return false;
        if (foregroundPackages == null) return true;

        if (blockDuringAnyAppUse) {
            for (String packageName : foregroundPackages) {
                if (packageName == null
                        || packageName.isEmpty()
                        || packageName.equals(appPackage)
                        || packageName.equals(launcherPackage)
                        || "com.android.systemui".equals(packageName)
                        || "android".equals(packageName)) {
                    continue;
                }
                return true;
            }
        }

        if (selectedFilterActive) {
            for (String packageName : selectedApps) {
                if (foregroundPackages.contains(packageName)) return true;
            }
        }
        return false;
    }

    static boolean isDeviceLocked(Context context) {
        KeyguardManager keyguard =
                (KeyguardManager) context.getSystemService(Context.KEYGUARD_SERVICE);
        return keyguard != null && keyguard.isKeyguardLocked();
    }

    /**
     * Returns packages with at least one resumed activity according to UsageEvents.
     * A null result means the foreground state could not be determined.
     */
    private static synchronized Set<String> getForegroundPackages(Context context) {
        if (!hasUsageAccess(context)) { cacheWall = 0; resumedCache.clear(); return null; }

        UsageStatsManager usage =
                (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (usage == null) return null;

        long now = System.currentTimeMillis();
        long bootTime = now - SystemClock.elapsedRealtime();
        long elapsed = SystemClock.elapsedRealtime();
        boolean rebuild = cacheWall == 0 || now < cacheWall
                || Math.abs((now - cacheWall) - (elapsed - cacheElapsed)) > 5_000L
                || now - cacheWall > USAGE_LOOKBACK_MS;
        if (rebuild) resumedCache.clear();
        long begin = rebuild ? Math.max(bootTime, now - USAGE_LOOKBACK_MS)
                : Math.max(bootTime, cacheWall - CACHE_OVERLAP_MS);

        try {
            UsageEvents events = usage.queryEvents(begin, now);
            if (events == null) { cacheWall = 0; resumedCache.clear(); return null; }

            Map<String, Set<String>> resumedByPackage = resumedCache;
            UsageEvents.Event event = new UsageEvents.Event();

            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                String packageName = event.getPackageName();
                if (packageName == null || packageName.isEmpty()) continue;

                int type = event.getEventType();
                boolean foreground = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                        || (Build.VERSION.SDK_INT >= 29
                        && type == UsageEvents.Event.ACTIVITY_RESUMED);
                boolean background = type == UsageEvents.Event.MOVE_TO_BACKGROUND
                        || (Build.VERSION.SDK_INT >= 29
                        && (type == UsageEvents.Event.ACTIVITY_PAUSED
                        || type == UsageEvents.Event.ACTIVITY_STOPPED));

                if (!foreground && !background) continue;

                String className = event.getClassName();
                if (className == null || className.isEmpty()) className = "*";

                if (foreground) {
                    Set<String> activities = resumedByPackage.get(packageName);
                    if (activities == null) {
                        activities = new HashSet<>();
                        resumedByPackage.put(packageName, activities);
                    }
                    activities.add(className);
                } else {
                    Set<String> activities = resumedByPackage.get(packageName);
                    if (activities != null) {
                        if ("*".equals(className)
                                || type == UsageEvents.Event.MOVE_TO_BACKGROUND) {
                            activities.clear();
                        } else {
                            activities.remove(className);
                        }
                        if (activities.isEmpty()) resumedByPackage.remove(packageName);
                    }
                }
            }

            Set<String> foregroundPackages = new HashSet<>();
            for (Map.Entry<String, Set<String>> entry : resumedByPackage.entrySet()) {
                if (!entry.getValue().isEmpty()) foregroundPackages.add(entry.getKey());
            }
            cacheWall = now;
            cacheElapsed = elapsed;
            return foregroundPackages;
        } catch (Throwable error) {
            cacheWall = 0;
            resumedCache.clear();
            android.util.Log.w("NightScreenAutoStart",
                    "Could not identify foreground apps from usage events.", error);
            return null;
        }
    }

    private static boolean hasUsageAccess(Context context) {
        try {
            AppOpsManager manager =
                    (AppOpsManager) context.getSystemService(Context.APP_OPS_SERVICE);
            return manager != null && manager.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.getPackageName())
                    == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static String getHomePackage(Context context) {
        try {
            Intent home = new Intent(Intent.ACTION_MAIN);
            home.addCategory(Intent.CATEGORY_HOME);
            PackageManager pm = context.getPackageManager();
            ResolveInfo info = pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY);
            return info == null || info.activityInfo == null
                    ? null : info.activityInfo.packageName;
        } catch (Throwable ignored) {
            return null;
        }
    }
}
