package com.urbanonorte.autoaceite;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Build;
import android.os.Bundle;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;

import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_MEDIA_PROJECTION = 101;
    private static final int REQ_NOTIFICATIONS = 102;

    private BotConfig config;

    private TextView headerStatusBadge;
    private TextView wizardTitleView;
    private ProgressBar wizardProgress;
    private TextView wizardStatusView;
    private Button wizardNextBtn;

    private TextView notifBadge;
    private TextView overlayBadge;
    private TextView batteryBadge;
    private TextView accessBadge;
    private TextView accessWarningView;
    private TextView shareBadge;

    private Button mainCaptureBtn;
    private AlertDialog shareGuideDialog;
    private boolean askedNotificationsOnce = false;
    private int lastWizardReadyCount = -1;

    private Switch turboSwitch;
    private LinearLayout filterContainer;
    private Switch minPriceSwitch;
    private EditText minPriceInput;
    private Switch maxDistSwitch;
    private EditText maxDistInput;
    private Switch strictSwitch;

    private TextView durationLabel;
    private SeekBar durationSeek;
    private TextView cooldownLabel;
    private SeekBar cooldownSeek;
    private Switch onlyUrbanoSwitch;
    private Switch autoCenterSwitch;

    private TextView statsView;
    private TextView logView;

    private final BotState.StateListener stateListener = this::refreshUi;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new BotConfig(this);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(Color.parseColor("#0D1117"));
        scroll.setFillViewport(true);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(22), dp(16), dp(30));

        // Header + chip do perfil do aparelho
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(6));

        LinearLayout titleCol = new LinearLayout(this);
        titleCol.setOrientation(LinearLayout.VERTICAL);
        TextView title = new TextView(this);
        title.setText("Urbano AutoAceite");
        title.setTextColor(Color.WHITE);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 24);
        title.setTypeface(null, Typeface.BOLD);

        TextView subtitle = new TextView(this);
        subtitle.setText("v1.1 • Captura em tempo real + Auto-Arrasto");
        subtitle.setTextColor(Color.parseColor("#94A3B8"));
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        titleCol.addView(title);
        titleCol.addView(subtitle);

        headerStatusBadge = makeBadge("PARADO", "#334155");
        header.addView(titleCol, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(headerStatusBadge);
        root.addView(header);

        TextView profileChip = new TextView(this);
        profileChip.setText(PermissionHelper.getDeviceProfileLabel());
        profileChip.setTextColor(Color.parseColor(
                PermissionHelper.isGalaxyS20Series() ? "#4ADE80" : "#93C5FD"));
        profileChip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        profileChip.setPadding(dp(10), dp(6), dp(10), dp(6));
        GradientDrawable chipBg = new GradientDrawable();
        chipBg.setColor(Color.parseColor("#111827"));
        chipBg.setCornerRadius(dp(10));
        chipBg.setStroke(dp(1), Color.parseColor(
                PermissionHelper.isGalaxyS20Series() ? "#166534" : "#1E3A8A"));
        profileChip.setBackground(chipBg);
        LinearLayout.LayoutParams chipLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        chipLp.bottomMargin = dp(12);
        root.addView(profileChip, chipLp);

        // Card 1: Assistente guiado de permissoes (5 passos)
        LinearLayout permCard = makeCard("1. Assistente de Permissões");
        wizardTitleView = new TextView(this);
        wizardTitleView.setTextColor(Color.parseColor("#93C5FD"));
        wizardTitleView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        wizardTitleView.setTypeface(null, Typeface.BOLD);
        permCard.addView(wizardTitleView);

        wizardProgress = new ProgressBar(this, null, android.R.attr.progressBarStyleHorizontal);
        wizardProgress.setMax(5);
        wizardProgress.setProgress(0);
        LinearLayout.LayoutParams progLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(10));
        progLp.topMargin = dp(6);
        progLp.bottomMargin = dp(6);
        permCard.addView(wizardProgress, progLp);

        wizardStatusView = new TextView(this);
        wizardStatusView.setTextColor(Color.parseColor("#CBD5E1"));
        wizardStatusView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        wizardStatusView.setPadding(0, 0, 0, dp(8));
        permCard.addView(wizardStatusView);

        wizardNextBtn = makeActionBtn("CONFIGURAR PRÓXIMO PASSO →", "#2563EB");
        wizardNextBtn.setOnClickListener(v -> runNextWizardStep());
        LinearLayout.LayoutParams wnLp = (LinearLayout.LayoutParams) wizardNextBtn.getLayoutParams();
        wnLp.height = dp(44);
        wnLp.bottomMargin = dp(12);
        wizardNextBtn.setLayoutParams(wnLp);
        permCard.addView(wizardNextBtn);

        // Linha 1: Notificacoes
        LinearLayout rowNotif = makePermRow("1. Notificações (Serviço 1º plano)");
        notifBadge = (TextView) rowNotif.getTag();
        rowNotif.addView(makeSmallBtn("Permitir", "#2563EB", v -> triggerNotificationStep()));
        permCard.addView(rowNotif);

        // Linha 2: Sobreposicao
        LinearLayout rowOverlay = makePermRow("2. Sobreposição (Aparecer sobre outros)");
        overlayBadge = (TextView) rowOverlay.getTag();
        rowOverlay.addView(makeSmallBtn("Ativar", "#2563EB", v -> triggerOverlayStep()));
        permCard.addView(rowOverlay);

        // Linha 3: Bateria
        LinearLayout rowBattery = makePermRow("3. Bateria sem Restrições (Samsung)");
        batteryBadge = (TextView) rowBattery.getTag();
        rowBattery.addView(makeSmallBtn("Liberar", "#2563EB", v -> triggerBatteryStep()));
        permCard.addView(rowBattery);

        // Linha 4: Acessibilidade + botao secundario Desbloquear ⋮
        LinearLayout rowAccess = makePermRow("4. Acessibilidade (Gesto de arrasto)");
        accessBadge = (TextView) rowAccess.getTag();
        rowAccess.addView(makeSmallBtn("Ativar", "#2563EB", v -> triggerAccessibilityStep()));
        permCard.addView(rowAccess);

        LinearLayout accessSubRow = new LinearLayout(this);
        accessSubRow.setOrientation(LinearLayout.HORIZONTAL);
        accessSubRow.setGravity(Gravity.CENTER_VERTICAL);
        accessSubRow.setPadding(0, 0, 0, dp(6));

        accessWarningView = new TextView(this);
        accessWarningView.setText("Se o botão aparecer bloqueado, toque em 'Desbloquear ⋮'.");
        accessWarningView.setTextColor(Color.parseColor("#94A3B8"));
        accessWarningView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);

        Button unlockBtn = makeSmallBtn("Desbloquear ⋮", "#D97706", v -> triggerRestrictedUnlockStep());
        unlockBtn.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        accessSubRow.addView(accessWarningView, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        accessSubRow.addView(unlockBtn);
        permCard.addView(accessSubRow);

        // Linha 5: Compartilhamento de tela
        LinearLayout rowShare = makePermRow("5. Compartilhamento (Tela inteira)");
        shareBadge = (TextView) rowShare.getTag();
        rowShare.addView(makeSmallBtn("Guiar", "#16A34A", v -> showScreenShareGuideDialog()));
        permCard.addView(rowShare);

        root.addView(permCard);

        // Botoes principais
        mainCaptureBtn = makeActionBtn("INICIAR CAPTURA EM TEMPO REAL", "#16A34A");
        mainCaptureBtn.setOnClickListener(v -> onMainCaptureClicked());
        root.addView(mainCaptureBtn);

        Button shareGuideLink = makeSmallBtn("? Guia de Compartilhamento (Android 14–16)", "#1E293B",
                v -> showScreenShareGuideDialog());
        LinearLayout.LayoutParams sgLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(36));
        sgLp.topMargin = dp(6);
        shareGuideLink.setLayoutParams(sgLp);
        root.addView(shareGuideLink);

        Button simBtn = makeActionBtn("TESTAR NO SIMULADOR DE CORRIDA", "#1E293B");
        simBtn.setOnClickListener(v -> startActivity(new Intent(this, SimulatorActivity.class)));
        LinearLayout.LayoutParams simLp = (LinearLayout.LayoutParams) simBtn.getLayoutParams();
        simLp.topMargin = dp(8);
        simLp.bottomMargin = dp(14);
        simBtn.setLayoutParams(simLp);
        root.addView(simBtn);

        // Card 2: Regra de aceite
        LinearLayout ruleCard = makeCard("2. Regra de Aceite");

        turboSwitch = makeSwitch("Modo Turbo (aceitar toda corrida na hora)", config.turboMode);
        ruleCard.addView(turboSwitch);

        filterContainer = new LinearLayout(this);
        filterContainer.setOrientation(LinearLayout.VERTICAL);
        filterContainer.setPadding(0, dp(6), 0, 0);

        minPriceSwitch = makeSwitch("Filtrar valor mínimo (R$)", config.filterMinPriceEnabled);
        minPriceInput = makeDecimalInput(String.format(Locale.US, "%.2f", config.minPrice));
        filterContainer.addView(minPriceSwitch);
        filterContainer.addView(minPriceInput);

        maxDistSwitch = makeSwitch("Filtrar distância máxima embarque (km)", config.filterMaxDistEnabled);
        maxDistInput = makeDecimalInput(String.format(Locale.US, "%.1f", config.maxDistKm));
        filterContainer.addView(maxDistSwitch);
        filterContainer.addView(maxDistInput);

        strictSwitch = makeSwitch("Modo seguro (se não ler valor/distância, não aceitar)", config.strictFilterOnUnreadable);
        filterContainer.addView(strictSwitch);

        ruleCard.addView(filterContainer);
        root.addView(ruleCard);

        bindFilterListeners();

        // Card 3: Ajustes de arrasto e otimizacao
        LinearLayout gestureCard = makeCard("3. Ajustes de Arrasto e Otimização");

        TextView s20Note = new TextView(this);
        s20Note.setText("Otimizado para Samsung S20 (120Hz, slice-copy de baixo calor e limite em 91,5% para não abrir o Painel Edge). "
                + "Dica extra: nos Apps Recentes, toque no ícone do Urbano AutoAceite → 'Manter aberto'.");
        s20Note.setTextColor(Color.parseColor("#94A3B8"));
        s20Note.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        s20Note.setPadding(0, 0, 0, dp(8));
        gestureCard.addView(s20Note);

        durationLabel = makeLabel("");
        durationSeek = new SeekBar(this);
        durationSeek.setMax(370); // 80..450
        durationSeek.setProgress(Math.max(0, config.swipeDurationMs - 80));
        durationSeek.setOnSeekBarChangeListener(new SimpleSeekListener(p -> {
            config.swipeDurationMs = 80 + p;
            config.save();
            updateSeekLabels();
        }));
        gestureCard.addView(durationLabel);
        gestureCard.addView(durationSeek);

        cooldownLabel = makeLabel("");
        cooldownSeek = new SeekBar(this);
        cooldownSeek.setMax(65); // 1.5s..8.0s (step 0.1s)
        cooldownSeek.setProgress(Math.max(0, Math.round((config.cooldownMs - 1500) / 100f)));
        cooldownSeek.setOnSeekBarChangeListener(new SimpleSeekListener(p -> {
            config.cooldownMs = 1500 + p * 100;
            config.save();
            updateSeekLabels();
        }));
        gestureCard.addView(cooldownLabel);
        gestureCard.addView(cooldownSeek);

        onlyUrbanoSwitch = makeSwitch("Detectar somente no Urbano Norte (e Simulador)", config.onlyUrbanoPackage);
        onlyUrbanoSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.onlyUrbanoPackage = checked;
            config.save();
        });
        gestureCard.addView(onlyUrbanoSwitch);

        autoCenterSwitch = makeSwitch("Auto-centralizar no carrinho verde detectado", config.autoCenterOnGreenRing);
        autoCenterSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.autoCenterOnGreenRing = checked;
            config.save();
        });
        gestureCard.addView(autoCenterSwitch);

        LinearLayout calibRow = new LinearLayout(this);
        calibRow.setOrientation(LinearLayout.HORIZONTAL);
        calibRow.setPadding(0, dp(10), 0, 0);

        Button calibBtn = makeSmallBtn("Calibrar Posição", "#2563EB", v -> {
            if (!BotState.capturing) {
                Toast.makeText(this, "Inicie a captura primeiro para calibrar sobre a tela.", Toast.LENGTH_SHORT).show();
                return;
            }
            Intent i = new Intent(this, ScreenCaptureService.class);
            i.setAction(ScreenCaptureService.ACTION_OPEN_CALIBRATION);
            startService(i);
        });
        Button resetBtn = makeSmallBtn("Restaurar Padrão", "#475569", v -> {
            config.resetCalibration();
            Toast.makeText(this, "Posição padrão restaurada.", Toast.LENGTH_SHORT).show();
            BotState.addLog("Calibração restaurada para o padrão Urbano Norte.");
        });

        LinearLayout.LayoutParams cLp1 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        cLp1.rightMargin = dp(6);
        calibBtn.setLayoutParams(cLp1);
        LinearLayout.LayoutParams cLp2 = new LinearLayout.LayoutParams(0, dp(40), 1f);
        cLp2.leftMargin = dp(6);
        resetBtn.setLayoutParams(cLp2);

        calibRow.addView(calibBtn);
        calibRow.addView(resetBtn);
        gestureCard.addView(calibRow);

        root.addView(gestureCard);

        // Card 4: Log em tempo real
        LinearLayout logCard = makeCard("4. Status e Log em Tempo Real");
        statsView = new TextView(this);
        statsView.setTextColor(Color.parseColor("#38BDF8"));
        statsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        statsView.setTypeface(null, Typeface.BOLD);
        statsView.setPadding(0, 0, 0, dp(6));
        logCard.addView(statsView);

        logView = new TextView(this);
        logView.setTextColor(Color.parseColor("#CBD5E1"));
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setBackgroundColor(Color.parseColor("#0B0F14"));
        logView.setPadding(dp(10), dp(10), dp(10), dp(10));
        logCard.addView(logView);

        Button clearBtn = makeSmallBtn("Limpar Log", "#334155", v -> BotState.clearLogs());
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, dp(36));
        clLp.topMargin = dp(8);
        clLp.gravity = Gravity.END;
        clearBtn.setLayoutParams(clLp);
        logCard.addView(clearBtn);

        root.addView(logCard);

        scroll.addView(root);
        setContentView(scroll);

        updateFilterVisibility();
        updateSeekLabels();
        refreshUi();
    }

    @Override
    protected void onResume() {
        super.onResume();
        BotState.addListener(stateListener);
        PermissionGuideOverlay.dismiss();
        refreshUi();

        if (BotState.wizardInProgress) {
            int readyNow = PermissionHelper.countReadySteps(this);
            if (lastWizardReadyCount >= 0 && readyNow > lastWizardReadyCount) {
                Toast.makeText(this, "Passo concluído! (" + readyNow + "/5 prontas)", Toast.LENGTH_SHORT).show();
            }
            lastWizardReadyCount = readyNow;

            boolean baseReady = PermissionHelper.hasNotificationPermission(this)
                    && PermissionHelper.hasOverlayPermission(this)
                    && PermissionHelper.isIgnoringBatteryOptimizations(this)
                    && PermissionHelper.isAccessibilityRunning();

            if (baseReady && !BotState.capturing && (shareGuideDialog == null || !shareGuideDialog.isShowing())) {
                BotState.wizardInProgress = false;
                showScreenShareGuideDialog();
            }
        }
    }

    @Override
    protected void onPause() {
        BotState.removeListener(stateListener);
        super.onPause();
    }

    private void runNextWizardStep() {
        BotState.wizardInProgress = true;
        lastWizardReadyCount = PermissionHelper.countReadySteps(this);

        if (!PermissionHelper.hasNotificationPermission(this)) {
            triggerNotificationStep();
            return;
        }
        if (!PermissionHelper.hasOverlayPermission(this)) {
            triggerOverlayStep();
            return;
        }
        if (!PermissionHelper.isIgnoringBatteryOptimizations(this)) {
            triggerBatteryStep();
            return;
        }
        if (!PermissionHelper.isAccessibilityRunning()) {
            triggerAccessibilityStep();
            return;
        }
        BotState.wizardInProgress = false;
        if (!BotState.capturing) {
            showScreenShareGuideDialog();
        } else {
            Toast.makeText(this, "Tudo configurado e capturando em tempo real!", Toast.LENGTH_SHORT).show();
        }
    }

    private void triggerNotificationStep() {
        if (PermissionHelper.hasNotificationPermission(this)) {
            Toast.makeText(this, "Notificações já estão liberadas.", Toast.LENGTH_SHORT).show();
            return;
        }
        if (Build.VERSION.SDK_INT >= 33) {
            if (!askedNotificationsOnce || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS)) {
                askedNotificationsOnce = true;
                requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, REQ_NOTIFICATIONS);
            } else {
                Toast.makeText(this, "Ative as notificações nas configurações do app.", Toast.LENGTH_LONG).show();
                PermissionHelper.openNotificationSettings(this);
            }
        }
    }

    private void triggerOverlayStep() {
        if (PermissionHelper.hasOverlayPermission(this)) {
            Toast.makeText(this, "Sobreposição já está liberada.", Toast.LENGTH_SHORT).show();
            return;
        }
        Toast.makeText(this, "Localize 'Urbano AutoAceite' e ative 'Aparecer sobre outros'.", Toast.LENGTH_LONG).show();
        PermissionHelper.openOverlaySettings(this);
    }

    private void triggerBatteryStep() {
        if (PermissionHelper.isIgnoringBatteryOptimizations(this)) {
            Toast.makeText(this, "Bateria já está sem restrições.", Toast.LENGTH_SHORT).show();
            return;
        }
        PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_BATTERY);
        PermissionHelper.openBatterySettings(this);
    }

    private void triggerAccessibilityStep() {
        if (PermissionHelper.isAccessibilityRunning()) {
            Toast.makeText(this, "Acessibilidade já está conectada.", Toast.LENGTH_SHORT).show();
            return;
        }
        PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_ACCESSIBILITY);
        PermissionHelper.openAccessibilitySettings(this);
    }

    private void triggerRestrictedUnlockStep() {
        PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_RESTRICTED);
        PermissionHelper.openAppDetailsSettings(this);
    }

    private void onMainCaptureClicked() {
        if (BotState.capturing) {
            Intent stop = new Intent(this, ScreenCaptureService.class);
            stop.setAction(ScreenCaptureService.ACTION_STOP);
            startService(stop);
            return;
        }
        if (!PermissionHelper.hasNotificationPermission(this)) {
            BotState.wizardInProgress = true;
            triggerNotificationStep();
            return;
        }
        if (!PermissionHelper.hasOverlayPermission(this)) {
            BotState.wizardInProgress = true;
            triggerOverlayStep();
            return;
        }
        if (!PermissionHelper.isAccessibilityRunning()) {
            BotState.wizardInProgress = true;
            triggerAccessibilityStep();
            return;
        }

        if (config.skipShareGuide) {
            launchScreenCaptureRequest();
        } else {
            showScreenShareGuideDialog();
        }
    }

    private void showScreenShareGuideDialog() {
        if (shareGuideDialog != null && shareGuideDialog.isShowing()) {
            return;
        }

        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setPadding(dp(18), dp(18), dp(18), dp(16));
        GradientDrawable dialogBg = new GradientDrawable();
        dialogBg.setColor(Color.parseColor("#0F172A"));
        dialogBg.setCornerRadius(dp(16));
        dialogBg.setStroke(dp(1), Color.parseColor("#334155"));
        box.setBackground(dialogBg);

        TextView heading = new TextView(this);
        heading.setText("Como ativar o Compartilhamento (Android 14–16)");
        heading.setTextColor(Color.WHITE);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setPadding(0, 0, 0, dp(12));
        box.addView(heading);

        // Mini-mockup visual: escolha certa vs errada
        TextView goodOption = new TextView(this);
        goodOption.setText("📱  Compartilhar a tela inteira    ✓");
        goodOption.setTextColor(Color.parseColor("#4ADE80"));
        goodOption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        goodOption.setTypeface(null, Typeface.BOLD);
        goodOption.setPadding(dp(12), dp(10), dp(12), dp(10));
        GradientDrawable goodBg = new GradientDrawable();
        goodBg.setColor(Color.parseColor("#14532D"));
        goodBg.setCornerRadius(dp(10));
        goodBg.setStroke(dp(2), Color.parseColor("#22C55E"));
        goodOption.setBackground(goodBg);
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gLp.bottomMargin = dp(8);
        box.addView(goodOption, gLp);

        TextView badOption = new TextView(this);
        badOption.setText("✕  Nunca escolha \"Um aplicativo\"");
        badOption.setTextColor(Color.parseColor("#FCA5A5"));
        badOption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        badOption.setPadding(dp(12), dp(8), dp(12), dp(8));
        GradientDrawable badBg = new GradientDrawable();
        badBg.setColor(Color.parseColor("#450A0A"));
        badBg.setCornerRadius(dp(10));
        badBg.setStroke(dp(1), Color.parseColor("#DC2626"));
        badOption.setBackground(badBg);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = dp(12);
        box.addView(badOption, bLp);

        TextView steps = new TextView(this);
        steps.setText("1. O app já solicita \"Tela inteira\" automaticamente no Android 14–16.\n"
                + "2. Se aparecer um seletor, confirme \"Tela inteira\".\n"
                + "3. Toque em \"Iniciar\" / \"Iniciar agora\".");
        steps.setTextColor(Color.parseColor("#E2E8F0"));
        steps.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        steps.setPadding(0, 0, 0, dp(10));
        box.addView(steps);

        CheckBox skipCheck = new CheckBox(this);
        skipCheck.setText("Não mostrar este guia nas próximas vezes");
        skipCheck.setTextColor(Color.parseColor("#CBD5E1"));
        skipCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        skipCheck.setChecked(config.skipShareGuide);
        skipCheck.setPadding(0, dp(2), 0, dp(12));
        box.addView(skipCheck);

        Button startShareBtn = makeActionBtn("ABRIR COMPARTILHAMENTO AGORA →", "#16A34A");
        LinearLayout.LayoutParams stLp = (LinearLayout.LayoutParams) startShareBtn.getLayoutParams();
        stLp.height = dp(46);
        startShareBtn.setLayoutParams(stLp);
        box.addView(startShareBtn);

        Button cancelBtn = makeSmallBtn("Agora não", "#334155", v -> {
            if (shareGuideDialog != null) shareGuideDialog.dismiss();
        });
        LinearLayout.LayoutParams cnLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        cnLp.topMargin = dp(8);
        cancelBtn.setLayoutParams(cnLp);
        box.addView(cancelBtn);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box)
                .setCancelable(true)
                .create();

        startShareBtn.setOnClickListener(v -> {
            config.skipShareGuide = skipCheck.isChecked();
            config.save();
            dialog.dismiss();
            launchScreenCaptureRequest();
        });

        shareGuideDialog = dialog;
        dialog.show();
    }

    private void launchScreenCaptureRequest() {
        Intent captureIntent = PermissionHelper.createOptimizedScreenCaptureIntent(this);
        if (captureIntent == null) {
            Toast.makeText(this, "MediaProjectionManager indisponível neste aparelho.", Toast.LENGTH_LONG).show();
            return;
        }
        try {
            startActivityForResult(captureIntent, REQ_MEDIA_PROJECTION);
        } catch (Throwable t) {
            BotState.addLog("Erro ao abrir seletor de tela: " + t.getMessage());
            Toast.makeText(this, "Erro ao abrir compartilhamento de tela.", Toast.LENGTH_LONG).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQ_NOTIFICATIONS) {
            refreshUi();
            if (PermissionHelper.hasNotificationPermission(this) && BotState.wizardInProgress) {
                Toast.makeText(this, "Notificações liberadas! Indo para o próximo passo...", Toast.LENGTH_SHORT).show();
                runNextWizardStep();
            }
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQ_MEDIA_PROJECTION) {
            if (resultCode == RESULT_OK && data != null) {
                Intent svc = new Intent(this, ScreenCaptureService.class);
                svc.setAction(ScreenCaptureService.ACTION_START);
                svc.putExtra(ScreenCaptureService.EXTRA_RESULT_CODE, resultCode);
                svc.putExtra(ScreenCaptureService.EXTRA_RESULT_DATA, data);
                if (Build.VERSION.SDK_INT >= 26) {
                    startForegroundService(svc);
                } else {
                    startService(svc);
                }
                Toast.makeText(this, "Captura iniciada! Use o botão flutuante.", Toast.LENGTH_SHORT).show();
            } else {
                BotState.addLog("Permissão de captura cancelada pelo usuário.");
            }
        }
    }

    private void bindFilterListeners() {
        turboSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.turboMode = checked;
            config.save();
            updateFilterVisibility();
        });
        minPriceSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.filterMinPriceEnabled = checked;
            config.save();
        });
        maxDistSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.filterMaxDistEnabled = checked;
            config.save();
        });
        strictSwitch.setOnCheckedChangeListener((b, checked) -> {
            config.strictFilterOnUnreadable = checked;
            config.save();
        });
        minPriceInput.addTextChangedListener(new SimpleTextWatcher(s -> {
            Float v = parseFloatSafe(s);
            if (v != null && v >= 0f) {
                config.minPrice = v;
                config.save();
            }
        }));
        maxDistInput.addTextChangedListener(new SimpleTextWatcher(s -> {
            Float v = parseFloatSafe(s);
            if (v != null && v > 0f) {
                config.maxDistKm = v;
                config.save();
            }
        }));
    }

    private void updateFilterVisibility() {
        filterContainer.setVisibility(config.turboMode ? View.GONE : View.VISIBLE);
    }

    private void updateSeekLabels() {
        durationLabel.setText("Duração do arrasto: " + config.swipeDurationMs + " ms");
        cooldownLabel.setText(String.format(Locale.US, "Intervalo pós-arrasto: %.1f s", config.cooldownMs / 1000f));
    }

    private void refreshUi() {
        boolean hasNotif = PermissionHelper.hasNotificationPermission(this);
        boolean hasOverlay = PermissionHelper.hasOverlayPermission(this);
        boolean hasBattery = PermissionHelper.isIgnoringBatteryOptimizations(this);
        boolean hasAccess = PermissionHelper.isAccessibilityRunning();
        boolean accessEnabledInSettings = PermissionHelper.isAccessibilityEnabledInSettings(this);
        boolean isCapturing = BotState.capturing;

        int readyCount = PermissionHelper.countReadySteps(this);
        wizardProgress.setProgress(readyCount);
        wizardTitleView.setText("Progresso: " + readyCount + "/5 etapas prontas");

        updateBadge(notifBadge, hasNotif ? "OK" : "PENDENTE", hasNotif ? "#16A34A" : "#B45309");
        updateBadge(overlayBadge, hasOverlay ? "OK" : "PENDENTE", hasOverlay ? "#16A34A" : "#B45309");
        updateBadge(batteryBadge, hasBattery ? "OK" : "IMPORTANTE", hasBattery ? "#16A34A" : "#D97706");

        if (hasAccess) {
            updateBadge(accessBadge, "OK", "#16A34A");
            accessWarningView.setText("Acessibilidade ativa e conectada.");
            accessWarningView.setTextColor(Color.parseColor("#4ADE80"));
        } else if (accessEnabledInSettings) {
            updateBadge(accessBadge, "REATIVAR", "#DC2626");
            accessWarningView.setText("A Samsung suspendeu o serviço — desligue e ligue a chave novamente.");
            accessWarningView.setTextColor(Color.parseColor("#FCA5A5"));
        } else {
            updateBadge(accessBadge, "PENDENTE", "#B45309");
            accessWarningView.setText("Se o botão aparecer bloqueado, toque em 'Desbloquear ⋮'.");
            accessWarningView.setTextColor(Color.parseColor("#94A3B8"));
        }

        if (isCapturing) {
            updateBadge(shareBadge, BotState.captureContentVisible ? "ATIVO" : "PARCIAL",
                    BotState.captureContentVisible ? "#16A34A" : "#D97706");
        } else {
            updateBadge(shareBadge, "AGUARDANDO", "#334155");
        }

        if (!hasNotif) {
            wizardStatusView.setText("Próximo: liberar Notificações (serviço em 1º plano).");
            wizardNextBtn.setText("CONFIGURAR PRÓXIMO PASSO (1/5) →");
            setRoundedBg(wizardNextBtn, "#2563EB", 12);
        } else if (!hasOverlay) {
            wizardStatusView.setText("Próximo: permitir Sobreposição (botão flutuante e guias).");
            wizardNextBtn.setText("CONFIGURAR PRÓXIMO PASSO (2/5) →");
            setRoundedBg(wizardNextBtn, "#2563EB", 12);
        } else if (!hasBattery) {
            wizardStatusView.setText("Próximo: liberar Bateria sem Restrições (evita fechar no S20).");
            wizardNextBtn.setText("CONFIGURAR PRÓXIMO PASSO (3/5) →");
            setRoundedBg(wizardNextBtn, "#2563EB", 12);
        } else if (!hasAccess) {
            wizardStatusView.setText("Próximo: ativar Acessibilidade (abre guia flutuante automático).");
            wizardNextBtn.setText("CONFIGURAR PRÓXIMO PASSO (4/5) →");
            setRoundedBg(wizardNextBtn, "#2563EB", 12);
        } else if (!isCapturing) {
            wizardStatusView.setText("Base pronta! Falta ativar o Compartilhamento de Tela inteira.");
            wizardNextBtn.setText("ATIVAR COMPARTILHAMENTO (5/5) →");
            setRoundedBg(wizardNextBtn, "#16A34A", 12);
        } else {
            wizardStatusView.setText("✓ Todas as 5 etapas estão ativas e prontas.");
            wizardNextBtn.setText("✓ TUDO CONFIGURADO");
            setRoundedBg(wizardNextBtn, "#166534", 12);
        }

        if (isCapturing) {
            if (!BotState.captureContentVisible) {
                updateBadge(headerStatusBadge, "PARCIAL", "#D97706");
            } else {
                updateBadge(headerStatusBadge, BotState.armed ? "ATIVO" : "PAUSADO",
                        BotState.armed ? "#16A34A" : "#D97706");
            }
            mainCaptureBtn.setText("PARAR CAPTURA");
            setRoundedBg(mainCaptureBtn, "#DC2626", 12);
        } else {
            updateBadge(headerStatusBadge, "PARADO", "#334155");
            mainCaptureBtn.setText("INICIAR CAPTURA EM TEMPO REAL");
            setRoundedBg(mainCaptureBtn, "#16A34A", 12);
        }

        statsView.setText("Aceitas: " + BotState.acceptedCount
                + "  |  Ignoradas: " + BotState.skippedCount
                + "\nÚltimo: " + BotState.lastSummary);

        List<String> logs = BotState.getLogsSnapshot();
        if (logs.isEmpty()) {
            logView.setText("Nenhum evento ainda.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String line : logs) {
                sb.append(line).append('\n');
            }
            logView.setText(sb.toString().trim());
        }
    }

    private LinearLayout makeCard(String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(14));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#161B22"));
        bg.setCornerRadius(dp(12));
        bg.setStroke(dp(1), Color.parseColor("#30363D"));
        card.setBackground(bg);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(Color.WHITE);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        h.setTypeface(null, Typeface.BOLD);
        h.setPadding(0, 0, 0, dp(8));
        card.addView(h);
        return card;
    }

    private LinearLayout makePermRow(String label) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(4), 0, dp(4));

        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);

        TextView badge = makeBadge("PENDENTE", "#B45309");
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.rightMargin = dp(6);
        badge.setLayoutParams(bLp);

        row.addView(tv, new LinearLayout.LayoutParams(
                0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(badge);
        row.setTag(badge);
        return row;
    }

    private TextView makeBadge(String text, String colorHex) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.WHITE);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(dp(7), dp(3), dp(7), dp(3));
        setRoundedBg(tv, colorHex, 8);
        return tv;
    }

    private void updateBadge(TextView tv, String text, String colorHex) {
        tv.setText(text);
        setRoundedBg(tv, colorHex, 8);
    }

    private Button makeActionBtn(String text, String colorHex) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        b.setTypeface(null, Typeface.BOLD);
        setRoundedBg(b, colorHex, 12);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(50));
        b.setLayoutParams(lp);
        return b;
    }

    private Button makeSmallBtn(String text, String colorHex, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        b.setPadding(dp(10), dp(4), dp(10), dp(4));
        b.setMinHeight(0);
        b.setMinimumHeight(0);
        b.setMinWidth(0);
        b.setMinimumWidth(0);
        setRoundedBg(b, colorHex, 8);
        b.setOnClickListener(click);
        return b;
    }

    private Switch makeSwitch(String label, boolean checked) {
        Switch sw = new Switch(this);
        sw.setText(label);
        sw.setTextColor(Color.parseColor("#E2E8F0"));
        sw.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        sw.setChecked(checked);
        sw.setPadding(0, dp(6), 0, dp(6));
        return sw;
    }

    private EditText makeDecimalInput(String value) {
        EditText et = new EditText(this);
        et.setText(value);
        et.setTextColor(Color.WHITE);
        et.setHintTextColor(Color.parseColor("#64748B"));
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        setRoundedBg(et, "#0B0F14", 8);
        et.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(42));
        lp.bottomMargin = dp(6);
        et.setLayoutParams(lp);
        return et;
    }

    private TextView makeLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(Color.parseColor("#E2E8F0"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        tv.setPadding(0, dp(6), 0, dp(2));
        return tv;
    }

    private void setRoundedBg(View v, String colorHex, int radiusDp) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(radiusDp));
        v.setBackground(bg);
    }

    private Float parseFloatSafe(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return Float.parseFloat(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static final class SimpleSeekListener implements SeekBar.OnSeekBarChangeListener {
        interface Callback { void onChange(int progress); }
        private final Callback cb;
        SimpleSeekListener(Callback cb) { this.cb = cb; }
        @Override public void onProgressChanged(SeekBar sb, int p, boolean fromUser) { cb.onChange(p); }
        @Override public void onStartTrackingTouch(SeekBar sb) {}
        @Override public void onStopTrackingTouch(SeekBar sb) {}
    }

    private static final class SimpleTextWatcher implements TextWatcher {
        interface Callback { void onText(String text); }
        private final Callback cb;
        SimpleTextWatcher(Callback cb) { this.cb = cb; }
        @Override public void beforeTextChanged(CharSequence s, int start, int count, int after) {}
        @Override public void onTextChanged(CharSequence s, int start, int before, int count) {}
        @Override public void afterTextChanged(Editable s) { cb.onText(s.toString()); }
    }
}
