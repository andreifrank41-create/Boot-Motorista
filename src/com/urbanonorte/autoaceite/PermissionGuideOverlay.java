package com.urbanonorte.autoaceite;

import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.PixelFormat;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import com.urbanonorte.autoaceite.ui.InkTheme;

public final class PermissionGuideOverlay {
    public static final int GUIDE_ACCESSIBILITY = 1;
    public static final int GUIDE_RESTRICTED = 2;
    public static final int GUIDE_BATTERY = 3;

    private static final long AUTO_TIMEOUT_MS = 90_000L;
    private static final Handler MAIN_HANDLER = new Handler(Looper.getMainLooper());

    private static View overlayView = null;
    private static WindowManager windowManager = null;
    private static TextView messageView = null;
    private static Button actionButton = null;
    private static Context appContext = null;

    private static final Runnable TIMEOUT_RUNNABLE = PermissionGuideOverlay::dismiss;

    private PermissionGuideOverlay() {}

    public static void show(Context ctx, int guideType) {
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        MAIN_HANDLER.post(() -> showInternal(appCtx, guideType));
    }

    public static void dismiss() {
        MAIN_HANDLER.post(PermissionGuideOverlay::dismissInternal);
    }

    public static void onAccessibilityConnected(Context ctx) {
        if (ctx == null) return;
        final Context appCtx = ctx.getApplicationContext();
        MAIN_HANDLER.post(() -> {
            if (overlayView == null && !BotState.wizardInProgress) {
                return;
            }
            MAIN_HANDLER.removeCallbacks(TIMEOUT_RUNNABLE);
            if (overlayView != null) {
                if (messageView != null) {
                    messageView.setText("✓ Acessibilidade ativada! Voltando ao app...");
                    messageView.setTextColor(Color.parseColor("#4ADE80"));
                }
                if (actionButton != null) {
                    actionButton.setVisibility(View.GONE);
                }
            }
            long delayMs = overlayView != null ? 900L : 500L;
            MAIN_HANDLER.postDelayed(() -> {
                dismissInternal();
                try {
                    Intent back = new Intent(appCtx, MainActivity.class);
                    back.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK
                            | Intent.FLAG_ACTIVITY_SINGLE_TOP
                            | Intent.FLAG_ACTIVITY_CLEAR_TOP);
                    appCtx.startActivity(back);
                } catch (Throwable ignored) {
                }
            }, delayMs);
        });
    }

    private static void showInternal(Context appCtx, int guideType) {
        if (!Settings.canDrawOverlays(appCtx)) {
            return;
        }
        dismissInternal();

        appContext = appCtx;
        windowManager = (WindowManager) appCtx.getSystemService(Context.WINDOW_SERVICE);
        if (windowManager == null) {
            return;
        }

        LinearLayout card = new LinearLayout(appCtx);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(appCtx, 14), dp(appCtx, 12), dp(appCtx, 14), dp(appCtx, 14));
        card.setBackground(InkTheme.createBentoCard(appCtx, InkTheme.CARD_WHITE,
                guideType == GUIDE_RESTRICTED ? InkTheme.ACCENT_AMBER : InkTheme.INK_DARK, 18f, 3f));

        LinearLayout topRow = new LinearLayout(appCtx);
        topRow.setOrientation(LinearLayout.HORIZONTAL);
        topRow.setGravity(Gravity.CENTER_VERTICAL);

        TextView titleTv = new TextView(appCtx);
        titleTv.setTextColor(InkTheme.INK_DARK);
        titleTv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        titleTv.setTypeface(null, Typeface.BOLD);

        TextView closeBtn = new TextView(appCtx);
        closeBtn.setText("✕");
        closeBtn.setTextColor(InkTheme.INK_SOFT);
        closeBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        closeBtn.setPadding(dp(appCtx, 10), dp(appCtx, 2), dp(appCtx, 4), dp(appCtx, 2));
        closeBtn.setOnClickListener(v -> dismissInternal());

        topRow.addView(titleTv, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topRow.addView(closeBtn);
        card.addView(topRow);

        messageView = new TextView(appCtx);
        messageView.setTextColor(InkTheme.INK_SOFT);
        messageView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        messageView.setPadding(0, dp(appCtx, 6), 0, dp(appCtx, 8));
        card.addView(messageView);

        actionButton = new Button(appCtx);
        actionButton.setAllCaps(false);
        actionButton.setTextColor(Color.WHITE);
        actionButton.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        actionButton.setTypeface(null, Typeface.BOLD);
        GradientDrawable btnBg = new GradientDrawable();
        btnBg.setCornerRadius(dp(appCtx, 10));

        if (guideType == GUIDE_ACCESSIBILITY) {
            if (PermissionHelper.isSamsung()) {
                titleTv.setText("Passo 4/5 • Ativar Acessibilidade (Samsung)");
                messageView.setText("1. Toque em \"Aplicativos instalados\"\n"
                        + "2. Toque em \"Urbano AutoAceite\"\n"
                        + "3. Ative a chave e toque em \"Permitir\"");
            } else {
                titleTv.setText("Passo 4/5 • Ativar Acessibilidade");
                messageView.setText("1. Role e toque em \"Urbano AutoAceite\"\n"
                        + "2. Ative \"Usar Urbano AutoAceite\" → \"Permitir\"");
            }
            btnBg.setColor(Color.parseColor("#D97706"));
            actionButton.setText("Está bloqueado? Abrir ⋮");
            actionButton.setBackground(btnBg);
            actionButton.setOnClickListener(v -> {
                PermissionHelper.openAppDetailsSettings(appCtx);
                show(appCtx, GUIDE_RESTRICTED);
            });
        } else if (guideType == GUIDE_RESTRICTED) {
            titleTv.setText("Desbloquear Configuração Restrita (Android 13–16)");
            messageView.setText("1. Toque nos 3 pontinhos (⋮) no canto superior direito\n"
                    + "2. Toque em \"Permitir configurações restritas\"\n"
                    + "3. Volte e ative a Acessibilidade");
            btnBg.setColor(Color.parseColor("#16A34A"));
            actionButton.setText("Ir para Acessibilidade →");
            actionButton.setBackground(btnBg);
            actionButton.setOnClickListener(v -> {
                PermissionHelper.openAccessibilitySettings(appCtx);
                show(appCtx, GUIDE_ACCESSIBILITY);
            });
        } else {
            titleTv.setText("Passo 3/5 • Bateria sem Restrições (Samsung S20)");
            messageView.setText("Toque em \"Permitir\" ou vá em Bateria → \"Não restrito\" para a One UI não fechar o app.");
            actionButton.setVisibility(View.GONE);
        }

        if (actionButton.getVisibility() == View.VISIBLE) {
            LinearLayout.LayoutParams btnLp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, dp(appCtx, 38));
            card.addView(actionButton, btnLp);
        }

        int overlayType = Build.VERSION.SDK_INT >= 26
                ? WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
                : WindowManager.LayoutParams.TYPE_PHONE;

        int maxW = Math.max(dp(appCtx, 280), appCtx.getResources().getDisplayMetrics().widthPixels - dp(appCtx, 24));
        WindowManager.LayoutParams lp = new WindowManager.LayoutParams(
                maxW,
                WindowManager.LayoutParams.WRAP_CONTENT,
                overlayType,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE | WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT);
        lp.gravity = Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL;
        lp.y = dp(appCtx, 24);

        try {
            windowManager.addView(card, lp);
            overlayView = card;
            MAIN_HANDLER.postDelayed(TIMEOUT_RUNNABLE, AUTO_TIMEOUT_MS);
        } catch (Throwable ignored) {
            overlayView = null;
            messageView = null;
            actionButton = null;
        }
    }

    private static void dismissInternal() {
        MAIN_HANDLER.removeCallbacks(TIMEOUT_RUNNABLE);
        if (overlayView != null && windowManager != null) {
            try {
                windowManager.removeView(overlayView);
            } catch (Throwable ignored) {
            }
        }
        overlayView = null;
        messageView = null;
        actionButton = null;
        appContext = null;
    }

    private static int dp(Context ctx, int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, ctx.getResources().getDisplayMetrics()));
    }
}
