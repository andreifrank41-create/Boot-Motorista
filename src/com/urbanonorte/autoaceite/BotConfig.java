package com.urbanonorte.autoaceite;

import android.content.Context;
import android.content.SharedPreferences;

public class BotConfig {
    private static final String PREFS_NAME = "urbano_autoaceite_prefs";

    public static final float DEFAULT_START_X_NORM = 0.50f;
    public static final float DEFAULT_END_X_NORM = 0.89f;
    public static final float DEFAULT_SLIDER_Y_NORM = 0.877f;

    public static final int DEFAULT_SWIPE_DURATION_MS = 180;
    public static final int DEFAULT_COOLDOWN_MS = 3500;
    public static final int DEFAULT_CAPTURE_INTERVAL_MS = 45;
    public static final int DEFAULT_CONFIRM_FRAMES = 2;

    public static final int PERF_AUTO = 0;
    public static final int PERF_ECO = 1;
    public static final int PERF_BALANCED = 2;
    public static final int PERF_MAX = 3;

    public static volatile int version = 1;

    public boolean turboMode = true;
    public boolean filterMinPriceEnabled = false;
    public float minPrice = 12.0f;
    public boolean filterMaxDistEnabled = false;
    public float maxDistKm = 3.0f;
    public boolean blockCashEnabled = false;
    public boolean blockCategoriesEnabled = false;
    public String blockedCategoriesCsv = "Via central, Entrega";
    public boolean autoDeclineOnFilterFail = false;
    public boolean strictFilterOnUnreadable = true;

    public boolean onlyUrbanoPackage = true;
    public boolean autoCenterOnGreenRing = true;
    public boolean skipShareGuide = false;
    public boolean darkInkMode = false;
    public boolean enable3dBackground = true;
    public int model3dYawOffsetDeg = 0;
    public int dashOffsetYDp = 0;
    public float dashHeightFrac = 0.56f;
    public float dashCamZoom = 1.0f;
    public int perfProfile = PERF_AUTO;

    public int swipeDurationMs = DEFAULT_SWIPE_DURATION_MS;
    public int cooldownMs = DEFAULT_COOLDOWN_MS;
    public int captureIntervalMs = DEFAULT_CAPTURE_INTERVAL_MS;
    public int confirmFrames = DEFAULT_CONFIRM_FRAMES;

    public float startXNorm = DEFAULT_START_X_NORM;
    public float endXNorm = DEFAULT_END_X_NORM;
    public float sliderYNorm = DEFAULT_SLIDER_Y_NORM;

    private final SharedPreferences prefs;

    public BotConfig(Context ctx) {
        this.prefs = ctx.getApplicationContext().getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE);
        reload();
    }

    public synchronized void reload() {
        turboMode = prefs.getBoolean("turbo_mode", true);
        filterMinPriceEnabled = prefs.getBoolean("filter_min_price_enabled", false);
        minPrice = prefs.getFloat("min_price", 12.0f);
        filterMaxDistEnabled = prefs.getBoolean("filter_max_dist_enabled", false);
        maxDistKm = prefs.getFloat("max_dist_km", 3.0f);
        blockCashEnabled = prefs.getBoolean("block_cash_enabled", false);
        blockCategoriesEnabled = prefs.getBoolean("block_categories_enabled", false);
        blockedCategoriesCsv = prefs.getString("blocked_categories_csv", "Via central, Entrega");
        if (blockedCategoriesCsv == null) blockedCategoriesCsv = "";
        autoDeclineOnFilterFail = prefs.getBoolean("auto_decline_on_filter_fail", false);
        strictFilterOnUnreadable = prefs.getBoolean("strict_filter_unreadable", true);

        onlyUrbanoPackage = prefs.getBoolean("only_urbano_package", true);
        autoCenterOnGreenRing = prefs.getBoolean("auto_center_green_ring", true);
        skipShareGuide = prefs.getBoolean("skip_share_guide", false);
        darkInkMode = prefs.getBoolean("dark_ink_mode", false);
        enable3dBackground = prefs.getBoolean("enable_3d_bg", true);
        model3dYawOffsetDeg = prefs.getInt("model_3d_yaw_deg", 0) % 360;
        dashOffsetYDp = clampInt(prefs.getInt("dash_offset_y_dp", 0), -140, 140);
        dashHeightFrac = clampFloat(prefs.getFloat("dash_height_frac", 0.56f), 0.38f, 0.84f);
        dashCamZoom = clampFloat(prefs.getFloat("dash_cam_zoom", 1.0f), 0.65f, 1.50f);
        perfProfile = clampInt(prefs.getInt("perf_profile", PERF_AUTO), PERF_AUTO, PERF_MAX);

        swipeDurationMs = clampInt(prefs.getInt("swipe_duration_ms", DEFAULT_SWIPE_DURATION_MS), 80, 450);
        cooldownMs = clampInt(prefs.getInt("cooldown_ms", DEFAULT_COOLDOWN_MS), 1000, 10000);
        captureIntervalMs = clampInt(prefs.getInt("capture_interval_ms", DEFAULT_CAPTURE_INTERVAL_MS), 30, 250);
        confirmFrames = clampInt(prefs.getInt("confirm_frames", DEFAULT_CONFIRM_FRAMES), 1, 3);

        startXNorm = clampFloat(prefs.getFloat("start_x_norm", DEFAULT_START_X_NORM), 0.25f, 0.75f);
        endXNorm = clampFloat(prefs.getFloat("end_x_norm", DEFAULT_END_X_NORM), 0.65f, 0.92f);
        sliderYNorm = clampFloat(prefs.getFloat("slider_y_norm", DEFAULT_SLIDER_Y_NORM), 0.65f, 0.95f);
    }

    public synchronized void save() {
        prefs.edit()
                .putBoolean("turbo_mode", turboMode)
                .putBoolean("filter_min_price_enabled", filterMinPriceEnabled)
                .putFloat("min_price", minPrice)
                .putBoolean("filter_max_dist_enabled", filterMaxDistEnabled)
                .putFloat("max_dist_km", maxDistKm)
                .putBoolean("block_cash_enabled", blockCashEnabled)
                .putBoolean("block_categories_enabled", blockCategoriesEnabled)
                .putString("blocked_categories_csv", blockedCategoriesCsv != null ? blockedCategoriesCsv : "")
                .putBoolean("auto_decline_on_filter_fail", autoDeclineOnFilterFail)
                .putBoolean("strict_filter_unreadable", strictFilterOnUnreadable)
                .putBoolean("only_urbano_package", onlyUrbanoPackage)
                .putBoolean("auto_center_green_ring", autoCenterOnGreenRing)
                .putBoolean("skip_share_guide", skipShareGuide)
                .putBoolean("dark_ink_mode", darkInkMode)
                .putBoolean("enable_3d_bg", enable3dBackground)
                .putInt("model_3d_yaw_deg", model3dYawOffsetDeg % 360)
                .putInt("dash_offset_y_dp", clampInt(dashOffsetYDp, -140, 140))
                .putFloat("dash_height_frac", clampFloat(dashHeightFrac, 0.38f, 0.84f))
                .putFloat("dash_cam_zoom", clampFloat(dashCamZoom, 0.65f, 1.50f))
                .putInt("perf_profile", clampInt(perfProfile, PERF_AUTO, PERF_MAX))
                .putInt("swipe_duration_ms", clampInt(swipeDurationMs, 80, 450))
                .putInt("cooldown_ms", clampInt(cooldownMs, 1000, 10000))
                .putInt("capture_interval_ms", clampInt(captureIntervalMs, 30, 250))
                .putInt("confirm_frames", clampInt(confirmFrames, 1, 3))
                .putFloat("start_x_norm", clampFloat(startXNorm, 0.25f, 0.75f))
                .putFloat("end_x_norm", clampFloat(endXNorm, 0.65f, 0.92f))
                .putFloat("slider_y_norm", clampFloat(sliderYNorm, 0.65f, 0.95f))
                .apply();
        version++;
    }

    public synchronized void resetCalibration() {
        startXNorm = DEFAULT_START_X_NORM;
        endXNorm = DEFAULT_END_X_NORM;
        sliderYNorm = DEFAULT_SLIDER_Y_NORM;
        save();
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float clampFloat(float v, float min, float max) {
        if (Float.isNaN(v) || Float.isInfinite(v)) return min;
        return Math.max(min, Math.min(max, v));
    }
}
