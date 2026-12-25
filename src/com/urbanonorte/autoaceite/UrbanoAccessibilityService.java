package com.urbanonorte.autoaceite;

import android.accessibilityservice.AccessibilityService;
import android.accessibilityservice.GestureDescription;
import android.graphics.Path;
import android.os.Handler;
import android.os.Looper;
import android.view.accessibility.AccessibilityEvent;

import java.util.Locale;

public class UrbanoAccessibilityService extends AccessibilityService {
    public static final String URBANO_NORTE_PACKAGE = "br.com.urbanonorte.taxi.drivermachine";

    public static volatile UrbanoAccessibilityService instance = null;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    @Override
    protected void onServiceConnected() {
        super.onServiceConnected();
        instance = this;
        BotState.accessibilityConnected = true;
        BotState.addLog("Serviço de Acessibilidade conectado.");
        SetupNotificationHelper.cancel(this);
        PermissionGuideOverlay.onAccessibilityConnected(this);
    }

    @Override
    public void onAccessibilityEvent(AccessibilityEvent event) {
        if (event == null || event.getPackageName() == null) {
            return;
        }
        String pkg = event.getPackageName().toString();
        if (pkg.isEmpty() || "com.android.systemui".equals(pkg)) {
            return;
        }
        BotState.activePackage = pkg;
        if (isUrbanoOrSimulatorActive(true)) {
            ScreenCaptureService.notifyUiChanged();
        }
    }

    @Override
    public void onInterrupt() {
        BotState.addLog("Acessibilidade interrompida pelo sistema.");
    }

    @Override
    public boolean onUnbind(android.content.Intent intent) {
        if (instance == this) {
            instance = null;
        }
        BotState.accessibilityConnected = false;
        BotState.addLog("Serviço de Acessibilidade desconectado.");
        return super.onUnbind(intent);
    }

    @Override
    public void onDestroy() {
        if (instance == this) {
            instance = null;
        }
        BotState.accessibilityConnected = false;
        super.onDestroy();
    }

    public boolean isUrbanoOrSimulatorActive(boolean onlyUrbano) {
        if (!onlyUrbano) {
            return true;
        }
        if (SimulatorActivity.isVisible) {
            return true;
        }
        String pkg = BotState.activePackage;
        if (pkg == null || pkg.isEmpty()) {
            return false;
        }
        String lower = pkg.toLowerCase(Locale.ROOT);
        if (lower.equals(URBANO_NORTE_PACKAGE)) {
            return true;
        }
        return lower.contains("urbanonorte") || lower.contains("drivermachine");
    }

    public void performSlideGesture(
            final float startX,
            final float startY,
            final float endX,
            final float endY,
            final int durationMs,
            final Runnable onDone) {
        performSlideGesture(startX, startY, endX, endY, durationMs, SimulatorActivity.isVisible, onDone);
    }

    public void performSlideGesture(
            final float startX,
            final float startY,
            final float endX,
            final float endY,
            final int durationMs,
            final boolean isSimulation,
            final Runnable onDone) {

        mainHandler.post(() -> {
            try {
                final int clampedDuration = Math.max(60, Math.min(800, durationMs));
                int screenW = getResources().getDisplayMetrics().widthPixels;
                final float safeEndX = screenW > 0
                        ? Math.max(screenW * 0.085f, Math.min(endX, screenW * 0.92f))
                        : endX;
                final float dir = safeEndX >= startX ? 1.0f : -1.0f;
                final Path anchorPath = new Path();
                anchorPath.moveTo(startX, startY);
                anchorPath.lineTo(startX + dir, startY);

                final GestureDescription.StrokeDescription anchorStroke =
                        new GestureDescription.StrokeDescription(anchorPath, 0L, 20L, true);

                final GestureDescription anchorGesture = new GestureDescription.Builder()
                        .addStroke(anchorStroke)
                        .build();

                boolean accepted = dispatchGesture(anchorGesture, new GestureResultCallback() {
                    @Override
                    public void onCompleted(GestureDescription gestureDescription) {
                        try {
                            Path movePath = new Path();
                            movePath.moveTo(startX + dir, startY);
                            float midX = (startX + safeEndX) * 0.5f;
                            movePath.quadTo(midX, startY + 2.0f, safeEndX, endY);

                            GestureDescription.StrokeDescription moveStroke =
                                    anchorStroke.continueStroke(movePath, 0L, clampedDuration, false);

                            GestureDescription moveGesture = new GestureDescription.Builder()
                                    .addStroke(moveStroke)
                                    .build();

                            boolean moveDispatched = dispatchGesture(moveGesture, new GestureResultCallback() {
                                @Override
                                public void onCompleted(GestureDescription gd2) {
                                    BotState.addChannelLog(isSimulation, String.format(Locale.US,
                                            "Arrasto concluído (%.0f,%.0f -> %.0f,%.0f em %dms)",
                                            startX, startY, safeEndX, endY, clampedDuration));
                                    if (onDone != null) onDone.run();
                                }

                                @Override
                                public void onCancelled(GestureDescription gd2) {
                                    BotState.addChannelLog(isSimulation, "Arrasto cancelado na fase de deslize.");
                                    if (onDone != null) onDone.run();
                                }
                            }, mainHandler);

                            if (!moveDispatched) {
                                BotState.addChannelLog(isSimulation, "Falha ao despachar continuação do arrasto.");
                                if (onDone != null) onDone.run();
                            }
                        } catch (Throwable t) {
                            BotState.addChannelLog(isSimulation, "Erro no arrasto (fase 2): " + t.getMessage());
                            if (onDone != null) onDone.run();
                        }
                    }

                    @Override
                    public void onCancelled(GestureDescription gestureDescription) {
                        BotState.addChannelLog(isSimulation, "Arrasto cancelado na ancoragem inicial.");
                        if (onDone != null) onDone.run();
                    }
                }, mainHandler);

                if (!accepted) {
                    BotState.addChannelLog(isSimulation, "Sistema recusou o gesto de arrasto.");
                    if (onDone != null) onDone.run();
                }
            } catch (Throwable t) {
                BotState.addChannelLog(isSimulation, "Erro ao executar gesto: " + t.getMessage());
                if (onDone != null) onDone.run();
            }
        });
    }
}
