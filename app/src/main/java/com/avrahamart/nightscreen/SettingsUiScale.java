package com.avrahamart.nightscreen;

import android.content.Context;
import android.content.res.Configuration;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ImageButton;
import android.widget.ImageView;

/** Consistent settings UI density for wide screens; retains the user's font scale. */
final class SettingsUiScale {
    private SettingsUiScale() {}

    static final int CONFIRMATION_MESSAGE_GAP_DP = 22;
    private static final int FIXED_HEADER_GAP_DP = 7;

    static Context wrap(Context base) {
        Configuration config = new Configuration(base.getResources().getConfiguration());
        int width = config.screenWidthDp;
        int height = config.screenHeightDp;
        if (width <= 0 || height <= 0) return base;
        float scale = Math.max(1f, Math.min(2f, Math.min(width / 420f, height / 360f)));
        if (scale <= 1f) return base;
        int oldDensity = config.densityDpi;
        config.densityDpi = Math.round(oldDensity * scale);
        float actualScale = (float) config.densityDpi / oldDensity;
        config.screenWidthDp = Math.round(width / actualScale);
        config.screenHeightDp = Math.round(height / actualScale);
        if (config.smallestScreenWidthDp > 0) {
            config.smallestScreenWidthDp = Math.round(config.smallestScreenWidthDp / actualScale);
        }
        return base.createConfigurationContext(config);
    }

    private static int dp(Context context, float value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }

    static View addBackButton(Context context, FrameLayout header, int color, Runnable onBack) {
        ImageButton back = new ImageButton(context);
        back.setImageResource(R.drawable.ic_settings_back_arrow);
        back.setColorFilter(color);
        back.setScaleType(ImageView.ScaleType.FIT_CENTER);
        back.setPadding(dp(context, 9), dp(context, 9), dp(context, 9), dp(context, 9));
        android.graphics.drawable.GradientDrawable bg = new android.graphics.drawable.GradientDrawable();
        bg.setColor(android.graphics.Color.rgb(31, 42, 59));
        bg.setCornerRadius(dp(context, 12));
        bg.setStroke(Math.max(1, dp(context, 1)), android.graphics.Color.rgb(62, 88, 116));
        back.setBackground(bg);
        back.setLayoutDirection(View.LAYOUT_DIRECTION_LTR);
        back.setContentDescription(context.getString(R.string.settings_back));
        back.setFocusable(true);
        back.setOnClickListener(v -> onBack.run());
        header.addView(back, new FrameLayout.LayoutParams(dp(context, 40), dp(context, 40),
                Gravity.RIGHT | Gravity.CENTER_VERTICAL));
        header.setMinimumHeight(dp(context, 64));
        return back;
    }

    // This spacer is a sibling of the ScrollView, so its height never scrolls.
    static void addFixedHeaderGap(Context context, LinearLayout root) {
        View gap = new View(context);
        root.addView(gap, new LinearLayout.LayoutParams(-1, dp(context, FIXED_HEADER_GAP_DP)));
    }

    static void addConfirmationDivider(Context context, LinearLayout panel, int color) {
        addDialogDivider(context, panel, color, CONFIRMATION_MESSAGE_GAP_DP);
    }

    static void addDialogDivider(Context context, LinearLayout panel, int color) {
        addDialogDivider(context, panel, color, 10);
    }

    private static void addDialogDivider(Context context, LinearLayout panel, int color, int bottomGapDp) {
        View divider = new View(context);
        divider.setBackgroundColor(color);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-1, dp(context, 1));
        params.topMargin = dp(context, 13);
        params.bottomMargin = dp(context, bottomGapDp);
        panel.addView(divider, params);
    }
}
