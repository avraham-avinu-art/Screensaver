package com.avrahamart.nightscreen;

import android.content.Context;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.drawable.Drawable;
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
    private static final int TOTAL_HEADER_GAP_DP = 7;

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

    // Draw the divider along the rounded lower edge, not as a separate
    // rectangular strip that would fill the corners again.
    static void applyRoundedHeader(Context context, FrameLayout header, int fill, int outline) {
        final float radius = dp(context, 17);
        final float strokeWidth = Math.max(1, dp(context, 1));
        header.setBackground(new Drawable() {
            private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
            private final Path shape = new Path();
            private final Path lowerEdge = new Path();
            private final RectF bounds = new RectF();
            private int alpha = 255;

            @Override public void draw(Canvas canvas) {
                Rect rect = getBounds();
                float r = Math.min(radius, Math.min(rect.width() / 2f, rect.height()));
                bounds.set(rect);
                shape.reset();
                shape.addRoundRect(bounds,
                        new float[]{0, 0, 0, 0, r, r, r, r}, Path.Direction.CW);
                paint.setStyle(Paint.Style.FILL);
                paint.setColor(fill);
                paint.setAlpha(alpha);
                canvas.drawPath(shape, paint);

                float half = strokeWidth / 2f;
                float l = rect.left + half;
                float right = rect.right - half;
                float bottom = rect.bottom - half;
                float arc = Math.max(0, r - half);
                float cornerTop = bottom - arc;
                lowerEdge.reset();
                lowerEdge.moveTo(l, cornerTop);
                lowerEdge.arcTo(l, bottom - 2 * arc, l + 2 * arc, bottom,
                        180, -90, false);
                lowerEdge.lineTo(right - arc, bottom);
                lowerEdge.arcTo(right - 2 * arc, bottom - 2 * arc, right, bottom,
                        90, -90, false);
                paint.setStyle(Paint.Style.STROKE);
                paint.setStrokeWidth(strokeWidth);
                paint.setColor(outline);
                paint.setAlpha(alpha);
                canvas.drawPath(lowerEdge, paint);
            }

            @Override public void setAlpha(int value) {
                alpha = value;
                invalidateSelf();
            }

            @Override public void setColorFilter(ColorFilter filter) {
                paint.setColorFilter(filter);
                invalidateSelf();
            }

            @Override public int getOpacity() {
                return PixelFormat.TRANSLUCENT;
            }
        });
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
        header.setMinimumHeight(dp(context, 65));
        return back;
    }

    // Android 15+ can enforce a transparent status bar. Paint the top inset
    // behind the system icons to match the header, without changing the body.
    static void applySystemBarBackground(LinearLayout root, int bodyColor, int headerColor) {
        root.setBackground(new Drawable() {
            private final Paint paint = new Paint();
            @Override public void draw(Canvas canvas) {
                Rect b = getBounds();
                paint.setColor(bodyColor);
                canvas.drawRect(b, paint);
                paint.setColor(headerColor);
                canvas.drawRect(b.left, b.top, b.right,
                        Math.min(b.bottom, b.top + root.getPaddingTop()), paint);
            }
            @Override public void setAlpha(int alpha) { }
            @Override public void setColorFilter(ColorFilter filter) { }
            @Override public int getOpacity() { return PixelFormat.OPAQUE; }
        });
    }

    private static int fixedHeaderGapPx(Context context) {
        return (dp(context, TOTAL_HEADER_GAP_DP) + 1) / 2;
    }

    static int scrollingHeaderGapPx(Context context) {
        return dp(context, TOTAL_HEADER_GAP_DP) - fixedHeaderGapPx(context);
    }

    // Half stays outside the ScrollView, and half scrolls with its content.
    static void addFixedHeaderGap(Context context, LinearLayout root) {
        View gap = new View(context);
        root.addView(gap, new LinearLayout.LayoutParams(-1, fixedHeaderGapPx(context)));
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
