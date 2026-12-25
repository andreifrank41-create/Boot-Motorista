package com.urbanonorte.autoaceite;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.os.Build;

/**
 * Guia interativo via notificacao de alta prioridade.
 * No Android 14-16 o sistema oculta overlays sobre telas de Configuracoes
 * (HIDE_NON_SYSTEM_OVERLAY_WINDOWS), mas a notificacao com botoes diretos
 * continua sempre visivel na barra superior.
 */
public final class SetupNotificationHelper {
    public static final int STEP_OVERLAY = 1;
    public static final int STEP_BATTERY = 2;
    public static final int STEP_ACCESS_TRIGGER = 3;
    public static final int STEP_ACCESS_UNLOCK = 4;
    public static final int STEP_ACCESS_ENABLE = 5;

    private static final String CHANNEL_ID = "urbano_setup_guide_channel";
    private static final int NOTIF_GUIDE_ID = 1002;

    private SetupNotificationHelper() {}

    public static void showStepNotification(Context ctx, int stepType) {
        if (ctx == null || !PermissionHelper.hasNotificationPermission(ctx)) {
            return;
        }
        try {
            Context appCtx = ctx.getApplicationContext();
            NotificationManager nm = (NotificationManager) appCtx.getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm == null) {
                return;
            }
            ensureChannel(nm);

            Intent backGuide = new Intent(appCtx, AccessibilityGuideActivity.class);
            backGuide.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent piBackGuide = PendingIntent.getActivity(
                    appCtx, 201, backGuide, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            Intent backMain = new Intent(appCtx, MainActivity.class);
            backMain.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP | Intent.FLAG_ACTIVITY_CLEAR_TOP);
            PendingIntent piBackMain = PendingIntent.getActivity(
                    appCtx, 202, backMain, PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);

            String title;
            String body;
            PendingIntent contentIntent = piBackMain;

            Notification.Builder nb = Build.VERSION.SDK_INT >= 26
                    ? new Notification.Builder(appCtx, CHANNEL_ID)
                    : new Notification.Builder(appCtx);

            switch (stepType) {
                case STEP_ACCESS_TRIGGER: {
                    title = "Passo 1/3 • Toque em Urbano AutoAceite → OK";
                    body = "Na tela de Acessibilidade, toque em 'Urbano AutoAceite' e tente ativar. Quando aparecer 'Configuração restrita', toque em OK e clique no botão abaixo.";
                    contentIntent = piBackGuide;
                    PendingIntent piDetails = PendingIntent.getActivity(
                            appCtx, 203, PermissionHelper.buildAppDetailsIntent(appCtx),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    nb.addAction(new Notification.Action.Builder(null, "2. Abrir Infos do App", piDetails).build());
                    nb.addAction(new Notification.Action.Builder(null, "Voltar ao Guia", piBackGuide).build());
                    break;
                }
                case STEP_ACCESS_UNLOCK: {
                    title = "Passo 2/3 • Toque em ⋮ → Permitir config. restritas";
                    body = "No topo direito toque nos 3 pontinhos (⋮) → 'Permitir configurações restritas' (ou role até o final da tela) e confirme seu PIN/digital. Depois toque no botão abaixo.";
                    contentIntent = piBackGuide;
                    PendingIntent piAccess = PendingIntent.getActivity(
                            appCtx, 204, PermissionHelper.buildBestAccessibilityIntent(appCtx),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    nb.addAction(new Notification.Action.Builder(null, "3. Ativar Acessibilidade", piAccess).build());
                    nb.addAction(new Notification.Action.Builder(null, "Voltar ao Guia", piBackGuide).build());
                    break;
                }
                case STEP_ACCESS_ENABLE: {
                    title = "Passo 3/3 • Ative Urbano AutoAceite";
                    body = "Toque em 'Urbano AutoAceite', ligue a chave e confirme em 'Permitir'. O app voltará sozinho!";
                    contentIntent = piBackMain;
                    PendingIntent piDetails = PendingIntent.getActivity(
                            appCtx, 205, PermissionHelper.buildAppDetailsIntent(appCtx),
                            PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
                    nb.addAction(new Notification.Action.Builder(null, "2. Infos do App (⋮)", piDetails).build());
                    nb.addAction(new Notification.Action.Builder(null, "Voltar ao App", piBackMain).build());
                    break;
                }
                case STEP_OVERLAY: {
                    title = "Sobreposição • Ative Urbano AutoAceite";
                    body = "Localize 'Urbano AutoAceite' na lista, ligue a chave e toque aqui para voltar.";
                    nb.addAction(new Notification.Action.Builder(null, "Voltar ao App", piBackMain).build());
                    break;
                }
                case STEP_BATTERY:
                default: {
                    title = "Bateria • Escolha 'Não restrito'";
                    body = "Toque em 'Permitir' ou em Bateria → 'Não restrito' para a Samsung não pausar o app.";
                    nb.addAction(new Notification.Action.Builder(null, "Voltar ao App", piBackMain).build());
                    break;
                }
            }

            Notification notif = nb
                    .setSmallIcon(R.drawable.ic_launcher)
                    .setContentTitle(title)
                    .setContentText(body)
                    .setStyle(new Notification.BigTextStyle().bigText(body))
                    .setContentIntent(contentIntent)
                    .setOngoing(true)
                    .setAutoCancel(false)
                    .setPriority(Notification.PRIORITY_HIGH)
                    .build();

            nm.notify(NOTIF_GUIDE_ID, notif);
        } catch (Throwable ignored) {
        }
    }

    public static void cancel(Context ctx) {
        if (ctx == null) return;
        try {
            NotificationManager nm = (NotificationManager) ctx.getApplicationContext()
                    .getSystemService(Context.NOTIFICATION_SERVICE);
            if (nm != null) {
                nm.cancel(NOTIF_GUIDE_ID);
            }
        } catch (Throwable ignored) {
        }
    }

    private static void ensureChannel(NotificationManager nm) {
        if (Build.VERSION.SDK_INT >= 26) {
            NotificationChannel ch = new NotificationChannel(
                    CHANNEL_ID,
                    "Guia de Configuração",
                    NotificationManager.IMPORTANCE_HIGH);
            ch.setDescription("Atalhos rápidos para ativar permissões no Android 14–16.");
            ch.setSound(null, null);
            ch.enableVibration(false);
            nm.createNotificationChannel(ch);
        }
    }
}
