package com.urbanonorte.autoaceite.ui;

import android.animation.Animator;
import android.animation.AnimatorListenerAdapter;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.app.Activity;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.os.Build;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsetsController;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Sistema de Design Paper & Ink com alternancia dinamica Dia (Paper & Ink)
 * <-> Noite (Dark Ink para dirigir a noite sem ofuscar).
 */
public final class InkTheme {
    private static volatile boolean darkMode = false;
    private static volatile boolean glass3dMode = false;

    public static volatile int BG_PAPER = 0xFFE6E7E8;
    public static volatile int CARD_LIGHT = 0xFFEEF0F1;
    public static volatile int CARD_WHITE = 0xFFF7F8F9;
    public static volatile int INK_DARK = 0xFF23272A;
    public static volatile int INK_SOFT = 0xFF4B5258;
    public static volatile int INK_MUTED = 0xFF7B838A;
    public static volatile int INK_ON_DARK = 0xFFFFFFFF;
    public static volatile int SHADOW_COLOR = 0x2B000000;

    public static volatile int ACCENT_GREEN = 0xFF1F9D55;
    public static volatile int ACCENT_GREEN_BG = 0xFFE3F5EA;
    public static volatile int ACCENT_AMBER = 0xFFC97A16;
    public static volatile int ACCENT_AMBER_BG = 0xFFFAF0DF;
    public static volatile int ACCENT_RED = 0xFFC93B3B;
    public static volatile int ACCENT_RED_BG = 0xFFFBE6E6;
    public static volatile int ACCENT_SLATE = 0xFF4E5D83;

    private InkTheme() {}

    public static boolean isDarkMode() {
        return darkMode;
    }

    public static boolean isGlass3dMode() {
        return glass3dMode;
    }

    public static void setGlass3dMode(boolean enabled) {
        glass3dMode = enabled;
    }

    /** Cor de card translúcida quando o fundo 3D está ligado (mais leve no modo noite para o carro 3D destacar). */
    public static int cardSurface(int baseColor) {
        if (!glass3dMode) return baseColor;
        int alphaMask = darkMode ? 0xA6000000 : 0xBD000000;
        return (baseColor & 0x00FFFFFF) | alphaMask;
    }

    public static void setDarkMode(boolean dark) {
        darkMode = dark;
        if (dark) {
            BG_PAPER = 0xFF14171A;
            CARD_LIGHT = 0xFF1D2227;
            CARD_WHITE = 0xFF262C33;
            INK_DARK = 0xFFECEFF1;
            INK_SOFT = 0xFFA6B0BA;
            INK_MUTED = 0xFF727C86;
            INK_ON_DARK = 0xFF14171A;
            SHADOW_COLOR = 0x66000000;

            ACCENT_GREEN = 0xFF34D399;
            ACCENT_GREEN_BG = 0xFF133325;
            ACCENT_AMBER = 0xFFFBBF24;
            ACCENT_AMBER_BG = 0xFF3A2910;
            ACCENT_RED = 0xFFF87171;
            ACCENT_RED_BG = 0xFF3B1515;
            ACCENT_SLATE = 0xFF93A8D8;
        } else {
            BG_PAPER = 0xFFE6E7E8;
            CARD_LIGHT = 0xFFEEF0F1;
            CARD_WHITE = 0xFFF7F8F9;
            INK_DARK = 0xFF23272A;
            INK_SOFT = 0xFF4B5258;
            INK_MUTED = 0xFF7B838A;
            INK_ON_DARK = 0xFFFFFFFF;
            SHADOW_COLOR = 0x2B000000;

            ACCENT_GREEN = 0xFF1F9D55;
            ACCENT_GREEN_BG = 0xFFE3F5EA;
            ACCENT_AMBER = 0xFFC97A16;
            ACCENT_AMBER_BG = 0xFFFAF0DF;
            ACCENT_RED = 0xFFC93B3B;
            ACCENT_RED_BG = 0xFFFBE6E6;
            ACCENT_SLATE = 0xFF4E5D83;
        }
    }

    public static int dp(Context ctx, float value) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics()));
    }

    public static float dpf(Context ctx, float value) {
        return TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, value, ctx.getResources().getDisplayMetrics());
    }

    public static Drawable createBentoCard(Context ctx, int fillColor, int strokeColor, float radiusDp, float shadowDp) {
        int r = dp(ctx, radiusDp);
        int sh = dp(ctx, shadowDp);
        int strokePx = Math.max(2, dp(ctx, 1.75f));

        GradientDrawable shadow = new GradientDrawable();
        shadow.setColor(SHADOW_COLOR);
        shadow.setCornerRadius(r);

        GradientDrawable front = new GradientDrawable();
        front.setColor(fillColor);
        front.setCornerRadius(r);
        if (strokeColor != Color.TRANSPARENT) {
            front.setStroke(strokePx, strokeColor);
        }

        LayerDrawable layer = new LayerDrawable(new Drawable[]{shadow, front});
        layer.setLayerInset(0, 0, sh, 0, 0);
        layer.setLayerInset(1, 0, 0, 0, sh);
        return layer;
    }

    public static Drawable createPill(Context ctx, int fillColor, int strokeColor, float radiusDp) {
        GradientDrawable gd = new GradientDrawable();
        gd.setColor(fillColor);
        gd.setCornerRadius(dp(ctx, radiusDp));
        if (strokeColor != Color.TRANSPARENT) {
            gd.setStroke(Math.max(2, dp(ctx, 1.5f)), strokeColor);
        }
        return gd;
    }

    public static TextView makeButton(
            Context ctx,
            String label,
            int fillColor,
            int textColor,
            int strokeColor,
            int heightDp,
            Runnable onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(ctx, 14), dp(ctx, 8), dp(ctx, 14), dp(ctx, 10));
        btn.setBackground(createBentoCard(ctx, fillColor, strokeColor, 16f, 2.5f));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(ctx, heightDp));
        btn.setLayoutParams(lp);
        attachSpringPress(btn, onClick);
        return btn;
    }

    public static TextView makeCompactButton(
            Context ctx,
            String label,
            int fillColor,
            int textColor,
            int strokeColor,
            Runnable onClick) {
        TextView btn = new TextView(ctx);
        btn.setText(label);
        btn.setTextColor(textColor);
        btn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        btn.setTypeface(null, Typeface.BOLD);
        btn.setGravity(Gravity.CENTER);
        btn.setPadding(dp(ctx, 12), dp(ctx, 7), dp(ctx, 12), dp(ctx, 9));
        btn.setBackground(createBentoCard(ctx, fillColor, strokeColor, 13f, 2f));
        attachSpringPress(btn, onClick);
        return btn;
    }

    public static TextView makeBadge(Context ctx, String text, int bgColor, int textColor) {
        TextView tv = new TextView(ctx);
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(dp(ctx, 8), dp(ctx, 3.5f), dp(ctx, 8), dp(ctx, 3.5f));
        tv.setBackground(createPill(ctx, bgColor, Color.TRANSPARENT, 99f));
        return tv;
    }

    public static void updateBadge(Context ctx, TextView tv, String text, int bgColor, int textColor) {
        tv.setText(text);
        tv.setTextColor(textColor);
        tv.setBackground(createPill(ctx, bgColor, Color.TRANSPARENT, 99f));
    }

    public static void attachSpringPress(final View v, final Runnable onClick) {
        v.setClickable(true);
        final int touchSlop = ViewConfiguration.get(v.getContext()).getScaledTouchSlop();
        final float pressY = dpf(v.getContext(), 2f);

        v.setOnTouchListener(new View.OnTouchListener() {
            private float downX, downY;
            private boolean active = false;

            @Override
            public boolean onTouch(View view, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        downX = e.getX();
                        downY = e.getY();
                        active = true;
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                        view.animate().cancel();
                        view.animate()
                                .scaleX(0.95f)
                                .scaleY(0.95f)
                                .translationY(pressY)
                                .setDuration(85L)
                                .setInterpolator(new DecelerateInterpolator())
                                .start();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        if (!active) return false;
                        float dx = Math.abs(e.getX() - downX);
                        float dy = Math.abs(e.getY() - downY);
                        if (dx > touchSlop * 1.4f || dy > touchSlop * 1.4f) {
                            active = false;
                            springRelease(view);
                            return false;
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                        if (active) {
                            active = false;
                            springRelease(view);
                            boolean inside = e.getX() >= -touchSlop && e.getX() <= view.getWidth() + touchSlop
                                    && e.getY() >= -touchSlop && e.getY() <= view.getHeight() + touchSlop;
                            if (inside && onClick != null) {
                                onClick.run();
                            }
                            return true;
                        }
                        return false;
                    case MotionEvent.ACTION_CANCEL:
                        if (active) {
                            active = false;
                            springRelease(view);
                        }
                        return false;
                    default:
                        return false;
                }
            }
        });
    }

    private static void springRelease(View view) {
        view.animate().cancel();
        view.animate()
                .scaleX(1f)
                .scaleY(1f)
                .translationY(0f)
                .setDuration(220L)
                .setInterpolator(new OvershootInterpolator(2.2f))
                .start();
    }

    public static void animateBentoEntrance(ViewGroup container) {
        if (container == null) return;
        float offset = dpf(container.getContext(), 16f);
        int count = container.getChildCount();
        for (int i = 0; i < count; i++) {
            View child = container.getChildAt(i);
            if (child.getVisibility() != View.VISIBLE) continue;
            child.animate().cancel();
            child.setAlpha(0f);
            child.setTranslationY(offset);
            child.setScaleX(0.97f);
            child.setScaleY(0.97f);
            child.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(i * 35L)
                    .setDuration(260L)
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .start();
        }
    }

    public static void pulseOnce(View v) {
        if (v == null) return;
        ObjectAnimator anim = ObjectAnimator.ofPropertyValuesHolder(
                v,
                PropertyValuesHolder.ofFloat(View.SCALE_X, 1f, 1.06f, 1f),
                PropertyValuesHolder.ofFloat(View.SCALE_Y, 1f, 1.06f, 1f));
        anim.setDuration(240L);
        anim.setInterpolator(new OvershootInterpolator(1.5f));
        anim.start();
    }

    public static void animateReveal(final View v, boolean show) {
        if (v == null) return;
        if (show) {
            if (v.getVisibility() == View.VISIBLE && v.getAlpha() >= 0.99f) return;
            v.animate().cancel();
            v.setVisibility(View.VISIBLE);
            v.setAlpha(0f);
            v.setTranslationY(-dpf(v.getContext(), 8f));
            v.animate()
                    .alpha(1f)
                    .translationY(0f)
                    .setDuration(220L)
                    .setInterpolator(new DecelerateInterpolator())
                    .setListener(null)
                    .start();
        } else {
            if (v.getVisibility() == View.GONE) return;
            v.animate().cancel();
            v.animate()
                    .alpha(0f)
                    .translationY(-dpf(v.getContext(), 6f))
                    .setDuration(160L)
                    .setListener(new AnimatorListenerAdapter() {
                        @Override
                        public void onAnimationEnd(Animator animation) {
                            v.setVisibility(View.GONE);
                        }
                    })
                    .start();
        }
    }

    public static void applyLightSystemBars(Activity activity) {
        if (activity == null) return;
        Window window = activity.getWindow();
        if (window == null) return;
        window.setStatusBarColor(BG_PAPER);
        window.setNavigationBarColor(BG_PAPER);
        boolean lightIcons = !darkMode;
        if (Build.VERSION.SDK_INT >= 30) {
            View decor = window.getDecorView();
            WindowInsetsController ctrl = decor != null ? decor.getWindowInsetsController() : null;
            if (ctrl != null) {
                int mask = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                        | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                ctrl.setSystemBarsAppearance(lightIcons ? mask : 0, mask);
            }
        } else {
            View decor = window.getDecorView();
            int flags = decor.getSystemUiVisibility();
            if (lightIcons) {
                flags |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 27) {
                    flags |= View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            } else {
                flags &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                if (Build.VERSION.SDK_INT >= 27) {
                    flags &= ~View.SYSTEM_UI_FLAG_LIGHT_NAVIGATION_BAR;
                }
            }
            decor.setSystemUiVisibility(flags);
        }
    }
}
