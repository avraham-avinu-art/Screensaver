package com.avrahamart.nightscreen;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.AccessibilityServiceInfo;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.os.Bundle;
import android.os.SystemClock;
import android.provider.Settings;
import android.view.accessibility.AccessibilityEvent;
import android.view.accessibility.AccessibilityManager;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;
import android.widget.Toast;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Opt-in activity signals, kept in memory; no event text or input is recorded. */
public final class ActivityAccessibilityService extends AccessibilityService {
    private static volatile ActivityAccessibilityService connected;
    private volatile long lastActivity;
    private volatile Set<String> foreground;
    private Set<String> previousWindows;
    private SharedPreferences prefs;
    private volatile boolean active;
    private final android.os.Handler handler = new android.os.Handler(android.os.Looper.getMainLooper());
    private boolean refreshPending;
    private final Runnable refreshTask = () -> { refreshPending = false; refreshWindows(); };
    private int configuredEventTypes;
    private final SharedPreferences.OnSharedPreferenceChangeListener listener = (p, key) -> {
        if (key == null || "accessibilityDetection".equals(key) || "autoStartOnIdle".equals(key)
                || "preventAutoStartDuringUse".equals(key) || "autoStartPaused".equals(key)) updateMode();
    };

    public static boolean isEnabled(Context context) {
        try {
            AccessibilityManager manager = (AccessibilityManager)
                    context.getSystemService(Context.ACCESSIBILITY_SERVICE);
            if (manager == null) return false;
            ComponentName component = new ComponentName(context, ActivityAccessibilityService.class);
            for (AccessibilityServiceInfo info :
                    manager.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)) {
                if (component.equals(ComponentName.unflattenFromString(info.getId()))) return true;
            }
        } catch (Throwable ignored) { }
        return false;
    }

    static boolean openSettings(Context context) {
        try {
            context.startActivity(new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS));
            return true;
        } catch (Throwable error) {
            AppToast.makeText(context, context.getString(R.string.accessibility_permission_unavailable),
                    Toast.LENGTH_LONG).show();
            return false;
        }
    }

    @Override protected void onServiceConnected() {
        super.onServiceConnected();
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        prefs.registerOnSharedPreferenceChangeListener(listener);
        connected = this;
        AccessibilityServiceInfo info = getServiceInfo();
        configuredEventTypes = AccessibilityEvent.TYPE_VIEW_CLICKED | AccessibilityEvent.TYPE_VIEW_LONG_CLICKED
                | AccessibilityEvent.TYPE_VIEW_SCROLLED | AccessibilityEvent.TYPE_VIEW_SELECTED
                | AccessibilityEvent.TYPE_VIEW_FOCUSED | AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED
                | AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED | AccessibilityEvent.TYPE_TOUCH_INTERACTION_START
                | AccessibilityEvent.TYPE_TOUCH_INTERACTION_END | AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED
                | AccessibilityEvent.TYPE_WINDOWS_CHANGED;
        updateMode();
    }

    private void updateMode() {
        boolean enabled = prefs != null && prefs.getBoolean("accessibilityDetection", false)
                && !prefs.getBoolean("autoStartPaused", false)
                && (prefs.getBoolean("autoStartOnIdle", false)
                || prefs.getBoolean("preventAutoStartDuringUse", false));
        AccessibilityServiceInfo info = getServiceInfo();
        if (info != null) {
            int target = enabled ? configuredEventTypes : 0;
            if (info.eventTypes != target) {
                info.eventTypes = target;
                setServiceInfo(info);
            }
        }
        if (enabled == active) return;
        handler.removeCallbacks(refreshTask);
        refreshPending = false;
        active = enabled;
        lastActivity = enabled ? SystemClock.elapsedRealtime() : 0;
        foreground = null;
        previousWindows = null;
        if (enabled) refreshWindows();
    }

    private void refreshWindows() {
        if (!active) return;
        Set<String> packages = new HashSet<>();
        try {
            List<AccessibilityWindowInfo> windows = getWindows();
            if (windows != null) for (AccessibilityWindowInfo window : windows) {
                if (window.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) continue;
                AccessibilityNodeInfo root = window.getRoot();
                if (root == null) continue;
                try {
                    CharSequence name = root.getPackageName();
                    if (name != null && name.length() > 0) packages.add(name.toString());
                } finally { root.recycle(); }
            }
        } catch (Throwable ignored) {
            foreground = null;
            return;
        }
        // An unknown foreground must never be interpreted as the home screen.
        foreground = packages.isEmpty() ? null : packages;
        if (foreground != null && !foreground.equals(previousWindows)) lastActivity = SystemClock.elapsedRealtime();
        previousWindows = foreground;
    }

    @Override public void onAccessibilityEvent(AccessibilityEvent event) {
        if (!active || event == null) return;
        switch (event.getEventType()) {
            case AccessibilityEvent.TYPE_VIEW_CLICKED:
            case AccessibilityEvent.TYPE_VIEW_LONG_CLICKED:
            case AccessibilityEvent.TYPE_VIEW_SCROLLED:
            case AccessibilityEvent.TYPE_VIEW_SELECTED:
            case AccessibilityEvent.TYPE_VIEW_FOCUSED:
            case AccessibilityEvent.TYPE_VIEW_TEXT_CHANGED:
            case AccessibilityEvent.TYPE_VIEW_TEXT_SELECTION_CHANGED:
            case AccessibilityEvent.TYPE_TOUCH_INTERACTION_START:
            case AccessibilityEvent.TYPE_TOUCH_INTERACTION_END:
                lastActivity = SystemClock.elapsedRealtime();
                if (foreground == null) refreshWindows();
                break;
            case AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED:
            case AccessibilityEvent.TYPE_WINDOWS_CHANGED:
                // Coalesce bursts, but invalidate stale foreground until refreshed.
                foreground = null;
                if (!refreshPending) { refreshPending = true; handler.postDelayed(refreshTask, 100L); }
                break;
            default: break;
        }
    }

    static void writeState(Bundle result) {
        ActivityAccessibilityService service = connected;
        boolean ready = service != null && service.active;
        result.putBoolean("accessibilityReady", ready);
        if (!ready) return;
        result.putLong("accessibilityLastActivity", service.lastActivity);
        Set<String> packages = service.foreground;
        if (packages != null) result.putStringArrayList("accessibilityForegroundPackages",
                new ArrayList<>(packages));
    }

    @Override public void onInterrupt() { }

    @Override public boolean onUnbind(Intent intent) {
        clearState();
        return super.onUnbind(intent);
    }

    @Override public void onDestroy() {
        clearState();
        super.onDestroy();
    }

    private void clearState() {
        handler.removeCallbacks(refreshTask);
        refreshPending = false;
        if (connected == this) connected = null;
        if (prefs != null) prefs.unregisterOnSharedPreferenceChangeListener(listener);
        active = false;
        foreground = null;
        lastActivity = 0;
    }
}
