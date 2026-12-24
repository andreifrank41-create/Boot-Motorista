package com.urbanonorte.autoaceite;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.media.projection.MediaProjectionConfig;
import android.media.projection.MediaProjectionManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.PowerManager;
import android.provider.Settings;
import android.text.TextUtils;

import java.util.Locale;

public final class PermissionHelper {
    private static final String EXTRA_FRAGMENT_ARG_KEY = ":settings:fragment_args_key";
    private static final String EXTRA_SHOW_FRAGMENT_ARGS = ":settings:show_fragment_args";

    private PermissionHelper() {}

    public static boolean isSamsung() {
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER : "";
        String brand = Build.BRAND != null ? Build.BRAND : "";
        return manufacturer.toLowerCase(Locale.ROOT).contains("samsung")
                || brand.toLowerCase(Locale.ROOT).contains("samsung");
    }

    public static boolean isGalaxyS20Series() {
        if (!isSamsung()) {
            return false;
        }
        String model = Build.MODEL != null ? Build.MODEL.toUpperCase(Locale.ROOT) : "";
        return model.startsWith("SM-G98") || model.startsWith("SM-G78") || model.contains("S20");
    }

    public static String getDeviceProfileLabel() {
        String model = Build.MODEL != null ? Build.MODEL : "Android";
        String rel = Build.VERSION.RELEASE != null ? Build.VERSION.RELEASE : "?";
        int sdk = Build.VERSION.SDK_INT;
        if (isGalaxyS20Series()) {
            return "Samsung S20 (" + model + ") • Android " + rel + " (API " + sdk + ") — Perfil S20 120Hz ativo";
        }
        if (isSamsung()) {
            return "Samsung (" + model + ") • Android " + rel + " (API " + sdk + ")";
        }
        return model + " • Android " + rel + " (API " + sdk + ")";
    }

    public static boolean hasNotificationPermission(Context ctx) {
        if (Build.VERSION.SDK_INT < 33) {
            return true;
        }
        return ctx.checkSelfPermission(Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }

    public static boolean hasOverlayPermission(Context ctx) {
        return Settings.canDrawOverlays(ctx);
    }

    public static boolean isIgnoringBatteryOptimizations(Context ctx) {
        PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
        if (pm == null) {
            return true;
        }
        return pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
    }

    public static boolean isAccessibilityRunning() {
        return BotState.accessibilityConnected && UrbanoAccessibilityService.instance != null;
    }

    public static boolean isAccessibilityEnabledInSettings(Context ctx) {
        try {
            String enabled = Settings.Secure.getString(
                    ctx.getContentResolver(), Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
            if (TextUtils.isEmpty(enabled)) {
                return false;
            }
            String pkg = ctx.getPackageName();
            String full = pkg + "/" + UrbanoAccessibilityService.class.getName();
            String shortName = pkg + "/.UrbanoAccessibilityService";
            String[] parts = enabled.split(":");
            for (String p : parts) {
                if (full.equalsIgnoreCase(p) || shortName.equalsIgnoreCase(p)) {
                    return true;
                }
            }
        } catch (Throwable ignored) {
        }
        return false;
    }

    public static int countReadySteps(Context ctx) {
        int ready = 0;
        if (hasNotificationPermission(ctx)) ready++;
        if (hasOverlayPermission(ctx)) ready++;
        if (isIgnoringBatteryOptimizations(ctx)) ready++;
        if (isAccessibilityRunning()) ready++;
        if (BotState.capturing) ready++;
        return ready;
    }

    public static void openNotificationSettings(Context ctx) {
        try {
            Intent intent = new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS);
            intent.putExtra(Settings.EXTRA_APP_PACKAGE, ctx.getPackageName());
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            openAppDetailsSettings(ctx);
        }
    }

    public static void openOverlaySettings(Context ctx) {
        String pkg = ctx.getPackageName();
        try {
            Intent intent = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + pkg));
            attachHighlightExtra(intent, pkg);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            try {
                Intent fallback = new Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION);
                fallback.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
                ctx.startActivity(fallback);
            } catch (Throwable t2) {
                openAppDetailsSettings(ctx);
            }
        }
    }

    public static void openBatterySettings(Context ctx) {
        String pkg = ctx.getPackageName();
        try {
            Intent intent = new Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS);
            intent.setData(Uri.parse("package:" + pkg));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
            return;
        } catch (Throwable ignored) {
        }
        try {
            Intent intent = new Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
            return;
        } catch (Throwable ignored) {
        }
        openAppDetailsSettings(ctx);
    }

    public static void openAccessibilitySettings(Context ctx) {
        String pkg = ctx.getPackageName();
        String componentKey = pkg + "/" + UrbanoAccessibilityService.class.getName();
        try {
            Intent intent = new Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS);
            attachHighlightExtra(intent, componentKey);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable t) {
            openAppDetailsSettings(ctx);
        }
    }

    public static void openAppDetailsSettings(Context ctx) {
        try {
            Intent intent = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                    Uri.parse("package:" + ctx.getPackageName()));
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            ctx.startActivity(intent);
        } catch (Throwable ignored) {
        }
    }

    public static Intent createOptimizedScreenCaptureIntent(Context ctx) {
        MediaProjectionManager mpm = (MediaProjectionManager) ctx.getSystemService(Context.MEDIA_PROJECTION_SERVICE);
        if (mpm == null) {
            return null;
        }
        if (Build.VERSION.SDK_INT >= 34) {
            try {
                return Api34ProjectionHelper.createDefaultDisplayIntent(mpm);
            } catch (Throwable ignored) {
            }
        }
        return mpm.createScreenCaptureIntent();
    }

    private static void attachHighlightExtra(Intent intent, String key) {
        Bundle args = new Bundle();
        args.putString(EXTRA_FRAGMENT_ARG_KEY, key);
        intent.putExtra(EXTRA_FRAGMENT_ARG_KEY, key);
        intent.putExtra(EXTRA_SHOW_FRAGMENT_ARGS, args);
    }

    private static final class Api34ProjectionHelper {
        static Intent createDefaultDisplayIntent(MediaProjectionManager mpm) {
            MediaProjectionConfig cfg = MediaProjectionConfig.createConfigForDefaultDisplay();
            return mpm.createScreenCaptureIntent(cfg);
        }
    }
}
