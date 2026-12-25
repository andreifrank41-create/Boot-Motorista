package com.urbanonorte.autoaceite;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.content.res.Configuration;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Point;
import android.graphics.Rect;
import android.graphics.drawable.GradientDrawable;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.media.Image;
import android.media.ImageReader;
import android.media.projection.MediaProjection;
import android.media.projection.MediaProjectionManager;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.os.IBinder;
import android.os.Looper;
import android.os.SystemClock;
import android.os.VibrationEffect;
import android.os.Vibrator;
import android.provider.Settings;
import android.util.DisplayMetrics;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowManager;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import com.urbanonorte.autoaceite.ui.InkTheme;

import java.nio.ByteBuffer;
import java.util.Locale;

public class ScreenCaptureService extends Service {
    public static final String ACTION_START = "com.urbanonorte.autoaceite.ACTION_START";
    public static final String ACTION_STOP = "com.urbanonorte.autoaceite.ACTION_STOP";
    public static final String ACTION_OPEN_CALIBRATION = "com.urbanonorte.autoaceite.ACTION_OPEN_CALIBRATION";

    public static final String EXTRA_RESULT_CODE = "extra_result_code";
    public static final String EXTRA_RESULT_DATA = "extra_result_data";

    private static final String CHANNEL_ID = "urbano_capture_channel";
    private static final int NOTIF_ID = 1001;

    private static volatile boolean forceNextFrame = false;

    public static void notifyUiChanged() {
        forceNextFrame = true;
    }

    private BotConfig config;
    private int cachedConfigVersion = -1;
    private DeviceProfiler.DeviceProfile deviceProfile;
    private WindowManager windowManager;
    private MediaProjection mediaProjection;
    private VirtualDisplay virtualDisplay;
    private ImageReader imageReader;
    private HandlerThread captureThread;
    private Handler captureHandler;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private int screenWidth;
    private int screenHeight;
    private int screenDensityDpi;
    private int captureWidth;
    private int captureHeight;

    private byte[] frameBytes = new byte[0];
    private long lastProcessedMs = 0L;
    private long lastSwipeMs = 0L;
    private long lastSkipLogMs = 0L;
    private int consecutiveHits = 0;
    private volatile boolean gestureInFlight = false;

    private LinearLayout floatingRoot;
    private WindowManager.LayoutParams floatingParams;
    private TextView floatingStatusLabel;
    private TextView floatingCountLabel;
    private LinearLayout floatingMenu;
    private boolean floatingAttached = false;

    private LinearLayout calibrationRoot;
    private boolean calibrationAttached = false;

    private final BotState.StateListener stateListener = this::updateFloatingUi;

    private final MediaProjection.Callback projectionCallback = new MediaProjection.Callback() {
        @Override
        public void onStop() {
            BotState.addLog("Captura encerrada pelo sistema.");
            mainHandler.post(() -> stopCaptureAndSelf());
        }

        @Override
        public void onCapturedContentResize(int width, int height) {
            if (width <= 0 || height <= 0) {
                return;
            }
            if (captureHandler != null) {
                captureHandler.post(() -> handleContentResize(width, height));
            }
        }

        @Override
        public void onCapturedContentVisibilityChanged(boolean isVisible) {
            BotState.captureContentVisible = isVisible;
            if (!isVisible) {
                BotState.addLog("Aviso: conteúdo da captura ficou oculto (verifique se escolheu 'Tela inteira').");
            }
            BotState.notifyChanged();
        }
    };

    @Override
    public void onCreate() {
        super.onCreate();
        config = new BotConfig(this);
        cachedConfigVersion = BotConfig.version;
        InkTheme.setDarkMode(config.darkInkMode);
        deviceProfile = DeviceProfiler.inspect(this, config.perfProfile);
        windowManager = (WindowManager) getSystemService(WINDOW_SERVICE);
        BotState.addListener(stateListener);
    }

    @Override
    public int onStartCommand(Intent intent, int flags, int startId) {
        String action = intent != null ? intent.getAction() : null;

        if (ACTION_STOP.equals(action)) {
            stopCaptureAndSelf();
            return START_NOT_STICKY;
        }

        if (ACTION_OPEN_CALIBRATION.equals(action)) {
            mainHandler.post(this::showCalibrationOverlay);
            return START_NOT_STICKY;
        }

        if (!ACTION_START.equals(action) || intent == null) {
            BotState.addLog("Serviço de captura encerrado (sem token ativo).");
            stopCaptureAndSelf();
            return START_NOT_STICKY;
        }

        // Android 14-16: startForeground com FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION
        // deve rodar OBRIGATORIAMENTE antes de getMediaProjection().
        startForegroundSafe();

        int resultCode = intent.getIntExtra(EXTRA_RESULT_CODE, 0);
        Intent resultData = intent.getParcelableExtra(EXTRA_RESULT_DATA);
        if (resultData == null || resultCode == 0) {
            BotState.addLog("Permissão de captura inválida.");
            stopCaptureAndSelf();
            return START_NOT_STICKY;
        }
        initCapturePipeline(resultCode, resultData);
        mainHandler.post(this::showFloatingOverlay);

        // Sempre START_NOT_STICKY com MediaProjection (Android 14-16 proibe restart sem token).
        return START_NOT_STICKY;
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (BotState.capturing && captureHandler != null) {
            captureHandler.post(() -> {
                int oldW = captureWidth;
                int oldH = captureHeight;
                readScreenMetrics();
                if (oldW != captureWidth || oldH != captureHeight) {
                    rebuildVirtualDisplaySurface();
                }
            });
        }
    }

    @Override
    public IBinder onBind(Intent intent) {
        return null;
    }

    @Override
    public void onDestroy() {
        BotState.removeListener(stateListener);
        cleanupResources();
        super.onDestroy();
    }

    private void startForegroundSafe() {
        createNotificationChannel();
        Intent openIntent = new Intent(this, MainActivity.class);
        PendingIntent pi = PendingIntent.getActivity(
                this, 0, openIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Intent stopIntent = new Intent(this, ScreenCaptureService.class);
        stopIntent.setAction(ACTION_STOP);
        PendingIntent stopPi = PendingIntent.getService(
                this, 1, stopIntent,
                PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

        Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                ? new Notification.Builder(this, CHANNEL_ID)
                : new Notification.Builder(this);

        Notification notification = nb
                .setContentTitle("Urbano AutoAceite ativo")
                .setContentText("Monitorando corridas em tempo real (baixo consumo).")
                .setSmallIcon(R.drawable.ic_launcher)
                .setContentIntent(pi)
                .setOngoing(true)
                .addAction(new Notification.Action.Builder(null, "Parar", stopPi).build())
                .build();

        if (Build.VERSION.SDK_INT >= 29) {
            startForeground(NOTIF_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PROJECTION);
        } else {
            startForeground(NOTIF_ID, notification);
        }
    }

    private void createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationManager nm = (NotificationManager) getSystemService(NOTIFICATION_SERVICE);
            if (nm != null) {
                NotificationChannel ch = new NotificationChannel(
                        CHANNEL_ID,
                        "Captura de Tela - Urbano AutoAceite",
                        NotificationManager.IMPORTANCE_LOW);
                ch.setDescription("Notificação persistente durante o monitoramento de corridas.");
                nm.createNotificationChannel(ch);
            }
        }
    }

    private void readScreenMetrics() {
        if (Build.VERSION.SDK_INT >= 30) {
            Rect bounds = windowManager.getCurrentWindowMetrics().getBounds();
            screenWidth = bounds.width();
            screenHeight = bounds.height();
            screenDensityDpi = getResources().getDisplayMetrics().densityDpi;
        } else {
            DisplayMetrics dm = new DisplayMetrics();
            Point size = new Point();
            windowManager.getDefaultDisplay().getRealSize(size);
            screenWidth = size.x;
            screenHeight = size.y;
            windowManager.getDefaultDisplay().getRealMetrics(dm);
            screenDensityDpi = dm.densityDpi;
        }

        if (screenWidth <= 0) screenWidth = 1080;
        if (screenHeight <= 0) screenHeight = 2400;
        if (screenDensityDpi <= 0) screenDensityDpi = DisplayMetrics.DENSITY_XHIGH;

        computeCaptureSize();
    }

    private void computeCaptureSize() {
        if (deviceProfile == null) {
            deviceProfile = DeviceProfiler.inspect(this, config != null ? config.perfProfile : BotConfig.PERF_AUTO);
        }
        // Alinhamento em multiplos de 16 calibrado pelo hardware real do aparelho.
        int targetW = Math.min(screenWidth, deviceProfile.captureWidth);
        captureWidth = Math.max(192, (targetW / 16) * 16);
        int rawH = Math.round(screenHeight * (captureWidth / (float) screenWidth));
        captureHeight = Math.max(320, (rawH / 16) * 16);
    }

    private void handleContentResize(int newW, int newH) {
        if (!BotState.capturing || virtualDisplay == null) {
            return;
        }
        int prevCapW = captureWidth;
        int prevCapH = captureHeight;
        readScreenMetrics();
        if (newW > 0 && newH > 0) {
            float oldRatio = screenWidth / (float) Math.max(1, screenHeight);
            float newRatio = newW / (float) Math.max(1, newH);
            if (Math.abs(oldRatio - newRatio) > 0.08f) {
                screenWidth = newW;
                screenHeight = newH;
                computeCaptureSize();
            }
        }
        if (captureWidth != prevCapW || captureHeight != prevCapH) {
            rebuildVirtualDisplaySurface();
        }
    }

    private void rebuildVirtualDisplaySurface() {
        if (virtualDisplay == null || captureHandler == null) {
            return;
        }
        int maxImg = deviceProfile != null ? deviceProfile.maxImages : 3;
        ImageReader oldReader = imageReader;
        try {
            ImageReader newReader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, maxImg);
            newReader.setOnImageAvailableListener(this::onImageAvailable, captureHandler);
            virtualDisplay.resize(captureWidth, captureHeight, screenDensityDpi);
            virtualDisplay.setSurface(newReader.getSurface());
            imageReader = newReader;
            if (oldReader != null) {
                try { oldReader.close(); } catch (Throwable ignored) {}
            }
            BotState.addLog(String.format(Locale.US,
                    "Resolução adaptada (%dx%d -> análise %dx%d).",
                    screenWidth, screenHeight, captureWidth, captureHeight));
        } catch (Throwable t) {
            BotState.addLog("Erro ao redimensionar captura: " + t.getMessage());
        }
    }

    private void initCapturePipeline(int resultCode, Intent resultData) {
        stopCapturePipelineOnly();
        readScreenMetrics();

        MediaProjectionManager mpm = (MediaProjectionManager) getSystemService(MEDIA_PROJECTION_SERVICE);
        if (mpm == null) {
            BotState.addLog("MediaProjectionManager indisponível.");
            stopCaptureAndSelf();
            return;
        }

        try {
            mediaProjection = mpm.getMediaProjection(resultCode, resultData);
        } catch (Throwable t) {
            BotState.addLog("Erro ao iniciar MediaProjection: " + t.getMessage());
            stopCaptureAndSelf();
            return;
        }

        if (mediaProjection == null) {
            BotState.addLog("MediaProjection retornou nulo.");
            stopCaptureAndSelf();
            return;
        }

        captureThread = new HandlerThread("UrbanoCaptureThread");
        captureThread.start();
        captureHandler = new Handler(captureThread.getLooper());

        // Registrar callback OBRIGATORIAMENTE antes de createVirtualDisplay() no Android 14+.
        mediaProjection.registerCallback(projectionCallback, captureHandler);

        deviceProfile = DeviceProfiler.inspect(this, config.perfProfile);
        computeCaptureSize();
        int maxImg = deviceProfile.maxImages;
        imageReader = ImageReader.newInstance(captureWidth, captureHeight, PixelFormat.RGBA_8888, maxImg);
        imageReader.setOnImageAvailableListener(this::onImageAvailable, captureHandler);

        virtualDisplay = mediaProjection.createVirtualDisplay(
                "UrbanoAutoAceiteDisplay",
                captureWidth,
                captureHeight,
                screenDensityDpi,
                DisplayManager.VIRTUAL_DISPLAY_FLAG_AUTO_MIRROR,
                imageReader.getSurface(),
                null,
                captureHandler);

        BotState.capturing = true;
        BotState.armed = true;
        BotState.calibrating = false;
        BotState.captureContentVisible = true;
        BotState.captureStartedAtMs = SystemClock.elapsedRealtime();
        BotState.addLog(String.format(Locale.US,
                "Captura otimizada iniciada (%dx%d -> análise %dx%d).",
                screenWidth, screenHeight, captureWidth, captureHeight));
    }

    private void onImageAvailable(ImageReader reader) {
        Image image = null;
        try {
            image = reader.acquireLatestImage();
            if (image == null) {
                return;
            }

            // Skip ultra-rapido antes de acessar planes/ByteBuffer (~0% CPU fora do app).
            if (!BotState.armed || BotState.calibrating || gestureInFlight) {
                consecutiveHits = 0;
                return;
            }

            int cfgVer = BotConfig.version;
            if (cachedConfigVersion != cfgVer) {
                config.reload();
                cachedConfigVersion = cfgVer;
                InkTheme.setDarkMode(config.darkInkMode);
                deviceProfile = DeviceProfiler.inspect(this, config.perfProfile);
                mainHandler.post(this::updateFloatingUi);
            }

            long now = SystemClock.elapsedRealtime();
            if (now - lastSwipeMs < config.cooldownMs) {
                consecutiveHits = 0;
                return;
            }

            UrbanoAccessibilityService svc = UrbanoAccessibilityService.instance;
            if (svc == null || !svc.isUrbanoOrSimulatorActive(config.onlyUrbanoPackage)) {
                consecutiveHits = 0;
                return;
            }

            // Event-driven boost: se Acessibilidade sinalizou mudanca de UI, ignora throttle.
            int effectiveInterval = deviceProfile != null ? deviceProfile.captureIntervalMs : config.captureIntervalMs;
            if (forceNextFrame) {
                forceNextFrame = false;
            } else if (now - lastProcessedMs < effectiveInterval) {
                return;
            }
            lastProcessedMs = now;

            Image.Plane[] planes = image.getPlanes();
            if (planes == null || planes.length == 0) {
                return;
            }
            Image.Plane plane = planes[0];
            ByteBuffer buffer = plane.getBuffer();
            int rowStride = plane.getRowStride();
            int pixelStride = plane.getPixelStride();
            int imgW = image.getWidth();
            int imgH = image.getHeight();
            if (rowStride <= 0 || pixelStride < 3 || imgW < 64 || imgH < 64) {
                return;
            }

            // Slice-copy: copia apenas a faixa inferior onde o card de aceite aparece (~75% menos RAM).
            int[] bounds = RideDetector.computeScanBounds(imgH, config.sliderYNorm);
            int sliceStartY = Math.max(0, bounds[0] - 4);
            int sliceEndY = Math.min(imgH - 1, bounds[1] + 4);
            int sliceH = sliceEndY - sliceStartY + 1;

            buffer.clear();
            int startByte = sliceStartY * rowStride;
            int capacity = buffer.capacity();
            if (startByte >= capacity) {
                return;
            }
            int copyLen = Math.min(capacity - startByte, sliceH * rowStride);
            if (copyLen <= 0) {
                return;
            }
            if (frameBytes.length < copyLen) {
                frameBytes = new byte[copyLen];
            }
            buffer.position(startByte);
            buffer.get(frameBytes, 0, copyLen);

            RideDetector.DetectionResult result = RideDetector.detectRgbaSlice(
                    frameBytes,
                    imgW,
                    imgH,
                    sliceStartY,
                    sliceH,
                    rowStride,
                    pixelStride,
                    config.sliderYNorm,
                    config.startXNorm,
                    config.endXNorm);

            if (!result.detected) {
                consecutiveHits = 0;
                return;
            }

            consecutiveHits++;
            if (consecutiveHits < config.confirmFrames) {
                return;
            }
            consecutiveHits = 0;

            long t0 = SystemClock.elapsedRealtime();
            boolean isSim = SimulatorActivity.isVisible;
            RideFilterParser.RideInfo rideInfo = RideFilterParser.extractFromAccessibility(svc, screenHeight);
            StringBuilder reason = new StringBuilder();
            boolean shouldAccept = RideFilterParser.shouldAccept(rideInfo, config, reason);

            if (!shouldAccept) {
                if (config.autoDeclineOnFilterFail) {
                    float useStartX = config.autoCenterOnGreenRing ? result.startXNorm : config.startXNorm;
                    float useStartY = config.autoCenterOnGreenRing ? result.startYNorm : config.sliderYNorm;
                    float minSafeLeft = deviceProfile != null ? Math.max(0.085f, 1.0f - deviceProfile.safeMaxEndXNorm) : RideDetector.MIN_EDGE_SAFE_DECLINE_X;
                    float declineX = Math.max(minSafeLeft, result.declineXNorm);

                    float sx = useStartX * screenWidth;
                    float sy = useStartY * screenHeight;
                    float ex = declineX * screenWidth;

                    gestureInFlight = true;
                    lastSwipeMs = now;
                    String summary = "Recusando auto: " + rideInfo.rawSummary + " (" + reason + ")";
                    BotState.recordSkipped(isSim, summary);
                    vibrateShort();
                    svc.performSlideGesture(sx, sy, ex, sy, config.swipeDurationMs, isSim, () -> gestureInFlight = false);
                    return;
                }
                if (now - lastSkipLogMs > 2000L) {
                    lastSkipLogMs = now;
                    String summary = "Ignorada: " + rideInfo.rawSummary + " (" + reason + ")";
                    BotState.recordSkipped(isSim, summary);
                }
                lastSwipeMs = now - Math.max(0, config.cooldownMs - 2000);
                return;
            }

            float maxSafeEnd = deviceProfile != null ? deviceProfile.safeMaxEndXNorm : RideDetector.MAX_EDGE_SAFE_END_X;
            float useStartX = config.autoCenterOnGreenRing ? result.startXNorm : config.startXNorm;
            float useStartY = config.autoCenterOnGreenRing ? result.startYNorm : config.sliderYNorm;
            float useEndX = Math.min(maxSafeEnd,
                    config.autoCenterOnGreenRing ? result.endXNorm : config.endXNorm);
            float useEndY = useStartY;

            float sx = useStartX * screenWidth;
            float sy = useStartY * screenHeight;
            float ex = useEndX * screenWidth;
            float ey = useEndY * screenHeight;

            gestureInFlight = true;
            lastSwipeMs = now;
            long detectMs = SystemClock.elapsedRealtime() - t0;

            String msg = "Aceitando " + rideInfo.rawSummary + " [" + reason + ", " + detectMs + "ms]";
            BotState.recordAccepted(isSim, msg);
            vibrateShort();

            svc.performSlideGesture(sx, sy, ex, ey, config.swipeDurationMs, isSim, () -> gestureInFlight = false);
        } catch (Throwable t) {
            BotState.addLog("Erro ao processar frame: " + t.getMessage());
            gestureInFlight = false;
        } finally {
            if (image != null) {
                try { image.close(); } catch (Throwable ignored) {}
            }
        }
    }

    private void vibrateShort() {
        try {
            Vibrator v = (Vibrator) getSystemService(VIBRATOR_SERVICE);
            if (v != null && v.hasVibrator()) {
                if (Build.VERSION.SDK_INT >= 26) {
                    v.vibrate(VibrationEffect.createOneShot(60, VibrationEffect.DEFAULT_AMPLITUDE));
                } else {
                    v.vibrate(60);
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private void showFloatingOverlay() {
        if (floatingAttached) {
            updateFloatingUi();
            return;
        }
        if (!Settings.canDrawOverlays(this)) {
            BotState.addLog("Sem permissão de sobreposição para o botão flutuante.");
            return;
        }

        floatingRoot = new LinearLayout(this);
        floatingRoot.setOrientation(LinearLayout.VERTICAL);

        LinearLayout pill = new LinearLayout(this);
        pill.setOrientation(LinearLayout.HORIZONTAL);
        pill.setGravity(Gravity.CENTER_VERTICAL);
        pill.setPadding(dp(12), dp(8), dp(10), dp(10));

        floatingStatusLabel = new TextView(this);
        floatingStatusLabel.setTextColor(InkTheme.INK_DARK);
        floatingStatusLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        floatingStatusLabel.setTypeface(null, android.graphics.Typeface.BOLD);

        floatingCountLabel = new TextView(this);
        floatingCountLabel.setTextColor(Color.WHITE);
        floatingCountLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        floatingCountLabel.setTypeface(null, android.graphics.Typeface.BOLD);
        floatingCountLabel.setPadding(dp(7), dp(2), dp(7), dp(2));
        floatingCountLabel.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 8f));
        LinearLayout.LayoutParams cntLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cntLp.setMargins(dp(8), 0, dp(6), 0);
        floatingCountLabel.setLayoutParams(cntLp);

        TextView gearBtn = new TextView(this);
        gearBtn.setText("≡");
        gearBtn.setTextColor(InkTheme.INK_DARK);
        gearBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        gearBtn.setTypeface(null, android.graphics.Typeface.BOLD);
        gearBtn.setPadding(dp(6), dp(1), dp(4), dp(1));

        pill.addView(floatingStatusLabel);
        pill.addView(floatingCountLabel);
        pill.addView(gearBtn);
        floatingRoot.addView(pill);

        floatingMenu = new LinearLayout(this);
        floatingMenu.setOrientation(LinearLayout.VERTICAL);
        floatingMenu.setVisibility(View.GONE);
        floatingMenu.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 16f, 2.5f));
        floatingMenu.setPadding(dp(8), dp(6), dp(8), dp(10));

        LinearLayout.LayoutParams menuLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT);
        menuLp.topMargin = dp(4);
        floatingMenu.setLayoutParams(menuLp);

        floatingMenu.addView(createMenuButton("Calibrar", v -> {
            toggleFloatingMenu(false);
            showCalibrationOverlay();
        }));
        floatingMenu.addView(createMenuButton("Simular", v -> {
            toggleFloatingMenu(false);
            Intent sim = new Intent(this, SimulatorActivity.class);
            sim.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(sim);
        }));
        floatingMenu.addView(createMenuButton("Abrir App", v -> {
            toggleFloatingMenu(false);
            Intent open = new Intent(this, MainActivity.class);
            open.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            startActivity(open);
        }));
        floatingMenu.addView(createMenuButton("Parar", v -> stopCaptureAndSelf()));

        floatingRoot.addView(floatingMenu);

        int overlayType = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        floatingParams = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.WRAP_CONTENT,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        floatingParams.gravity = Gravity.TOP | Gravity.START;
        // Lado esquerdo para nao colidir com o Painel Edge / borda direita curva do Samsung S20.
        floatingParams.x = dp(10);
        floatingParams.y = Math.round(screenHeight * 0.22f);

        gearBtn.setOnClickListener(v -> toggleFloatingMenu(floatingMenu.getVisibility() != View.VISIBLE));

        pill.setOnTouchListener(new View.OnTouchListener() {
            private int startX, startY;
            private float touchX, touchY;
            private boolean moved;

            @Override
            public boolean onTouch(View v, MotionEvent e) {
                switch (e.getAction()) {
                    case MotionEvent.ACTION_DOWN:
                        startX = floatingParams.x;
                        startY = floatingParams.y;
                        touchX = e.getRawX();
                        touchY = e.getRawY();
                        moved = false;
                        v.animate().scaleX(0.94f).scaleY(0.94f).setDuration(80L).start();
                        return true;
                    case MotionEvent.ACTION_MOVE:
                        int dx = Math.round(e.getRawX() - touchX);
                        int dy = Math.round(e.getRawY() - touchY);
                        if (Math.abs(dx) > dp(6) || Math.abs(dy) > dp(6)) {
                            moved = true;
                        }
                        if (moved && floatingAttached) {
                            floatingParams.x = Math.max(0, startX + dx);
                            floatingParams.y = Math.max(dp(24), Math.min(screenHeight - dp(90), startY + dy));
                            try {
                                windowManager.updateViewLayout(floatingRoot, floatingParams);
                            } catch (Throwable ignored) {}
                        }
                        return true;
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL:
                        v.animate().scaleX(1f).scaleY(1f).setDuration(200L)
                                .setInterpolator(new OvershootInterpolator(2.0f)).start();
                        if (e.getAction() == MotionEvent.ACTION_UP && !moved) {
                            BotState.armed = !BotState.armed;
                            BotState.addLog(BotState.armed ? "Auto-aceite ATIVADO." : "Auto-aceite PAUSADO.");
                            updateFloatingUi();
                        }
                        return true;
                    default:
                        return false;
                }
            }
        });

        try {
            windowManager.addView(floatingRoot, floatingParams);
            floatingAttached = true;
            updateFloatingUi();
        } catch (Throwable t) {
            BotState.addLog("Erro ao abrir botão flutuante: " + t.getMessage());
        }
    }

    private void toggleFloatingMenu(boolean show) {
        if (floatingMenu == null) return;
        if (show) {
            floatingMenu.setVisibility(View.VISIBLE);
            floatingMenu.setAlpha(0f);
            floatingMenu.setTranslationY(-dp(6));
            floatingMenu.animate().alpha(1f).translationY(0f).setDuration(180L)
                    .setInterpolator(new DecelerateInterpolator()).start();
        } else {
            floatingMenu.setVisibility(View.GONE);
        }
    }

    private TextView createMenuButton(String label, View.OnClickListener click) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor("Parar".equals(label) ? InkTheme.ACCENT_RED : InkTheme.INK_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setTypeface(null, android.graphics.Typeface.BOLD);
        tv.setPadding(dp(12), dp(8), dp(12), dp(8));
        tv.setOnClickListener(click);
        return tv;
    }

    private void updateFloatingUi() {
        if (!floatingAttached || floatingRoot == null) {
            return;
        }
        View pill = floatingRoot.getChildAt(0);
        if (!BotState.captureContentVisible) {
            pill.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.ACCENT_AMBER, 20f, 2.5f));
            floatingStatusLabel.setText("⚠ PARCIAL");
            floatingStatusLabel.setTextColor(InkTheme.ACCENT_AMBER);
        } else if (BotState.armed) {
            pill.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 20f, 2.5f));
            floatingStatusLabel.setText("● ATIVO");
            floatingStatusLabel.setTextColor(InkTheme.ACCENT_GREEN);
        } else {
            pill.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_DARK, 20f, 2.5f));
            floatingStatusLabel.setText("● PAUSA");
            floatingStatusLabel.setTextColor(InkTheme.ACCENT_AMBER);
        }
        floatingCountLabel.setTextColor(InkTheme.INK_ON_DARK);
        floatingCountLabel.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 8f));
        if (SimulatorActivity.isVisible) {
            floatingCountLabel.setText("SIM " + BotState.simAcceptedCount);
        } else {
            floatingCountLabel.setText("✓ " + BotState.realAcceptedCount);
        }
    }

    private void showCalibrationOverlay() {
        if (calibrationAttached || !Settings.canDrawOverlays(this)) {
            return;
        }
        readScreenMetrics();
        config.reload();
        cachedConfigVersion = BotConfig.version;
        BotState.calibrating = true;

        calibrationRoot = new LinearLayout(this);
        calibrationRoot.setOrientation(LinearLayout.VERTICAL);

        final CalibrationCanvasView canvasView = new CalibrationCanvasView(
                this, config.startXNorm, config.endXNorm, config.sliderYNorm);

        LinearLayout bar = new LinearLayout(this);
        bar.setOrientation(LinearLayout.HORIZONTAL);
        bar.setGravity(Gravity.CENTER);
        bar.setBackgroundColor(Color.parseColor("#EE0F172A"));
        bar.setPadding(dp(10), dp(10), dp(10), dp(10));

        Button btnTest = makeCalibBtn("Testar", "#2563EB");
        Button btnReset = makeCalibBtn("Padrão", "#475569");
        Button btnSave = makeCalibBtn("Salvar", "#16A34A");
        Button btnCancel = makeCalibBtn("Fechar", "#DC2626");

        btnTest.setOnClickListener(v -> {
            UrbanoAccessibilityService svc = UrbanoAccessibilityService.instance;
            if (svc == null) {
                Toast.makeText(this, "Ative a Acessibilidade primeiro.", Toast.LENGTH_SHORT).show();
                return;
            }
            float sx = canvasView.startXNorm * screenWidth;
            float sy = canvasView.yNorm * screenHeight;
            float ex = canvasView.endXNorm * screenWidth;
            removeCalibrationOverlay();
            BotState.addLog("Testando gesto calibrado...");
            svc.performSlideGesture(sx, sy, ex, sy, config.swipeDurationMs, null);
        });

        btnReset.setOnClickListener(v -> {
            canvasView.startXNorm = BotConfig.DEFAULT_START_X_NORM;
            canvasView.endXNorm = BotConfig.DEFAULT_END_X_NORM;
            canvasView.yNorm = BotConfig.DEFAULT_SLIDER_Y_NORM;
            canvasView.invalidate();
        });

        btnSave.setOnClickListener(v -> {
            config.startXNorm = canvasView.startXNorm;
            config.endXNorm = canvasView.endXNorm;
            config.sliderYNorm = canvasView.yNorm;
            config.save();
            cachedConfigVersion = BotConfig.version;
            BotState.addLog(String.format(Locale.US,
                    "Calibração salva: início=%.2f fim=%.2f Y=%.3f",
                    config.startXNorm, config.endXNorm, config.sliderYNorm));
            removeCalibrationOverlay();
        });

        btnCancel.setOnClickListener(v -> removeCalibrationOverlay());

        bar.addView(btnTest);
        bar.addView(btnReset);
        bar.addView(btnSave);
        bar.addView(btnCancel);

        calibrationRoot.addView(bar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));
        calibrationRoot.addView(canvasView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        int overlayType = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.MATCH_PARENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN | WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.TOP | Gravity.START;
        if (Build.VERSION.SDK_INT >= 28) {
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
        }

        try {
            windowManager.addView(calibrationRoot, lp);
            calibrationAttached = true;
        } catch (Throwable t) {
            BotState.calibrating = false;
            BotState.addLog("Erro ao abrir calibração: " + t.getMessage());
        }
    }

    private Button makeCalibBtn(String text, String colorHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setTextColor(Color.WHITE);
        b.setAllCaps(false);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(8));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        lp.setMargins(dp(4), 0, dp(4), 0);
        b.setLayoutParams(lp);
        return b;
    }

    private void removeCalibrationOverlay() {
        BotState.calibrating = false;
        if (calibrationAttached && calibrationRoot != null) {
            try { windowManager.removeView(calibrationRoot); } catch (Throwable ignored) {}
        }
        calibrationRoot = null;
        calibrationAttached = false;
    }

    private void removeFloatingOverlay() {
        if (floatingAttached && floatingRoot != null) {
            try { windowManager.removeView(floatingRoot); } catch (Throwable ignored) {}
        }
        floatingRoot = null;
        floatingAttached = false;
    }

    private void stopCapturePipelineOnly() {
        BotState.capturing = false;
        BotState.captureStartedAtMs = 0L;
        if (virtualDisplay != null) {
            try { virtualDisplay.release(); } catch (Throwable ignored) {}
            virtualDisplay = null;
        }
        if (imageReader != null) {
            try { imageReader.close(); } catch (Throwable ignored) {}
            imageReader = null;
        }
        if (mediaProjection != null) {
            try { mediaProjection.unregisterCallback(projectionCallback); } catch (Throwable ignored) {}
            try { mediaProjection.stop(); } catch (Throwable ignored) {}
            mediaProjection = null;
        }
        if (captureThread != null) {
            captureThread.quitSafely();
            captureThread = null;
            captureHandler = null;
        }
    }

    private void cleanupResources() {
        removeCalibrationOverlay();
        removeFloatingOverlay();
        stopCapturePipelineOnly();
        BotState.calibrating = false;
        BotState.capturing = false;
        BotState.captureContentVisible = true;
        BotState.notifyChanged();
    }

    private void stopCaptureAndSelf() {
        cleanupResources();
        if (Build.VERSION.SDK_INT >= 24) {
            stopForeground(STOP_FOREGROUND_REMOVE);
        } else {
            stopForeground(true);
        }
        stopSelf();
        BotState.addLog("Captura parada.");
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static final class CalibrationCanvasView extends View {
        float startXNorm;
        float endXNorm;
        float yNorm;
        private int dragging = 0; // 1 = start, 2 = end

        private final Paint zonePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint startPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint endPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        CalibrationCanvasView(Context ctx, float sX, float eX, float yN) {
            super(ctx);
            this.startXNorm = sX;
            this.endXNorm = Math.min(0.92f, eX);
            this.yNorm = yN;

            zonePaint.setColor(Color.parseColor("#8838BDF8"));
            zonePaint.setStyle(Paint.Style.STROKE);
            zonePaint.setStrokeWidth(4f);
            zonePaint.setPathEffect(new DashPathEffect(new float[]{14f, 10f}, 0f));

            linePaint.setColor(Color.parseColor("#22C55E"));
            linePaint.setStrokeWidth(12f);
            linePaint.setStrokeCap(Paint.Cap.ROUND);

            startPaint.setColor(Color.parseColor("#22C55E"));
            startPaint.setStyle(Paint.Style.FILL);

            endPaint.setColor(Color.parseColor("#3B82F6"));
            endPaint.setStyle(Paint.Style.FILL);

            textPaint.setColor(Color.WHITE);
            textPaint.setTextSize(34f);
            textPaint.setTextAlign(Paint.Align.CENTER);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            canvas.drawColor(Color.parseColor("#55000000"));
            int w = getWidth();
            int h = getHeight();
            int[] loc = new int[2];
            getLocationOnScreen(loc);
            float offsetY = loc[1];
            float totalH = h + offsetY;

            float zTop = totalH * Math.max(0.72f, yNorm - 0.12f) - offsetY;
            float zBot = totalH * Math.min(0.97f, yNorm + 0.09f) - offsetY;
            canvas.drawRect(w * 0.04f, zTop, w * 0.96f, zBot, zonePaint);

            float sx = startXNorm * w;
            float ex = endXNorm * w;
            float py = yNorm * totalH - offsetY;

            canvas.drawLine(sx, py, ex, py, linePaint);
            canvas.drawCircle(sx, py, 42f, startPaint);
            canvas.drawCircle(ex, py, 42f, endPaint);

            canvas.drawText("INÍCIO", sx, py - 56f, textPaint);
            canvas.drawText("FIM", ex, py - 56f, textPaint);
            canvas.drawText("Arraste as bolinhas sobre o carrinho (verde) e o ✓ (azul)", w * 0.5f, zTop - 28f, textPaint);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            int w = getWidth();
            int h = getHeight();
            if (w <= 0 || h <= 0) return false;
            int[] loc = new int[2];
            getLocationOnScreen(loc);
            float offsetY = loc[1];
            float totalH = h + offsetY;

            float x = event.getX();
            float y = event.getY();
            float sx = startXNorm * w;
            float ex = endXNorm * w;
            float py = yNorm * totalH - offsetY;

            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    double dStart = Math.hypot(x - sx, y - py);
                    double dEnd = Math.hypot(x - ex, y - py);
                    if (dStart < 120) {
                        dragging = 1;
                    } else if (dEnd < 120) {
                        dragging = 2;
                    } else {
                        dragging = 0;
                    }
                    return dragging != 0;
                case MotionEvent.ACTION_MOVE:
                    if (dragging == 1) {
                        startXNorm = Math.max(0.25f, Math.min(0.75f, x / w));
                        yNorm = Math.max(0.65f, Math.min(0.95f, (y + offsetY) / totalH));
                        if (endXNorm < startXNorm + 0.15f) {
                            endXNorm = Math.min(0.92f, startXNorm + 0.15f);
                        }
                        invalidate();
                    } else if (dragging == 2) {
                        endXNorm = Math.max(Math.min(0.92f, startXNorm + 0.15f), Math.min(0.92f, x / w));
                        yNorm = Math.max(0.65f, Math.min(0.95f, (y + offsetY) / totalH));
                        invalidate();
                    }
                    return true;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    dragging = 0;
                    return true;
                default:
                    return false;
            }
        }
    }
}
