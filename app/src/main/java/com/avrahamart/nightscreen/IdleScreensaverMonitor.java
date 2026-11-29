package com.avrahamart.nightscreen;

import android.app.AppOpsManager;
import android.app.usage.UsageEvents;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.BroadcastReceiver;
import android.content.IntentFilter;
import android.content.Intent;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.PowerManager;
import android.os.SystemClock;
import android.provider.Settings;

/**
 * Starts the screensaver after Android reports no user interaction for the selected period.
 * Uses UsageStats by default, or opt-in accessibility activity signals.
 */
final class IdleScreensaverMonitor {
    private static final long POLL_INTERVAL_MS = 2_000L;
    private static final long QUERY_OVERLAP_MS = 1_000L;
    private static final long LAUNCH_RETRY_COOLDOWN_MS = 10_000L;

    private final Context context;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable pollRunnable = this::poll;

    private UsageStatsManager usageStatsManager;
    private long lastUsageQueryWallTime;
    private long lastUserActivityWallTime;
    private long idleSinceElapsed = -1L;
    private long lastLaunchAttemptElapsed;
    private boolean running;
    private boolean launchPending;
    private boolean accessibilityMode;
    private boolean screenWasInteractive;
    private long lastAccessibilitySignal;
    private boolean screenReceiverRegistered;
    private long lastPollElapsed;
    private long lastPollWall;
    private final BroadcastReceiver screenReceiver = new BroadcastReceiver() {
        @Override public void onReceive(Context c, Intent i) {
            handler.removeCallbacks(pollRunnable);
            if (!running) return;
            resetIdleClock();
            if (Intent.ACTION_SCREEN_ON.equals(i.getAction())) handler.post(pollRunnable);
        }
    };

    IdleScreensaverMonitor(Context context) {
        this.context = context.getApplicationContext();
    }

    void start() {
        if (running) {
            handler.removeCallbacks(pollRunnable);
            if (isInteractive() || !screenReceiverRegistered) handler.post(pollRunnable);
            return;
        }
        MonitorSettingsSnapshot settings = MonitorSettingsSnapshot.read(context);
        if (settings == null || !settings.autoStartOnIdle) return;
        accessibilityMode = settings.accessibilityDetection;
        if (!accessibilityMode && !hasUsageAccess()) return;
        usageStatsManager = (UsageStatsManager) context.getSystemService(Context.USAGE_STATS_SERVICE);
        if (!accessibilityMode && usageStatsManager == null) return;
        lastAccessibilitySignal = 0;
        screenWasInteractive = false;

        running = true;
        launchPending = false;
        long nowWall = System.currentTimeMillis();
        long nowElapsed = SystemClock.elapsedRealtime();

        // Enabling or restarting starts a full new wait. Earlier inactivity is not counted.
        lastUsageQueryWallTime = nowWall;
        lastUserActivityWallTime = nowWall;
        idleSinceElapsed = nowElapsed;

        lastPollElapsed = nowElapsed;
        lastPollWall = nowWall;
        IntentFilter filter = new IntentFilter(Intent.ACTION_SCREEN_ON);
        filter.addAction(Intent.ACTION_SCREEN_OFF);
        try {
            if (Build.VERSION.SDK_INT >= 33) context.registerReceiver(screenReceiver, filter, Context.RECEIVER_NOT_EXPORTED);
            else context.registerReceiver(screenReceiver, filter);
            screenReceiverRegistered = true;
        } catch (RuntimeException ignored) { screenReceiverRegistered = false; }
        if (isInteractive() || !screenReceiverRegistered) handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
    }

    private boolean isInteractive() {
        PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        return power != null && power.isInteractive();
    }

    private void resetIdleClock() {
        idleSinceElapsed = SystemClock.elapsedRealtime();
        lastPollElapsed = idleSinceElapsed;
        lastUsageQueryWallTime = System.currentTimeMillis();
        lastPollWall = lastUsageQueryWallTime;
        lastUserActivityWallTime = lastUsageQueryWallTime;
        launchPending = false;
        screenWasInteractive = false;
    }

    void stop() {
        running = false;
        handler.removeCallbacks(pollRunnable);
        if (screenReceiverRegistered) {
            try { context.unregisterReceiver(screenReceiver); } catch (RuntimeException ignored) { }
            screenReceiverRegistered = false;
        }
        idleSinceElapsed = -1L;
        launchPending = false;
        usageStatsManager = null;
    }

    private void poll() {
        if (!running) return;
        if (!isInteractive()) {
            resetIdleClock();
            if (!screenReceiverRegistered) handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
            return;
        }
        long elapsedNow = SystemClock.elapsedRealtime();
        long wallNow = System.currentTimeMillis();
        if (clockChanged(lastPollWall, lastPollElapsed, wallNow, elapsedNow)) resetIdleClock();
        lastPollElapsed = elapsedNow;
        lastPollWall = wallNow;
        MonitorSettingsSnapshot snapshot = MonitorSettingsSnapshot.read(context);
        if (snapshot == null) {
            handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
            return;
        }
        if (!snapshot.autoStartOnIdle || snapshot.autoStartPaused) {
            stop();
            return;
        }
        if (snapshot.screensaverVisible) {
            resetIdleClock();
            handler.postDelayed(pollRunnable, POLL_INTERVAL_MS);
            return;
        }
        if (launchPending && launchTimedOut(lastLaunchAttemptElapsed, elapsedNow)) {
            launchPending = false;
            MonitorSettingsSnapshot.setSuppressNextDeviceLockScreenOff(context, false);
        }
        if (accessibilityMode != snapshot.accessibilityDetection) {
            stop();
            start();
            return;
        }
        if (accessibilityMode) {
            PowerManager power = (PowerManager) context.getSystemService(Context.POWER_SERVICE);
            boolean interactive = power != null && power.isInteractive();
            long now = SystemClock.elapsedRealtime();
            if (!canEvaluateAccessibilityIdle(snapshot.accessibilityReady, interactive)) {
                idleSinceElapsed = now;
                launchPending = false;
                screenWasInteractive = false;
            } else {
                if (!screenWasInteractive) {
                    idleSinceElapsed = now;
                    launchPending = false;
                }
                screenWasInteractive = true;
                if (snapshot.accessibilityLastActivity > lastAccessibilitySignal) {
                    lastAccessibilitySignal = snapshot.accessibilityLastActivity;
                    idleSinceElapsed = latestIdleStart(idleSinceElapsed, lastAccessibilitySignal, now);
                    launchPending = false;
                }
                maybeLaunchFromIdle(snapshot);
            }
        } else {
            if (!hasUsageAccess()) { stop(); return; }
            long nowWall = System.currentTimeMillis();
            long begin = Math.max(0L, lastUsageQueryWallTime - QUERY_OVERLAP_MS);
            if (nowWall > begin && readUsageEvents(begin, nowWall)) {
                lastUsageQueryWallTime = nowWall;
                maybeLaunchFromIdle(snapshot);
            }
        }
        if (running) {
            long delay = accessibilityMode && snapshot.accessibilityReady && !launchPending
                    ? accessibilityPollDelay(idleSinceElapsed, SystemClock.elapsedRealtime(), snapshot.idleWaitSeconds * 1000L)
                    : POLL_INTERVAL_MS;
            handler.postDelayed(pollRunnable, delay);
        }
    }

    private boolean readUsageEvents(long begin, long end) {
        try {
            UsageEvents events = usageStatsManager.queryEvents(begin, end);
            if (events == null) return false;

            UsageEvents.Event event = new UsageEvents.Event();
            while (events.hasNextEvent()) {
                events.getNextEvent(event);
                int type = event.getEventType();

                boolean activityResumed = type == UsageEvents.Event.MOVE_TO_FOREGROUND
                        || (Build.VERSION.SDK_INT >= 29
                        && type == UsageEvents.Event.ACTIVITY_RESUMED);
                boolean userInteraction = type == UsageEvents.Event.USER_INTERACTION;
                boolean screenBecameInteractive = Build.VERSION.SDK_INT >= 28
                        && type == UsageEvents.Event.SCREEN_INTERACTIVE;

                if (activityResumed || userInteraction || screenBecameInteractive) {
                    recordUserActivity(event.getTimeStamp(), end);
                }
            }
            return true;
        } catch (Throwable error) {
            android.util.Log.w("NightScreenIdle",
                    "Unable to read user interaction events.", error);
            return false;
        }
    }

    private void recordUserActivity(long eventWallTime, long nowWallTime) {
        if (eventWallTime <= lastUserActivityWallTime) return;

        lastUserActivityWallTime = eventWallTime;
        long ageMs = Math.max(0L, nowWallTime - eventWallTime);
        idleSinceElapsed = Math.max(0L, SystemClock.elapsedRealtime() - ageMs);
        launchPending = false;
    }

    private void maybeLaunchFromIdle(MonitorSettingsSnapshot snapshot) {
        if (!running || launchPending || idleSinceElapsed < 0L) return;
        PowerManager power =
                (PowerManager) context.getSystemService(Context.POWER_SERVICE);
        if (power == null || !power.isInteractive()) return;

        int seconds = snapshot.idleWaitSeconds;
        long requiredMs = seconds * 1_000L;
        long elapsed = SystemClock.elapsedRealtime() - idleSinceElapsed;
        if (!shouldLaunch(snapshot.autoStartOnIdle,
                power.isInteractive(), elapsed, requiredMs)) return;

        long nowElapsed = SystemClock.elapsedRealtime();
        if (nowElapsed - lastLaunchAttemptElapsed < LAUNCH_RETRY_COOLDOWN_MS) return;

        if (!snapshot.autoStartOnIdle || !AutoStartConditions.canActivate(context, snapshot)) return;
        if (Build.VERSION.SDK_INT >= 29 && !Settings.canDrawOverlays(context)) return;
        if (snapshot.screensaverVisible) return;

        launchPending = true;
        lastLaunchAttemptElapsed = nowElapsed;
        idleSinceElapsed = nowElapsed;
        lastUserActivityWallTime = System.currentTimeMillis();
        MonitorSettingsSnapshot.setSuppressNextDeviceLockScreenOff(context, true);

        Intent launch = new Intent(context, MainActivity.class);
        launch.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                | Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        launch.putExtra(MainActivity.EXTRA_OPENED_BY_IDLE, true);
        try {
            context.startActivity(launch);
        } catch (Throwable error) {
            launchPending = false;
            MonitorSettingsSnapshot.setSuppressNextDeviceLockScreenOff(context, false);
            android.util.Log.w("NightScreenIdle",
                    "Android blocked the user-idle screensaver launch.", error);
        }
    }

    static boolean clockChanged(long previousWall, long previousElapsed, long wall, long elapsed) {
        return Math.abs((wall - previousWall) - (elapsed - previousElapsed)) > 5_000L;
    }

    static boolean launchTimedOut(long attempted, long now) {
        return now - attempted >= LAUNCH_RETRY_COOLDOWN_MS;
    }

    static long accessibilityPollDelay(long idleStart, long now, long required) {
        return Math.max(POLL_INTERVAL_MS, Math.min(30_000L, required - (now - idleStart)));
    }

    static boolean canEvaluateAccessibilityIdle(boolean ready, boolean screenInteractive) {
        return ready && screenInteractive;
    }

    static long latestIdleStart(long currentStart, long signal, long now) {
        return Math.max(currentStart, Math.min(now, signal));
    }

    static boolean shouldLaunch(boolean enabled, boolean screenInteractive,
                                long idleElapsedMs, long requiredIdleMs) {
        return enabled && screenInteractive
                && requiredIdleMs > 0L && idleElapsedMs >= requiredIdleMs;
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager manager = (AppOpsManager)
                    context.getSystemService(Context.APP_OPS_SERVICE);
            return manager != null && manager.checkOpNoThrow(
                    AppOpsManager.OPSTR_GET_USAGE_STATS,
                    android.os.Process.myUid(), context.getPackageName())
                    == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }
}
