package com.avrahamart.nightscreen;

import android.app.Activity;
import android.app.admin.DevicePolicyManager;
import android.app.AlertDialog;
import android.app.AppOpsManager;
import android.app.NotificationManager;
import android.content.ActivityNotFoundException;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.ColorDrawable;
import android.os.Build;
import android.os.Bundle;
import android.os.Process;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.Window;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.text.Editable;
import android.text.TextWatcher;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.content.pm.ResolveInfo;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Spinner;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import com.kosherjava.zmanim.hebrewcalendar.HebrewDateFormatter;
import com.kosherjava.zmanim.hebrewcalendar.JewishDate;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.text.Collator;
import java.util.Locale;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

public class SettingsActivity extends Activity {
    private static final int REQUEST_AUTO_START_NOTIFICATION_PERMISSION = 8143;
    private static final int SURFACE = Color.rgb(9, 19, 33);
    private static final int CARD_SURFACE = Color.rgb(20, 36, 56);
    private static final int CONTROL_SURFACE = Color.rgb(27, 47, 70);
    private static final int ICON_SURFACE = Color.rgb(36, 57, 80);
    private static final int ON_SURFACE = Color.rgb(239, 246, 255);
    private static final int MUTED = Color.rgb(156, 178, 203);
    private static final int OUTLINE = Color.rgb(62, 88, 116);
    private static final int CARD_OUTLINE = Color.rgb(42, 67, 95);
    private static final int TRACK = Color.rgb(62, 82, 105);
    private static final int ACCENT = Color.rgb(70, 200, 244);

    private SharedPreferences prefs;
    private LinearLayout content;
    private LinearLayout currentSettingsGroup;
    private LinearLayout currentSettingsGroupParent;
    private String currentSettingsGroupTitle;
    private LinearLayout clockDateCard;
    private LinearLayout playerFrameCard;
    private Switch showPlayerToggle;
    private Switch autoStartOnChargeToggle;
    private Switch autoStartOnDeviceLockToggle;
    private Switch autoStartOnBootToggle;
    private Switch autoStartOnWakeToggle;
    private Switch wakeOnTrackChangeToggle;
    private Switch autoStartOnIdleToggle;
    private Switch preventUseToggle;
    private Switch accessibilityDetectionToggle;
    private Switch excludedAppsToggle;
    private TextView activityCapabilityNotice;


    private TextView screenTitle;
    private TextView screenSubtitle;
    private ScrollView settingsScroll;
    private FrameLayout screenHeader;
    private LinearLayout headerTitleBlock;
    private View headerBack;
    private boolean refreshingPermissionSwitches;
    private int currentCategory = 0;
    private static final int CATEGORY_DASHBOARD = 0;
    private static final int CATEGORY_CLOCK_DATE = 1;
    private static final int CATEGORY_ACTIVITY = 2;
    private static final int CATEGORY_APPEARANCE = 3;
    private static final int CATEGORY_PLAYER = 4;
    private static final int CATEGORY_ADVANCED = 5;

    @Override
    protected void attachBaseContext(Context base) {
        super.attachBaseContext(SettingsUiScale.wrap(base));
    }

    @Override
    protected void onSaveInstanceState(Bundle outState) {
        outState.putInt("settingsCategory", currentCategory);
        super.onSaveInstanceState(outState);
    }

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        prefs = getSharedPreferences("settings", MODE_PRIVATE);
        // Convert the previous inverse preference once, preserving an explicit user choice.
        LockBehaviorPreferences.isPreventionEnabled(this);

        Window window = getWindow();
        window.setWindowAnimations(0);
        window.clearFlags(android.view.WindowManager.LayoutParams.FLAG_FULLSCREEN);
        window.setStatusBarColor(CARD_SURFACE);
        window.setNavigationBarColor(SURFACE);
        if (Build.VERSION.SDK_INT >= 29) {
            window.setStatusBarContrastEnforced(false);
            window.setNavigationBarContrastEnforced(false);
        }
        // Keep the system-bar layout space stable from the first frame. Using
        // insetsIgnoringVisibility prevents the content from moving when Android
        // finishes revealing bars after the Activity transition.
        window.getDecorView().setSystemUiVisibility(0);
        int initialTopInset = systemBarDimension("status_bar_height", dp(24));
        int initialBottomInset = systemBarDimension("navigation_bar_height", dp(24));
        if (Build.VERSION.SDK_INT >= 30) {
            window.setDecorFitsSystemWindows(false);
            try {
                android.view.WindowMetrics metrics = getWindowManager().getCurrentWindowMetrics();
                android.view.WindowInsets initialInsets = metrics.getWindowInsets();
                int barsType = android.view.WindowInsets.Type.statusBars()
                        | android.view.WindowInsets.Type.navigationBars();
                android.graphics.Insets bars = initialInsets.getInsetsIgnoringVisibility(barsType);
                initialTopInset = Math.max(initialTopInset, bars.top);
                initialBottomInset = bars.bottom;
            } catch (Throwable ignored) {
                // Stable resource dimensions remain available as a fallback.
            }
        }

        final int stableTopInset = initialTopInset;
        final int stableBottomInset = initialBottomInset;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        root.setTextDirection(View.TEXT_DIRECTION_RTL);
        SettingsUiScale.applySystemBarBackground(root, SURFACE, CARD_SURFACE);
        // Clip scrolling content to its own viewport, below the fixed header.
        root.setClipChildren(true);
        root.setClipToPadding(true);
        root.setPadding(0, initialTopInset, 0, initialBottomInset);
        if (Build.VERSION.SDK_INT >= 30) {
            root.setOnApplyWindowInsetsListener((view, insets) -> {
                android.graphics.Insets systemBars = insets.getInsetsIgnoringVisibility(
                        android.view.WindowInsets.Type.statusBars()
                                | android.view.WindowInsets.Type.navigationBars());
                view.setPadding(0, Math.max(stableTopInset, systemBars.top),
                        0, Math.max(stableBottomInset, systemBars.bottom));
                // Prevent the ScrollView and its children from applying the
                // same system-bar insets a second time.
                android.view.WindowInsets.Builder builder =
                        new android.view.WindowInsets.Builder(insets);
                int bars = android.view.WindowInsets.Type.statusBars()
                        | android.view.WindowInsets.Type.navigationBars();
                builder.setInsets(bars, android.graphics.Insets.NONE);
                builder.setInsetsIgnoringVisibility(bars, android.graphics.Insets.NONE);
                return builder.build();
            });
        }

        // FrameLayout keeps the heading independently positioned within the header.
        screenHeader = new FrameLayout(this);
        screenHeader.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        screenHeader.setPadding(dp(12), dp(12), dp(12), dp(12));
        SettingsUiScale.applyRoundedHeader(this, screenHeader, CARD_SURFACE, CARD_OUTLINE);

        headerTitleBlock = new LinearLayout(this);
        headerTitleBlock.setOrientation(LinearLayout.VERTICAL);
        headerTitleBlock.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        headerTitleBlock.setGravity(Gravity.CENTER);
        headerTitleBlock.setPadding(0, 0, 0, 0);

        screenTitle = textView(getString(R.string.settings_activity_text_001), 24, ON_SURFACE);
        screenTitle.setIncludeFontPadding(false);
        screenTitle.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        screenTitle.setLetterSpacing(-0.015f);
        screenTitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screenTitle.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        screenTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        headerTitleBlock.addView(screenTitle, new LinearLayout.LayoutParams(-1, -2));

        screenSubtitle = textView(getString(R.string.settings_activity_text_002), 16, MUTED);
        screenSubtitle.setIncludeFontPadding(false);
        screenSubtitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screenSubtitle.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        screenSubtitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        screenSubtitle.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        LinearLayout.LayoutParams headerSubtitleParams =
                new LinearLayout.LayoutParams(-1, -2);
        headerSubtitleParams.topMargin = 0;
        headerTitleBlock.addView(screenSubtitle, headerSubtitleParams);

        FrameLayout.LayoutParams titleBlockParams =
                new FrameLayout.LayoutParams(-1, -2, Gravity.CENTER);
        screenHeader.addView(headerTitleBlock, titleBlockParams);
        headerBack = SettingsUiScale.addBackButton(this, screenHeader, ON_SURFACE, this::onBackPressed);

        settingsScroll = new ScrollView(this);
        settingsScroll.setFillViewport(true);
        settingsScroll.setVerticalScrollBarEnabled(false);
        settingsScroll.setOverScrollMode(View.OVER_SCROLL_IF_CONTENT_SCROLLS);
        settingsScroll.setClipToPadding(true);
        settingsScroll.setClipChildren(true);
        settingsScroll.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        settingsScroll.setPadding(0, 0, 0, 0);

        LinearLayout scrollContent = new LinearLayout(this);
        scrollContent.setOrientation(LinearLayout.VERTICAL);
        scrollContent.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        scrollContent.setTextDirection(View.TEXT_DIRECTION_RTL);
        root.addView(screenHeader, new LinearLayout.LayoutParams(-1, -2));

        SettingsUiScale.addFixedHeaderGap(this, root);

        content = new LinearLayout(this);
        content.setOrientation(LinearLayout.VERTICAL);
        content.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        content.setTextDirection(View.TEXT_DIRECTION_RTL);
        content.setClipChildren(false);
        content.setClipToPadding(false);
        scrollContent.addView(content, new LinearLayout.LayoutParams(-1, -2));
        settingsScroll.addView(scrollContent, new ScrollView.LayoutParams(-1, -2));
        root.addView(settingsScroll, new LinearLayout.LayoutParams(-1, 0, 1f));

        buildDashboard();
        if (state != null && state.getInt("settingsCategory", CATEGORY_DASHBOARD) != CATEGORY_DASHBOARD) {
            showCategory(state.getInt("settingsCategory"));
        }

        setContentView(root);
    }

@Override
    public void onBackPressed() {
        if (currentCategory != CATEGORY_DASHBOARD) {
            buildDashboard();
        } else {
            super.onBackPressed();
        }
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (content != null) {
            // The Android-owned Dream selection is authoritative for the charging
            // route. Synchronize it before dependency validation and UI refresh.
            syncAndroidDreamChargeSetting();
            handlePlayerPermissionResult();
            handleChargerPermissionResult();
            handleLockStartPermissionResult();
            if (handlePendingFeaturePermission()) return;
            String disabledFeatures =
                    PermissionDependencySync.disableFeaturesWithoutPermissions(this);
            if (!disabledFeatures.isEmpty()) {
                AppToast.makeText(this, disabledFeatures, Toast.LENGTH_LONG).show();
            }
            refreshPermissionDependentToggles();
            LockScreenMonitorService.sync(this);
            NightScreenApplication.syncChargerReceiver(this);
            ensureAutoStartNotificationPermission();
            updateDeviceCapabilityNotice();
        }
    }

    private void buildDashboard() {
        currentCategory = CATEGORY_DASHBOARD;
        clockDateCard = null;
        playerFrameCard = null;
        activityCapabilityNotice = null;
if (content == null) return;
        if (settingsScroll != null) settingsScroll.setFillViewport(true);
        content.setPadding(dp(10), SettingsUiScale.scrollingHeaderGapPx(this), dp(10), 0);
        content.setLayoutParams(new LinearLayout.LayoutParams(-1, 0, 1f));
        content.removeAllViews();
        currentSettingsGroup = null;
        currentSettingsGroupParent = null;
        currentSettingsGroupTitle = null;
screenTitle.setText(getString(R.string.settings_activity_text_001));
        screenSubtitle.setText(getString(R.string.settings_activity_text_002));

        screenHeader.setVisibility(View.VISIBLE);
        // The dashboard uses only the right-aligned "הגדרות" title.
        screenHeader.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        screenHeader.setPadding(dp(12), dp(12), dp(12), dp(12));
        screenSubtitle.setVisibility(View.GONE);
        screenTitle.setTextSize(24);
        headerBack.setVisibility(View.VISIBLE);
        headerTitleBlock.setPadding(0, 0, dp(50), 0);
        headerTitleBlock.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screenTitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screenTitle.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        screenSubtitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        screenSubtitle.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);

        addDashboardButton(getString(R.string.settings_activity_text_003),
                getString(R.string.settings_activity_text_004),
                "power-category", CATEGORY_ACTIVITY);
        addDashboardButton(getString(R.string.settings_activity_text_005),
                getString(R.string.settings_activity_text_006),
                "palette", CATEGORY_APPEARANCE);
        addDashboardButton(getString(R.string.settings_activity_text_007),
                getString(R.string.settings_activity_text_008),
                "calendar-clock", CATEGORY_CLOCK_DATE);
        addDashboardButton(getString(R.string.settings_activity_text_009),
                getString(R.string.settings_activity_text_010),
                "music-note", CATEGORY_PLAYER);
        addDashboardButton(getString(R.string.settings_activity_text_011),
                getString(R.string.settings_activity_text_012),
                "tune", CATEGORY_ADVANCED);

        addDashboardNavigation();
        // Do not leave an extra gap below the final item at the bottom of the screen.
        if (content.getChildCount() > 0) {
            View lastItem = content.getChildAt(content.getChildCount() - 1);
            if (lastItem.getLayoutParams() instanceof LinearLayout.LayoutParams) {
                LinearLayout.LayoutParams lastParams =
                        (LinearLayout.LayoutParams) lastItem.getLayoutParams();
                lastParams.bottomMargin = dp(12);
                lastItem.setLayoutParams(lastParams);
            }
        }

        // The dashboard and every inner category share this ScrollView.
        // Reset its position when returning from a scrolled category.
        if (settingsScroll != null) {
            settingsScroll.scrollTo(0, 0);
            settingsScroll.post(() -> settingsScroll.scrollTo(0, 0));
        }
    }

    private LinearLayout.LayoutParams dashboardButtonParams() {
        LinearLayout.LayoutParams params =
                new LinearLayout.LayoutParams(-1, 0, 1f);
        params.bottomMargin = dp(7);
        return params;
    }

    private void addDashboardButton(String title, String description,
                                    String iconName, int category) {
        addDashboardActionButton(title, description, iconName,
                () -> showCategory(category));
    }

    private void addDashboardNavigation() {
        addDashboardActionButton(getString(R.string.settings_activity_text_013),
                getString(R.string.permissions_activity_text_002), "shield-alert",
                () -> startActivity(new Intent(this, PermissionsActivity.class)));
    }

    private void addDashboardNavigationButton(String title, String iconName,
                                              Runnable action) {
        addDashboardActionButton(title, null, iconName, action);
    }

    private void addDashboardActionButton(String title, String description,
                                          String iconName, Runnable action) {
        LinearLayout button = new LinearLayout(this);
        button.setOrientation(LinearLayout.HORIZONTAL);
        button.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        button.setGravity(Gravity.CENTER_VERTICAL);
        button.setPadding(dp(14), dp(12), dp(23), dp(12));
        button.setMinimumHeight(dp(99));
        button.setBackground(dashboardButtonOutline(CARD_SURFACE, dp(19), CARD_OUTLINE));
        button.setClickable(true);
        button.setFocusable(true);
        button.setContentDescription(description == null || description.isEmpty()
                ? title : title + ". " + description);

        FrameLayout iconBadge = new FrameLayout(this);
        iconBadge.setBackground(circleOutline(ICON_SURFACE, ACCENT));
        View glyph = makeIconGlyph(iconName, ACCENT);
        glyph.setTranslationX(0f);
        glyph.setTranslationY(0f);
        iconBadge.addView(glyph,
                new FrameLayout.LayoutParams(dp(35), dp(35), Gravity.CENTER));
        LinearLayout.LayoutParams iconParams =
                new LinearLayout.LayoutParams(dp(48), dp(48));
        iconParams.leftMargin = dp(8);
        button.addView(iconBadge, iconParams);

        LinearLayout copy = new LinearLayout(this);
        copy.setOrientation(LinearLayout.VERTICAL);
        copy.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        copy.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleView = textView(title, 20, ON_SURFACE);
        titleView.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        titleView.setIncludeFontPadding(false);
        titleView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        titleView.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        titleView.setTextDirection(View.TEXT_DIRECTION_RTL);
        copy.addView(titleView, new LinearLayout.LayoutParams(-1, -2));

        if (description != null && !description.isEmpty()) {
            TextView descriptionView = textView(description, 15, MUTED);
            descriptionView.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            descriptionView.setIncludeFontPadding(false);
            descriptionView.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            descriptionView.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            descriptionView.setTextDirection(View.TEXT_DIRECTION_RTL);
            descriptionView.setMaxLines(2);
            LinearLayout.LayoutParams descriptionParams =
                    new LinearLayout.LayoutParams(-1, -2);
            descriptionParams.topMargin = dp(3);
            copy.addView(descriptionView, descriptionParams);
        }

        button.addView(copy, new LinearLayout.LayoutParams(0, -2, 1f));

        button.setOnClickListener(v -> action.run());
        content.addView(button, dashboardButtonParams());
    }

    private void showCategory(int category) {
        currentCategory = category;
        screenHeader.setVisibility(View.VISIBLE);
        screenSubtitle.setVisibility(View.GONE);
        screenTitle.setTextSize(24);
        screenTitle.setText(getString(category == CATEGORY_CLOCK_DATE ? R.string.settings_activity_text_007
                : category == CATEGORY_ACTIVITY ? R.string.settings_activity_text_003
                : category == CATEGORY_APPEARANCE ? R.string.settings_activity_text_005
                : category == CATEGORY_PLAYER ? R.string.settings_activity_text_009
                : R.string.settings_activity_text_011));
        headerBack.setVisibility(View.VISIBLE);
        if (settingsScroll != null) settingsScroll.setFillViewport(true);
        content.setPadding(dp(10), SettingsUiScale.scrollingHeaderGapPx(this), dp(10), 0);
        content.setLayoutParams(new LinearLayout.LayoutParams(-1, -2));
        content.removeAllViews();
        currentSettingsGroup = null;
        currentSettingsGroupParent = null;
        currentSettingsGroupTitle = null;
        clockDateCard = null;
        playerFrameCard = null;
        activityCapabilityNotice = null;


        switch (category) {
            case CATEGORY_CLOCK_DATE:
                buildClockDateSettings();
                break;
            case CATEGORY_ACTIVITY:
                buildActivitySettings();
                break;
            case CATEGORY_APPEARANCE:
                buildAppearanceSettings();
                break;
            case CATEGORY_PLAYER:
                buildPlayerSettings();
                break;
            case CATEGORY_ADVANCED:
                buildAdvancedSettings();
                break;
            default:
                buildDashboard();
                return;
        }

        finishSettingsGroup();
        if (settingsScroll != null) {
            settingsScroll.scrollTo(0, 0);
            settingsScroll.post(() -> settingsScroll.scrollTo(0, 0));
        }
    }

    private void finishSettingsGroup() {
        if (currentSettingsGroup != null
                && currentSettingsGroupParent == content
                && currentSettingsGroup.getParent() == content) {
            // Keep the frame's internal padding unchanged; put the clearance
            // outside the last frame, matching the horizontal screen inset.
            currentSettingsGroup.setPadding(0, 0, 0, 0);
            LinearLayout.LayoutParams params =
                    (LinearLayout.LayoutParams) currentSettingsGroup.getLayoutParams();
            params.bottomMargin = dp(10);
            currentSettingsGroup.setLayoutParams(params);
        }
    }

    

    

    
    private void buildClockDateSettings() {
        addCheck(content, getString(R.string.settings_activity_text_015), "showHebrew", true);
        String[] hebrewDateFormats = {"plain", "yearArticle", "monthBet", "monthBetYearArticle"};
        addSpinner(content, getString(R.string.settings_activity_text_016),
                currentHebrewDateSamples(), hebrewDateFormats, "hebrewDateFormat");
        addCheck(content, getString(R.string.settings_activity_text_017), "showGregorian", true);
        String[] gregorianDateFormats = {
                "dd.MM.yyyy", "dd.MM.yy", "dd/MM/yy",
                "dd/MM/yyyy", "yyyy/MM/dd", getString(R.string.settings_activity_text_018)
        };
        addSpinner(content, getString(R.string.settings_activity_text_019),
                currentGregorianDateSamples(gregorianDateFormats),
                gregorianDateFormats, "gregorianDateFormat");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_020),
                new String[]{getString(R.string.settings_activity_text_021), getString(R.string.settings_activity_text_022)},
                new String[]{"24", "12"}, "timeFormat");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_023),
                new String[]{getString(R.string.settings_activity_text_024), getString(R.string.settings_activity_text_025)},
                new String[]{"digital", "analog"}, "clockDisplayMode");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_026),
                new String[]{getString(R.string.settings_activity_text_027), getString(R.string.settings_activity_text_028), getString(R.string.settings_activity_text_029)},
                new String[]{"numbers_only", "lines_only", "lines_numbers"}, "clockDialStyle");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_030),
                new String[]{getString(R.string.settings_activity_text_031), getString(R.string.settings_activity_text_032), getString(R.string.settings_activity_text_033), getString(R.string.settings_activity_text_034), getString(R.string.settings_activity_text_035)},
                new String[]{"60", "72", "84", "96", "108"}, "clockDateSize");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_036),
                new String[]{getString(R.string.settings_activity_text_037), getString(R.string.settings_activity_text_033), getString(R.string.settings_activity_text_038), getString(R.string.settings_activity_text_039)},
                new String[]{"-1", "0", "1", "2"}, "fontWeight");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_040),
                new String[]{getString(R.string.settings_activity_text_041), getString(R.string.settings_activity_text_042), getString(R.string.settings_activity_text_043)},
                new String[]{"right", "center", "left"}, "clockTextAlignment");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_044),
                new String[]{getString(R.string.settings_activity_text_045), getString(R.string.settings_activity_text_046), getString(R.string.settings_activity_text_047)},
                new String[]{"top", "upper", "middle"}, "clockDatePosition");
        addLineSlider(content, getString(R.string.settings_activity_text_048), "clockHorizontalOffset", -20, 20);
    }

    private String[] currentGregorianDateSamples(String[] patterns) {
        Calendar today = Calendar.getInstance();
        String[] samples = new String[patterns.length];
        for (int i = 0; i < patterns.length; i++) {
            Locale locale = getString(R.string.settings_activity_text_018).equals(patterns[i])
                    ? new Locale("he", "IL") : Locale.US;
            SimpleDateFormat formatter = new SimpleDateFormat(patterns[i], locale);
            formatter.setTimeZone(today.getTimeZone());
            samples[i] = formatter.format(today.getTime());
        }
        return samples;
    }

    private String[] currentHebrewDateSamples() {
        try {
            Calendar today = Calendar.getInstance();
            JewishDate jewishDate = new JewishDate(today);
            HebrewDateFormatter formatter = new HebrewDateFormatter();
            formatter.setHebrewFormat(true);
            formatter.setUseGershGershayim(true);
            formatter.setUseLongHebrewYears(false);
            String rawDate = formatter.format(jewishDate);
            return new String[]{
                    formatHebrewDateSample(rawDate, "plain"),
                    formatHebrewDateSample(rawDate, "yearArticle"),
                    formatHebrewDateSample(rawDate, "monthBet"),
                    formatHebrewDateSample(rawDate, "monthBetYearArticle")
            };
        } catch (Throwable ignored) {
            return new String[]{"", "", "", ""};
        }
    }

    private String formatHebrewDateSample(String rawDate, String format) {
        String normalized = rawDate
                .replace(getString(R.string.settings_activity_text_049), getString(R.string.settings_activity_text_050))
                .replace(getString(R.string.settings_activity_text_051), getString(R.string.settings_activity_text_050))
                .replace(getString(R.string.settings_activity_text_052), getString(R.string.settings_activity_text_050))
                .replace("׳", "'")
                .replace("״", "\"")
                .replace("’", "'")
                .replace("”", "\"")
                .replace("“", "\"");
        int firstSpace = normalized.indexOf(' ');
        int lastSpace = normalized.lastIndexOf(' ');
        if (firstSpace <= 0 || lastSpace <= firstSpace) return normalized;
        String day = normalized.substring(0, firstSpace);
        String month = normalized.substring(firstSpace + 1, lastSpace);
        String year = normalized.substring(lastSpace + 1);
        if ("monthBet".equals(format) || "monthBetYearArticle".equals(format)) {
            month = getString(R.string.settings_activity_text_053) + month;
        }
        if ("yearArticle".equals(format) || "monthBetYearArticle".equals(format)) {
            year = getString(R.string.settings_activity_text_054) + year;
        }
        return day + " " + month + " " + year;
    }

    
    private void buildActivitySettings() {
        LinearLayout durationCard = addSegmentedChoices(content, getString(R.string.settings_activity_text_056),
                new String[]{getString(R.string.settings_activity_text_057), getString(R.string.settings_activity_text_058), getString(R.string.settings_activity_text_059), getString(R.string.settings_activity_text_060)},
                new String[]{"device", "1", "5", "0"}, "screenSaverDuration");
        addActivityCapabilityNotice(durationCard);
        addCheck(content, getString(R.string.settings_activity_text_061), "preventLockWhileActive", false);
        addCheck(content, getString(R.string.settings_activity_text_062), "continueOnLockScreen", false);
        addCheck(content, getString(R.string.settings_activity_text_063), "autoStartOnDeviceLock", false);
        addCheck(content, getString(R.string.settings_activity_text_064), "autoStartOnBoot", false);
        addCheck(content, getString(R.string.settings_activity_text_065), "autoStartOnWake", false);
        addCheck(content, getString(R.string.settings_activity_text_066), "autoStartOnCharge", false);
        addCheck(content, getString(R.string.settings_activity_text_270), "autoStartOnIdle", false);
        addDiscreteSlider(content, getString(R.string.settings_activity_text_271),
                new String[]{getString(R.string.settings_activity_text_296),
                        getString(R.string.settings_activity_text_297),
                        getString(R.string.settings_activity_text_298),
                        getString(R.string.settings_activity_text_299),
                        getString(R.string.settings_activity_text_300)},
                new String[]{"30", "60", "120", "300", "600"}, "idleWaitSeconds");
        addCheck(content, getString(R.string.settings_activity_text_068), "noShutdownWhileCharging", false);
        addSegmentedChoices(content, getString(R.string.settings_activity_text_069),
                new String[]{getString(R.string.settings_activity_text_070), getString(R.string.settings_activity_text_071), getString(R.string.settings_activity_text_072), getString(R.string.settings_activity_text_073)},
                new String[]{"off", "percent", "icon", "icon_percent"},
                "chargingBatteryDisplayMode");
        addCheck(content, getString(R.string.settings_activity_text_266), "wakeOnTrackChange", false);
    }

    private void addExcludedAppsPicker(LinearLayout parent) {
        LinearLayout card = parent;
        Button choose = makeActionButton(getString(R.string.settings_activity_text_074));
        choose.setBackground(roundOutline(ACCENT, dp(12), ACCENT));
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(-2, dp(42));
        buttonParams.gravity = Gravity.CENTER_HORIZONTAL;
        buttonParams.topMargin = dp(14);
        card.addView(choose, buttonParams);
        choose.setOnClickListener(v -> {
            if (!hasUsageAccess()) {
                AppToast.makeText(this,
                        getString(R.string.settings_activity_text_075),
                        Toast.LENGTH_LONG).show();
                try {
                    startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
                } catch (Throwable ignored) {
                    AppToast.makeText(this, getString(R.string.settings_activity_text_076),
                            Toast.LENGTH_LONG).show();
                }
                return;
            }
            showExcludedAppsDialog();
        });
    }

    private boolean hasUsageAccess() {
        try {
            AppOpsManager manager = (AppOpsManager) getSystemService(APP_OPS_SERVICE);
            if (manager == null) return false;
            return manager.checkOpNoThrow(AppOpsManager.OPSTR_GET_USAGE_STATS,
                    Process.myUid(), getPackageName()) == AppOpsManager.MODE_ALLOWED;
        } catch (Throwable ignored) {
            return false;
        }
    }

    private static int appNameSortGroup(String label) {
        if (label == null) return 2;
        for (int offset = 0; offset < label.length();) {
            int codePoint = label.codePointAt(offset);
            offset += Character.charCount(codePoint);
            if (!Character.isLetter(codePoint)) continue;
            Character.UnicodeScript script = Character.UnicodeScript.of(codePoint);
            if (script == Character.UnicodeScript.HEBREW) return 0;
            if (script == Character.UnicodeScript.LATIN) return 1;
            return 2;
        }
        return 2;
    }

    private void showExcludedAppsDialog() {
        PackageManager pm = getPackageManager();
        Set<String> selected = new HashSet<>(
                prefs.getStringSet("excludedForegroundPackages", Collections.emptySet()));

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setPadding(dp(16), dp(14), dp(16), dp(14));
        panel.setBackground(roundOutline(CARD_SURFACE, dp(18), CARD_OUTLINE));

        TextView title = textView(getString(R.string.settings_activity_text_077), 21, ON_SURFACE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        panel.addView(title, new LinearLayout.LayoutParams(-1, -2));
        SettingsUiScale.addDialogDivider(this, panel, CARD_OUTLINE);

        EditText search = new EditText(this);
        search.setSingleLine(true);
        search.setTextSize(16);
        search.setGravity(Gravity.CENTER);
        search.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        search.setTextColor(ON_SURFACE);
        search.setHintTextColor(MUTED);
        search.setHint(getString(R.string.settings_activity_text_280));
        search.setPadding(dp(12), 0, dp(12), 0);
        search.setBackground(roundOutline(CONTROL_SURFACE, dp(10), OUTLINE));
        LinearLayout.LayoutParams searchParams = new LinearLayout.LayoutParams(-1, dp(42));
        searchParams.topMargin = dp(8);
        panel.addView(search, searchParams);

        LinearLayout filterRow = new LinearLayout(this);
        filterRow.setOrientation(LinearLayout.HORIZONTAL);
        filterRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        filterRow.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams filterParams = new LinearLayout.LayoutParams(-1, dp(38));
        filterParams.topMargin = dp(9);
        panel.addView(filterRow, filterParams);

        String[] filterLabels = {
                getString(R.string.settings_activity_text_286),
                getString(R.string.settings_activity_text_287)
        };
        TextView[] filterButtons = new TextView[filterLabels.length];
        final int[] activeFilter = {0};
        for (int i = 0; i < filterLabels.length; i++) {
            final int index = i;
            TextView filter = textView(filterLabels[i], 15,
                    index == activeFilter[0] ? Color.rgb(7, 31, 49) : ON_SURFACE);
            filter.setGravity(Gravity.CENTER);
            filter.setSingleLine(true);
            filter.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            filter.setPadding(dp(4), 0, dp(4), 0);
            filter.setBackground(roundOutline(
                    index == activeFilter[0] ? ACCENT : CONTROL_SURFACE,
                    dp(9), index == activeFilter[0] ? ACCENT : OUTLINE));
            filter.setClickable(true);
            filter.setFocusable(true);
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(0, dp(34), 1f);
            if (i > 0) params.rightMargin = dp(6);
            filterRow.addView(filter, params);
            filterButtons[i] = filter;
        }

        TextView loading = textView(getString(R.string.settings_activity_text_288), 14, MUTED);
        loading.setGravity(Gravity.CENTER);
        LinearLayout.LayoutParams loadingParams = new LinearLayout.LayoutParams(-1, dp(34));
        loadingParams.topMargin = dp(4);
        panel.addView(loading, loadingParams);

        class PickerEntry {
            final ApplicationInfo info;
            final String packageName;
            final String label;
            final boolean systemApp;

            PickerEntry(ApplicationInfo app, String appLabel) {
                info = app;
                packageName = app.packageName;
                label = appLabel;
                systemApp = (app.flags & (ApplicationInfo.FLAG_SYSTEM
                        | ApplicationInfo.FLAG_UPDATED_SYSTEM_APP)) != 0;
            }
        }
        class RowHolder {
            android.widget.ImageView icon;
            CheckBox check;
        }

        ArrayList<PickerEntry> allEntries = new ArrayList<>();
        ArrayList<PickerEntry> visibleEntries = new ArrayList<>();
        android.util.LruCache<String, android.graphics.drawable.Drawable> iconCache =
                new android.util.LruCache<>(48);
        Set<String> iconsLoading = java.util.concurrent.ConcurrentHashMap.newKeySet();
        java.util.concurrent.ExecutorService loader =
                java.util.concurrent.Executors.newFixedThreadPool(2);
        android.os.Handler mainHandler = new android.os.Handler(android.os.Looper.getMainLooper());
        java.util.concurrent.atomic.AtomicBoolean dismissed =
                new java.util.concurrent.atomic.AtomicBoolean(false);
        final boolean[] loadFinished = {false};

        android.widget.BaseAdapter adapter = new android.widget.BaseAdapter() {
            @Override public int getCount() { return visibleEntries.size(); }
            @Override public PickerEntry getItem(int position) { return visibleEntries.get(position); }
            @Override public long getItemId(int position) { return position; }

            @Override public View getView(int position, View convertView,
                                          android.view.ViewGroup parent) {
                RowHolder holder;
                if (convertView == null) {
                    LinearLayout row = new LinearLayout(SettingsActivity.this);
                    row.setOrientation(LinearLayout.HORIZONTAL);
                    row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                    row.setGravity(Gravity.CENTER_VERTICAL);
                    row.setPadding(dp(8), dp(4), dp(8), dp(4));
                    row.setBackground(roundOutline(CONTROL_SURFACE, dp(9), CARD_OUTLINE));
                    holder = new RowHolder();
                    holder.icon = new android.widget.ImageView(SettingsActivity.this);
                    holder.icon.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
                    row.addView(holder.icon, new LinearLayout.LayoutParams(dp(30), dp(30)));
                    holder.check = new CheckBox(SettingsActivity.this);
                    holder.check.setTextSize(15);
                    holder.check.setGravity(Gravity.CENTER);
                    holder.check.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                    holder.check.setTextColor(ON_SURFACE);
                    holder.check.setSingleLine(true);
                    holder.check.setEllipsize(android.text.TextUtils.TruncateAt.END);
                    holder.check.setButtonTintList(new ColorStateList(
                            new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                            new int[]{ACCENT, MUTED}));
                    LinearLayout.LayoutParams checkParams =
                            new LinearLayout.LayoutParams(0, -1, 1f);
                    checkParams.rightMargin = dp(7);
                    row.addView(holder.check, checkParams);
                    row.setTag(holder);
                    convertView = row;
                } else {
                    holder = (RowHolder) convertView.getTag();
                }

                PickerEntry entry = getItem(position);
                holder.check.setOnCheckedChangeListener(null);
                holder.check.setText(entry.label);
                holder.check.setTag(entry.packageName);
                holder.check.setChecked(selected.contains(entry.packageName));
                holder.check.setOnCheckedChangeListener((button, checked) -> {
                    String packageName = String.valueOf(button.getTag());
                    if (checked) selected.add(packageName);
                    else selected.remove(packageName);
                });
                RowHolder currentHolder = holder;
                convertView.setOnClickListener(v ->
                        currentHolder.check.setChecked(!currentHolder.check.isChecked()));

                android.graphics.drawable.Drawable cached = iconCache.get(entry.packageName);
                if (cached != null) {
                    android.graphics.drawable.Drawable.ConstantState state = cached.getConstantState();
                    holder.icon.setImageDrawable(state == null ? cached : state.newDrawable(getResources()));
                } else {
                    holder.icon.setImageResource(android.R.drawable.sym_def_app_icon);
                    if (iconsLoading.add(entry.packageName)) {
                        String packageName = entry.packageName;
                        try {
                            loader.execute(() -> {
                                try {
                                    android.graphics.drawable.Drawable drawable =
                                            pm.getApplicationIcon(entry.info);
                                    if (drawable != null) iconCache.put(packageName, drawable);
                                } catch (Throwable ignored) {
                                } finally {
                                    iconsLoading.remove(packageName);
                                }
                                mainHandler.post(() -> {
                                    if (!dismissed.get()) notifyDataSetChanged();
                                });
                            });
                        } catch (java.util.concurrent.RejectedExecutionException ignored) {
                            iconsLoading.remove(packageName);
                        }
                    }
                }
                return convertView;
            }
        };

        FrameLayout listFrame = new FrameLayout(this);
        android.widget.ListView list = new android.widget.ListView(this);
        list.setAdapter(adapter);
        list.setDivider(null);
        list.setSelector(android.R.color.transparent);
        list.setVerticalScrollBarEnabled(false);
        list.setCacheColorHint(Color.TRANSPARENT);
        list.setItemsCanFocus(false);
        listFrame.addView(list, new FrameLayout.LayoutParams(-1, -1));

        TextView empty = textView(getString(R.string.settings_activity_text_281), 16, MUTED);
        empty.setGravity(Gravity.CENTER);
        listFrame.addView(empty, new FrameLayout.LayoutParams(-1, -1));
        list.setEmptyView(empty);

        LinearLayout.LayoutParams listParams = new LinearLayout.LayoutParams(-1, 0, 1f);
        listParams.topMargin = dp(3);
        listParams.bottomMargin = dp(8);
        panel.addView(listFrame, listParams);

        Runnable updateFilterButtons = () -> {
            for (int i = 0; i < filterButtons.length; i++) {
                boolean active = i == activeFilter[0];
                filterButtons[i].setTextColor(active ? Color.rgb(7, 31, 49) : ON_SURFACE);
                filterButtons[i].setBackground(roundOutline(
                        active ? ACCENT : CONTROL_SURFACE,
                        dp(9), active ? ACCENT : OUTLINE));
            }
        };
        Runnable applyFilters = () -> {
            visibleEntries.clear();
            String query = search.getText() == null ? ""
                    : search.getText().toString().trim().toLowerCase(Locale.ROOT);
            for (PickerEntry entry : allEntries) {
                if (activeFilter[0] == 0 && entry.systemApp) continue;
                if (activeFilter[0] == 1 && !entry.systemApp) continue;
                if (!query.isEmpty()
                        && !entry.label.toLowerCase(Locale.ROOT).contains(query)
                        && !entry.packageName.toLowerCase(Locale.ROOT).contains(query)) continue;
                visibleEntries.add(entry);
            }
            adapter.notifyDataSetChanged();
            loading.setVisibility(loadFinished[0] ? View.GONE : View.VISIBLE);
        };
        for (int i = 0; i < filterButtons.length; i++) {
            final int index = i;
            filterButtons[i].setOnClickListener(v -> {
                activeFilter[0] = index;
                updateFilterButtons.run();
                applyFilters.run();
            });
        }
        search.addTextChangedListener(new TextWatcher() {
            @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) { }
            @Override public void onTextChanged(CharSequence s, int start, int before, int count) {
                applyFilters.run();
            }
            @Override public void afterTextChanged(Editable s) { }
        });
        updateFilterButtons.run();

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        TextView save = textView(getString(R.string.settings_activity_text_079), 17,
                Color.rgb(7, 31, 49));
        save.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        save.setGravity(Gravity.CENTER);
        save.setBackground(roundOutline(ACCENT, dp(10), ACCENT));
        save.setClickable(true);
        TextView cancel = textView(getString(R.string.settings_activity_text_078), 17, ON_SURFACE);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(roundOutline(CONTROL_SURFACE, dp(10), OUTLINE));
        cancel.setClickable(true);
        LinearLayout.LayoutParams buttonParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
        actions.addView(save, buttonParams);
        LinearLayout.LayoutParams cancelParams = new LinearLayout.LayoutParams(0, dp(42), 1f);
        cancelParams.rightMargin = dp(8);
        actions.addView(cancel, cancelParams);
        panel.addView(actions, new LinearLayout.LayoutParams(-1, dp(42)));

        AlertDialog dialog = new AlertDialog.Builder(this).setView(panel).create();
        cancel.setOnClickListener(v -> dialog.dismiss());
        save.setOnClickListener(v -> {
            prefs.edit().putStringSet("excludedForegroundPackages",
                    new HashSet<>(selected)).apply();
            dialog.dismiss();
        });
        dialog.setOnDismissListener(ignored -> {
            dismissed.set(true);
            loader.shutdownNow();
            iconCache.evictAll();
        });
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            window.setLayout(Math.min(dp(460), metrics.widthPixels - dp(32)),
                    Math.min(dp(560), metrics.heightPixels - dp(100)));
        }

        // Package enumeration, sorting and icon loading run off the settings UI thread.
        loader.execute(() -> {
            ArrayList<PickerEntry> loaded = new ArrayList<>();
            try {
                Intent launcherIntent = new Intent(Intent.ACTION_MAIN);
                launcherIntent.addCategory(Intent.CATEGORY_LAUNCHER);
                // Launcher activities are commonly declared with MAIN + LAUNCHER
                // but without CATEGORY_DEFAULT. MATCH_DEFAULT_ONLY therefore hides
                // many installed apps from this picker.
                List<ResolveInfo> launchActivities =
                        pm.queryIntentActivities(launcherIntent, 0);
                Set<String> includedPackages = new HashSet<>();
                for (ResolveInfo launchActivity : launchActivities) {
                    if (dismissed.get() || launchActivity.activityInfo == null
                            || !launchActivity.activityInfo.exported
                            || !launchActivity.activityInfo.enabled) continue;
                    ApplicationInfo app = launchActivity.activityInfo.applicationInfo;
                    if (app == null || !app.enabled || getPackageName().equals(app.packageName)
                            || !includedPackages.add(app.packageName)) continue;
                    String appLabel;
                    try { appLabel = String.valueOf(pm.getApplicationLabel(app)); }
                    catch (Throwable ignored) { appLabel = app.packageName; }
                    loaded.add(new PickerEntry(app, appLabel));
                }
                Collator hebrewCollator = Collator.getInstance(new Locale("he", "IL"));
                Collator latinCollator = Collator.getInstance(Locale.US);
                loaded.sort((left, right) -> {
                    int leftGroup = appNameSortGroup(left.label);
                    int rightGroup = appNameSortGroup(right.label);
                    if (leftGroup != rightGroup) return Integer.compare(leftGroup, rightGroup);
                    Collator collator = leftGroup == 0 ? hebrewCollator : latinCollator;
                    int byName = collator.compare(left.label, right.label);
                    return byName != 0 ? byName
                            : left.packageName.compareTo(right.packageName);
                });
            } catch (Throwable ignored) {
            }
            mainHandler.post(() -> {
                if (dismissed.get()) return;
                allEntries.clear();
                allEntries.addAll(loaded);
                loadFinished[0] = true;
                loading.setVisibility(View.GONE);
                applyFilters.run();
            });
        });
    }

    private void buildAppearanceSettings() {
        addColorChoices(content, getString(R.string.settings_activity_text_080),
                new String[]{getString(R.string.settings_activity_text_081), getString(R.string.settings_activity_text_082), getString(R.string.settings_activity_text_083), getString(R.string.settings_activity_text_084),
                        getString(R.string.settings_activity_text_085), getString(R.string.settings_activity_text_086), getString(R.string.settings_activity_text_087), getString(R.string.settings_activity_text_088)},
                new String[]{"#000000", "#142438", "#091321", "#12313A",
                        "#252B33", "#20362E", "#193740", "#303943"},
                "screenBackgroundColor");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_089),
                new String[]{getString(R.string.settings_activity_text_090), getString(R.string.settings_activity_text_091), getString(R.string.settings_activity_text_092), getString(R.string.settings_activity_text_093)},
                new String[]{"solid", "gradient", "glow", "vignette"}, "backgroundStyle");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_094),
                new String[]{getString(R.string.settings_activity_text_057),
                        getString(R.string.settings_activity_text_310),
                        getString(R.string.settings_activity_text_311),
                        getString(R.string.settings_activity_text_312),
                        getString(R.string.settings_activity_text_313)},
                new String[]{"-1", "25", "50", "75", "100"}, "screenBrightness");
        addSpinner(content, getString(R.string.settings_activity_text_095),
                new String[]{getString(R.string.settings_activity_text_096), "DL Adva", "Keter Aram Tsova", "Shofar",
                        "Gveret Levin", "Yehuda CLM", "Stam Ashkenaz", "DL Apollo Black",
                        "DL Normador", "Ozrad CLM Bold", "Haim FB Black", "Coming Soon",
                        "Short Stack"},
                new String[]{"sans-serif", "custom:DL Adva.ttf",
                        "custom:KeterAramTsova.ttf", "custom:ShofarRegular.ttf",
                        "custom:gveretlevi-regular.ttf", "custom:yehudaclm-light.ttf",
                        "custom:Ashkenazi-Stam.ttf", "custom:DL ApolloBlack.ttf",
                        "custom:DL Normador.TTF", "custom:OzradCLM-Bold.otf",
                        "custom:fmhaimblack.ttf", "custom:ComingSoon.ttf",
                        "custom:ShortStack-Regular.ttf"}, "fontFamily");
        addColorChoices(content, getString(R.string.settings_activity_text_097),
                new String[]{getString(R.string.settings_activity_text_098), getString(R.string.settings_activity_text_099), getString(R.string.settings_activity_text_100), getString(R.string.settings_activity_text_101), getString(R.string.settings_activity_text_102)},
                new String[]{"white", "blue", "silver", "gray", "light"}, "fontColor");
    }

    
    private void buildPlayerSettings() {
        addSegmentedChoices(content, getString(R.string.settings_activity_text_103),
                new String[]{getString(R.string.settings_activity_text_104), getString(R.string.settings_activity_text_105), getString(R.string.settings_activity_text_106)},
                new String[]{"off", "on", "start"}, "playerDisplayMode");
        addCheck(content, getString(R.string.settings_activity_text_107), "showDetails", getBool("showDetails", true));
        addSegmentedChoices(content, getString(R.string.settings_activity_text_108),
                new String[]{getString(R.string.settings_activity_text_104), getString(R.string.settings_activity_text_105), getString(R.string.settings_activity_text_106)},
                new String[]{"off", "on", "start"}, "playerControlsDisplayMode");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_109),
                new String[]{getString(R.string.settings_activity_text_031), getString(R.string.settings_activity_text_032), getString(R.string.settings_activity_text_034), getString(R.string.settings_activity_text_035)},
                new String[]{"14", "17", "20", "23"}, "playerSize");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_110),
                new String[]{getString(R.string.settings_activity_text_111), getString(R.string.settings_activity_text_112)},
                new String[]{"lower", "bottom"}, "playerPosition");
        addSegmentedChoices(content, getString(R.string.settings_activity_text_040),
                new String[]{getString(R.string.settings_activity_text_041), getString(R.string.settings_activity_text_042), getString(R.string.settings_activity_text_043)},
                new String[]{"right", "center", "left"}, "playerTextAlignment");
        addLineSlider(content, getString(R.string.settings_activity_text_113), "playerHorizontalOffset", -20, 20);
        addCheck(content, getString(R.string.settings_activity_text_114), "frameEnabled", false);
        addCheck(content, getString(R.string.settings_activity_text_115), "frameUseAlbumArt",
                getBool("frameUseAlbumArt", true));
        addColorChoices(content, getString(R.string.settings_activity_text_116),
                new String[]{getString(R.string.settings_activity_text_098), getString(R.string.settings_activity_text_099), getString(R.string.settings_activity_text_100), getString(R.string.settings_activity_text_101), getString(R.string.settings_activity_text_102)},
                new String[]{"white", "blue", "silver", "gray", "light"}, "frameColor");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_117),
                new String[]{getString(R.string.settings_activity_text_037), getString(R.string.settings_activity_text_033), getString(R.string.settings_activity_text_039)},
                new String[]{"1", "2", "3"}, "frameWidth");
        addDiscreteSlider(content, getString(R.string.settings_activity_text_118),
                new String[]{getString(R.string.settings_activity_text_119), getString(R.string.settings_activity_text_120), getString(R.string.settings_activity_text_121)},
                new String[]{"0", "10", "20"}, "frameRadius");
    }

    
    private void buildAdvancedSettings() {
        if (!prefs.contains("playerStartDurationSeconds")) {
            prefs.edit().putInt("playerStartDurationSeconds", 6).apply();
        }
        if (!prefs.contains("batteryProtectionThreshold")) {
            prefs.edit().putInt("batteryProtectionThreshold", 20).apply();
        }
        if ("system".equals(getString("timeFormat", "24"))) {
            prefs.edit().putString("timeFormat", "24").apply();
        }
        String[] hourNames = new String[24];
        String[] hourValues = new String[24];
        for (int hour = 0; hour < 24; hour++) {
            hourNames[hour] = String.format(Locale.US, "%02d:00", hour);
            hourValues[hour] = String.valueOf(hour);
        }
        LinearLayout nightModeCard = addCheck(
                content, getString(R.string.settings_activity_text_122),
                "nightModeEnabled", false);
        addNightModeHoursSection(nightModeCard, hourNames, hourValues);

        addDiscreteSlider(content, getString(R.string.settings_activity_text_284),
                new String[]{getString(R.string.settings_activity_text_301),
                        getString(R.string.settings_activity_text_302),
                        getString(R.string.settings_activity_text_303),
                        getString(R.string.settings_activity_text_304)},
                new String[]{"3", "6", "10", "15"}, "playerStartDurationSeconds");

        addCheck(content, getString(R.string.settings_activity_text_125),
                "batteryProtectionEnabled", false);
        addDiscreteSlider(content, getString(R.string.settings_activity_text_126),
                new String[]{getString(R.string.settings_activity_text_305),
                        getString(R.string.settings_activity_text_306),
                        getString(R.string.settings_activity_text_307),
                        getString(R.string.settings_activity_text_308),
                        getString(R.string.settings_activity_text_309)},
                new String[]{"10", "15", "20", "25", "30"},
                "batteryProtectionThreshold");
        addBatteryProtectionActions(content);

        addCheck(content, getString(R.string.settings_activity_text_127),
                "useAndroidDreamForCharging", getBool("useAndroidDreamForCharging", false));

        addCheck(content, getString(R.string.settings_activity_text_067),
                "autoStartOnlyWhenLocked", false);
        addCheck(content, getString(R.string.settings_activity_text_129),
                "preventAutoStartDuringUse", false);
        addCheck(content, getString(R.string.settings_activity_text_128),
                "pauseWhenExcludedAppActive", false);
        if (currentSettingsGroup != null && currentSettingsGroup.getChildCount() > 1) {
            View exclusionCard = currentSettingsGroup.getChildAt(
                    currentSettingsGroup.getChildCount() - 1);
            if (exclusionCard instanceof LinearLayout) {
                addExcludedAppsPicker((LinearLayout) exclusionCard);
            }
        }
        addCheck(content, getString(R.string.accessibility_detection_title),
                "accessibilityDetection", false);
        addCheck(content, getString(R.string.settings_activity_text_130),
                "settingsButtonAlwaysVisible", false);
        addDisplayProfiles(content);
        addResetAllSettingsControl(content);
    }

    private void addBatteryProtectionActions(LinearLayout parent) {
        LinearLayout card = addSettingCard(parent, getString(R.string.battery_action_title),
                "batteryProtectionAction");
        int[] labels = {R.string.battery_action_dim, R.string.battery_action_block,
                R.string.battery_action_close};
        int[] actions = {BatteryProtection.DIM, BatteryProtection.BLOCK, BatteryProtection.CLOSE};
        for (int index = 0; index < labels.length; index++) {
            final int action = actions[index];
            CheckBox check = new CheckBox(this);
            check.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            check.setTextDirection(View.TEXT_DIRECTION_RTL);
            check.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            check.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            check.setText(getString(labels[index]));
            check.setTextSize(16);
            check.setTextColor(ON_SURFACE);
            check.setButtonTintList(new ColorStateList(
                    new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                    new int[]{ACCENT, MUTED}));
            check.setMinimumHeight(dp(44));
            check.setPadding(dp(4), 0, dp(4), 0);
            check.setChecked(BatteryProtection.includes(BatteryProtection.actions(prefs), action));
            check.setOnCheckedChangeListener((button, checked) -> {
                int next = BatteryProtection.withAction(BatteryProtection.actions(prefs), action, checked);
                prefs.edit().putInt(BatteryProtection.ACTIONS_KEY, next).apply();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.leftMargin = dp(11);
            params.rightMargin = dp(11);
            if (index == 0) params.topMargin = dp(7);
            card.addView(check, params);
        }
    }

    private void addDisplayProfiles(LinearLayout parent) {
        LinearLayout card = addSettingCard(parent, getString(R.string.display_profiles_title), "displayProfiles");
        int[] titles = {R.string.display_profile_day, R.string.display_profile_night, R.string.display_profile_charge};
        // Use the same label typography and physical alignment as the night-mode hour rows.
        Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        labelPaint.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        labelPaint.setTextSize(15f * getResources().getDisplayMetrics().scaledDensity);
        float widestLabel = 0f;
        for (int title : titles) {
            widestLabel = Math.max(widestLabel, labelPaint.measureText(getString(title)));
        }
        int labelWidth = (int) Math.ceil(widestLabel) + dp(2);
        for (int index = 0; index < titles.length; index++) {
            final int slot = index;
            LinearLayout row = new LinearLayout(this);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            row.setTextDirection(View.TEXT_DIRECTION_RTL);
            row.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);

            Button load = makeProfileButton(getString(R.string.display_profile_load), false);
            Button save = makeProfileButton(getString(R.string.settings_activity_text_079), true);
            LinearLayout.LayoutParams loadParams = new LinearLayout.LayoutParams(0, dp(40), 1f);
            loadParams.rightMargin = dp(8);
            row.addView(load, loadParams);
            row.addView(save, new LinearLayout.LayoutParams(0, dp(40), 1f));

            TextView label = textView(getString(titles[index]), 15, ON_SURFACE);
            label.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            label.setIncludeFontPadding(false);
            label.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            label.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            label.setTextDirection(View.TEXT_DIRECTION_RTL);
            LinearLayout.LayoutParams labelParams = new LinearLayout.LayoutParams(labelWidth, -2);
            labelParams.leftMargin = dp(9);
            row.addView(label, labelParams);

            load.setEnabled(DisplayProfiles.exists(prefs, slot));
            save.setOnClickListener(view -> {
                if (DisplayProfiles.save(prefs, slot)) {
                    load.setEnabled(true);
                    AppToast.makeText(this, getString(R.string.display_profile_saved), Toast.LENGTH_SHORT).show();
                } else AppToast.makeText(this, getString(R.string.display_profile_error), Toast.LENGTH_LONG).show();
            });
            load.setOnClickListener(view -> {
                if (DisplayProfiles.load(prefs, slot)) {
                    AppToast.makeText(this, getString(R.string.display_profile_loaded), Toast.LENGTH_SHORT).show();
                    showCategory(currentCategory);
                } else AppToast.makeText(this, getString(R.string.display_profile_error), Toast.LENGTH_LONG).show();
            });
            LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
            params.leftMargin = dp(5);
            params.rightMargin = dp(42);
            params.topMargin = dp(index == 0 ? 8 : 2);
            card.addView(row, params);
        }
    }

    private Button makeProfileButton(String text, boolean primary) {
        Button button = makeActionButton(text);
        button.setTextSize(15);
        button.setPadding(dp(8), 0, dp(8), 0);
        button.setGravity(Gravity.CENTER);
        button.setElevation(0);
        button.setStateListAnimator(null);
        android.graphics.drawable.StateListDrawable background =
                new android.graphics.drawable.StateListDrawable();
        background.addState(new int[]{-android.R.attr.state_enabled},
                roundOutline(CONTROL_SURFACE, dp(12), CARD_OUTLINE));
        background.addState(new int[]{android.R.attr.state_pressed},
                roundOutline(primary ? ON_SURFACE : ICON_SURFACE, dp(12), ACCENT));
        background.addState(new int[]{},
                roundOutline(primary ? ACCENT : CONTROL_SURFACE, dp(12),
                        primary ? ACCENT : OUTLINE));
        button.setBackground(background);
        button.setTextColor(new ColorStateList(
                new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
                new int[]{MUTED, primary ? Color.rgb(7, 31, 49) : ON_SURFACE}));
        return button;
    }

    private void addResetAllSettingsControl(LinearLayout parent) {
        LinearLayout card = addSettingCard(parent,
                getString(R.string.settings_activity_text_290), "resetAllSettings");
        Button resetButton = makeActionButton(getString(R.string.settings_activity_text_291));
        resetButton.setBackground(roundOutline(ACCENT, dp(12), ACCENT));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, dp(42));
        params.gravity = Gravity.CENTER_HORIZONTAL;
        params.topMargin = dp(14);
        card.addView(resetButton, params);
        resetButton.setOnClickListener(v -> showResetAllSettingsConfirmation());
    }

    private void showResetAllSettingsConfirmation() {
        AlertDialog dialog = new AlertDialog.Builder(this).create();

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setTextDirection(View.TEXT_DIRECTION_RTL);
        panel.setPadding(dp(18), dp(14), dp(18), dp(13));
        panel.setBackground(roundOutline(CARD_SURFACE, dp(22), CARD_OUTLINE));
        if (Build.VERSION.SDK_INT >= 21) panel.setElevation(dp(3));

        TextView title = textView(getString(R.string.settings_activity_text_290), 21, ON_SURFACE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setGravity(Gravity.CENTER);
        title.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        title.setIncludeFontPadding(false);
        panel.addView(title, new LinearLayout.LayoutParams(-1, -2));

        SettingsUiScale.addConfirmationDivider(this, panel, CARD_OUTLINE);

        TextView message = textView(
                getString(R.string.settings_activity_text_292), 16, ON_SURFACE);
        message.setGravity(Gravity.CENTER);
        message.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        message.setTextDirection(View.TEXT_DIRECTION_RTL);
        message.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        message.setLineSpacing(dp(3), 1.0f);
        message.setIncludeFontPadding(false);
        message.setPadding(dp(2), 0, dp(2), 0);
        panel.addView(message, new LinearLayout.LayoutParams(-1, -2));

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        actions.setPadding(dp(12), 0, dp(12), 0);

        TextView confirm = textView(
                getString(R.string.settings_activity_text_293), 17, Color.rgb(7, 31, 49));
        confirm.setGravity(Gravity.CENTER);
        confirm.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        confirm.setBackground(roundOutline(ACCENT, dp(10), ACCENT));
        confirm.setClickable(true);
        confirm.setFocusable(true);

        TextView cancel = textView(
                getString(R.string.settings_activity_text_078), 17, ON_SURFACE);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(roundOutline(CONTROL_SURFACE, dp(10), OUTLINE));
        cancel.setClickable(true);
        cancel.setFocusable(true);

        LinearLayout.LayoutParams actionButtonParams =
                new LinearLayout.LayoutParams(0, dp(40), 1f);
        actions.addView(confirm, actionButtonParams);
        LinearLayout.LayoutParams cancelParams =
                new LinearLayout.LayoutParams(0, dp(40), 1f);
        cancelParams.rightMargin = dp(9);
        actions.addView(cancel, cancelParams);

        LinearLayout.LayoutParams actionsParams =
                new LinearLayout.LayoutParams(-1, dp(40));
        actionsParams.topMargin = dp(SettingsUiScale.CONFIRMATION_MESSAGE_GAP_DP);
        panel.addView(actions, actionsParams);

        dialog.setView(panel);
        confirm.setOnClickListener(v -> {
            dialog.dismiss();
            resetAllApplicationSettings();
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
        dialog.setCancelable(true);
        dialog.setCanceledOnTouchOutside(true);
        dialog.show();

        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.addFlags(android.view.WindowManager.LayoutParams.FLAG_DIM_BEHIND);
            android.util.DisplayMetrics metrics = getResources().getDisplayMetrics();
            android.view.WindowManager.LayoutParams windowParams = window.getAttributes();
            windowParams.width = Math.min(dp(430), metrics.widthPixels - dp(32));
            windowParams.height = android.view.WindowManager.LayoutParams.WRAP_CONTENT;
            windowParams.gravity = Gravity.CENTER;
            windowParams.dimAmount = 0.62f;
            window.setAttributes(windowParams);
        }
    }

    private void resetAllApplicationSettings() {
        boolean cleared;
        try {
            cleared = prefs.edit().clear().commit();
        } catch (Throwable ignored) {
            cleared = false;
        }
        if (!cleared) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_295),
                    Toast.LENGTH_LONG).show();
            return;
        }
        LockScreenMonitorService.sync(this);
        NightScreenApplication.syncChargerReceiver(this);
        AppToast.makeText(this, getString(R.string.settings_activity_text_294),
                Toast.LENGTH_SHORT).show();

        // Clear the existing MainActivity instance and create a fresh one so
        // initSettings() writes the application's complete defaults again.
        Intent restart = new Intent(this, MainActivity.class);
        restart.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(restart);
    }

    private String settingsGroupTitleFor(String key) {
        switch (currentCategory) {
            case CATEGORY_CLOCK_DATE:
                if ("timeFormat".equals(key) || "clockDisplayMode".equals(key)
                        || "clockDialStyle".equals(key)) return getString(R.string.settings_activity_text_131);
                if ("showHebrew".equals(key) || "showGregorian".equals(key)
                        || "hebrewDateFormat".equals(key) || "gregorianDateFormat".equals(key)) {
                    return getString(R.string.settings_activity_text_132);
                }
                return getString(R.string.settings_activity_text_133);
            case CATEGORY_ACTIVITY:
                if ("screenSaverDuration".equals(key)
                        || "preventLockWhileActive".equals(key)
                        || "continueOnLockScreen".equals(key)) {
                    return getString(R.string.settings_activity_text_134);
                }
                if ("autoStartOnDeviceLock".equals(key) || "autoStartOnBoot".equals(key)
                        || "autoStartOnWake".equals(key)
                        || "autoStartOnCharge".equals(key)
                        || "autoStartOnIdle".equals(key)
                        || "idleWaitSeconds".equals(key)) {
                    return getString(R.string.settings_activity_text_135);
                }
                return getString(R.string.settings_activity_text_136);
            case CATEGORY_APPEARANCE:
                        if ("screenBackgroundColor".equals(key) || "screenBrightness".equals(key)
                        || "backgroundStyle".equals(key)) {
                    return getString(R.string.settings_activity_text_137);
                }
                return getString(R.string.settings_activity_text_138);
            case CATEGORY_PLAYER:
                if ("frameEnabled".equals(key) || "frameUseAlbumArt".equals(key)
                        || "frameColor".equals(key) || "frameWidth".equals(key)
                        || "frameRadius".equals(key)) {
                    return getString(R.string.settings_activity_text_139);
                }
                return getString(R.string.settings_activity_text_140);
            case CATEGORY_ADVANCED:
                if ("playerStartDurationSeconds".equals(key)) {
                    return getString(R.string.settings_activity_text_140);
                }
                if ("useAndroidDreamForCharging".equals(key)) return getString(R.string.settings_activity_text_066);
                if ("settingsButtonAlwaysVisible".equals(key)) return getString(R.string.settings_activity_text_141);
        if ("resetAllSettings".equals(key)) return getString(R.string.settings_activity_text_316);
                if ("nightModeEnabled".equals(key)
                        || "nightModeStartHour".equals(key)
                        || "nightModeEndHour".equals(key)) {
                    return getString(R.string.settings_activity_text_142);
                }
                if ("batteryProtectionEnabled".equals(key)
                        || "batteryProtectionThreshold".equals(key) || "batteryProtectionAction".equals(key)) return getString(R.string.settings_activity_text_143);
                if ("displayProfiles".equals(key)) return getString(R.string.display_profiles_title);
                if ("accessibilityDetection".equals(key)) {
                    return getString(R.string.accessibility_detection_group);
                }
                if ("pauseWhenExcludedAppActive".equals(key)
                        || "preventAutoStartDuringUse".equals(key)
                        || "autoStartOnlyWhenLocked".equals(key)) {
                    return getString(R.string.settings_activity_text_144);
                }
                return getString(R.string.settings_activity_text_011);
            default:
                return getString(R.string.settings_activity_text_001);
        }
    }

    private void addSettingsGroupHeading(LinearLayout group, String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        row.setGravity(Gravity.CENTER_VERTICAL);

        TextView heading = textView(label, 18, Color.rgb(79, 195, 247));
        heading.setTypeface(Typeface.create("sans-serif", Typeface.BOLD));
        heading.setIncludeFontPadding(false);
        heading.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        heading.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        heading.setTextDirection(View.TEXT_DIRECTION_RTL);
        heading.setPadding(0, 0, dp(7), 0);
        row.addView(heading, new LinearLayout.LayoutParams(0, dp(26), 1f));

        LinearLayout.LayoutParams headingParams =
                new LinearLayout.LayoutParams(-1, dp(26));
        headingParams.topMargin = dp(15);
        headingParams.bottomMargin = dp(8);
        headingParams.leftMargin = dp(14);
        headingParams.rightMargin = dp(5);
        group.addView(row, headingParams);

        View headingDivider = new View(this);
        headingDivider.setBackgroundColor(Color.rgb(54, 78, 102));
        LinearLayout.LayoutParams headingDividerParams =
                new LinearLayout.LayoutParams(-1, dp(1));
        headingDividerParams.leftMargin = dp(13);
        headingDividerParams.rightMargin = dp(13);
        group.addView(headingDivider, headingDividerParams);
    }

    private boolean settingHasToggle(String key) {
        switch (key) {
            case "showHebrew":
            case "showGregorian":
            case "preventLockWhileActive":
            case "continueOnLockScreen":
            case "autoStartOnDeviceLock":
            case "autoStartOnBoot":
            case "autoStartOnWake":
            case "autoStartOnCharge":
            case "autoStartOnIdle":
            case "noShutdownWhileCharging":
            case "wakeOnTrackChange":
            case "showDetails":
            case "frameEnabled":
            case "frameUseAlbumArt":
            case "nightModeEnabled":
            case "batteryProtectionEnabled":
            case "useAndroidDreamForCharging":
            case "autoStartOnlyWhenLocked":
            case "accessibilityDetection":
            case "preventAutoStartDuringUse":
            case "pauseWhenExcludedAppActive":
            case "settingsButtonAlwaysVisible":
                return true;
            default:
                return false;
        }
    }

    private LinearLayout addSettingCard(LinearLayout parent, String label, String key) {
        String groupTitle = settingsGroupTitleFor(key);
        boolean beginsNewGroup = currentSettingsGroup == null
                || currentSettingsGroupParent != parent
                || !groupTitle.equals(currentSettingsGroupTitle);

        if (beginsNewGroup) {
            if (currentSettingsGroup != null
                    && currentSettingsGroupParent == parent) {
                LinearLayout.LayoutParams previousGroupParams =
                        (LinearLayout.LayoutParams) currentSettingsGroup.getLayoutParams();
                previousGroupParams.bottomMargin = dp(11);
                currentSettingsGroup.setLayoutParams(previousGroupParams);
            }

            currentSettingsGroup = new LinearLayout(this);
            currentSettingsGroup.setOrientation(LinearLayout.VERTICAL);
            currentSettingsGroup.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            currentSettingsGroup.setClipChildren(false);
            currentSettingsGroup.setClipToPadding(false);
            currentSettingsGroup.setBackground(
                    roundOutline(CARD_SURFACE, dp(17), CARD_OUTLINE));
            LinearLayout.LayoutParams groupParams =
                    new LinearLayout.LayoutParams(-1, -2);
            groupParams.bottomMargin = 0;
            parent.addView(currentSettingsGroup, groupParams);
            currentSettingsGroupParent = parent;
            currentSettingsGroupTitle = groupTitle;
            addSettingsGroupHeading(currentSettingsGroup, groupTitle);
        } else if (currentSettingsGroup.getChildCount() > 1
                && !"idleWaitSeconds".equals(key)) {
            View divider = new View(this);
            divider.setBackgroundColor(Color.rgb(54, 78, 102));
            LinearLayout.LayoutParams dividerParams =
                    new LinearLayout.LayoutParams(-1, dp(1));
            dividerParams.leftMargin = dp(13);
            dividerParams.rightMargin = dp(13);
            currentSettingsGroup.addView(divider, dividerParams);
        }

        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        card.setTextDirection(View.TEXT_DIRECTION_RTL);
        int cardTopPadding = "idleWaitSeconds".equals(key) ? dp(2) : dp(12);
        int cardBottomPadding = "autoStartOnIdle".equals(key) ? dp(7) : dp(14);
        // Keep the card content area symmetric. This is important for
        // segmented selectors, color palettes and sliders, whose controls
        // must keep exactly the same inset from the left and right frame.
        card.setPadding(dp(7), cardTopPadding, dp(7), cardBottomPadding);
        card.setClipChildren(false);
        card.setClipToPadding(false);
        card.setBackgroundColor(Color.TRANSPARENT);

        LinearLayout.LayoutParams cardParams =
                new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = 0;
        currentSettingsGroup.addView(card, cardParams);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setClipChildren(false);
        header.setClipToPadding(false);
        // For rows without a switch, move only the text block's far-left
        // boundary inward by 18dp (7dp card inset + 18dp = 25dp).
        // The setting icon stays on its shared 12dp right-side inset.
        if (!settingHasToggle(key)) header.setPadding(dp(18), 0, 0, 0);

        LinearLayout textBlock = new LinearLayout(this);
        textBlock.setOrientation(LinearLayout.VERTICAL);
        textBlock.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        textBlock.setGravity(Gravity.CENTER_VERTICAL);

        TextView title = textView(label, 16, ON_SURFACE);
        title.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        title.setIncludeFontPadding(false);
        title.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        title.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        textBlock.addView(title, new LinearLayout.LayoutParams(-1, -2));

        String descriptionText = settingDescription(key);
        if (descriptionText != null && !descriptionText.isEmpty()) {
            TextView description = textView(descriptionText, 13, MUTED);
            description.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
            description.setIncludeFontPadding(false);
            description.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
            description.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
            LinearLayout.LayoutParams descriptionParams =
                    new LinearLayout.LayoutParams(-1, -2);
            descriptionParams.topMargin = dp(3);
            textBlock.addView(description, descriptionParams);
        }

        LinearLayout.LayoutParams textBlockParams =
                new LinearLayout.LayoutParams(0, -2, 1f);
        textBlockParams.rightMargin = dp(7);
        header.addView(textBlock, textBlockParams);
        LinearLayout.LayoutParams settingIconParams =
                new LinearLayout.LayoutParams(dp(30), dp(30));
        settingIconParams.rightMargin = dp(5);
        header.addView(makeSettingIconBadge(key, label), settingIconParams);

        card.addView(header, new LinearLayout.LayoutParams(-1, -2));
        return card;
    }

    private String settingDescription(String key) {
        if ("batteryProtectionAction".equals(key)) return getString(R.string.battery_action_description);
        if ("displayProfiles".equals(key)) return getString(R.string.display_profiles_description);
        if ("accessibilityDetection".equals(key)) return getString(R.string.accessibility_detection_description);
        if ("resetAllSettings".equals(key)) return getString(R.string.settings_activity_text_314);
        if ("showHebrew".equals(key)) return getString(R.string.settings_activity_text_145);
        if ("showGregorian".equals(key)) return getString(R.string.settings_activity_text_146);
        if ("hebrewDateFormat".equals(key)) return getString(R.string.settings_activity_text_147);
        if ("gregorianDateFormat".equals(key)) return getString(R.string.settings_activity_text_148);
        if ("clockDateSize".equals(key)) return getString(R.string.settings_activity_text_149);
        if ("clockDisplayMode".equals(key)) return getString(R.string.settings_activity_text_150);
        if ("clockDialStyle".equals(key)) return getString(R.string.settings_activity_text_151);
        if ("clockTextAlignment".equals(key)) return getString(R.string.settings_activity_text_152);
        if ("playerTextAlignment".equals(key)) return getString(R.string.settings_activity_text_153);
        if ("autoStartOnlyWhenLocked".equals(key)) return getString(R.string.settings_activity_text_154);
        if ("preventAutoStartDuringUse".equals(key)) return getString(R.string.settings_activity_text_155);
        if ("pauseWhenExcludedAppActive".equals(key)) return getString(R.string.settings_activity_text_156);
        if ("nightModeStartHour".equals(key) || "nightModeEndHour".equals(key)) return "";
        if ("wakeOnTrackChange".equals(key)) return getString(R.string.settings_activity_text_272);
        if ("autoStartOnIdle".equals(key)) return getString(R.string.settings_activity_text_273);
        if ("fontWeight".equals(key)) return getString(R.string.settings_activity_text_157);
        if ("clockDatePosition".equals(key)) return getString(R.string.settings_activity_text_158);
        if ("screenSaverDuration".equals(key)) return getString(R.string.settings_activity_text_159);
        if ("preventLockWhileActive".equals(key)) return getString(R.string.settings_activity_text_160);
        if ("continueOnLockScreen".equals(key)) return getString(R.string.settings_activity_text_161);
        if ("autoStartOnDeviceLock".equals(key)) return getString(R.string.settings_activity_text_162);
        if ("autoStartOnBoot".equals(key)) return getString(R.string.settings_activity_text_163);
        if ("autoStartOnWake".equals(key)) return getString(R.string.settings_activity_text_164);
        if ("autoStartOnCharge".equals(key)) return getString(R.string.settings_activity_text_165);
        if ("wakeOnTrackChange".equals(key)) return getString(R.string.settings_activity_text_274);
        if ("autoStartOnIdle".equals(key)) return getString(R.string.settings_activity_text_275);
        if ("playerStartDurationSeconds".equals(key)) {
            return getString(R.string.settings_activity_text_285);
        }
        if ("noShutdownWhileCharging".equals(key)) return getString(R.string.settings_activity_text_166);
        if ("screenBackgroundColor".equals(key)) return getString(R.string.settings_activity_text_167);
        if ("screenBrightness".equals(key)) return getString(R.string.settings_activity_text_168);
        if ("fontFamily".equals(key)) return getString(R.string.settings_activity_text_169);
        if ("fontColor".equals(key)) return getString(R.string.settings_activity_text_170);
        if ("settingsButtonAlwaysVisible".equals(key)) return getString(R.string.settings_activity_text_171);
        if ("playerDisplayMode".equals(key)) return getString(R.string.settings_activity_text_172);
        if ("showPlayerOnlyAtStart".equals(key)) return getString(R.string.settings_activity_text_173);
        if ("showDetails".equals(key)) return getString(R.string.settings_activity_text_174);
        if ("playerControlsDisplayMode".equals(key)) return getString(R.string.settings_activity_text_175);
        if ("chargingBatteryDisplayMode".equals(key)) return getString(R.string.settings_activity_text_176);
        if ("clockHorizontalOffset".equals(key)) return getString(R.string.settings_activity_text_177);
        if ("playerHorizontalOffset".equals(key)) return getString(R.string.settings_activity_text_178);
        if ("backgroundStyle".equals(key)) return getString(R.string.settings_activity_text_179);
        if ("nightModeEnabled".equals(key)) return getString(R.string.settings_activity_text_180);
        if ("nightModeStartHour".equals(key)) return getString(R.string.settings_activity_text_181);
        if ("nightModeEndHour".equals(key)) return getString(R.string.settings_activity_text_182);
        if ("timeFormat".equals(key)) return getString(R.string.settings_activity_text_183);
        if ("batteryProtectionEnabled".equals(key)) return getString(R.string.settings_activity_text_184);
        if ("useAndroidDreamForCharging".equals(key)) return getString(R.string.settings_activity_text_185);
        if ("batteryProtectionThreshold".equals(key)) return getString(R.string.settings_activity_text_186);
        if ("playerSize".equals(key)) return getString(R.string.settings_activity_text_187);
        if ("playerPosition".equals(key)) return getString(R.string.settings_activity_text_188);
        if ("frameEnabled".equals(key)) return getString(R.string.settings_activity_text_189);
        if ("frameUseAlbumArt".equals(key)) return getString(R.string.settings_activity_text_190);
        if ("frameColor".equals(key)) return getString(R.string.settings_activity_text_191);
        if ("frameWidth".equals(key)) return getString(R.string.settings_activity_text_192);
        if ("frameRadius".equals(key)) return getString(R.string.settings_activity_text_193);
        return "";
    }

    
    private LinearLayout addCheck(
            LinearLayout parent, String label, String key, boolean defaultValue) {
        LinearLayout card = addSettingCard(parent, label, key);
        LinearLayout row = (LinearLayout) card.getChildAt(0);
        row.setClickable(true);
        row.setFocusable(true);

        Switch toggle = new Switch(this);
        toggle.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        toggle.setMinimumWidth(dp(56));
        toggle.setShowText(false);
        toggle.setContentDescription(label);
        if ("showPlayer".equals(key)) showPlayerToggle = toggle;
        if ("autoStartOnCharge".equals(key)) autoStartOnChargeToggle = toggle;
        if ("autoStartOnDeviceLock".equals(key)) autoStartOnDeviceLockToggle = toggle;
        if ("autoStartOnBoot".equals(key)) autoStartOnBootToggle = toggle;
        if ("autoStartOnWake".equals(key)) autoStartOnWakeToggle = toggle;
        if ("wakeOnTrackChange".equals(key)) wakeOnTrackChangeToggle = toggle;
        if ("autoStartOnIdle".equals(key)) autoStartOnIdleToggle = toggle;
        if ("preventAutoStartDuringUse".equals(key)) preventUseToggle = toggle;
        if ("accessibilityDetection".equals(key)) accessibilityDetectionToggle = toggle;
        if ("pauseWhenExcludedAppActive".equals(key)) excludedAppsToggle = toggle;
        toggle.setChecked(getBool(key, defaultValue));
        if (Build.VERSION.SDK_INT >= 21) {
            toggle.setThumbTintList(new ColorStateList(
                    new int[][]{
                            new int[]{android.R.attr.state_checked},
                            new int[]{}
                    },
                    new int[]{ACCENT, Color.rgb(177, 191, 207)}));
            toggle.setTrackTintList(new ColorStateList(
                    new int[][]{
                            new int[]{android.R.attr.state_checked},
                            new int[]{}
                    },
                    new int[]{Color.rgb(39, 123, 153), Color.rgb(49, 67, 88)}));
        }
        LinearLayout.LayoutParams switchParams =
                new LinearLayout.LayoutParams(dp(56), dp(38));
        // Keep the complete switch inside the row bounds to prevent edge clipping.
        switchParams.leftMargin = 0;
        row.addView(toggle, 0, switchParams);

        toggle.setOnCheckedChangeListener((button, checked) -> {
            if (refreshingPermissionSwitches) return;
            boolean openingSystemSettingsForAutoStart = false;
            if (checked && requestMissingFeaturePermission(key, toggle)) return;
            try {
                prefs.edit().putBoolean(key, checked).apply();

            } catch (Throwable ignored) {
            }
            if ("accessibilityDetection".equals(key)) {
                String disabled = PermissionDependencySync.disableFeaturesWithoutPermissions(this);
                if (!disabled.isEmpty()) AppToast.makeText(this, disabled, Toast.LENGTH_LONG).show();
                refreshPermissionDependentToggles();
                LockScreenMonitorService.sync(this);
            } else if ("useAndroidDreamForCharging".equals(key)) {
                prefs.edit().putBoolean("autoStartOverlayPermissionPending", false).apply();
                LockScreenMonitorService.sync(this);
                if (checked) {
                    openingSystemSettingsForAutoStart = true;
                    try {
                        startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
                    } catch (Throwable ignored) {
                        prefs.edit().putBoolean(key, false).apply();
                        toggle.setChecked(false);
                        AppToast.makeText(this,
                                getString(R.string.settings_activity_text_228),
                                Toast.LENGTH_LONG).show();
                    }
                } else if (getBool("autoStartOnCharge", false)
                        && Build.VERSION.SDK_INT >= 29
                        && !Settings.canDrawOverlays(this)) {
                    openingSystemSettingsForAutoStart = true;
                    prefs.edit().putBoolean("autoStartOverlayPermissionPending", true).apply();
                    requestChargerOverlayPermission();
                }
            } else if ("autoStartOnCharge".equals(key)) {
                if (checked && getBool("useAndroidDreamForCharging", false)
                        && !AndroidDreamSettings.isReadyForCharging(this)) {
                    prefs.edit().putBoolean("autoStartOnCharge", false).apply();
                    toggle.setChecked(false);
                    openingSystemSettingsForAutoStart = true;
                    AppToast.makeText(this,
                            getString(R.string.settings_activity_text_276),
                            Toast.LENGTH_LONG).show();
                    try {
                        startActivity(new Intent(Settings.ACTION_DREAM_SETTINGS));
                    } catch (Throwable ignored) {
                        AppToast.makeText(this,
                                getString(R.string.settings_activity_text_230),
                                Toast.LENGTH_LONG).show();
                    }
                }
                if (checked && !getBool("useAndroidDreamForCharging", false)
                        && Build.VERSION.SDK_INT >= 29
                        && !Settings.canDrawOverlays(this)) {
                    openingSystemSettingsForAutoStart = true;
                    prefs.edit().putBoolean("autoStartOverlayPermissionPending", true).apply();
                    requestChargerOverlayPermission();
                } else {
                    prefs.edit().putBoolean("autoStartOverlayPermissionPending", false).apply();
                }
                if (!checked) {
                    prefs.edit()
                            .remove("autoStartOverlayPermissionAsked")
                            .remove("autoStartOverlayDenialNotified")
                            .putBoolean("autoStartOverlayPermissionPending", false)
                            .apply();
                }
                updateOverlayPermissionCardVisibility();
                LockScreenMonitorService.sync(this);
            } else if ("autoStartOnDeviceLock".equals(key)) {
                if (checked && Build.VERSION.SDK_INT >= 29
                        && !Settings.canDrawOverlays(this)) {
                    openingSystemSettingsForAutoStart = true;
                    prefs.edit().putBoolean("autoStartOnLockOverlayPermissionPending", true).apply();
                    requestLockStartOverlayPermission();
                } else {
                    prefs.edit().putBoolean("autoStartOnLockOverlayPermissionPending", false).apply();
                }
                if (!checked) {
                    prefs.edit()
                            .putBoolean("autoStartOnLockOverlayPermissionPending", false)
                            .apply();
                    MonitorSettingsSnapshot.resetDeviceLockActivation(this);
                }
                LockScreenMonitorService.sync(this);
                updateOverlayPermissionCardVisibility();
            } else if ("autoStartOnBoot".equals(key) || "autoStartOnWake".equals(key)) {
                if (checked && Build.VERSION.SDK_INT >= 29
                        && !Settings.canDrawOverlays(this)) {
                    AppToast.makeText(this,
                            getString(R.string.settings_activity_text_231),
                            Toast.LENGTH_LONG).show();
                    if (openOverlayPermissionSettings()) {
                        openingSystemSettingsForAutoStart = true;
                    } else {
                        prefs.edit().putBoolean(key, false).apply();
                        toggle.setChecked(false);
                    }
                }
                // Keep the same persistent notification for every enabled mode.
                // Actual event subscriptions remain independently gated.
                LockScreenMonitorService.sync(this);
            } else if ("wakeOnTrackChange".equals(key)) {
                if (checked && !getBool("showPlayer", false)) {
                    prefs.edit().putBoolean(key, false).apply();
                    setSwitchSilently(toggle, false);
                    AppToast.makeText(this, getString(R.string.settings_activity_text_277),
                            Toast.LENGTH_LONG).show();
                }
            } else if ("autoStartOnIdle".equals(key)) {
                LockScreenMonitorService.sync(this);
            } else if ("showPlayer".equals(key)) {
                if (checked && !hasNotificationAccess()) {
                    prefs.edit().putBoolean("showPlayerPermissionPending", true).apply();
                    requestPlayerNotificationAccessIfNeeded();
                } else {
                    prefs.edit().putBoolean("showPlayerPermissionPending", false).apply();
                }
                if (!checked && getBool("wakeOnTrackChange", false)) {
                    prefs.edit().putBoolean("wakeOnTrackChange", false).apply();
                    if (wakeOnTrackChangeToggle != null) {
                        wakeOnTrackChangeToggle.setChecked(false);
                    }
                }

            }

            
            // Re-enabling any of the automatic-start modes also clears the
            // temporary pause selected from the persistent notification.
            // Check the persisted value after permission validation above so a
            // rejected toggle cannot accidentally resume automatic activation.
            if (AutoStartConditions.shouldResumeAfterAutoStartSettingEnabled(
                    isAutoStartSetting(key) || "wakeOnTrackChange".equals(key),
                    checked && getBool(key, false))) {
                AutoStartPauseReceiver.resumeIfPaused(this);
            }

            NightScreenApplication.syncChargerReceiver(this);

            // Do not open two Android permission/settings screens at the same time.
            // If an external settings screen was opened above, onResume() requests
            // the notification permission after the user returns.
            if (!openingSystemSettingsForAutoStart
                    && (isAutoStartSetting(key) || "useAndroidDreamForCharging".equals(key))) {
                ensureAutoStartNotificationPermission();
            }
        });
        row.setOnClickListener(v -> {
            if (v != toggle) toggle.setChecked(!toggle.isChecked());
        });
        return card;
    }

    private void addNightModeHoursSection(
            LinearLayout card, String[] hourNames, String[] hourValues) {
        View divider = new View(this);
        divider.setBackgroundColor(Color.rgb(54, 78, 102));
        LinearLayout.LayoutParams dividerParams =
                new LinearLayout.LayoutParams(-1, dp(1));
        // The card itself already adds 7dp on each side; keep the inner
        // divider 13dp from the outer frame, like the other group separators.
        dividerParams.leftMargin = dp(6);
        dividerParams.rightMargin = dp(6);
        // Keep the same breathing room above separators as the other setting rows.
        dividerParams.topMargin = dp(9);
        dividerParams.bottomMargin = dp(8);
        card.addView(divider, dividerParams);

        LinearLayout sectionTitleRow = new LinearLayout(this);
        sectionTitleRow.setOrientation(LinearLayout.HORIZONTAL);
        sectionTitleRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        sectionTitleRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView sectionTitle = textView(
                getString(R.string.settings_activity_text_289), 16, ON_SURFACE);
        sectionTitle.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        sectionTitle.setIncludeFontPadding(false);
        sectionTitle.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        sectionTitle.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        sectionTitle.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams sectionTitleTextParams =
                new LinearLayout.LayoutParams(0, dp(30), 1f);
        sectionTitleTextParams.rightMargin = dp(7);
        sectionTitleRow.addView(sectionTitle, sectionTitleTextParams);

        FrameLayout sectionTitleIcon = makeIconBadge(
                "setting-night-mode-hours", getString(R.string.settings_activity_text_289));
        sectionTitleRow.addView(sectionTitleIcon,
                new LinearLayout.LayoutParams(dp(30), dp(30)));

        LinearLayout.LayoutParams titleRowParams =
                new LinearLayout.LayoutParams(-1, dp(30));
        titleRowParams.bottomMargin = dp(8);
        // Match the ordinary setting header: 7dp card inset on the left,
        // and 7dp + 5dp icon margin on the right.
        titleRowParams.leftMargin = 0;
        titleRowParams.rightMargin = dp(5);
        card.addView(sectionTitleRow, titleRowParams);

        Paint hourLabelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        hourLabelPaint.setTypeface(Typeface.create(
                "sans-serif-medium", Typeface.NORMAL));
        hourLabelPaint.setTextSize(
                15f * getResources().getDisplayMetrics().scaledDensity);
        int hourLabelWidth = (int) Math.ceil(Math.max(
                hourLabelPaint.measureText(getString(R.string.settings_activity_text_268)),
                hourLabelPaint.measureText(getString(R.string.settings_activity_text_269))))
                + dp(2);

        addNightModeHourRow(card, getString(R.string.settings_activity_text_268),
                hourNames, hourValues, "nightModeStartHour", hourLabelWidth);
        addNightModeHourRow(card, getString(R.string.settings_activity_text_269),
                hourNames, hourValues, "nightModeEndHour", hourLabelWidth);
    }

    private void addNightModeHourRow(
            LinearLayout card, String label, String[] names, String[] values,
            String key, int hourLabelWidth) {
        final int selectedPosition = selectedIndex(key, values);
        // The two night-mode hour selectors use a slightly shorter closed
        // control; keep enough room for the displayed hour and chevron.
        Paint optionPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        optionPaint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        optionPaint.setTextSize(15f * getResources().getDisplayMetrics().scaledDensity);
        float optionWidth = 0f;
        for (String name : names) optionWidth = Math.max(optionWidth, optionPaint.measureText(name));
        final int visibleWidth = (int) Math.ceil(optionWidth) + dp(54);
        final int dropdownWidth = dropdownWidthForOptions(names);

        LinearLayout row = new LinearLayout(this);
        // Use an explicit physical order for both rows: selector on the left,
        // label on the right. This stays identical in RTL screens and groups.
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        row.setTextDirection(View.TEXT_DIRECTION_RTL);
        // Anchor the complete selector-and-label group to the physical right.
        // With this LTR child order, the selector sits immediately left of its label.
        row.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);

        Spinner spinner = new Spinner(this);
        spinner.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        spinner.setGravity(Gravity.CENTER);
        spinner.setContentDescription(label);
        spinner.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, names) {
            @Override public View getView(int position, View convertView,
                                          android.view.ViewGroup parent) {
                TextView view = convertView instanceof TextView
                        ? (TextView) convertView : new TextView(SettingsActivity.this);
                view.setText(names[position]);
                styleSpinnerText(view, true, false);
                view.setTextDirection(View.TEXT_DIRECTION_LTR);
                view.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
                view.setLayoutParams(new android.view.ViewGroup.LayoutParams(-1, -1));
                return view;
            }

            @Override public View getDropDownView(int position, View convertView,
                                                  android.view.ViewGroup parent) {
                if (parent instanceof View) ((View) parent).setVerticalScrollBarEnabled(false);
                TextView view = new TextView(SettingsActivity.this);
                view.setText(names[position]);
                styleDropdownOptionText(view, position == selectedIndex(key, values));
                view.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, dp(39)));
                return view;
            }
        };
        spinner.setAdapter(adapter);
        spinner.setPadding(dp(24), 0, dp(24), 0);
        spinner.setBackgroundColor(Color.TRANSPARENT);
        spinner.setDropDownWidth(Math.max(dropdownWidth, visibleWidth));
        if (Build.VERSION.SDK_INT >= 16) {
            spinner.setPopupBackgroundDrawable(roundOutline(CARD_SURFACE, dp(12), OUTLINE));
        }
        spinner.setSelection(selectedPosition, false);

        FrameLayout spinnerContainer = new FrameLayout(this);
        spinnerContainer.setBackground(roundOutline(ACCENT, dp(12), ACCENT));
        spinnerContainer.setTag(spinner);
        spinnerContainer.addView(spinner,
                new FrameLayout.LayoutParams(-1, -1));
        View dropdownIcon = makeIconGlyph("chevron", Color.rgb(7, 31, 49));
        FrameLayout.LayoutParams dropdownIconParams =
                new FrameLayout.LayoutParams(dp(18), dp(18),
                        Gravity.LEFT | Gravity.CENTER_VERTICAL);
        dropdownIconParams.leftMargin = dp(4);
        spinnerContainer.addView(dropdownIcon, dropdownIconParams);

        LinearLayout.LayoutParams spinnerParams =
                new LinearLayout.LayoutParams(visibleWidth, dp(40));

        TextView rowLabel = textView(label, 15, ON_SURFACE);
        rowLabel.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        rowLabel.setIncludeFontPadding(false);
        rowLabel.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        rowLabel.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        rowLabel.setTextDirection(View.TEXT_DIRECTION_RTL);
        LinearLayout.LayoutParams labelParams =
                new LinearLayout.LayoutParams(hourLabelWidth, dp(40));
        // The label remains anchored to the same right edge as before.
        // Its left margin is the small gap to the selector beside it.
        labelParams.leftMargin = dp(9);
        // LTR container with selector first places the selector physically
        // left and the RTL label physically right, for both start and end rows.
        row.addView(spinnerContainer, spinnerParams);
        row.addView(rowLabel, labelParams);

        LinearLayout.LayoutParams rowParams =
                new LinearLayout.LayoutParams(-1, dp(42));
        // Align both rows with the section title text, beneath it,
        // rather than extending to the right edge of the card.
        rowParams.rightMargin = dp(42);
        rowParams.leftMargin = dp(5);
        card.addView(row, rowParams);

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean initialSelectionPending = true;
            private int lastHandledPosition = selectedPosition;

            @Override public void onItemSelected(AdapterView<?> parent, View view,
                                                 int position, long id) {
                if (initialSelectionPending) {
                    initialSelectionPending = false;
                    if (position == selectedPosition) {
                        lastHandledPosition = position;
                        return;
                    }
                }
                if (position == lastHandledPosition) return;
                lastHandledPosition = position;
                persistOption(key, values[position]);
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    // Use one consistent segmented selector for all discrete settings.
    // Existing values and ranges are intentionally preserved.

    private void addLineSlider(LinearLayout parent, String label, String key,
                               int minValue, int maxValue) {
        LinearLayout card = addSettingCard(parent, label, key);
        card.setClipChildren(false);
        card.setClipToPadding(false);

        LinearLayout resetRow = new LinearLayout(this);
        resetRow.setOrientation(LinearLayout.HORIZONTAL);
        resetRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        resetRow.setGravity(Gravity.CENTER_HORIZONTAL);

        TextView reset = textView(getString(R.string.settings_activity_text_233), 13, ON_SURFACE);
        reset.setGravity(Gravity.CENTER);
        reset.setIncludeFontPadding(false);
        reset.setPadding(dp(12), dp(5), dp(12), dp(5));
        reset.setBackground(roundOutline(CONTROL_SURFACE, dp(9), OUTLINE));
        reset.setClickable(true);
        reset.setFocusable(true);
        reset.setContentDescription(getString(R.string.settings_activity_text_234) + label + getString(R.string.settings_activity_text_235));
        resetRow.addView(reset, new LinearLayout.LayoutParams(-2, dp(32)));
        LinearLayout adjustmentRow = new LinearLayout(this);
        adjustmentRow.setOrientation(LinearLayout.HORIZONTAL);
        adjustmentRow.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        adjustmentRow.setGravity(Gravity.CENTER_VERTICAL);
        // Inset the complete horizontal-offset control as one unit:
        // both direction labels and the SeekBar move inward by an extra 10dp.
        adjustmentRow.setPadding(dp(18), 0, dp(18), 0);
        adjustmentRow.setClipChildren(false);
        adjustmentRow.setClipToPadding(false);

        TextView left = textView(getString(R.string.settings_activity_text_236), 14, MUTED);
        left.setGravity(Gravity.LEFT | Gravity.CENTER_VERTICAL);
        left.setSingleLine(true);
        LinearLayout.LayoutParams leftParams = new LinearLayout.LayoutParams(-2, dp(34));
        leftParams.rightMargin = dp(7);
        adjustmentRow.addView(left, leftParams);

        SeekBar seekBar = new SeekBar(this);
        seekBar.setMax(maxValue - minValue);
        seekBar.setProgress(Math.max(0, Math.min(maxValue - minValue,
                getInt(key, 0) - minValue)));
        seekBar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        seekBar.setContentDescription(label);
        seekBar.setMinimumHeight(dp(44));
        seekBar.setPadding(dp(10), 0, dp(10), 0);
        if (Build.VERSION.SDK_INT >= 21) {
            seekBar.setProgressTintList(ColorStateList.valueOf(ACCENT));
            seekBar.setThumbTintList(ColorStateList.valueOf(ON_SURFACE));
            seekBar.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK));
        }
        LinearLayout.LayoutParams seekParams = new LinearLayout.LayoutParams(0, dp(46), 1f);
        adjustmentRow.addView(seekBar, seekParams);

        TextView right = textView(getString(R.string.settings_activity_text_237), 14, MUTED);
        right.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        right.setSingleLine(true);
        LinearLayout.LayoutParams rightParams = new LinearLayout.LayoutParams(-2, dp(34));
        rightParams.leftMargin = dp(7);
        adjustmentRow.addView(right, rightParams);

        LinearLayout.LayoutParams adjustmentParams = new LinearLayout.LayoutParams(-1, dp(46));
        adjustmentParams.topMargin = dp(2);
        card.addView(adjustmentRow, adjustmentParams);

        LinearLayout.LayoutParams resetParams = new LinearLayout.LayoutParams(-1, dp(38));
        resetParams.topMargin = dp(6);
        resetParams.bottomMargin = 0;
        card.addView(resetRow, resetParams);

        Runnable updateReset = () -> {
            int value = seekBar.getProgress() + minValue;
            reset.setAlpha(value == 0 ? 0.65f : 1f);
        };
        seekBar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                int value = progress + minValue;
                updateReset.run();
                if (fromUser) prefs.edit().putInt(key, value).apply();
            }
            @Override public void onStartTrackingTouch(SeekBar bar) { }
            @Override public void onStopTrackingTouch(SeekBar bar) { }
        });
        reset.setOnClickListener(v -> {
            int defaultValue = Math.max(minValue, Math.min(maxValue, 0));
            seekBar.setProgress(defaultValue - minValue);
            prefs.edit().putInt(key, defaultValue).apply();
            updateReset.run();
        });
        updateReset.run();
    }

    private LinearLayout addDiscreteSlider(LinearLayout parent, String label,
                                            String[] names, String[] values, String key) {
        return addSegmentedChoices(parent, label, names, values, key);
    }

    private LinearLayout addSegmentedChoices(LinearLayout parent, String label,
                                               String[] names, String[] values, String key) {
        if (names == null || values == null || names.length == 0
                || names.length != values.length) return null;

        LinearLayout card = addSettingCard(parent, label, key);
        LinearLayout tiles = new LinearLayout(this);
        tiles.setOrientation(LinearLayout.HORIZONTAL);
        tiles.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        tiles.setGravity(Gravity.CENTER_VERTICAL);
        tiles.setClipChildren(false);
        tiles.setClipToPadding(false);
        // Add the requested extra 10dp inset to segmented choice controls only.
        // Keep both horizontal sides identical; sliders and other controls are untouched.
        tiles.setPadding(dp(11), 0, dp(11), 0);

        final TextView[] options = new TextView[names.length];
        final FrameLayout[] optionTiles = new FrameLayout[names.length];
        final LinearLayout.LayoutParams[] optionLayoutParams =
                new LinearLayout.LayoutParams[names.length];
        // Only these long labels may receive extra width, and only on layouts
        // where an equally divided selector would actually cut their text.
        final int[] responsiveTextWidths = new int[names.length];
        final int[] responsiveExpandedWidths = new int[names.length];
        int initial = selectedIndex(key, values);
        int optionTileHeight = "clockDialStyle".equals(key) ? 104 : 37;

        for (int i = 0; i < names.length; i++) {
            final int index = i;
            boolean selected = i == initial;
            FrameLayout tile = new FrameLayout(this);
            tile.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            tile.setClipChildren(false);
            tile.setClipToPadding(false);
            tile.setBackground(roundOutline(
                    selected ? ACCENT : CONTROL_SURFACE,
                    dp(8), selected ? ACCENT : Color.rgb(48, 68, 91)));
            optionTiles[i] = tile;

            TextView option = textView(names[i], 14,
                    selected ? Color.rgb(7, 31, 49) : ON_SURFACE);
            option.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            option.setGravity(Gravity.CENTER);
            option.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            option.setTextDirection(View.TEXT_DIRECTION_RTL);
            option.setSingleLine(true);
            option.setIncludeFontPadding(false);
            option.setPadding(dp(1), 0, dp(1), 0);
            if (Build.VERSION.SDK_INT >= 26) {
                option.setAutoSizeTextTypeUniformWithConfiguration(
                        10, 14, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            if ("clockDialStyle".equals(key)) {
                LinearLayout previewContent = new LinearLayout(this);
                previewContent.setOrientation(LinearLayout.VERTICAL);
                previewContent.setGravity(Gravity.CENTER);
                previewContent.setPadding(0, dp(3), 0, dp(2));

                AnalogClockView dialPreview = new AnalogClockView(this);
                dialPreview.setTime(10, 10);
                dialPreview.setColors(ON_SURFACE, CARD_SURFACE);
                boolean enlargedNumbersPreview = "numbers_only".equals(values[i]);
                dialPreview.setDialStyle(values[i]);
                int previewDiameter = enlargedNumbersPreview ? 90 : 60;
                if (enlargedNumbersPreview) {
                    previewContent.setClipChildren(false);
                    previewContent.setClipToPadding(false);
                }
                previewContent.addView(dialPreview,
                        new LinearLayout.LayoutParams(dp(previewDiameter),
                                dp(previewDiameter)));

                option.setGravity(Gravity.CENTER);
                option.setTextSize(12);
                // Keep the numbers-only caption aligned with its established preview position.
                if (enlargedNumbersPreview) {
                    option.setTranslationY(-dp(12));
                }
                previewContent.addView(option,
                        new LinearLayout.LayoutParams(-1, dp(22)));
                tile.addView(previewContent, new FrameLayout.LayoutParams(-1, -1));
            } else {
                tile.addView(option, new FrameLayout.LayoutParams(-1, -1));
            }
            options[i] = option;

            tile.setContentDescription(label + ": " + names[i]);
            tile.setClickable(true);
            tile.setFocusable(true);
            tile.setOnClickListener(v -> {
                persistOption(key, values[index]);
                if ("playerDisplayMode".equals(key)) {
                    boolean enabled = !"off".equals(values[index]);
                    boolean onlyAtStart = "start".equals(values[index]);
                    boolean permissionMissing = enabled && !hasNotificationAccess();
                    prefs.edit()
                            .putBoolean("showPlayer", enabled)
                            .putBoolean("showPlayerOnlyAtStart", onlyAtStart)
                            .putBoolean("showPlayerPermissionPending", permissionMissing)
                            .apply();
                    if (permissionMissing) requestPlayerNotificationAccessIfNeeded();
                }
                int selectedAfterAction = index;
                if ("playerDisplayMode".equals(key) && !getBool("showPlayer", false)) {
                    selectedAfterAction = 0;
                }
                for (int j = 0; j < options.length; j++) {
                    boolean isSelected = j == selectedAfterAction;
                    options[j].setTextColor(isSelected
                            ? Color.rgb(7, 31, 49) : ON_SURFACE);
                    optionTiles[j].setBackground(roundOutline(
                            isSelected ? ACCENT : CONTROL_SURFACE,
                            dp(8), isSelected ? ACCENT : Color.rgb(48, 68, 91)));
                    options[j].setSelected(isSelected);
                }
                if ("screenSaverDuration".equals(key)) updateDeviceCapabilityNotice();
            });

            boolean mayExpandOnNarrowScreens =
                    (("screenBrightness".equals(key)
                            || "screenSaverDuration".equals(key)) && i == 0)
                    || (("playerDisplayMode".equals(key)
                            || "playerControlsDisplayMode".equals(key)) && i == 2)
                    || ("chargingBatteryDisplayMode".equals(key) && i == 3);
            if (mayExpandOnNarrowScreens) {
                int textWidth = (int) Math.ceil(option.getPaint().measureText(names[i]));
                responsiveTextWidths[i] = textWidth + dp(2);
                int extraWidth = (("playerDisplayMode".equals(key)
                        || "playerControlsDisplayMode".equals(key)) && i == 2)
                        ? 16 : ("chargingBatteryDisplayMode".equals(key) && i == 3 ? 18 : 8);
                responsiveExpandedWidths[i] = textWidth + dp(extraWidth);
            }

            // Start with identical weighted widths. A measured narrow layout
            // may selectively widen only the long-label tiles above.
            LinearLayout.LayoutParams tileParams = new LinearLayout.LayoutParams(
                    0, dp(optionTileHeight), 1f);
            tileParams.leftMargin = dp(2);
            tileParams.rightMargin = dp(2);
            optionLayoutParams[i] = tileParams;
            tiles.addView(tile, tileParams);
            if (i < names.length - 1) {
                View segmentGap = new View(this);
                tiles.addView(segmentGap, new LinearLayout.LayoutParams(dp(1), 1));
            }
        }

        final int[] lastMeasuredWidth = {-1};
        tiles.addOnLayoutChangeListener((view, left, top, right, bottom,
                                         oldLeft, oldTop, oldRight, oldBottom) -> {
            int measuredWidth = right - left;
            if (measuredWidth <= 0 || measuredWidth == lastMeasuredWidth[0]) return;
            lastMeasuredWidth[0] = measuredWidth;

            int availableForTiles = measuredWidth
                    - tiles.getPaddingLeft() - tiles.getPaddingRight()
                    - dp(1) * Math.max(0, names.length - 1);
            int responsiveCount = 0;
            int expandedWidthTotal = 0;
            int widestLongLabel = 0;
            for (int i = 0; i < names.length; i++) {
                LinearLayout.LayoutParams params = optionLayoutParams[i];
                availableForTiles -= params.leftMargin + params.rightMargin;
                if (responsiveTextWidths[i] > 0) {
                    responsiveCount++;
                    expandedWidthTotal += responsiveExpandedWidths[i];
                    widestLongLabel = Math.max(widestLongLabel, responsiveTextWidths[i]);
                }
            }

            int equalTileWidth = availableForTiles / names.length;
            boolean allTextFitsEqually = equalTileWidth >= widestLongLabel;
            int remainingCount = names.length - responsiveCount;
            int remainingWidth = availableForTiles - expandedWidthTotal;
            boolean enoughRoomForOtherTiles = remainingWidth >= 0
                    && (remainingCount == 0
                    || remainingWidth / remainingCount >= dp(24));
            boolean useResponsiveWidths = responsiveCount > 0
                    && !allTextFitsEqually && enoughRoomForOtherTiles;

            for (int i = 0; i < names.length; i++) {
                LinearLayout.LayoutParams params = optionLayoutParams[i];
                if (useResponsiveWidths && responsiveExpandedWidths[i] > 0) {
                    params.width = responsiveExpandedWidths[i];
                    params.weight = 0f;
                } else {
                    params.width = 0;
                    params.weight = 1f;
                }
                optionTiles[i].setLayoutParams(params);
            }
        });

        LinearLayout.LayoutParams tilesParams =
                new LinearLayout.LayoutParams(-1, dp(optionTileHeight + 6));
        tilesParams.topMargin = dp(7);
        card.addView(tiles, tilesParams);
        return card;
    }

    private void addActivityCapabilityNotice(LinearLayout card) {
        activityCapabilityNotice = textView("", 13, MUTED);
        activityCapabilityNotice.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        activityCapabilityNotice.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        activityCapabilityNotice.setTextDirection(View.TEXT_DIRECTION_RTL);
        activityCapabilityNotice.setLineSpacing(dp(2), 1f);
        activityCapabilityNotice.setPadding(dp(11), dp(8), dp(11), dp(8));
        activityCapabilityNotice.setBackground(roundOutline(CONTROL_SURFACE, dp(11), OUTLINE));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, -2);
        params.topMargin = dp(4);
        params.bottomMargin = dp(3);
        card.addView(activityCapabilityNotice, params);
        updateDeviceCapabilityNotice();
    }

    private boolean isScreenLockAdminActive() {
        try {
            DevicePolicyManager manager = (DevicePolicyManager)
                    getSystemService(Context.DEVICE_POLICY_SERVICE);
            ComponentName admin = new ComponentName(this, ScreenLockAdminReceiver.class);
            return manager != null && manager.isAdminActive(admin);
        } catch (Throwable ignored) {
            return false;
        }
    }

    private void updateDeviceCapabilityNotice() {
        if (activityCapabilityNotice == null) return;

        java.util.ArrayList<String> notices = new java.util.ArrayList<>();
        boolean automotive = getPackageManager().hasSystemFeature(
                "android.hardware.type.automotive");
        boolean keyguardObservationKnown =
                prefs.getBoolean("screenLockObservationKnown", false);
        boolean keyguardObserved = prefs.getBoolean("screenLockObserved", true);

        if (keyguardObservationKnown && !keyguardObserved) {
            notices.add(getString(R.string.settings_activity_text_238));
        } else if (automotive) {
            notices.add(getString(R.string.settings_activity_text_239));
        }

        // This warning only applies when the app cannot lock the device itself.
        boolean screenLockAdminActive = isScreenLockAdminActive();
        String duration = getString("screenSaverDuration", "device");
        if (!screenLockAdminActive
                && ("1".equals(duration) || "5".equals(duration))) {
            long timeoutMs = -1L;
            try {
                timeoutMs = Settings.System.getLong(
                        getContentResolver(), Settings.System.SCREEN_OFF_TIMEOUT);
            } catch (Throwable ignored) {
            }
            long requestedMs = "1".equals(duration) ? 60_000L : 300_000L;
            if (timeoutMs <= 0L) {
                notices.add(getString(R.string.settings_activity_text_240));
            } else if (timeoutMs >= Integer.MAX_VALUE - 1000L) {
                notices.add(getString(R.string.settings_activity_text_241));
            } else if (timeoutMs > requestedMs) {
                notices.add(getString(R.string.settings_activity_text_242));
            }
        }

        if (notices.isEmpty()) {
            activityCapabilityNotice.setVisibility(View.GONE);
        } else {
            activityCapabilityNotice.setText(android.text.TextUtils.join("\n\n", notices));
            activityCapabilityNotice.setVisibility(View.VISIBLE);
        }
    }

    private void addColorChoices(LinearLayout parent, String label,
                                 String[] names, String[] values, String key) {
        if (names == null || values == null || names.length == 0
                || names.length != values.length) return;

        LinearLayout card = addSettingCard(parent, label, key);
        LinearLayout choices = new LinearLayout(this);
        choices.setOrientation(LinearLayout.VERTICAL);
        choices.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        choices.setGravity(Gravity.CENTER);

        int initial = selectedIndex(key, values);
        if ("screenBackgroundColor".equals(key) && prefs.contains(key)
                && getInt(key, Color.TRANSPARENT) == colorValue("#332820")) {
            initial = 4;
            persistOption(key, values[initial]);
        }
        final int selectedInitially = initial;
        final ColorSwatchView[] swatches = new ColorSwatchView[names.length];
        final TextView[] captions = new TextView[names.length];
        final int columnsPerRow = names.length > 5 ? 4 : 5;

        ColorSwatchView customColorSwatch = new ColorSwatchView(
                this,
                String.format(Locale.US, "#%08X",
                        getInt(key, "screenBackgroundColor".equals(key)
                                ? Color.BLACK : Color.WHITE)),
                selectedInitially < 0,
                "screenBackgroundColor".equals(key));
        final ColorSwatchView selectedCustomSwatch = customColorSwatch;

        // The custom-color label stays neutral in every selection state.
        final TextView customCaption = textView(getString(R.string.settings_activity_text_243), 13, MUTED);
        customCaption.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        customCaption.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        customCaption.setSingleLine(true);
        customCaption.setIncludeFontPadding(false);
        customCaption.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        final int customCaptionWidth = (int) Math.ceil(
                customCaption.getPaint().measureText(customCaption.getText().toString()))
                + dp(4);

        LinearLayout choiceRow = null;
        for (int i = 0; i < names.length; i++) {
            if (i % columnsPerRow == 0) {
                choiceRow = new LinearLayout(this);
                choiceRow.setOrientation(LinearLayout.HORIZONTAL);
                choiceRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
                choiceRow.setGravity(Gravity.CENTER_VERTICAL);
                LinearLayout.LayoutParams choiceRowParams =
                        new LinearLayout.LayoutParams(-1, -2);
                if (i > 0) choiceRowParams.topMargin = dp(5);
                choices.addView(choiceRow, choiceRowParams);
            }

            final int index = i;
            LinearLayout item = new LinearLayout(this);
            item.setOrientation(LinearLayout.VERTICAL);
            item.setGravity(Gravity.CENTER);
            item.setPadding(dp(1), dp(2), dp(1), 0);

            ColorSwatchView swatch = new ColorSwatchView(
                    this, values[i], i == selectedInitially,
                    "screenBackgroundColor".equals(key));
            swatches[i] = swatch;
            item.addView(swatch, new LinearLayout.LayoutParams(dp(38), dp(38)));

            TextView caption = textView(names[i], 12,
                    i == selectedInitially ? ACCENT : MUTED);
            caption.setGravity(Gravity.CENTER);
            caption.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            caption.setSingleLine(true);
            caption.setTypeface(Typeface.create("sans-serif-medium",
                    i == selectedInitially ? Typeface.BOLD : Typeface.NORMAL));
            caption.setIncludeFontPadding(false);
            if (Build.VERSION.SDK_INT >= 26) {
                caption.setAutoSizeTextTypeUniformWithConfiguration(
                        9, 12, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            }
            captions[i] = caption;
            LinearLayout.LayoutParams captionParams =
                    new LinearLayout.LayoutParams(-1, dp(22));
            captionParams.topMargin = dp(2);
            item.addView(caption, captionParams);

            item.setOnClickListener(v -> {
                persistOption(key, values[index]);
                for (int j = 0; j < swatches.length; j++) {
                    swatches[j].setSwatchSelected(j == index);
                    captions[j].setTextColor(j == index ? ACCENT : MUTED);
                    captions[j].setTypeface(Typeface.create("sans-serif-medium",
                            j == index ? Typeface.BOLD : Typeface.NORMAL));
                }
                selectedCustomSwatch.setSwatchSelected(false);
            });
            choiceRow.addView(item, new LinearLayout.LayoutParams(0, -2, 1f));
        }

        LinearLayout customColorRow = new LinearLayout(this);
        customColorRow.setOrientation(LinearLayout.HORIZONTAL);
        customColorRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        customColorRow.setGravity(Gravity.CENTER_VERTICAL);
        customColorRow.setClipChildren(false);

        // Give the custom swatch the exact width of the first palette column.
        // Its center therefore stays directly beneath the right-most swatch above.
        FrameLayout customColorCell = new FrameLayout(this);
        customColorCell.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        customColorCell.setClipChildren(false);
        customColorCell.addView(selectedCustomSwatch,
                new FrameLayout.LayoutParams(dp(38), dp(38), Gravity.CENTER));

        // The label is positioned to the physical left of the swatch without
        // affecting the cell width or shifting the swatch away from its column.
        FrameLayout.LayoutParams customCaptionParams = new FrameLayout.LayoutParams(
                customCaptionWidth, dp(38), Gravity.CENTER);
        customCaption.setTranslationX(-dp(27) - customCaptionWidth / 2f);
        customColorCell.addView(customCaption, customCaptionParams);

        Runnable openCustomColorPicker = () -> showCustomColorDialog(
                key, selectedCustomSwatch, () -> {
                    for (int j = 0; j < swatches.length; j++) {
                        swatches[j].setSwatchSelected(false);
                        captions[j].setTextColor(MUTED);
                        captions[j].setTypeface(Typeface.create(
                                "sans-serif-medium", Typeface.NORMAL));
                    }
                    selectedCustomSwatch.setSwatchSelected(true);
                    // Only the custom circle shows selection; its label remains neutral.
                });
        customColorCell.setClickable(true);
        customColorCell.setFocusable(true);
        customColorCell.setClipChildren(false);
        customColorCell.setClipToPadding(false);
        customColorCell.setOnClickListener(v -> openCustomColorPicker.run());
        customCaption.setClickable(true);
        customCaption.setFocusable(true);
        customCaption.setContentDescription(getString(R.string.settings_activity_text_243));
        customCaption.setOnClickListener(v -> openCustomColorPicker.run());
        // The label is positioned left of the swatch and extends outside the narrow swatch
        // cell; make the full custom-color row a direct hit target as well.
        customColorRow.setClickable(true);
        customColorRow.setFocusable(true);
        customColorRow.setClipChildren(false);
        customColorRow.setClipToPadding(false);
        customColorRow.setOnClickListener(v -> openCustomColorPicker.run());

        customColorRow.addView(customColorCell,
                new LinearLayout.LayoutParams(0, dp(42), 1f));
        View remainingSpace = new View(this);
        int firstRowColumnCount = Math.min(names.length, columnsPerRow);
        customColorRow.addView(remainingSpace,
                new LinearLayout.LayoutParams(0, dp(42),
                        Math.max(0, firstRowColumnCount - 1)));
        LinearLayout.LayoutParams customColorParams =
                new LinearLayout.LayoutParams(-1, -2);
        customColorParams.topMargin = dp(4);
        choices.addView(customColorRow, customColorParams);

        LinearLayout.LayoutParams choicesParams =
                new LinearLayout.LayoutParams(-1, -2);
        choicesParams.topMargin = dp(7);
        card.addView(choices, choicesParams);
    }

    private GradientDrawable makeCustomColorDot(int color) {
        GradientDrawable dot = new GradientDrawable();
        dot.setShape(GradientDrawable.OVAL);
        dot.setColor(color);
        dot.setStroke(dp(1), Color.rgb(145, 170, 196));
        return dot;
    }

    private GradientDrawable makeCustomColorPreview(int color) {
        GradientDrawable preview = new GradientDrawable();
        preview.setShape(GradientDrawable.RECTANGLE);
        preview.setColor(color);
        preview.setCornerRadius(dp(7));
        preview.setStroke(dp(1), Color.rgb(145, 170, 196));
        return preview;
    }

    
    private void showCustomColorDialog(String key, View preview, Runnable onSaved) {
        int current = getInt(key,
                "screenBackgroundColor".equals(key) ? Color.BLACK : Color.WHITE);
        final float[] hsv = new float[3];
        Color.colorToHSV(current, hsv);

        LinearLayout panel = new LinearLayout(this);
        panel.setOrientation(LinearLayout.VERTICAL);
        panel.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        panel.setPadding(dp(20), dp(16), dp(20), dp(16));
        panel.setClipChildren(false);
        panel.setClipToPadding(false);
        panel.setBackground(roundOutline(CARD_SURFACE, dp(18), CARD_OUTLINE));

        TextView heading = textView(getString(R.string.settings_activity_text_243), 21, ON_SURFACE);
        heading.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        heading.setGravity(Gravity.CENTER);
        heading.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
        panel.addView(heading, new LinearLayout.LayoutParams(-1, -2));
        SettingsUiScale.addDialogDivider(this, panel, CARD_OUTLINE);

        View colorPreview = new View(this);
        colorPreview.setBackground(makeCustomColorPreview(current));

        final int dialogWidth = Math.min(dp(390),
                getResources().getDisplayMetrics().widthPixels - dp(36));
        final int sliderHeight = dp(32);
        final int sampleGap = sliderHeight / 2;

        String[] captions = {getString(R.string.settings_activity_text_245), getString(R.string.settings_activity_text_246), getString(R.string.settings_activity_text_247)};
        int[] maxes = {359, 100, 100};

        Runnable updateSwatch = () -> {
            int selected = Color.HSVToColor(hsv);
            colorPreview.setBackground(makeCustomColorPreview(selected));
        };

        for (int i = 0; i < captions.length; i++) {
            final int index = i;
            LinearLayout control = new LinearLayout(this);
            control.setOrientation(LinearLayout.VERTICAL);
            control.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            control.setClipChildren(false);
            control.setClipToPadding(false);

            LinearLayout captionRow = new LinearLayout(this);
            captionRow.setOrientation(LinearLayout.HORIZONTAL);
            captionRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
            captionRow.setGravity(Gravity.CENTER);
            // Keep the caption and value together, close to the centered track.
            captionRow.setPadding(dp(12), 0, dp(12), 0);
            TextView caption = textView(captions[i], 17, ON_SURFACE);
            caption.setGravity(Gravity.CENTER);
            caption.setTextAlignment(View.TEXT_ALIGNMENT_CENTER);
            caption.setIncludeFontPadding(false);
            captionRow.addView(caption, new LinearLayout.LayoutParams(-2, -2));
            TextView value = textView("", 15, ACCENT);
            value.setGravity(Gravity.CENTER);
            value.setTextDirection(View.TEXT_DIRECTION_LTR);
            value.setIncludeFontPadding(false);
            LinearLayout.LayoutParams valueParams = new LinearLayout.LayoutParams(-2, -2);
            valueParams.rightMargin = dp(8);
            captionRow.addView(value, valueParams);
            control.addView(captionRow, new LinearLayout.LayoutParams(-1, -2));

            SeekBar bar = new SeekBar(this);
            bar.setMax(maxes[i]);
            bar.setProgress(Math.max(0, Math.min(maxes[i],
                    Math.round(hsv[i] * (i == 0 ? 1f : 100f)))));
            bar.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
            // Reserve room for the circular thumb at both endpoints and vertically.
            bar.setPadding(dp(12), 0, dp(12), 0);
            if (Build.VERSION.SDK_INT >= 21) {
                bar.setProgressTintList(ColorStateList.valueOf(ACCENT));
                bar.setThumbTintList(ColorStateList.valueOf(ON_SURFACE));
                bar.setProgressBackgroundTintList(ColorStateList.valueOf(TRACK));
            }
            value.setText(index == 0 ? bar.getProgress() + "°" : bar.getProgress() + "%");
            bar.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
                @Override public void onProgressChanged(SeekBar seek, int progress, boolean fromUser) {
                    if (!fromUser) return;
                    hsv[index] = index == 0 ? progress : progress / 100f;
                    value.setText(index == 0 ? progress + "°" : progress + "%");
                    updateSwatch.run();
                }
                @Override public void onStartTrackingTouch(SeekBar seek) { }
                @Override public void onStopTrackingTouch(SeekBar seek) { }
            });
            control.addView(bar, new LinearLayout.LayoutParams(-1, sliderHeight));
            LinearLayout.LayoutParams controlParams =
                    new LinearLayout.LayoutParams(-1, -2);
            if (i > 0) controlParams.topMargin = dp(1);
            panel.addView(control, controlParams);
        }

        LinearLayout sampleRow = new LinearLayout(this);
        sampleRow.setOrientation(LinearLayout.HORIZONTAL);
        sampleRow.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        sampleRow.setGravity(Gravity.CENTER);
        // Match the horizontal insets of the slider tracks and action buttons.
        sampleRow.setPadding(dp(12), 0, dp(12), 0);
        TextView sampleLabel = textView(getString(R.string.custom_color_sample), 17, ON_SURFACE);
        sampleRow.addView(sampleLabel, new LinearLayout.LayoutParams(-2, -2));
        // A 180% increase from 76dp is 212.8dp. Cap it to the space
        // available on narrow screens, retaining the label and panel insets.
        int available = Math.max(dp(1), dialogWidth - panel.getPaddingLeft()
                - panel.getPaddingRight() - sampleRow.getPaddingLeft()
                - sampleRow.getPaddingRight() - dp(10));
        sampleLabel.setMaxWidth(Math.max(dp(1), available - dp(48)));
        sampleLabel.measure(View.MeasureSpec.makeMeasureSpec(sampleLabel.getMaxWidth(),
                View.MeasureSpec.AT_MOST), View.MeasureSpec.makeMeasureSpec(0, View.MeasureSpec.UNSPECIFIED));
        int previewWidth = Math.min(dp(213), Math.max(dp(1),
                available - sampleLabel.getMeasuredWidth()));
        LinearLayout.LayoutParams previewParams = new LinearLayout.LayoutParams(previewWidth, dp(44));
        previewParams.rightMargin = dp(10);
        sampleRow.addView(colorPreview, previewParams);
        LinearLayout.LayoutParams sampleParams = new LinearLayout.LayoutParams(-1, -2);
        sampleParams.topMargin = 0;
        panel.addView(sampleRow, sampleParams);

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        actions.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        actions.setGravity(Gravity.CENTER_VERTICAL);
        // Keep the outer edges of both action buttons aligned with the SeekBar track.
        actions.setPadding(dp(12), 0, dp(12), 0);
        TextView save = textView(getString(R.string.settings_activity_text_079), 17, Color.rgb(7, 31, 49));
        save.setGravity(Gravity.CENTER);
        save.setTypeface(Typeface.create("sans-serif-medium", Typeface.BOLD));
        save.setBackground(roundOutline(ACCENT, dp(10), ACCENT));
        save.setClickable(true);
        save.setFocusable(true);
        TextView cancel = textView(getString(R.string.settings_activity_text_078), 17, ON_SURFACE);
        cancel.setGravity(Gravity.CENTER);
        cancel.setBackground(roundOutline(CONTROL_SURFACE, dp(10), OUTLINE));
        cancel.setClickable(true);
        cancel.setFocusable(true);
        LinearLayout.LayoutParams actionButtonParams =
                new LinearLayout.LayoutParams(0, dp(40), 1f);
        actions.addView(save, actionButtonParams);
        LinearLayout.LayoutParams cancelParams =
                new LinearLayout.LayoutParams(0, dp(40), 1f);
        cancelParams.rightMargin = dp(9);
        actions.addView(cancel, cancelParams);
        LinearLayout.LayoutParams actionsParams =
                new LinearLayout.LayoutParams(-1, dp(40));
        actionsParams.topMargin = sampleGap;
        panel.addView(actions, actionsParams);

        ScrollView dialogScroll = new ScrollView(this);
        dialogScroll.setVerticalScrollBarEnabled(false);
        dialogScroll.addView(panel, new ScrollView.LayoutParams(-1, -2));
        AlertDialog dialog = new AlertDialog.Builder(this).setView(dialogScroll).create();
        save.setOnClickListener(v -> {
            int selected = Color.HSVToColor(hsv);
            persistOption(key, String.format(Locale.US, "#%08X", selected));
            if (preview instanceof ColorSwatchView) {
                ((ColorSwatchView) preview).setSwatchColor(
                        String.format(Locale.US, "#%08X", selected), true);
            } else {
                preview.setBackground(makeCustomColorDot(selected));
            }
            if (onSaved != null) onSaved.run();
            dialog.dismiss();
        });
        cancel.setOnClickListener(v -> dialog.dismiss());
        dialog.show();
        Window window = dialog.getWindow();
        if (window != null) {
            window.setBackgroundDrawable(new ColorDrawable(Color.TRANSPARENT));
            window.setLayout(dialogWidth,
                    android.view.WindowManager.LayoutParams.WRAP_CONTENT);
        }
    }

    private void setSwitchSilently(Switch toggle, boolean checked) {
        if (toggle == null) return;
        boolean previous = refreshingPermissionSwitches;
        refreshingPermissionSwitches = true;
        try { toggle.setChecked(checked); }
        finally { refreshingPermissionSwitches = previous; }
    }

    private boolean requestMissingFeaturePermission(String key, Switch toggle) {
        boolean idle = "autoStartOnIdle".equals(key);
        boolean mode = "accessibilityDetection".equals(key);
        boolean useProtection = "preventAutoStartDuringUse".equals(key);
        boolean filter = "pauseWhenExcludedAppActive".equals(key);
        boolean useAccessibility = getBool("accessibilityDetection", false);
        boolean needsAccessibility = mode || (useAccessibility && (idle || useProtection));
        boolean needsUsage = filter || (!useAccessibility && (idle || useProtection));
        boolean track = "wakeOnTrackChange".equals(key) && getBool("showPlayer", false);
        if (!idle && !filter && !track && !mode && !useProtection) return false;
        String stage = needsAccessibility && !ActivityAccessibilityService.isEnabled(this) ? "accessibility"
                : needsUsage && !hasUsageAccess() ? "usage"
                : track && !hasNotificationAccess() ? "notification"
                : (idle || track) && !hasBackgroundActivityStartPermission() ? "overlay" : "";
        if (stage.isEmpty()) return false;
        prefs.edit().putBoolean(key, false).putString("pendingFeatureKey", key)
                .putString("pendingFeatureStage", stage).apply();
        setSwitchSilently(toggle, false);
        if (!openFeaturePermissionStage(stage, key)) clearPendingFeaturePermission();
        return true;
    }

    private boolean openFeaturePermissionStage(String stage, String key) {
        if ("accessibility".equals(stage)) {
            AppToast.makeText(this, getString(R.string.accessibility_permission_request), Toast.LENGTH_LONG).show();
            return ActivityAccessibilityService.openSettings(this);
        }
        if ("overlay".equals(stage)) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_282),
                    Toast.LENGTH_LONG).show();
            return openOverlayPermissionSettings();
        }
        if ("notification".equals(stage)) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_278),
                    Toast.LENGTH_LONG).show();
            return openNotificationAccessSettings();
        }
        AppToast.makeText(this, getString("autoStartOnIdle".equals(key)
                ? R.string.settings_activity_text_279 : R.string.settings_activity_text_232),
                Toast.LENGTH_LONG).show();
        try {
            startActivity(new Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS));
            return true;
        } catch (Throwable error) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_076),
                    Toast.LENGTH_LONG).show();
            return false;
        }
    }

    private void clearPendingFeaturePermission() {
        prefs.edit().remove("pendingFeatureKey").remove("pendingFeatureStage").apply();
    }

    // Returns true if a second Android settings screen was opened.
    private boolean handlePendingFeaturePermission() {
        String key = prefs.getString("pendingFeatureKey", "");
        String stage = prefs.getString("pendingFeatureStage", "");
        if (key.isEmpty()) return false;
        boolean idle = "autoStartOnIdle".equals(key);
        boolean track = "wakeOnTrackChange".equals(key);
        boolean mode = "accessibilityDetection".equals(key);
        boolean useProtection = "preventAutoStartDuringUse".equals(key);
        boolean filter = "pauseWhenExcludedAppActive".equals(key);
        boolean useAccessibility = getBool("accessibilityDetection", false);
        boolean needsAccessibility = mode || (useAccessibility && (idle || useProtection));
        boolean needsUsage = filter || (!useAccessibility && (idle || useProtection));
        boolean granted = "accessibility".equals(stage) ? ActivityAccessibilityService.isEnabled(this)
                : "usage".equals(stage) ? hasUsageAccess()
                : "notification".equals(stage) ? hasNotificationAccess()
                : "overlay".equals(stage) && hasBackgroundActivityStartPermission();
        if (!granted || (!idle && !track && !filter && !mode && !useProtection)
                || (track && !getBool("showPlayer", false))) {
            clearPendingFeaturePermission();
            return false;
        }
        if ((idle || track) && !hasBackgroundActivityStartPermission()) {
            prefs.edit().putString("pendingFeatureStage", "overlay").apply();
            if (openFeaturePermissionStage("overlay", key)) return true;
            clearPendingFeaturePermission();
            return false;
        }
        boolean ready = (!needsUsage || hasUsageAccess())
                && (!needsAccessibility || ActivityAccessibilityService.isEnabled(this))
                && (!track || hasNotificationAccess());
        clearPendingFeaturePermission();
        if (ready) {
            prefs.edit().putBoolean(key, true).apply();
            if (idle || track) AutoStartPauseReceiver.resumeIfPaused(this);
        }
        return false;
    }

    private void refreshPermissionDependentToggles() {
        setSwitchSilently(accessibilityDetectionToggle, getBool("accessibilityDetection", false));
        setSwitchSilently(preventUseToggle, getBool("preventAutoStartDuringUse", false));
        setSwitchSilently(excludedAppsToggle, getBool("pauseWhenExcludedAppActive", false));
        if (showPlayerToggle != null) {
            setSwitchSilently(showPlayerToggle, getBool("showPlayer", false));
        }
        if (autoStartOnChargeToggle != null) {
            setSwitchSilently(autoStartOnChargeToggle, getBool("autoStartOnCharge", false));
        }
        if (autoStartOnDeviceLockToggle != null) {
            setSwitchSilently(autoStartOnDeviceLockToggle, getBool("autoStartOnDeviceLock", false));
        }
        if (autoStartOnBootToggle != null) {
            setSwitchSilently(autoStartOnBootToggle, getBool("autoStartOnBoot", false));
        }
        if (autoStartOnWakeToggle != null) {
            setSwitchSilently(autoStartOnWakeToggle, getBool("autoStartOnWake", false));
        }
        if (wakeOnTrackChangeToggle != null) {
            setSwitchSilently(wakeOnTrackChangeToggle, getBool("wakeOnTrackChange", false));
        }
        if (autoStartOnIdleToggle != null) {
            setSwitchSilently(autoStartOnIdleToggle, getBool("autoStartOnIdle", false));
        }
    }

    private boolean isAutoStartSetting(String key) {
        return "autoStartOnCharge".equals(key)
                || "autoStartOnDeviceLock".equals(key)
                || "autoStartOnBoot".equals(key)
                || "autoStartOnWake".equals(key)
                || "autoStartOnIdle".equals(key);
    }

    private void syncAndroidDreamChargeSetting() {
        if (!getBool("useAndroidDreamForCharging", false)) return;

        // The app's charging switch mirrors the Android-owned Dream selection:
        // false when this Dream is not selected/enabled for sleep-on-charging,
        // true as soon as the user has completed that selection in Android.
        boolean androidDreamReady = AndroidDreamSettings.isReadyForCharging(this);
        boolean currentAutoStart = getBool("autoStartOnCharge", false);
        if (androidDreamReady == currentAutoStart) {
            if (autoStartOnChargeToggle != null) {
                autoStartOnChargeToggle.setChecked(androidDreamReady);
            }
            return;
        }

        prefs.edit().putBoolean("autoStartOnCharge", androidDreamReady).apply();
        if (autoStartOnChargeToggle != null) {
            autoStartOnChargeToggle.setChecked(androidDreamReady);
        }
        LockScreenMonitorService.sync(this);
        NightScreenApplication.syncChargerReceiver(this);
    }

    private boolean hasBackgroundActivityStartPermission() {
        return Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(this);
    }

    private void openBackgroundActivityStartPermissionSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                    android.net.Uri.parse("package:" + getPackageName()));
            startActivity(intent);
        } catch (Throwable error) {
            AppToast.makeText(this,
                    getString(R.string.settings_activity_text_283),
                    Toast.LENGTH_LONG).show();
        }
    }

    /**
     * Android 13+ requires the runtime notification permission for the
     * automatic-start notifications to appear in the drawer. The foreground
     * service and the automatic launch itself remain independent of this permission.
     */
    private void ensureAutoStartNotificationPermission() {
        if (Build.VERSION.SDK_INT < 33
                || checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                    == android.content.pm.PackageManager.PERMISSION_GRANTED) return;
        boolean anyAutoStartEnabled = getBool("autoStartOnDeviceLock", false)
                || getBool("autoStartOnBoot", false)
                || getBool("autoStartOnWake", false)
                || getBool("autoStartOnCharge", false);
        if (!anyAutoStartEnabled
                || prefs.getBoolean("autoStartNotificationPermissionAsked", false)) return;

        prefs.edit().putBoolean("autoStartNotificationPermissionAsked", true).apply();
        requestPermissions(
                new String[]{android.Manifest.permission.POST_NOTIFICATIONS},
                REQUEST_AUTO_START_NOTIFICATION_PERMISSION);
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions,
                                           int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode != REQUEST_AUTO_START_NOTIFICATION_PERMISSION) return;
        LockScreenMonitorService.sync(this);
        if (grantResults.length == 0
                || grantResults[0] != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            AppToast.makeText(this,
                    getString(R.string.settings_activity_text_248),
                    Toast.LENGTH_LONG).show();
        }
    }

    private void requestPlayerNotificationAccessIfNeeded() {
        if (hasNotificationAccess()) return;
        AppToast.makeText(this,
                getString(R.string.settings_activity_text_249),
                Toast.LENGTH_LONG).show();
        if (!openNotificationAccessSettings()) {
            prefs.edit()
                    .putBoolean("showPlayerPermissionPending", false)
                    .putBoolean("showPlayer", false)
                    .putBoolean("showPlayerOnlyAtStart", false)
                    .putString("playerDisplayMode", "off")
                    .apply();
            if (showPlayerToggle != null) showPlayerToggle.setChecked(false);
        }
    }

    private void handlePlayerPermissionResult() {
        if (!prefs.getBoolean("showPlayerPermissionPending", false)) return;

        prefs.edit().putBoolean("showPlayerPermissionPending", false).apply();
        if (hasNotificationAccess()) return;

        prefs.edit().putBoolean("showPlayer", false)
                .putBoolean("showPlayerOnlyAtStart", false)
                .putString("playerDisplayMode", "off").apply();
        if (showPlayerToggle != null && showPlayerToggle.isChecked()) {
            showPlayerToggle.setChecked(false);
        }
        AppToast.makeText(this,
                getString(R.string.settings_activity_text_250),
                Toast.LENGTH_LONG).show();
        if (currentCategory == CATEGORY_PLAYER) showCategory(CATEGORY_PLAYER);
    }

    private void requestChargerOverlayPermission() {
        if (getBool("useAndroidDreamForCharging", false)
                || Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(this)) return;

        AppToast.makeText(this,
                getString(R.string.settings_activity_text_251),
                Toast.LENGTH_LONG).show();
        if (!openOverlayPermissionSettings()) {
            prefs.edit().putBoolean("autoStartOverlayPermissionPending", false)
                    .putBoolean("autoStartOnCharge", false).apply();
            if (autoStartOnChargeToggle != null) autoStartOnChargeToggle.setChecked(false);
        }
    }

    private void handleChargerPermissionResult() {
        if (!prefs.getBoolean("autoStartOverlayPermissionPending", false)) return;

        prefs.edit().putBoolean("autoStartOverlayPermissionPending", false).apply();
        if (Settings.canDrawOverlays(this)
                || getBool("useAndroidDreamForCharging", false)) return;

        prefs.edit().putBoolean("autoStartOnCharge", false).apply();
        LockScreenMonitorService.sync(this);
                if (autoStartOnChargeToggle != null && autoStartOnChargeToggle.isChecked()) {
            autoStartOnChargeToggle.setChecked(false);
        }
        AppToast.makeText(this,
                getString(R.string.settings_activity_text_252),
                Toast.LENGTH_LONG).show();
    }

    private void requestLockStartOverlayPermission() {
        if (Build.VERSION.SDK_INT < 29 || Settings.canDrawOverlays(this)) return;

        AppToast.makeText(this,
                getString(R.string.settings_activity_text_253),
                Toast.LENGTH_LONG).show();
        if (!openOverlayPermissionSettings()) {
            prefs.edit().putBoolean("autoStartOnLockOverlayPermissionPending", false)
                    .putBoolean("autoStartOnDeviceLock", false).apply();
            if (autoStartOnDeviceLockToggle != null) {
                autoStartOnDeviceLockToggle.setChecked(false);
            }
        }
    }

    private void handleLockStartPermissionResult() {
        if (!prefs.getBoolean("autoStartOnLockOverlayPermissionPending", false)) return;

        prefs.edit().putBoolean("autoStartOnLockOverlayPermissionPending", false).apply();
        if (Settings.canDrawOverlays(this)) return;

        prefs.edit().putBoolean("autoStartOnDeviceLock", false).apply();
        if (autoStartOnDeviceLockToggle != null && autoStartOnDeviceLockToggle.isChecked()) {
            autoStartOnDeviceLockToggle.setChecked(false);
        }
        AppToast.makeText(this,
                getString(R.string.settings_activity_text_254),
                Toast.LENGTH_LONG).show();
    }

    private void persistOption(String key, String value) {
        try {
            SharedPreferences.Editor editor = prefs.edit();
            if ("dateDisplayMode".equals(key)) {
                editor.putString(key, value);
                editor.putBoolean("showHebrew",
                        "both".equals(value) || "hebrew".equals(value));
                editor.putBoolean("showGregorian",
                        "both".equals(value) || "gregorian".equals(value));
            } else if ("fontColor".equals(key) || "frameColor".equals(key)
                    || "screenBackgroundColor".equals(key)) {
                editor.putInt(key, colorValue(value));
            } else if ("fontWeight".equals(key) || "clockDateSize".equals(key)
                    || "clockHorizontalOffset".equals(key)
                    || "playerHorizontalOffset".equals(key)
                    || "batteryProtectionThreshold".equals(key)
                    || "nightModeStartHour".equals(key) || "nightModeEndHour".equals(key)
                    || "playerStartDurationSeconds".equals(key) || "idleWaitSeconds".equals(key)
                    || "playerSize".equals(key) || "frameWidth".equals(key)
                    || "frameRadius".equals(key) || "screenBrightness".equals(key)) {
                editor.putInt(key, Integer.parseInt(value));
            } else {
                editor.putString(key, value);
            }
            editor.apply();

        } catch (Throwable ignored) {
        }
    }

    private View makeIconGlyph(String iconName, int tint) {
        String resourceName = "icon_" + iconName.replace('-', '_');
        int resourceId = getResources().getIdentifier(
                resourceName, "drawable", getPackageName());
        if (resourceId == 0) {
            throw new IllegalStateException("Missing UI glyph resource: " + resourceName);
        }

        android.widget.ImageView image = new android.widget.ImageView(this);
        image.setImageResource(resourceId);
        if (!"lock-play".equals(iconName)) {
            image.setColorFilter(tint);
        }
        image.setScaleType(android.widget.ImageView.ScaleType.FIT_CENTER);
        image.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        image.setContentDescription(iconName);
        return image;
    }

    private FrameLayout makeSettingIconBadge(String settingKey, String settingLabel) {
        return makeIconBadge(SettingIconRegistry.iconNameForKey(settingKey), settingLabel);
    }

    /**
     * Shared badge renderer for ordinary setting rows and nested section headings.
     * Keeping one implementation guarantees identical 30dp frames, corner radius,
     * tint, glyph sizing and centering throughout the settings screen.
     */
    private FrameLayout makeIconBadge(String iconName, String accessibilityLabel) {
        FrameLayout badge = new FrameLayout(this);
        badge.setBackground(roundOutline(ICON_SURFACE, dp(10), CARD_OUTLINE));

        View graphic = makeIconGlyph(iconName, ACCENT);
        int glyphSize = "progress-time-digital".equals(iconName) ? dp(27)
                : "bold".equals(iconName) ? dp(24)
                : "phone-charging".equals(iconName) ? dp(24)
                : "power-off".equals(iconName) ? dp(19)
                : "panel-bottom".equals(iconName) ? dp(24)
                : "position-arrows".equals(iconName) ? dp(27)
                : "gregorian-date".equals(iconName) ? dp(25)
                : dp(22);
        FrameLayout.LayoutParams graphicParams =
                new FrameLayout.LayoutParams(glyphSize, glyphSize, Gravity.CENTER);
        badge.addView(graphic, graphicParams);
        graphic.setContentDescription(accessibilityLabel);
        return badge;
    }

    private void addSpinner(LinearLayout parent, String label, String[] names,
                            String[] values, String key) {
        LinearLayout card = addSettingCard(parent, label, key);
        int selected = selectedIndex(key, values);
        if ("fontFamily".equals(key)) {
            String storedFamily = getString(key, values[0]);
            boolean knownFamily = false;
            for (String value : values) {
                if (value.equals(storedFamily)) {
                    knownFamily = true;
                    break;
                }
            }
            if (!knownFamily) {
                selected = 0;
                persistOption(key, values[0]);
            }
        }

        final int selectedPosition = selected;
        int dropdownWidth = dropdownWidthForOptions(names);
        int fontFamilyWidthExtra = "fontFamily".equals(key) ? dp(6) : 0;
        int visibleWidth = spinnerVisibleWidthForOption(names[selected]) + fontFamilyWidthExtra;
        Spinner spinner = new Spinner(this);
        spinner.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        spinner.setContentDescription(label);
        spinner.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        ArrayAdapter<String> adapter = new ArrayAdapter<String>(
                this, android.R.layout.simple_spinner_item, names) {
            @Override public View getView(int position, View convertView,
                                          android.view.ViewGroup parent) {
                TextView view = convertView instanceof TextView
                        ? (TextView) convertView : new TextView(SettingsActivity.this);
                view.setText(names[position]);
                styleSpinnerText(view, true, false);
                if ("fontFamily".equals(key)) {
                }
                return view;
            }

            @Override public View getDropDownView(int position, View convertView,
                                                  android.view.ViewGroup parent) {
                if (parent instanceof View) ((View) parent).setVerticalScrollBarEnabled(false);
                TextView view = new TextView(SettingsActivity.this);
                view.setText(names[position]);
                styleDropdownOptionText(view, position == selectedIndex(key, values));
                if ("fontFamily".equals(key)) {
                }
                view.setLayoutParams(new android.widget.AbsListView.LayoutParams(-1, dp(39)));
                return view;
            }
        };
        spinner.setAdapter(adapter);
        spinner.setPadding(dp(7), 0, dp(7), 0);
        spinner.setBackgroundColor(Color.TRANSPARENT);
        spinner.setDropDownWidth(Math.max(dropdownWidth, visibleWidth));
        if (Build.VERSION.SDK_INT >= 16) {
            spinner.setPopupBackgroundDrawable(roundOutline(CARD_SURFACE, dp(12), OUTLINE));
        }
        spinner.setSelection(selectedPosition, false);

        FrameLayout spinnerContainer = new FrameLayout(this);
        spinnerContainer.setBackground(roundOutline(ACCENT, dp(12), ACCENT));
        spinnerContainer.setTag(spinner);
        spinnerContainer.addView(spinner,
                new FrameLayout.LayoutParams(-1, -1));
        View dropdownIcon = makeIconGlyph("chevron", Color.rgb(7, 31, 49));
        FrameLayout.LayoutParams dropdownIconParams =
                new FrameLayout.LayoutParams(dp(18), dp(18),
                        Gravity.LEFT | Gravity.CENTER_VERTICAL);
        dropdownIconParams.leftMargin = dp(8);
        spinnerContainer.addView(dropdownIcon, dropdownIconParams);

        // Keep the title and icon in their normal header row. Put the selector
        // underneath, like the segmented controls used by the other settings.
        LinearLayout.LayoutParams spinnerParams =
                new LinearLayout.LayoutParams(visibleWidth, dp(40));
        spinnerParams.gravity = Gravity.RIGHT;
        // Align the selector's right edge with the right-aligned title/description
        // block above it, accounting for the adjacent 30dp setting icon and margins.
        spinnerParams.rightMargin = dp(42);
        spinnerParams.topMargin = dp("fontFamily".equals(key) ? 9 : 7);
        card.addView(spinnerContainer, spinnerParams);

        spinner.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            private boolean initialSelectionPending = true;
            private int lastHandledPosition = selectedPosition;

            @Override public void onItemSelected(AdapterView<?> parent, View view,
                                                 int position, long id) {
                if (initialSelectionPending) {
                    initialSelectionPending = false;
                    if (position == selectedPosition) {
                        lastHandledPosition = position;
                        return;
                    }
                }
                if (position == lastHandledPosition) return;
                lastHandledPosition = position;
                LinearLayout.LayoutParams widthParams =
                        (LinearLayout.LayoutParams) spinnerContainer.getLayoutParams();
                int nextVisibleWidth = spinnerVisibleWidthForOption(names[position])
                        + fontFamilyWidthExtra;
                widthParams.width = nextVisibleWidth;
                spinnerContainer.setLayoutParams(widthParams);
                spinner.setDropDownWidth(Math.max(dropdownWidth, nextVisibleWidth));
                persistOption(key, values[position]);
            }

            @Override public void onNothingSelected(AdapterView<?> parent) {}
        });
    }

    

    private void styleSpinnerText(TextView view, boolean selected, boolean selectedOption) {
        view.setTextColor(Color.rgb(7, 31, 49));
        view.setTextSize(15);
        view.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);
        view.setSingleLine(true);
        view.setEllipsize(android.text.TextUtils.TruncateAt.END);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setPadding(dp(2), 0, dp(2), 0);
        view.setHeight(dp(38));
    }

    private void styleDropdownOptionText(TextView view, boolean selectedOption) {
        view.setTextColor(selectedOption ? Color.rgb(7, 31, 49) : ON_SURFACE);
        view.setTextSize(16);
        view.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        view.setIncludeFontPadding(false);
        view.setGravity(Gravity.CENTER);
        view.setLayoutDirection(View.LAYOUT_DIRECTION_RTL);
        view.setTextAlignment(View.TEXT_ALIGNMENT_GRAVITY);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);
        view.setSingleLine(true);
        view.setMinHeight(0);
        view.setMinimumHeight(0);
        view.setPadding(dp(6), dp(3), dp(6), dp(3));
        view.setBackground(pillBackground(selectedOption ? ACCENT : CARD_SURFACE, dp(8)));
        view.setHeight(dp(39));
    }

    private int spinnerVisibleWidthForOption(String name) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTypeface(Typeface.create("sans-serif", Typeface.NORMAL));
        paint.setTextSize(15f * getResources().getDisplayMetrics().scaledDensity);
        float textWidth = name == null ? 0f : paint.measureText(name);
        // Include the Spinner's horizontal padding and the custom dropdown chevron.
        int desiredWidth = (int) Math.ceil(textWidth) + dp(62);
        // Reserve the selector indent so even the longest font name stays inside the card.
        int availableWidth = getResources().getDisplayMetrics().widthPixels - dp(76);
        int maximumWidth = Math.max(dp(88), availableWidth);
        return Math.min(maximumWidth, Math.max(dp(124), desiredWidth));
    }

    private int dropdownWidthForOptions(String[] names) {
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setTextSize(16f * getResources().getDisplayMetrics().scaledDensity);
        float longestText = 0f;
        for (String name : names) {
            if (name != null) longestText = Math.max(longestText, paint.measureText(name));
        }
        int contentWidth = (int) Math.ceil(longestText) + dp(42);
        int minimumWidth = dp(124);
        int screenLimit = getResources().getDisplayMetrics().widthPixels - dp(100);
        int maximumWidth = Math.max(minimumWidth, screenLimit);
        return Math.min(maximumWidth, Math.max(minimumWidth, contentWidth));
    }

    
    private int selectedIndex(String key, String[] values) {
        int index = 0;
        if ("playerDisplayMode".equals(key)) {
            if (!getBool("showPlayer", false)) return 0;
            String storedMode = getString(key, "");
            if ("start".equals(storedMode)) return 2;
            if ("on".equals(storedMode)) return 1;
            return getBool("showPlayerOnlyAtStart", false) ? 2 : 1;
        }
        if ("dateDisplayMode".equals(key)) {
            if (prefs.contains(key)) {
                String storedMode = getString(key, "both");
                for (int i = 0; i < values.length; i++) {
                    if (values[i].equals(storedMode)) return i;
                }
            }
            boolean showHebrew = getBool("showHebrew", true);
            boolean showGregorian = getBool("showGregorian", true);
            if (showHebrew && showGregorian) return 0;
            if (showHebrew) return 1;
            if (showGregorian) return 2;
            return 0;
        }
        if ("fontColor".equals(key) || "frameColor".equals(key)
                || "screenBackgroundColor".equals(key)) {
            if (!prefs.contains(key)) {
                return "screenBackgroundColor".equals(key) || "fontColor".equals(key) ? 0 : -1;
            }
            int stored = getInt(key, colorValue(values[0]));
            for (int i = 0; i < values.length; i++) {
                if (colorValue(values[i]) == stored) return i;
            }
            return -1;
        } else if ("fontWeight".equals(key) || "clockDateSize".equals(key)
                || "clockHorizontalOffset".equals(key)
                || "playerHorizontalOffset".equals(key)
                || "batteryProtectionThreshold".equals(key)
                || "nightModeStartHour".equals(key) || "nightModeEndHour".equals(key)
                || "playerStartDurationSeconds".equals(key) || "idleWaitSeconds".equals(key)
                || "playerSize".equals(key) || "frameWidth".equals(key)
                || "frameRadius".equals(key) || "screenBrightness".equals(key)) {
            int fallback = "clockDateSize".equals(key) ? 84
                    : ("fontWeight".equals(key) ? 0 : parse(values[0], 0));
            int stored = getInt(key, fallback);
            for (int i = 0; i < values.length; i++) {
                if (parse(values[i], Integer.MIN_VALUE) == stored) return i;
            }
        } else {
            String defaultValue = ("clockTextAlignment".equals(key)
                    || "playerTextAlignment".equals(key)) ? "center" : values[0];
            String stored = getString(key, defaultValue);
            for (int i = 0; i < values.length; i++) {
                if (values[i].equals(stored)) return i;
            }
        }
        return index;
    }

    
    
    private void updateOverlayPermissionCardVisibility() {
        // Overlay permission management now lives in PermissionsActivity.
    }

    
    private boolean openOverlayPermissionSettings() {
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
            // Android 11+ opens a system list, so the package URI is used only on Android 10.
            if (Build.VERSION.SDK_INT < 30) {
                intent.setData(Uri.parse("package:" + getPackageName()));
            }
            startActivity(intent);
            return true;
        } catch (Throwable ex) {
            AppToast.makeText(this,
                    getString(R.string.settings_activity_text_264),
                    Toast.LENGTH_LONG).show();
            return false;
        }
    }

    
    
    private boolean hasNotificationAccess() {
        ComponentName component = new ComponentName(
                this, SystemMediaNotificationListener.class);
        try {
            if (Build.VERSION.SDK_INT >= 27) {
                NotificationManager manager =
                        (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
                return manager != null
                        && manager.isNotificationListenerAccessGranted(component);
            }
        } catch (Throwable ignored) {
        }
        try {
            String enabled = Settings.Secure.getString(
                    getContentResolver(), "enabled_notification_listeners");
            return enabled != null && enabled.contains(component.flattenToString());
        } catch (Throwable ignored) {
            return false;
        }
    }

    private boolean openNotificationAccessSettings() {
        try {
            startActivity(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS));
            return true;
        } catch (ActivityNotFoundException ignored) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_265),
                    Toast.LENGTH_LONG).show();
        } catch (Throwable ignored) {
            AppToast.makeText(this, getString(R.string.settings_activity_text_265),
                    Toast.LENGTH_LONG).show();
        }
        return false;
    }


    private Button makeActionButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setAllCaps(false);
        button.setTextSize(17);
        button.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
        button.setTextColor(Color.rgb(7, 31, 49));
        button.setMinWidth(0);
        button.setMinHeight(0);
        button.setPadding(dp(18), 0, dp(18), 0);
        button.setBackground(pillBackground(ACCENT, dp(22)));
        if (Build.VERSION.SDK_INT >= 21) button.setElevation(dp(1));
        return button;
    }

    private GradientDrawable pillBackground(int color, int radius) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(color);
        bg.setCornerRadius(radius);
        return bg;
    }

    private GradientDrawable roundOutline(int color, int radius, int strokeColor) {
        GradientDrawable bg = pillBackground(color, radius);
        bg.setStroke(dp(1), strokeColor);
        return bg;
    }

    private GradientDrawable circleOutline(int color, int strokeColor) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        circle.setColor(color);
        circle.setStroke(dp(1), strokeColor);
        return circle;
    }

    private GradientDrawable dashboardButtonOutline(int color, int radius, int strokeColor) {
        GradientDrawable bg = pillBackground(color, radius);
        bg.setStroke(dp(1), strokeColor);
        return bg;
    }

    private int colorValue(String value) {
        if (value != null && value.startsWith("#")) {
            try { return Color.parseColor(value); }
            catch (IllegalArgumentException ignored) { return Color.WHITE; }
        }
        if ("white".equals(value)) return Color.WHITE;
        if ("light".equals(value)) return Color.argb(102, 220, 220, 220);
        if ("gray".equals(value)) return Color.GRAY;
        if ("blue".equals(value)) return Color.rgb(120, 165, 205);
        if ("slate".equals(value)) return Color.rgb(100, 125, 150);
        if ("silver".equals(value)) return Color.rgb(155, 165, 175);
        if ("purple".equals(value)) return Color.rgb(145, 130, 165);
        if ("gold".equals(value)) return Color.rgb(190, 165, 105);
        return Color.WHITE;
    }

    private boolean getBool(String key, boolean fallback) {
        try {
            Object value = prefs.getAll().get(key);
            if (value instanceof Boolean) return (Boolean) value;
            if (value instanceof String) return Boolean.parseBoolean((String) value);
            if (value instanceof Number) return ((Number) value).intValue() != 0;
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private int getInt(String key, int fallback) {
        try {
            Object value = prefs.getAll().get(key);
            if (value instanceof Number) return ((Number) value).intValue();
            if (value instanceof String) return Integer.parseInt((String) value);
            if (value instanceof Boolean) return ((Boolean) value) ? 1 : 0;
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private String getString(String key, String fallback) {
        try {
            Object value = prefs.getAll().get(key);
            return value == null ? fallback : String.valueOf(value);
        } catch (Throwable ignored) {
        }
        return fallback;
    }

    private int parse(String value, int fallback) {
        try { return Integer.parseInt(value); }
        catch (Throwable ignored) { return fallback; }
    }

    private TextView textView(String text, float size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setTextDirection(View.TEXT_DIRECTION_RTL);
        view.setGravity(Gravity.RIGHT | Gravity.CENTER_VERTICAL);
        return view;
    }


    private class ColorSwatchView extends View {
        private String value;
        private boolean selected;
        private final boolean screenBackgroundPalette;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);

        ColorSwatchView(Context context, String value, boolean selected,
                        boolean screenBackgroundPalette) {
            super(context);
            this.value = value;
            this.selected = selected;
            this.screenBackgroundPalette = screenBackgroundPalette;
            setClickable(false);
        }

        void setSwatchSelected(boolean selected) {
            this.selected = selected;
            invalidate();
        }

        void setSwatchColor(String value, boolean selected) {
            this.value = value;
            this.selected = selected;
            invalidate();
        }

        @Override protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            float cx = getWidth() / 2f;
            float cy = getHeight() / 2f;
            float radius = Math.min(getWidth(), getHeight()) / 2f - dp(3);

            int swatchColor = colorValue(value);
            paint.setStyle(Paint.Style.FILL);
            paint.setColor(swatchColor);
            canvas.drawCircle(cx, cy, radius, paint);

            // A clearly visible outline separates every color sample from the card.
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(dp(selected ? 2 : 1));
            paint.setColor(selected ? ACCENT : Color.rgb(151, 177, 202));
            canvas.drawCircle(cx, cy, radius, paint);

            if (selected) {
                int luminance = Math.round(
                        Color.red(swatchColor) * 0.299f
                        + Color.green(swatchColor) * 0.587f
                        + Color.blue(swatchColor) * 0.114f);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(dp(2));
                paint.setStrokeCap(Paint.Cap.ROUND);
                paint.setStrokeJoin(Paint.Join.ROUND);
                paint.setColor(luminance < 145 ? Color.WHITE : Color.rgb(8, 26, 42));
                Path check = new Path();
                check.moveTo(cx - dp(5), cy);
                check.lineTo(cx - dp(1), cy + dp(4));
                check.lineTo(cx + dp(6), cy - dp(5));
                canvas.drawPath(check, paint);
            }
        }
    }

    private int systemBarDimension(String resourceName, int fallbackPx) {
        int resourceId = getResources().getIdentifier(resourceName, "dimen", "android");
        if (resourceId == 0) return fallbackPx;
        try {
            return Math.max(0, getResources().getDimensionPixelSize(resourceId));
        } catch (Throwable ignored) {
            return fallbackPx;
        }
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

}