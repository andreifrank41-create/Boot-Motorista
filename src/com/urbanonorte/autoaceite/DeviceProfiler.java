package com.urbanonorte.autoaceite;

import android.app.ActivityManager;
import android.content.Context;
import android.graphics.Insets;
import android.graphics.Rect;
import android.os.Build;
import android.view.Display;
import android.view.WindowInsets;
import android.view.WindowManager;
import android.view.WindowMetrics;

import java.util.Locale;

/**
 * Motor universal de auto-calibracao por hardware.
 * Inspeciona o aparelho real (Hz da tela, RAM, nucleos CPU, bordas de gesto
 * e fabricante) para otimizar qualquer Android (Samsung, Xiaomi/HyperOS,
 * Motorola, Pixel, Realme, etc.) sem ficar preso a um unico modelo.
 */
public final class DeviceProfiler {
    public static final int VENDOR_SAMSUNG = 1;
    public static final int VENDOR_XIAOMI = 2;
    public static final int VENDOR_MOTOROLA = 3;
    public static final int VENDOR_PIXEL = 4;
    public static final int VENDOR_OTHER = 5;

    public static final class DeviceProfile {
        public final String manufacturer;
        public final String model;
        public final int apiLevel;
        public final int vendorFamily;
        public final float refreshRateHz;
        public final int totalRamGb;
        public final int cpuCores;
        public final String tierLabel;
        public final int captureWidth;
        public final int maxImages;
        public final int captureIntervalMs;
        public final float safeMaxEndXNorm;
        public final float recommendedSliderYNorm;

        public DeviceProfile(
                String manufacturer,
                String model,
                int apiLevel,
                int vendorFamily,
                float refreshRateHz,
                int totalRamGb,
                int cpuCores,
                String tierLabel,
                int captureWidth,
                int maxImages,
                int captureIntervalMs,
                float safeMaxEndXNorm,
                float recommendedSliderYNorm) {
            this.manufacturer = manufacturer;
            this.model = model;
            this.apiLevel = apiLevel;
            this.vendorFamily = vendorFamily;
            this.refreshRateHz = refreshRateHz;
            this.totalRamGb = totalRamGb;
            this.cpuCores = cpuCores;
            this.tierLabel = tierLabel;
            this.captureWidth = captureWidth;
            this.maxImages = maxImages;
            this.captureIntervalMs = captureIntervalMs;
            this.safeMaxEndXNorm = safeMaxEndXNorm;
            this.recommendedSliderYNorm = recommendedSliderYNorm;
        }

        public String getShortChipLabel() {
            int hz = Math.round(refreshRateHz);
            String ram = totalRamGb > 0 ? (" • " + totalRamGb + "GB") : "";
            return model + " • " + hz + "Hz" + ram + " • " + tierLabel;
        }

        public String getBannerTag() {
            int hz = Math.round(refreshRateHz);
            String shortModel = model.length() > 10 ? model.substring(0, 10) : model;
            return "AUTO • " + shortModel.toUpperCase(Locale.ROOT) + " " + hz + "HZ";
        }
    }

    private DeviceProfiler() {}

    public static int detectVendor() {
        String m = (Build.MANUFACTURER != null ? Build.MANUFACTURER : "").toLowerCase(Locale.ROOT);
        String b = (Build.BRAND != null ? Build.BRAND : "").toLowerCase(Locale.ROOT);
        String combined = m + " " + b;
        if (combined.contains("samsung")) return VENDOR_SAMSUNG;
        if (combined.contains("xiaomi") || combined.contains("redmi") || combined.contains("poco")) return VENDOR_XIAOMI;
        if (combined.contains("motorola") || combined.contains("moto")) return VENDOR_MOTOROLA;
        if (combined.contains("google") || combined.contains("pixel")) return VENDOR_PIXEL;
        return VENDOR_OTHER;
    }

    public static DeviceProfile inspect(Context ctx, int perfOverride) {
        String manufacturer = Build.MANUFACTURER != null ? Build.MANUFACTURER : "Android";
        String model = Build.MODEL != null ? Build.MODEL : "Dispositivo";
        int vendor = detectVendor();
        int cores = Math.max(2, Runtime.getRuntime().availableProcessors());
        int ramGb = readTotalRamGb(ctx);
        float hz = readRefreshRate(ctx);

        // Calcula limites reais de gestos laterais e barra inferior (API 30+)
        float safeEndX = 0.915f;
        float sliderY = BotConfig.DEFAULT_SLIDER_Y_NORM;
        if (ctx != null && Build.VERSION.SDK_INT >= 30) {
            try {
                WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    WindowMetrics metrics = wm.getCurrentWindowMetrics();
                    Rect bounds = metrics.getBounds();
                    WindowInsets insets = metrics.getWindowInsets();
                    Insets sysGestures = insets.getInsets(WindowInsets.Type.systemGestures());
                    Insets navBars = insets.getInsets(WindowInsets.Type.navigationBars());

                    if (bounds.width() > 0) {
                        int minRightMarginPx = Math.max(sysGestures.right, Math.round(bounds.width() * 0.075f));
                        float computed = (bounds.width() - minRightMarginPx) / (float) bounds.width();
                        safeEndX = Math.max(0.86f, Math.min(0.92f, computed));
                    }
                    if (bounds.height() > 0 && navBars.bottom > 0) {
                        float navFrac = navBars.bottom / (float) bounds.height();
                        // Barra de 3 botoes (~0.05..0.07) sobe levemente o card comparado a gestos (~0.02)
                        if (navFrac > 0.042f) {
                            sliderY = Math.max(0.835f, BotConfig.DEFAULT_SLIDER_Y_NORM - (navFrac - 0.025f) * 0.65f);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
        }

        // Perfil automatico por hardware
        int capW;
        int maxImg;
        int intervalMs;
        String tier;

        boolean highRefresh = hz >= 112f;
        boolean midRefresh = hz >= 84f;

        if (ramGb >= 6 && cores >= 8) {
            capW = 320;
            maxImg = midRefresh ? 3 : 2;
            intervalMs = highRefresh ? 40 : (midRefresh ? 48 : 55);
            tier = highRefresh ? "Auto Alto" : "Auto Fluido";
        } else if (ramGb >= 4 || cores >= 6) {
            capW = 288;
            maxImg = midRefresh ? 3 : 2;
            intervalMs = midRefresh ? 55 : 65;
            tier = "Auto Equilibrado";
        } else {
            capW = 240;
            maxImg = 2;
            intervalMs = 80;
            tier = "Auto Econômico";
        }

        // Override manual escolhido pelo usuario
        if (perfOverride == BotConfig.PERF_ECO) {
            capW = 240;
            maxImg = 2;
            intervalMs = 80;
            tier = "Eco (Frio)";
        } else if (perfOverride == BotConfig.PERF_BALANCED) {
            capW = 288;
            maxImg = 2;
            intervalMs = 55;
            tier = "Equilibrado";
        } else if (perfOverride == BotConfig.PERF_MAX) {
            capW = 320;
            maxImg = 3;
            intervalMs = 35;
            tier = "Turbo Máx";
        }

        return new DeviceProfile(
                manufacturer,
                model,
                Build.VERSION.SDK_INT,
                vendor,
                hz,
                ramGb,
                cores,
                tier,
                capW,
                maxImg,
                intervalMs,
                safeEndX,
                sliderY);
    }

    public static String getPerfProfileLabel(int profile) {
        switch (profile) {
            case BotConfig.PERF_ECO: return "Eco (Frio)";
            case BotConfig.PERF_BALANCED: return "Equilibrado";
            case BotConfig.PERF_MAX: return "Turbo Máximo";
            case BotConfig.PERF_AUTO:
            default: return "Automático (Hardware)";
        }
    }

    private static int readTotalRamGb(Context ctx) {
        if (ctx == null) return 6;
        try {
            ActivityManager am = (ActivityManager) ctx.getSystemService(Context.ACTIVITY_SERVICE);
            if (am != null) {
                ActivityManager.MemoryInfo mi = new ActivityManager.MemoryInfo();
                am.getMemoryInfo(mi);
                return Math.max(1, (int) Math.round(mi.totalMem / (1024.0 * 1024.0 * 1024.0)));
            }
        } catch (Throwable ignored) {
        }
        return 6;
    }

    private static float readRefreshRate(Context ctx) {
        if (ctx == null) return 60f;
        try {
            Display d = null;
            if (Build.VERSION.SDK_INT >= 30) {
                try {
                    d = ctx.getDisplay();
                } catch (Throwable ignored) {
                }
            }
            if (d == null) {
                WindowManager wm = (WindowManager) ctx.getSystemService(Context.WINDOW_SERVICE);
                if (wm != null) {
                    d = wm.getDefaultDisplay();
                }
            }
            if (d != null) {
                float r = d.getRefreshRate();
                if (r >= 30f && r <= 240f) {
                    return r;
                }
            }
        } catch (Throwable ignored) {
        }
        return 60f;
    }
}
