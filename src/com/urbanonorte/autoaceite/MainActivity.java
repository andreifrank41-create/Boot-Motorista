package com.urbanonorte.autoaceite;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.InputType;
import android.text.TextWatcher;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.widget.CheckBox;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.urbanonorte.autoaceite.ui.Car3DBackgroundView;
import com.urbanonorte.autoaceite.ui.InkBottomNavView;
import com.urbanonorte.autoaceite.ui.InkCapsuleProgressView;
import com.urbanonorte.autoaceite.ui.InkDigitBlocksView;
import com.urbanonorte.autoaceite.ui.InkIllustrationView;
import com.urbanonorte.autoaceite.ui.InkPlayButtonView;
import com.urbanonorte.autoaceite.ui.InkRaceProgressView;
import com.urbanonorte.autoaceite.ui.InkSpriteView;
import com.urbanonorte.autoaceite.ui.InkTheme;
import com.urbanonorte.autoaceite.ui.InkToggleView;
import com.urbanonorte.autoaceite.ui.SevenSegmentView;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.List;
import java.util.Locale;

public class MainActivity extends Activity {
    private static final int REQ_MEDIA_PROJECTION = 101;
    private static final int REQ_NOTIFICATIONS = 102;

    private static int savedTabIndex = 0;
    private static Car3DBackgroundView shared3dView = null;
    private static boolean preserving3dForRecreate = false;

    private BotConfig config;
    private DeviceProfiler.DeviceProfile deviceProfile;
    private final Handler clockHandler = new Handler(Looper.getMainLooper());
    private final SimpleDateFormat clockFmt = new SimpleDateFormat("HH:mm:ss", Locale.getDefault());
    private boolean colonTick = false;

    // Header & Navigation + Fundo 3D + Splash
    private FrameLayout rootFrame;
    private Car3DBackgroundView car3dView;
    private TextView headerStatusBadge;
    private InkBottomNavView bottomNav;
    private final View[] tabPages = new View[4];
    private final LinearLayout[] tabContents = new LinearLayout[4];
    private FrameLayout dashboardOuterContainer;
    private View dashboardBezelCard;
    private LinearLayout dashboardHudTop;
    private TextView hudStatusText;
    private TextView hudClockText;
    private TextView hudModeBadge;
    private TextView hudAcceptedVal;
    private TextView hudSkippedVal;
    private TextView hudRateVal;
    private LinearLayout dashboardConsoleBottom;
    private TextView consoleRealBtn;
    private TextView consoleSimBtn;
    private TextView consoleTurboBtn;
    private LinearLayout dashboardCalibBar;
    private TextView dashboardCalibInfo;
    private TextView dashboardCamBadge;
    private boolean hasProjectedDashRect = false;
    private float projDashLeft = 0.02f;
    private float projDashTop = 0.34f;
    private float projDashRight = 0.98f;
    private float projDashBottom = 0.66f;
    private FrameLayout splashOverlay;
    private InkRaceProgressView splashProgress;
    private TextView splashStatusText;
    private boolean splashDismissed = false;
    private float splashSimProgress = 0.08f;
    private int currentTab = 0;

    // Aba 0: Inicio (Bento)
    private TextView homeStepBigNum;
    private TextView homeStepTitle;
    private TextView homeStepSub;
    private TextView homeSummaryText;
    private SevenSegmentView sevenSegmentView;
    private InkPlayButtonView playButton;
    private InkIllustrationView statusNightCard;
    private InkIllustrationView homeMiniBars;
    private InkDigitBlocksView homeAcceptedDigits;
    private InkToggleView homeTurboToggle;
    private InkCapsuleProgressView homeSetupBar;
    private TextView homeSetupLabel;

    // Aba 1: Regras
    private InkToggleView rulesTurboToggle;
    private LinearLayout filterContainer;
    private InkToggleView minPriceToggle;
    private EditText minPriceInput;
    private InkToggleView maxDistToggle;
    private EditText maxDistInput;
    private InkToggleView blockCashToggle;
    private InkToggleView blockCategoriesToggle;
    private EditText blockedCategoriesInput;
    private InkToggleView autoDeclineToggle;
    private InkToggleView strictToggle;
    private TextView durationValueView;
    private InkCapsuleProgressView durationSlider;
    private TextView cooldownValueView;
    private InkCapsuleProgressView cooldownSlider;
    private InkToggleView onlyUrbanoToggle;
    private InkToggleView autoCenterToggle;
    private InkToggleView enable3dToggle;
    private TextView yaw3dBtn;
    private final TextView[] perfProfileButtons = new TextView[4];
    private TextView deviceProfileDetailsView;
    private boolean updatingInputs = false;

    // Aba 2: Permissoes
    private TextView permProgressTitle;
    private InkCapsuleProgressView permProgressBar;
    private TextView permStatusHint;
    private TextView wizardNextBtn;
    private TextView notifBadge;
    private TextView overlayBadge;
    private TextView batteryBadge;
    private TextView accessBadge;
    private TextView accessSubText;
    private TextView shareBadge;

    // Aba 3: Atividade (canais separados: Real vs Simulacao)
    private boolean viewingSimActivity = false;
    private TextView activityTabRealBtn;
    private TextView activityTabSimBtn;
    private TextView activityAcceptedTitle;
    private TextView activitySkippedTitle;
    private TextView activityHistoryTitle;
    private InkDigitBlocksView activityAcceptedDigits;
    private InkDigitBlocksView activitySkippedDigits;
    private InkIllustrationView activityMiniBars;
    private TextView activityLastSummary;
    private TextView logView;

    private AlertDialog shareGuideDialog;
    private boolean askedNotificationsOnce = false;
    private int lastWizardReadyCount = -1;

    private final BotState.StateListener stateListener = this::refreshUi;

    private final Runnable clockRunnable = new Runnable() {
        @Override
        public void run() {
            updateClockDisplay();
            clockHandler.postDelayed(this, 1000L);
        }
    };

    private final Runnable splashTimeoutRunnable = () -> dismissSplash("Pronto");

    private final Runnable splashProgressTickRunnable = new Runnable() {
        @Override
        public void run() {
            if (splashDismissed || splashProgress == null) return;
            if (splashSimProgress < 0.88f) {
                splashSimProgress = Math.min(0.88f, splashSimProgress + (0.88f - splashSimProgress) * 0.12f);
                splashProgress.setProgress(splashSimProgress, true);
                clockHandler.postDelayed(this, 200L);
            }
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        config = new BotConfig(this);
        InkTheme.setDarkMode(config.darkInkMode);
        InkTheme.setGlass3dMode(config.enable3dBackground);
        InkTheme.applyLightSystemBars(this);
        deviceProfile = DeviceProfiler.inspect(this, config.perfProfile);

        currentTab = Math.max(0, Math.min(3, savedTabIndex));

        // Raiz com camada 3D no fundo (preservada entre troca de tema Dia/Noite!) + UI Paper & Ink + Splash
        rootFrame = new FrameLayout(this);
        rootFrame.setBackgroundColor(InkTheme.BG_PAPER);

        preserving3dForRecreate = false;
        if (shared3dView == null) {
            shared3dView = new Car3DBackgroundView(getApplicationContext());
        } else if (shared3dView.getParent() instanceof ViewGroup) {
            ((ViewGroup) shared3dView.getParent()).removeView(shared3dView);
        }
        car3dView = shared3dView;
        car3dView.setDarkThemeMode(config.darkInkMode);
        car3dView.setListener(new Car3DBackgroundView.Listener() {
            @Override
            public void on3DReady() {
                dismissSplash("Chegou! Tesla 3D pronto");
            }

            @Override
            public void on3DError(String reason) {
                dismissSplash("Modo leve ativo");
            }

            @Override
            public void onDashboardLocked() {
                if (dashboardCamBadge != null && config.enable3dBackground) {
                    dashboardCamBadge.setText("● FIXO 3D");
                    dashboardCamBadge.setTextColor(InkTheme.ACCENT_GREEN);
                }
            }

            @Override
            public void onDashboardScreenRect(float left, float top, float right, float bottom) {
                hasProjectedDashRect = true;
                projDashLeft = Math.max(0.01f, Math.min(0.35f, left));
                projDashRight = Math.max(0.65f, Math.min(0.99f, right));
                projDashTop = Math.max(0.12f, Math.min(0.58f, top));
                projDashBottom = Math.max(projDashTop + 0.18f, Math.min(0.88f, bottom));
                applyDashboardLayout();
            }
        });
        rootFrame.addView(car3dView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        LinearLayout shell = new LinearLayout(this);
        shell.setOrientation(LinearLayout.VERTICAL);
        shell.setBackgroundColor(Color.TRANSPARENT);

        // Header compacto
        shell.addView(buildHeader());

        // Area central de abas
        FrameLayout tabHost = new FrameLayout(this);
        tabContents[0] = buildHomeTab();
        tabContents[1] = buildRulesTab();
        tabContents[2] = buildPermissionsTab();
        tabContents[3] = buildActivityTab();

        for (int i = 0; i < 3; i++) {
            ScrollView sv = new ScrollView(this);
            sv.setFillViewport(true);
            sv.setOverScrollMode(View.OVER_SCROLL_NEVER);
            sv.setVerticalScrollBarEnabled(false);
            sv.addView(tabContents[i]);
            sv.setVisibility(i == currentTab ? View.VISIBLE : View.GONE);
            tabPages[i] = sv;
            tabHost.addView(sv, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        }

        // Aba 4 (Atividade): enquadrada como tela central opaca fixada no painel do Tesla com scroll interno fixo!
        View dashWrapper = buildDashboardActivityWrapper(tabContents[3]);
        dashWrapper.setVisibility(currentTab == 3 ? View.VISIBLE : View.GONE);
        tabPages[3] = dashWrapper;
        tabHost.addView(dashWrapper, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        shell.addView(tabHost, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        // Barra inferior flutuante Paper & Ink
        LinearLayout navWrap = new LinearLayout(this);
        navWrap.setPadding(dp(14), dp(4), dp(14), dp(12));
        bottomNav = new InkBottomNavView(this);
        bottomNav.selectTab(currentTab, false, false);
        bottomNav.setOnTabSelectedListener(this::switchToTab);
        navWrap.addView(bottomNav, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(64)));
        shell.addView(navWrap);

        rootFrame.addView(shell, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Splash sincronizado com o carregamento do Tesla 3D na abertura do app (sem botao pular)
        boolean shouldShowSplash = config.enable3dBackground && !car3dView.isViewerReady() && !BotState.splashShownOnce;
        if (shouldShowSplash) {
            splashOverlay = buildSplashOverlay();
            rootFrame.addView(splashOverlay, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            clockHandler.postDelayed(splashProgressTickRunnable, 140L);
            clockHandler.postDelayed(splashTimeoutRunnable, 16000L);
        } else {
            splashDismissed = true;
        }

        setContentView(rootFrame);
        syncRuleControlsFromConfig();
        refreshUi();
        updateClockDisplay();
        if (!shouldShowSplash && !config.enable3dBackground) {
            InkTheme.animateBentoEntrance(tabContents[currentTab]);
        }
        car3dView.setEnabled3D(config.enable3dBackground, currentTab,
                config.model3dYawOffsetDeg, config.dashCamZoom);
    }

    @Override
    protected void onResume() {
        super.onResume();
        BotState.addListener(stateListener);
        PermissionGuideOverlay.dismiss();
        SetupNotificationHelper.cancel(this);
        if (car3dView != null && config.enable3dBackground) {
            car3dView.resume3D();
        }
        refreshUi();
        clockHandler.removeCallbacks(clockRunnable);
        clockHandler.post(clockRunnable);

        if (BotState.wizardInProgress) {
            int readyNow = PermissionHelper.countReadySteps(this);
            if (lastWizardReadyCount >= 0 && readyNow > lastWizardReadyCount) {
                Toast.makeText(this, "Etapa concluída! (" + readyNow + "/5)", Toast.LENGTH_SHORT).show();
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
        clockHandler.removeCallbacks(clockRunnable);
        BotState.removeListener(stateListener);
        if (car3dView != null && !preserving3dForRecreate && !isChangingConfigurations()) {
            car3dView.pause3D();
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        clockHandler.removeCallbacks(splashTimeoutRunnable);
        clockHandler.removeCallbacks(splashProgressTickRunnable);
        if (car3dView != null) {
            boolean stillOwnedByThisActivity = (rootFrame != null && car3dView.getParent() == rootFrame);
            if (stillOwnedByThisActivity) {
                car3dView.setListener(null);
                rootFrame.removeView(car3dView);
                if (!preserving3dForRecreate && !isChangingConfigurations() && isFinishing()) {
                    car3dView.destroy3D();
                    if (shared3dView == car3dView) {
                        shared3dView = null;
                    }
                }
            }
        }
        super.onDestroy();
    }

    private FrameLayout buildSplashOverlay() {
        FrameLayout overlay = new FrameLayout(this);
        overlay.setBackgroundColor(InkTheme.BG_PAPER);
        overlay.setClickable(true);
        overlay.setFocusable(true);

        LinearLayout center = new LinearLayout(this);
        center.setOrientation(LinearLayout.VERTICAL);
        center.setGravity(Gravity.CENTER_HORIZONTAL);
        center.setPadding(dp(34), dp(24), dp(34), dp(24));

        FrameLayout logoCard = new FrameLayout(this);
        logoCard.setPadding(dp(10), dp(10), dp(10), dp(10));
        logoCard.setBackground(InkTheme.createBentoCard(this, 0xFFEEF0F1, InkTheme.INK_DARK, 26f, 4f));
        InkSpriteView logo = new InkSpriteView(this, new String[]{"nb_logo"}, InkIllustrationView.MODE_MINI_BARS);
        logoCard.addView(logo, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        LinearLayout.LayoutParams lgLp = new LinearLayout.LayoutParams(dp(92), dp(92));
        lgLp.bottomMargin = dp(18);
        center.addView(logoCard, lgLp);

        TextView appTitle = new TextView(this);
        appTitle.setText("Urbano AutoAceite");
        appTitle.setTextColor(InkTheme.INK_DARK);
        appTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 22);
        appTitle.setTypeface(null, Typeface.BOLD);
        appTitle.setGravity(Gravity.CENTER);
        center.addView(appTitle);

        TextView subtitle = new TextView(this);
        subtitle.setText("Preparando Tesla Model 3 em 3D...");
        subtitle.setTextColor(InkTheme.INK_SOFT);
        subtitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        subtitle.setGravity(Gravity.CENTER);
        subtitle.setPadding(0, dp(4), 0, dp(18));
        splashStatusText = subtitle;
        center.addView(subtitle);

        splashProgress = new InkRaceProgressView(this);
        splashProgress.setProgress(splashSimProgress, false);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(264), dp(48));
        center.addView(splashProgress, pLp);

        FrameLayout.LayoutParams cLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.CENTER);
        overlay.addView(center, cLp);
        return overlay;
    }

    private void dismissSplash(String statusMsg) {
        if (splashDismissed) return;
        splashDismissed = true;
        BotState.splashShownOnce = true;
        clockHandler.removeCallbacks(splashTimeoutRunnable);
        clockHandler.removeCallbacks(splashProgressTickRunnable);

        if (splashOverlay == null) return;
        if (splashProgress != null) {
            splashProgress.setProgress(1f, true);
        }
        if (splashStatusText != null && statusMsg != null) {
            splashStatusText.setText(statusMsg);
        }
        splashOverlay.animate()
                .alpha(0f)
                .scaleX(1.03f)
                .scaleY(1.03f)
                .setStartDelay(320L)
                .setDuration(280L)
                .withLayer()
                .setInterpolator(new DecelerateInterpolator(1.6f))
                .withEndAction(() -> {
                    if (splashOverlay != null) {
                        splashOverlay.setVisibility(View.GONE);
                    }
                })
                .start();
    }

    private View buildHeader() {
        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(dp(16), dp(16), dp(16), dp(8));

        InkSpriteView logoView = new InkSpriteView(this, new String[]{"nb_logo"}, InkIllustrationView.MODE_MINI_BARS);
        if (logoView.hasNanoBananaAssets()) {
            FrameLayout logoWrap = new FrameLayout(this);
            logoWrap.setPadding(dp(3), dp(3), dp(3), dp(3));
            logoWrap.setBackground(InkTheme.createPill(this, 0xFFEEF0F1, InkTheme.INK_DARK, 11f));
            logoWrap.addView(logoView, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            LinearLayout.LayoutParams lgLp = new LinearLayout.LayoutParams(dp(40), dp(40));
            lgLp.rightMargin = dp(10);
            header.addView(logoWrap, lgLp);
        }

        LinearLayout left = new LinearLayout(this);
        left.setOrientation(LinearLayout.VERTICAL);

        TextView title = new TextView(this);
        title.setText("Urbano AutoAceite");
        title.setTextColor(InkTheme.INK_DARK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        title.setTypeface(null, Typeface.BOLD);

        TextView sub = new TextView(this);
        sub.setText(deviceProfile.getShortChipLabel());
        sub.setTextColor(InkTheme.INK_SOFT);
        sub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        sub.setMaxLines(1);

        left.addView(title);
        left.addView(sub);

        TextView themeBtn = InkTheme.makeCompactButton(this,
                InkTheme.isDarkMode() ? "☀ Dia" : "☾ Noite",
                InkTheme.CARD_LIGHT, InkTheme.INK_DARK, InkTheme.INK_DARK, () -> {
                    config.darkInkMode = !config.darkInkMode;
                    config.save();
                    InkTheme.setDarkMode(config.darkInkMode);
                    savedTabIndex = currentTab;
                    preserving3dForRecreate = true;
                    BotState.notifyChanged();
                    recreate();
                    overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
                });
        LinearLayout.LayoutParams tbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        tbLp.rightMargin = dp(8);

        headerStatusBadge = InkTheme.makeBadge(this, "PARADO", InkTheme.INK_DARK, InkTheme.INK_ON_DARK);
        header.addView(left, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(themeBtn, tbLp);
        header.addView(headerStatusBadge);
        return header;
    }

    // ==================== ABA 0: INICIO (BENTO) ====================

    private LinearLayout buildHomeTab() {
        LinearLayout root = makeTabContainer();

        // Linha 1: Card Status (calendario-style) + Card Resumo
        LinearLayout row1 = new LinearLayout(this);
        row1.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r1Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r1Lp.bottomMargin = dp(12);

        // Card esquerdo: Status / Prontidao
        LinearLayout statusCard = makeBentoContainer(InkTheme.CARD_LIGHT, 12);
        statusCard.setPadding(dp(11), dp(10), dp(11), dp(12));
        TextView strip = new TextView(this);
        strip.setText(deviceProfile.getBannerTag());
        strip.setTextColor(InkTheme.INK_ON_DARK);
        strip.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        strip.setTypeface(null, Typeface.BOLD);
        strip.setGravity(Gravity.CENTER);
        strip.setPadding(dp(6), dp(3.5f), dp(6), dp(3.5f));
        strip.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 99f));
        statusCard.addView(strip, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout midRow = new LinearLayout(this);
        midRow.setOrientation(LinearLayout.HORIZONTAL);
        midRow.setGravity(Gravity.CENTER_VERTICAL);
        midRow.setPadding(0, dp(10), 0, dp(6));

        homeStepBigNum = new TextView(this);
        homeStepBigNum.setText("0/5");
        homeStepBigNum.setTextColor(InkTheme.INK_ON_DARK);
        homeStepBigNum.setTextSize(TypedValue.COMPLEX_UNIT_SP, 18);
        homeStepBigNum.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        homeStepBigNum.setGravity(Gravity.CENTER);
        homeStepBigNum.setPadding(dp(10), dp(10), dp(10), dp(10));
        homeStepBigNum.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 14f));

        LinearLayout stTexts = new LinearLayout(this);
        stTexts.setOrientation(LinearLayout.VERTICAL);
        stTexts.setPadding(dp(9), 0, 0, 0);

        homeStepTitle = new TextView(this);
        homeStepTitle.setText("SETUP");
        homeStepTitle.setTextColor(InkTheme.INK_DARK);
        homeStepTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        homeStepTitle.setTypeface(null, Typeface.BOLD);

        homeStepSub = new TextView(this);
        homeStepSub.setText("Toque p/ configurar");
        homeStepSub.setTextColor(InkTheme.INK_SOFT);
        homeStepSub.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);

        stTexts.addView(homeStepTitle);
        stTexts.addView(homeStepSub);
        midRow.addView(homeStepBigNum);
        midRow.addView(stTexts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        statusCard.addView(midRow);

        InkTheme.attachSpringPress(statusCard, () -> {
            if (PermissionHelper.countReadySteps(this) < 5) {
                bottomNav.selectTab(2, true, true);
            } else {
                bottomNav.selectTab(3, true, true);
            }
        });

        // Card direito: Resumo estilo editorial ("If one day...")
        LinearLayout noteCard = makeBentoContainer(InkTheme.CARD_LIGHT, 12);
        noteCard.setPadding(dp(12), dp(12), dp(12), dp(12));

        LinearLayout noteHeader = new LinearLayout(this);
        noteHeader.setOrientation(LinearLayout.HORIZONTAL);
        noteHeader.setGravity(Gravity.CENTER_VERTICAL);
        View vBar = new View(this);
        vBar.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 4f));
        noteHeader.addView(vBar, new LinearLayout.LayoutParams(dp(5), dp(16)));
        TextView noteTag = new TextView(this);
        noteTag.setText("Status ao vivo");
        noteTag.setTextColor(InkTheme.INK_DARK);
        noteTag.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        noteTag.setTypeface(null, Typeface.BOLD);
        noteTag.setPadding(dp(7), 0, 0, 0);
        noteHeader.addView(noteTag);
        noteCard.addView(noteHeader);

        homeSummaryText = new TextView(this);
        homeSummaryText.setText("Modo Turbo pronto.\nToque em ▷ para\niniciar captura.");
        homeSummaryText.setTextColor(InkTheme.INK_SOFT);
        homeSummaryText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        homeSummaryText.setLineSpacing(dp(2), 1f);
        homeSummaryText.setPadding(0, dp(8), 0, 0);
        noteCard.addView(homeSummaryText);

        InkTheme.attachSpringPress(noteCard, () -> bottomNav.selectTab(3, true, true));

        LinearLayout.LayoutParams sLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1.15f);
        sLp.rightMargin = dp(10);
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 0.95f);
        row1.addView(statusCard, sLp);
        row1.addView(noteCard, nLp);
        root.addView(row1, r1Lp);

        // Linha 2: Display 7-segmentos + Botao Play/Stop (identico a referencia!)
        LinearLayout row2 = new LinearLayout(this);
        row2.setOrientation(LinearLayout.HORIZONTAL);
        row2.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams r2Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r2Lp.bottomMargin = dp(12);

        FrameLayout clockBox = new FrameLayout(this);
        clockBox.setBackground(InkTheme.createBentoCard(this, InkTheme.cardSurface(InkTheme.CARD_LIGHT), InkTheme.INK_DARK, 22f, 3f));
        sevenSegmentView = new SevenSegmentView(this);
        clockBox.addView(sevenSegmentView, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, dp(82)));

        playButton = new InkPlayButtonView(this);
        InkTheme.attachSpringPress(playButton, this::onMainCaptureClicked);

        LinearLayout.LayoutParams ckLp = new LinearLayout.LayoutParams(0, dp(84), 1f);
        ckLp.rightMargin = dp(10);
        row2.addView(clockBox, ckLp);
        row2.addView(playButton, new LinearLayout.LayoutParams(dp(84), dp(84)));
        root.addView(row2, r2Lp);

        // Linha 3: Card vertical escuro (Prontidao %) + Coluna direita (MiniBars + Aceitas + Turbo/Simulador)
        LinearLayout row3 = new LinearLayout(this);
        row3.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams r3Lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        r3Lp.bottomMargin = dp(12);

        FrameLayout nightWrap = new FrameLayout(this);
        nightWrap.setBackground(InkTheme.createBentoCard(this, 0xFF23272A, InkTheme.INK_DARK, 22f, 3f));
        statusNightCard = new InkIllustrationView(this, InkIllustrationView.MODE_STATUS_NIGHT);
        nightWrap.addView(statusNightCard, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        InkTheme.attachSpringPress(nightWrap, () -> bottomNav.selectTab(2, true, true));

        LinearLayout rightCol = new LinearLayout(this);
        rightCol.setOrientation(LinearLayout.VERTICAL);

        // Sub-linha topo: 3 barrinhas + Aceitas em bloquinhos
        LinearLayout miniRow = new LinearLayout(this);
        miniRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams mrLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(82));
        mrLp.bottomMargin = dp(10);

        FrameLayout barsBox = new FrameLayout(this);
        barsBox.setBackground(InkTheme.createBentoCard(this, InkTheme.cardSurface(InkTheme.CARD_LIGHT), InkTheme.INK_DARK, 20f, 3f));
        homeMiniBars = new InkIllustrationView(this, InkIllustrationView.MODE_MINI_BARS);
        barsBox.addView(homeMiniBars, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
        InkTheme.attachSpringPress(barsBox, () -> bottomNav.selectTab(3, true, true));

        LinearLayout acceptCard = makeBentoContainer(InkTheme.CARD_LIGHT, 20);
        acceptCard.setPadding(dp(11), dp(9), dp(11), dp(11));
        acceptCard.setGravity(Gravity.CENTER_VERTICAL);
        TextView accLbl = new TextView(this);
        accLbl.setText("Aceitas hoje");
        accLbl.setTextColor(InkTheme.ACCENT_SLATE);
        accLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        accLbl.setTypeface(null, Typeface.BOLD);
        accLbl.setPadding(0, 0, 0, dp(6));
        homeAcceptedDigits = new InkDigitBlocksView(this, 3, "✓", InkTheme.ACCENT_GREEN);
        acceptCard.addView(accLbl);
        acceptCard.addView(homeAcceptedDigits);
        InkTheme.attachSpringPress(acceptCard, () -> bottomNav.selectTab(3, true, true));

        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(dp(76), LinearLayout.LayoutParams.MATCH_PARENT);
        bLp.rightMargin = dp(10);
        miniRow.addView(barsBox, bLp);
        miniRow.addView(acceptCard, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.MATCH_PARENT, 1f));
        rightCol.addView(miniRow, mrLp);

        // Sub-linha base: Modo Turbo + Simulador
        LinearLayout quickCard = makeBentoContainer(InkTheme.CARD_LIGHT, 20);
        quickCard.setPadding(dp(12), dp(10), dp(12), dp(12));

        LinearLayout turboLine = new LinearLayout(this);
        turboLine.setOrientation(LinearLayout.HORIZONTAL);
        turboLine.setGravity(Gravity.CENTER_VERTICAL);
        TextView tLbl = new TextView(this);
        tLbl.setText("Modo Turbo");
        tLbl.setTextColor(InkTheme.INK_DARK);
        tLbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        tLbl.setTypeface(null, Typeface.BOLD);
        homeTurboToggle = new InkToggleView(this);
        homeTurboToggle.setUseGreenAccent(true);
        homeTurboToggle.setOnCheckedChangeListener((t, checked) -> {
            config.turboMode = checked;
            config.save();
            syncRuleControlsFromConfig();
            refreshUi();
        });
        turboLine.addView(tLbl, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        turboLine.addView(homeTurboToggle);
        quickCard.addView(turboLine);

        TextView simQuickBtn = InkTheme.makeButton(this, "Testar no Simulador →",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, 40,
                () -> startActivity(new Intent(this, SimulatorActivity.class)));
        LinearLayout.LayoutParams sqLp = (LinearLayout.LayoutParams) simQuickBtn.getLayoutParams();
        sqLp.topMargin = dp(10);
        quickCard.addView(simQuickBtn, sqLp);

        rightCol.addView(quickCard, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        LinearLayout.LayoutParams nColLp = new LinearLayout.LayoutParams(dp(102), LinearLayout.LayoutParams.MATCH_PARENT);
        nColLp.rightMargin = dp(10);
        row3.addView(nightWrap, nColLp);
        row3.addView(rightCol, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(row3, r3Lp);

        // Linha 4: Barra de progresso em capsula + Ilustracao vetorial do motorista
        LinearLayout row4 = new LinearLayout(this);
        row4.setOrientation(LinearLayout.HORIZONTAL);
        row4.setGravity(Gravity.CENTER_VERTICAL);

        LinearLayout leftProg = new LinearLayout(this);
        leftProg.setOrientation(LinearLayout.VERTICAL);

        homeSetupBar = new InkCapsuleProgressView(this);
        leftProg.addView(homeSetupBar, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(24)));

        homeSetupLabel = new TextView(this);
        homeSetupLabel.setText("Setup: 0/5 etapas prontas");
        homeSetupLabel.setTextColor(InkTheme.INK_DARK);
        homeSetupLabel.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        homeSetupLabel.setTypeface(null, Typeface.BOLD);
        homeSetupLabel.setPadding(dp(2), dp(6), 0, dp(8));
        leftProg.addView(homeSetupLabel);

        TextView shareHelpBtn = InkTheme.makeCompactButton(this, "? Guia Tela Inteira",
                InkTheme.CARD_LIGHT, InkTheme.INK_DARK, InkTheme.INK_DARK,
                this::showScreenShareGuideDialog);
        leftProg.addView(shareHelpBtn, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT));

        InkSpriteView heroIllus = new InkSpriteView(
                this,
                new String[]{"nb_car_01", "nb_car_02", "nb_car_03", "nb_car_04"},
                InkIllustrationView.MODE_DRIVER_HERO);

        LinearLayout.LayoutParams lp4 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.0f);
        lp4.rightMargin = dp(8);
        row4.addView(leftProg, lp4);

        if (InkTheme.isDarkMode() && heroIllus.hasNanoBananaAssets()) {
            FrameLayout heroWrap = new FrameLayout(this);
            heroWrap.setPadding(dp(6), dp(6), dp(6), dp(8));
            heroWrap.setBackground(InkTheme.createBentoCard(this, 0xFFE6E7E8, InkTheme.INK_DARK, 18f, 2.5f));
            heroWrap.addView(heroIllus, new FrameLayout.LayoutParams(
                    FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));
            row4.addView(heroWrap, new LinearLayout.LayoutParams(0, dp(96), 1.0f));
        } else {
            row4.addView(heroIllus, new LinearLayout.LayoutParams(0, dp(96), 1.0f));
        }
        root.addView(row4);

        return root;
    }

    // ==================== ABA 1: REGRAS ====================

    private LinearLayout buildRulesTab() {
        LinearLayout root = makeTabContainer();

        // Card 1: Regra de Aceite
        LinearLayout ruleCard = makeSectionCard("Regra de Aceite");

        rulesTurboToggle = new InkToggleView(this);
        rulesTurboToggle.setUseGreenAccent(true);
        rulesTurboToggle.setOnCheckedChangeListener((t, checked) -> {
            config.turboMode = checked;
            config.save();
            homeTurboToggle.setChecked(checked, true);
            InkTheme.animateReveal(filterContainer, !checked);
            refreshUi();
        });
        ruleCard.addView(makeToggleRow("Modo Turbo", "Aceitar qualquer corrida na hora", rulesTurboToggle));

        filterContainer = new LinearLayout(this);
        filterContainer.setOrientation(LinearLayout.VERTICAL);
        filterContainer.setPadding(0, dp(8), 0, 0);

        // Valor minimo com botoes - / +
        minPriceToggle = new InkToggleView(this);
        minPriceToggle.setOnCheckedChangeListener((t, checked) -> {
            config.filterMinPriceEnabled = checked;
            config.save();
        });
        filterContainer.addView(makeToggleRow("Valor mínimo (R$)", "Ignora corridas abaixo deste valor", minPriceToggle));
        minPriceInput = makePaperDecimalInput();
        minPriceInput.addTextChangedListener(new SimpleTextWatcher(s -> {
            if (updatingInputs) return;
            Float v = parseFloatSafe(s);
            if (v != null && v >= 0f) {
                config.minPrice = v;
                config.save();
            }
        }));
        filterContainer.addView(makeStepperRow(minPriceInput,
                () -> adjustMinPrice(-1.0f), () -> adjustMinPrice(1.0f)));

        // Distancia maxima com botoes - / +
        maxDistToggle = new InkToggleView(this);
        maxDistToggle.setOnCheckedChangeListener((t, checked) -> {
            config.filterMaxDistEnabled = checked;
            config.save();
        });
        filterContainer.addView(makeToggleRow("Distância máx. embarque (km)", "Ignora embarques muito longe", maxDistToggle));
        maxDistInput = makePaperDecimalInput();
        maxDistInput.addTextChangedListener(new SimpleTextWatcher(s -> {
            if (updatingInputs) return;
            Float v = parseFloatSafe(s);
            if (v != null && v > 0f) {
                config.maxDistKm = v;
                config.save();
            }
        }));
        filterContainer.addView(makeStepperRow(maxDistInput,
                () -> adjustMaxDist(-0.5f), () -> adjustMaxDist(0.5f)));

        blockCashToggle = new InkToggleView(this);
        blockCashToggle.setOnCheckedChangeListener((t, checked) -> {
            config.blockCashEnabled = checked;
            config.save();
        });
        filterContainer.addView(makeToggleRow("Ignorar corridas em Dinheiro",
                "Segurança à noite — aceita Cartão/Pix", blockCashToggle));

        blockCategoriesToggle = new InkToggleView(this);
        blockCategoriesToggle.setOnCheckedChangeListener((t, checked) -> {
            config.blockCategoriesEnabled = checked;
            config.save();
            InkTheme.animateReveal(blockedCategoriesInput, checked);
        });
        filterContainer.addView(makeToggleRow("Ignorar categorias / chips",
                "Separe termos por vírgula (ex.: Via central, Entrega)", blockCategoriesToggle));

        blockedCategoriesInput = new EditText(this);
        blockedCategoriesInput.setTextColor(InkTheme.INK_DARK);
        blockedCategoriesInput.setHint("Via central, Entrega");
        blockedCategoriesInput.setHintTextColor(InkTheme.INK_MUTED);
        blockedCategoriesInput.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        blockedCategoriesInput.setBackground(InkTheme.createPill(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 12f));
        blockedCategoriesInput.setPadding(dp(12), dp(8), dp(12), dp(8));
        LinearLayout.LayoutParams bcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(40));
        bcLp.bottomMargin = dp(8);
        blockedCategoriesInput.setLayoutParams(bcLp);
        blockedCategoriesInput.addTextChangedListener(new SimpleTextWatcher(s -> {
            if (updatingInputs) return;
            config.blockedCategoriesCsv = s;
            config.save();
        }));
        filterContainer.addView(blockedCategoriesInput);

        autoDeclineToggle = new InkToggleView(this);
        autoDeclineToggle.setOnCheckedChangeListener((t, checked) -> {
            config.autoDeclineOnFilterFail = checked;
            config.save();
        });
        filterContainer.addView(makeToggleRow("Recusar automático (arrastar p/ ✕)",
                "Desliza para a esquerda se reprovar nos filtros", autoDeclineToggle));

        strictToggle = new InkToggleView(this);
        strictToggle.setOnCheckedChangeListener((t, checked) -> {
            config.strictFilterOnUnreadable = checked;
            config.save();
        });
        filterContainer.addView(makeToggleRow("Modo seguro", "Se não ler valor/distância, não aceitar", strictToggle));

        ruleCard.addView(filterContainer);
        root.addView(ruleCard);

        // Card 2: Dinamica do Arrasto
        LinearLayout gestureCard = makeSectionCard("Dinâmica do Arrasto");

        durationValueView = makeSubLabel("");
        gestureCard.addView(durationValueView);
        durationSlider = new InkCapsuleProgressView(this);
        durationSlider.setInteractive(true);
        durationSlider.setOnProgressChangeListener((p, fromUser) -> {
            if (!fromUser) return;
            config.swipeDurationMs = 80 + Math.round(p * 370f);
            config.save();
            updateSliderLabels();
        });
        LinearLayout.LayoutParams dsLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(28));
        dsLp.bottomMargin = dp(10);
        gestureCard.addView(durationSlider, dsLp);

        cooldownValueView = makeSubLabel("");
        gestureCard.addView(cooldownValueView);
        cooldownSlider = new InkCapsuleProgressView(this);
        cooldownSlider.setInteractive(true);
        cooldownSlider.setOnProgressChangeListener((p, fromUser) -> {
            if (!fromUser) return;
            config.cooldownMs = 1500 + Math.round(p * 65f) * 100;
            config.save();
            updateSliderLabels();
        });
        LinearLayout.LayoutParams csLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(28));
        csLp.bottomMargin = dp(10);
        gestureCard.addView(cooldownSlider, csLp);

        onlyUrbanoToggle = new InkToggleView(this);
        onlyUrbanoToggle.setOnCheckedChangeListener((t, checked) -> {
            config.onlyUrbanoPackage = checked;
            config.save();
        });
        gestureCard.addView(makeToggleRow("Somente Urbano Norte", "Ativo no Urbano Norte e Simulador", onlyUrbanoToggle));

        autoCenterToggle = new InkToggleView(this);
        autoCenterToggle.setOnCheckedChangeListener((t, checked) -> {
            config.autoCenterOnGreenRing = checked;
            config.save();
        });
        gestureCard.addView(makeToggleRow("Auto-centralizar no carrinho", "Trava no anel verde em tempo real", autoCenterToggle));
        root.addView(gestureCard);

        // Card 3: Fundo 3D Interativo (Tesla Model 3)
        LinearLayout card3d = makeSectionCard("Fundo 3D Interativo (Tesla Model 3)");
        enable3dToggle = new InkToggleView(this);
        enable3dToggle.setUseGreenAccent(true);
        enable3dToggle.setOnCheckedChangeListener((t, checked) -> {
            config.enable3dBackground = checked;
            config.save();
            InkTheme.setGlass3dMode(checked);
            savedTabIndex = currentTab;
            preserving3dForRecreate = true;
            if (checked && (shared3dView == null || !shared3dView.isViewerReady())) {
                BotState.splashShownOnce = false;
            }
            recreate();
            overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        });
        card3d.addView(makeToggleRow("Ativar Carro 3D no fundo",
                "Transita câmera por aba e pausa em 2º plano", enable3dToggle));

        yaw3dBtn = InkTheme.makeCompactButton(this, "Ajustar ângulo 3D (+45°) • " + config.model3dYawOffsetDeg + "°",
                InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK, () -> {
                    config.model3dYawOffsetDeg = (config.model3dYawOffsetDeg + 45) % 360;
                    config.save();
                    yaw3dBtn.setText("Ajustar ângulo 3D (+45°) • " + config.model3dYawOffsetDeg + "°");
                    if (car3dView != null) {
                        car3dView.setYawOffset(config.model3dYawOffsetDeg);
                    }
                });
        LinearLayout.LayoutParams yLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(38));
        yLp.topMargin = dp(8);
        card3d.addView(yaw3dBtn, yLp);
        root.addView(card3d);

        // Card 4: Auto-calibracao Universal + Calibracao na Tela
        LinearLayout calibCard = makeSectionCard("Otimização por Aparelho & Calibração");
        deviceProfileDetailsView = new TextView(this);
        deviceProfileDetailsView.setTextColor(InkTheme.INK_SOFT);
        deviceProfileDetailsView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        deviceProfileDetailsView.setPadding(0, 0, 0, dp(8));
        calibCard.addView(deviceProfileDetailsView);

        LinearLayout perfRow = new LinearLayout(this);
        perfRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams prLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        prLp.bottomMargin = dp(10);
        String[] perfNames = new String[]{"Auto", "Eco", "Equil.", "Máx"};
        for (int i = 0; i < 4; i++) {
            final int idx = i;
            TextView pb = InkTheme.makeCompactButton(this, perfNames[i],
                    InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK, () -> {
                        config.perfProfile = idx;
                        config.save();
                        deviceProfile = DeviceProfiler.inspect(this, config.perfProfile);
                        updatePerfProfileButtons();
                    });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(36), 1f);
            if (i > 0) lp.leftMargin = dp(5);
            perfRow.addView(pb, lp);
            perfProfileButtons[i] = pb;
        }
        calibCard.addView(perfRow, prLp);

        LinearLayout btnRow = new LinearLayout(this);
        btnRow.setOrientation(LinearLayout.HORIZONTAL);
        TextView calibBtn = InkTheme.makeButton(this, "Calibrar na Tela",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, 44, () -> {
                    if (!BotState.capturing) {
                        Toast.makeText(this, "Inicie a captura primeiro para calibrar sobre a tela.", Toast.LENGTH_SHORT).show();
                        return;
                    }
                    Intent i = new Intent(this, ScreenCaptureService.class);
                    i.setAction(ScreenCaptureService.ACTION_OPEN_CALIBRATION);
                    startService(i);
                });
        TextView resetBtn = InkTheme.makeButton(this, "Restaurar Padrão",
                InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK, 44, () -> {
                    config.resetCalibration();
                    Toast.makeText(this, "Posição padrão restaurada.", Toast.LENGTH_SHORT).show();
                    BotState.addLog("Calibração restaurada para o padrão Urbano Norte.");
                });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b1.rightMargin = dp(6);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(44), 1f);
        b2.leftMargin = dp(6);
        btnRow.addView(calibBtn, b1);
        btnRow.addView(resetBtn, b2);
        calibCard.addView(btnRow);
        root.addView(calibCard);

        return root;
    }

    // ==================== ABA 2: PERMISSOES ====================

    private LinearLayout buildPermissionsTab() {
        LinearLayout root = makeTabContainer();

        // Card Progresso + Botao Assistente
        LinearLayout progCard = makeSectionCard("Assistente Android 14–16");
        permProgressTitle = new TextView(this);
        permProgressTitle.setTextColor(InkTheme.INK_SOFT);
        permProgressTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        permProgressTitle.setTypeface(null, Typeface.BOLD);
        permProgressTitle.setPadding(0, 0, 0, dp(6));
        progCard.addView(permProgressTitle);

        permProgressBar = new InkCapsuleProgressView(this);
        LinearLayout.LayoutParams pbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(24));
        pbLp.bottomMargin = dp(8);
        progCard.addView(permProgressBar, pbLp);

        permStatusHint = new TextView(this);
        permStatusHint.setTextColor(InkTheme.INK_SOFT);
        permStatusHint.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        permStatusHint.setPadding(0, 0, 0, dp(10));
        progCard.addView(permStatusHint);

        wizardNextBtn = InkTheme.makeButton(this, "CONFIGURAR PRÓXIMO PASSO →",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, 46, this::runNextWizardStep);
        progCard.addView(wizardNextBtn);
        root.addView(progCard);

        // 5 Cards individuais limpos
        root.addView(buildPermStepCard("1", "Notificações", "Serviço em 1º plano e atalhos guia",
                "Permitir", this::triggerNotificationStep, badge -> notifBadge = badge, null));

        root.addView(buildPermStepCard("2", "Sobreposição", "Botão flutuante sobre o Urbano Norte",
                "Ativar", this::triggerOverlayStep, badge -> overlayBadge = badge, null));

        root.addView(buildPermStepCard("3", "Bateria sem Restrições", "Evita o sistema pausar o serviço",
                "Liberar", this::triggerBatteryStep, badge -> batteryBadge = badge, null));

        // Card 4: Acessibilidade com sub-acao Desbloquear ⋮
        LinearLayout accessExtra = new LinearLayout(this);
        accessExtra.setOrientation(LinearLayout.HORIZONTAL);
        accessExtra.setGravity(Gravity.CENTER_VERTICAL);
        accessExtra.setPadding(0, dp(8), 0, 0);

        accessSubText = new TextView(this);
        accessSubText.setText("Fluxo guiado em 3 etapas diretas para Android 16.");
        accessSubText.setTextColor(InkTheme.INK_SOFT);
        accessSubText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        TextView unlockBtn = InkTheme.makeCompactButton(this, "Desbloquear ⋮",
                InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER, InkTheme.ACCENT_AMBER,
                this::triggerRestrictedUnlockStep);
        accessExtra.addView(accessSubText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        accessExtra.addView(unlockBtn);

        root.addView(buildPermStepCard("4", "Acessibilidade", "Executa o arrasto realista no botão",
                "Guia 3 etapas", this::triggerAccessibilityStep, badge -> accessBadge = badge, accessExtra));

        root.addView(buildPermStepCard("5", "Compartilhamento", "Captura Tela Inteira (Android 14–16)",
                "Guiar", this::showScreenShareGuideDialog, badge -> shareBadge = badge, null));

        return root;
    }

    // ==================== ABA 3: ATIVIDADE ====================

    private LinearLayout buildActivityTab() {
        LinearLayout root = makeTabContainer();

        // Seletor segmentado: Urbano Norte (Real) vs Simulador (Testes)
        LinearLayout segWrap = new LinearLayout(this);
        segWrap.setOrientation(LinearLayout.HORIZONTAL);
        segWrap.setPadding(dp(5), dp(5), dp(5), dp(7));
        segWrap.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_DARK, 18f, 2.5f));
        LinearLayout.LayoutParams segLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        segLp.bottomMargin = dp(12);

        activityTabRealBtn = InkTheme.makeCompactButton(this, "Urbano Norte (Real)",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, Color.TRANSPARENT, () -> {
                    if (viewingSimActivity) {
                        viewingSimActivity = false;
                        refreshUi();
                    }
                });
        activityTabSimBtn = InkTheme.makeCompactButton(this, "Simulador (Testes)",
                Color.TRANSPARENT, InkTheme.INK_SOFT, Color.TRANSPARENT, () -> {
                    if (!viewingSimActivity) {
                        viewingSimActivity = true;
                        refreshUi();
                    }
                });

        LinearLayout.LayoutParams trLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        trLp.rightMargin = dp(4);
        LinearLayout.LayoutParams tsLp = new LinearLayout.LayoutParams(0, dp(38), 1f);
        tsLp.leftMargin = dp(4);
        segWrap.addView(activityTabRealBtn, trLp);
        segWrap.addView(activityTabSimBtn, tsLp);
        root.addView(segWrap, segLp);

        // Linha de contadores em bloquinhos
        LinearLayout countRow = new LinearLayout(this);
        countRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crLp.bottomMargin = dp(12);

        LinearLayout accCard = makeBentoContainer(InkTheme.CARD_LIGHT, 20);
        accCard.setPadding(dp(12), dp(12), dp(12), dp(14));
        activityAcceptedTitle = new TextView(this);
        activityAcceptedTitle.setText("Aceitas (Real)");
        activityAcceptedTitle.setTextColor(InkTheme.INK_SOFT);
        activityAcceptedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        activityAcceptedTitle.setTypeface(null, Typeface.BOLD);
        activityAcceptedTitle.setPadding(0, 0, 0, dp(8));
        activityAcceptedDigits = new InkDigitBlocksView(this, 3, "✓", InkTheme.ACCENT_GREEN);
        accCard.addView(activityAcceptedTitle);
        accCard.addView(activityAcceptedDigits);

        LinearLayout skpCard = makeBentoContainer(InkTheme.CARD_LIGHT, 20);
        skpCard.setPadding(dp(12), dp(12), dp(12), dp(14));
        activitySkippedTitle = new TextView(this);
        activitySkippedTitle.setText("Ignoradas (Real)");
        activitySkippedTitle.setTextColor(InkTheme.INK_SOFT);
        activitySkippedTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        activitySkippedTitle.setTypeface(null, Typeface.BOLD);
        activitySkippedTitle.setPadding(0, 0, 0, dp(8));
        activitySkippedDigits = new InkDigitBlocksView(this, 3, "✕", InkTheme.ACCENT_AMBER);
        skpCard.addView(activitySkippedTitle);
        skpCard.addView(activitySkippedDigits);

        LinearLayout.LayoutParams l1 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l1.rightMargin = dp(6);
        LinearLayout.LayoutParams l2 = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        l2.leftMargin = dp(6);
        countRow.addView(accCard, l1);
        countRow.addView(skpCard, l2);
        root.addView(countRow, crLp);

        // Card Ultimo evento + barras
        LinearLayout lastCard = makeBentoContainer(InkTheme.CARD_LIGHT, 20);
        lastCard.setOrientation(LinearLayout.HORIZONTAL);
        lastCard.setGravity(Gravity.CENTER_VERTICAL);
        lastCard.setPadding(dp(12), dp(12), dp(12), dp(14));
        LinearLayout.LayoutParams lcLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lcLp.bottomMargin = dp(12);

        activityMiniBars = new InkIllustrationView(this, InkIllustrationView.MODE_MINI_BARS);
        LinearLayout lastTexts = new LinearLayout(this);
        lastTexts.setOrientation(LinearLayout.VERTICAL);
        lastTexts.setPadding(dp(12), 0, 0, 0);
        TextView ltHead = new TextView(this);
        ltHead.setText("Último evento");
        ltHead.setTextColor(InkTheme.ACCENT_SLATE);
        ltHead.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11.5f);
        ltHead.setTypeface(null, Typeface.BOLD);
        activityLastSummary = new TextView(this);
        activityLastSummary.setText("Aguardando corrida no Urbano Norte...");
        activityLastSummary.setTextColor(InkTheme.INK_DARK);
        activityLastSummary.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        activityLastSummary.setPadding(0, dp(4), 0, 0);
        lastTexts.addView(ltHead);
        lastTexts.addView(activityLastSummary);

        lastCard.addView(activityMiniBars, new LinearLayout.LayoutParams(dp(58), dp(58)));
        lastCard.addView(lastTexts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        root.addView(lastCard, lcLp);

        // Card Historico
        LinearLayout logCard = makeBentoContainer(InkTheme.CARD_LIGHT, 22f);
        logCard.setPadding(dp(14), dp(14), dp(14), dp(16));
        LinearLayout.LayoutParams lCardLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lCardLp.bottomMargin = dp(12);
        logCard.setLayoutParams(lCardLp);

        activityHistoryTitle = new TextView(this);
        activityHistoryTitle.setText("Histórico • Urbano Norte (Real)");
        activityHistoryTitle.setTextColor(InkTheme.INK_DARK);
        activityHistoryTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        activityHistoryTitle.setTypeface(null, Typeface.BOLD);
        activityHistoryTitle.setPadding(0, 0, 0, dp(10));
        logCard.addView(activityHistoryTitle);

        logView = new TextView(this);
        logView.setTextColor(InkTheme.INK_DARK);
        logView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        logView.setTypeface(Typeface.MONOSPACE);
        logView.setBackground(InkTheme.createPill(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 14f));
        logView.setPadding(dp(12), dp(12), dp(12), dp(12));
        logCard.addView(logView);

        TextView clearBtn = InkTheme.makeCompactButton(this, "Limpar esta aba",
                InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK,
                () -> BotState.clearChannel(viewingSimActivity));
        LinearLayout.LayoutParams clLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        clLp.topMargin = dp(10);
        clLp.gravity = Gravity.END;
        logCard.addView(clearBtn, clLp);
        root.addView(logCard);

        return root;
    }

    // ==================== MOLDURA DE PAINEL AUTOMOTIVO (ABA 4) ====================

    private View buildDashboardActivityWrapper(LinearLayout innerContent) {
        // Container externo alinhado em coordenadas reais da tela para travar sobre o touchscreen 3D do Tesla
        FrameLayout outer = new FrameLayout(this);
        outer.setBackgroundColor(Color.TRANSPARENT);
        outer.setClipChildren(false);
        outer.setClipToPadding(false);
        outer.setPadding(config.enable3dBackground ? 0 : dp(12),
                config.enable3dBackground ? 0 : dp(8),
                config.enable3dBackground ? 0 : dp(12),
                config.enable3dBackground ? 0 : dp(8));
        dashboardOuterContainer = outer;

        // Moldura automotiva 100% opaca cobrindo exatamente a tela central 15" do Tesla Model 3
        LinearLayout bezel = new LinearLayout(this);
        bezel.setOrientation(LinearLayout.VERTICAL);
        bezel.setBackground(InkTheme.createBentoCard(this, 0xFF101317, 0xFF39414A, 14f, 3f));
        bezel.setPadding(dp(5), dp(5), dp(5), dp(6));
        bezel.setCameraDistance(9000f * getResources().getDisplayMetrics().density);

        // Barra superior do display central Tesla
        LinearLayout consoleTop = new LinearLayout(this);
        consoleTop.setOrientation(LinearLayout.HORIZONTAL);
        consoleTop.setGravity(Gravity.CENTER_VERTICAL);
        consoleTop.setPadding(dp(6), dp(1), dp(4), dp(6));

        TextView dot = new TextView(this);
        dot.setText("●");
        dot.setTextColor(InkTheme.ACCENT_GREEN);
        dot.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);

        TextView consoleTitle = new TextView(this);
        consoleTitle.setText("  PAINEL CENTRAL");
        consoleTitle.setTextColor(0xFFD5DCE2);
        consoleTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        consoleTitle.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        dashboardCamBadge = new TextView(this);
        dashboardCamBadge.setText(config.enable3dBackground ? "● FIXO 3D" : "PLANO");
        dashboardCamBadge.setTextColor(config.enable3dBackground ? InkTheme.ACCENT_GREEN : 0xFF8B95A0);
        dashboardCamBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8.5f);
        dashboardCamBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        dashboardCamBadge.setPadding(0, 0, dp(6), 0);

        TextView adjustBtn = makeDashMiniChip("⊞ Ajustar", false, () -> {
            if (dashboardCalibBar != null) {
                boolean show = dashboardCalibBar.getVisibility() != View.VISIBLE;
                dashboardCalibBar.setVisibility(show ? View.VISIBLE : View.GONE);
            }
        });

        consoleTop.addView(dot);
        consoleTop.addView(consoleTitle, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        consoleTop.addView(dashboardCamBadge);
        if (config.enable3dBackground) {
            consoleTop.addView(adjustBtn);
        }
        bezel.addView(consoleTop);

        // Micro-barra de ajuste fino do enquadramento no painel do Tesla (oculta por padrao)
        dashboardCalibBar = new LinearLayout(this);
        dashboardCalibBar.setOrientation(LinearLayout.VERTICAL);
        dashboardCalibBar.setBackground(InkTheme.createPill(this, 0xFF1D2228, 0xFF39414A, 11f));
        dashboardCalibBar.setPadding(dp(6), dp(5), dp(6), dp(5));
        dashboardCalibBar.setVisibility(View.GONE);
        LinearLayout.LayoutParams cbLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cbLp.bottomMargin = dp(6);

        LinearLayout calibRow = new LinearLayout(this);
        calibRow.setOrientation(LinearLayout.HORIZONTAL);
        calibRow.setGravity(Gravity.CENTER_VERTICAL);

        calibRow.addView(makeDashMiniChip("↑", true, () -> nudgeDashFrame(-12, 0f, 0f)));
        calibRow.addView(makeDashMiniChip("↓", true, () -> nudgeDashFrame(12, 0f, 0f)));
        calibRow.addView(makeDashMiniChip("−H", true, () -> nudgeDashFrame(0, -0.04f, 0f)));
        calibRow.addView(makeDashMiniChip("+H", true, () -> nudgeDashFrame(0, 0.04f, 0f)));
        calibRow.addView(makeDashMiniChip("Z−", true, () -> nudgeDashFrame(0, 0f, -0.12f)));
        calibRow.addView(makeDashMiniChip("Z+", true, () -> nudgeDashFrame(0, 0f, 0.12f)));
        calibRow.addView(makeDashMiniChip("↺", true, () -> {
            config.dashOffsetYDp = 0;
            config.dashHeightFrac = 0.56f;
            config.dashCamZoom = 1.0f;
            config.save();
            hasProjectedDashRect = false;
            applyDashboardLayout();
            if (car3dView != null) car3dView.setDashZoom(config.dashCamZoom);
        }));

        dashboardCalibInfo = new TextView(this);
        dashboardCalibInfo.setTextColor(0xFF9EA8B3);
        dashboardCalibInfo.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        dashboardCalibInfo.setTypeface(Typeface.MONOSPACE);
        dashboardCalibInfo.setGravity(Gravity.CENTER);
        dashboardCalibInfo.setPadding(0, dp(3), 0, 0);

        dashboardCalibBar.addView(calibRow);
        dashboardCalibBar.addView(dashboardCalibInfo);
        bezel.addView(dashboardCalibBar, cbLp);

        // Tela interna 100% opaca com ScrollView travado dentro do painel (perspectiva 3D fixa!)
        FrameLayout screenGlass = new FrameLayout(this);
        screenGlass.setBackground(InkTheme.createPill(this, InkTheme.BG_PAPER, 0xFF2B3137, 13f));

        innerContent.setPadding(dp(8), dp(8), dp(8), dp(12));
        ScrollView internalScroll = new ScrollView(this);
        internalScroll.setFillViewport(true);
        internalScroll.setOverScrollMode(View.OVER_SCROLL_NEVER);
        internalScroll.setVerticalScrollBarEnabled(false);
        internalScroll.addView(innerContent);
        screenGlass.addView(internalScroll, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        bezel.addView(screenGlass, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        dashboardBezelCard = bezel;
        FrameLayout.LayoutParams bezelLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT,
                config.enable3dBackground ? dp(300) : FrameLayout.LayoutParams.MATCH_PARENT,
                config.enable3dBackground ? (Gravity.TOP | Gravity.START) : Gravity.CENTER);
        outer.addView(bezel, bezelLp);

        // HUD no para-brisa (acima do painel) + Console de atalhos (abaixo do painel) no modo 3D
        dashboardHudTop = buildCockpitHudTop();
        dashboardHudTop.setVisibility(config.enable3dBackground ? View.VISIBLE : View.GONE);
        outer.addView(dashboardHudTop, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));

        dashboardConsoleBottom = buildCockpitConsoleBottom();
        dashboardConsoleBottom.setVisibility(config.enable3dBackground ? View.VISIBLE : View.GONE);
        outer.addView(dashboardConsoleBottom, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.START));

        outer.addOnLayoutChangeListener((v, l, t, r, b, ol, ot, or2, ob) -> {
            if ((b - t) != (ob - ot) || (r - l) != (or2 - ol)) {
                applyDashboardLayout();
            }
        });
        updateDashboardCalibInfo();
        return outer;
    }

    private LinearLayout buildCockpitHudTop() {
        LinearLayout hud = new LinearLayout(this);
        hud.setOrientation(LinearLayout.VERTICAL);
        hud.setBackground(InkTheme.createPill(this, 0xAA10161D, 0x667FA4C8, 16f));
        hud.setPadding(dp(12), dp(8), dp(12), dp(9));

        // Linha 1 do HUD: Status ao vivo + Cronometro/Hora + Modo
        LinearLayout topLine = new LinearLayout(this);
        topLine.setOrientation(LinearLayout.HORIZONTAL);
        topLine.setGravity(Gravity.CENTER_VERTICAL);

        hudStatusText = new TextView(this);
        hudStatusText.setText("○ AGUARDANDO");
        hudStatusText.setTextColor(0xFFD9E6F2);
        hudStatusText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10f);
        hudStatusText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        hudClockText = new TextView(this);
        hudClockText.setText("00:00:00");
        hudClockText.setTextColor(0xFFFFFFFF);
        hudClockText.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        hudClockText.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hudClockText.setPadding(dp(8), 0, dp(8), 0);

        hudModeBadge = new TextView(this);
        hudModeBadge.setText("TURBO");
        hudModeBadge.setTextColor(0xFF10161D);
        hudModeBadge.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9f);
        hudModeBadge.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);
        hudModeBadge.setPadding(dp(7), dp(2.5f), dp(7), dp(2.5f));
        hudModeBadge.setBackground(InkTheme.createPill(this, 0xFF34D399, Color.TRANSPARENT, 99f));

        topLine.addView(hudStatusText, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        topLine.addView(hudClockText);
        topLine.addView(hudModeBadge);
        hud.addView(topLine);

        // Linha 2 do HUD: Telemetria rapida (Aceitas / Ignoradas / Taxa)
        LinearLayout statsLine = new LinearLayout(this);
        statsLine.setOrientation(LinearLayout.HORIZONTAL);
        statsLine.setPadding(0, dp(6), 0, 0);

        hudAcceptedVal = makeHudStatColumn(statsLine, "ACEITAS", 0xFF34D399);
        hudSkippedVal = makeHudStatColumn(statsLine, "IGNORADAS", 0xFFFBBF24);
        hudRateVal = makeHudStatColumn(statsLine, "TAXA ACEITE", 0xFF93C5FD);

        hud.addView(statsLine);
        return hud;
    }

    private TextView makeHudStatColumn(LinearLayout parent, String label, int valueColor) {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setGravity(Gravity.CENTER_HORIZONTAL);
        col.setBackground(InkTheme.createPill(this, 0x441F2B38, 0x337FA4C8, 10f));
        col.setPadding(dp(4), dp(4), dp(4), dp(4));

        TextView lbl = new TextView(this);
        lbl.setText(label);
        lbl.setTextColor(0xFF9BB2C8);
        lbl.setTextSize(TypedValue.COMPLEX_UNIT_SP, 8f);
        lbl.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        TextView val = new TextView(this);
        val.setText("0");
        val.setTextColor(valueColor);
        val.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        val.setTypeface(Typeface.MONOSPACE, Typeface.BOLD);

        col.addView(lbl);
        col.addView(val);

        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f);
        if (parent.getChildCount() > 0) lp.leftMargin = dp(6);
        parent.addView(col, lp);
        return val;
    }

    private LinearLayout buildCockpitConsoleBottom() {
        LinearLayout console = new LinearLayout(this);
        console.setOrientation(LinearLayout.VERTICAL);
        console.setBackground(InkTheme.createBentoCard(this, 0xE213181E, 0xFF39424C, 16f, 3f));
        console.setPadding(dp(9), dp(8), dp(9), dp(9));

        // Linha 1 do console: Alternar canal Real vs Simulador
        LinearLayout chRow = new LinearLayout(this);
        chRow.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams crLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        crLp.bottomMargin = dp(6);

        consoleRealBtn = makeConsoleButton("● Urbano Norte (Real)", 0xFF1F9D55, 0xFFFFFFFF, () -> {
            if (viewingSimActivity) {
                viewingSimActivity = false;
                refreshUi();
            }
        });
        consoleSimBtn = makeConsoleButton("◎ Simulador (Testes)", 0xFF232A32, 0xFFB5C0CB, () -> {
            if (!viewingSimActivity) {
                viewingSimActivity = true;
                refreshUi();
            }
        });
        LinearLayout.LayoutParams b1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        b1.rightMargin = dp(5);
        LinearLayout.LayoutParams b2 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        b2.leftMargin = dp(5);
        chRow.addView(consoleRealBtn, b1);
        chRow.addView(consoleSimBtn, b2);
        console.addView(chRow, crLp);

        // Linha 2 do console: Acoes rapidas (Simulador, Modo Turbo, Limpar)
        LinearLayout actRow = new LinearLayout(this);
        actRow.setOrientation(LinearLayout.HORIZONTAL);

        TextView simBtn = makeConsoleButton("▶ Simulador", 0xFF232B34, 0xFFE6ECF2,
                () -> startActivity(new Intent(this, SimulatorActivity.class)));
        consoleTurboBtn = makeConsoleButton("⚡ Turbo: ON", 0xFF1D3329, 0xFF34D399, () -> {
            config.turboMode = !config.turboMode;
            config.save();
            syncRuleControlsFromConfig();
            refreshUi();
        });
        TextView clearBtn = makeConsoleButton("⌫ Limpar", 0xFF2A2124, 0xFFF8A5A5,
                () -> BotState.clearChannel(viewingSimActivity));

        LinearLayout.LayoutParams a1 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        a1.rightMargin = dp(4);
        LinearLayout.LayoutParams a2 = new LinearLayout.LayoutParams(0, dp(34), 1f);
        a2.leftMargin = dp(2);
        a2.rightMargin = dp(2);
        LinearLayout.LayoutParams a3 = new LinearLayout.LayoutParams(0, dp(34), 0.85f);
        a3.leftMargin = dp(4);
        actRow.addView(simBtn, a1);
        actRow.addView(consoleTurboBtn, a2);
        actRow.addView(clearBtn, a3);
        console.addView(actRow);
        return console;
    }

    private TextView makeConsoleButton(String label, int bg, int fg, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(fg);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 10.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setBackground(InkTheme.createPill(this, bg, 0xFF434E5A, 10f));
        InkTheme.attachSpringPress(tv, onClick);
        return tv;
    }

    private TextView makeDashMiniChip(String label, boolean weighted, Runnable onClick) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(0xFFE6ECF2);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 9.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setGravity(Gravity.CENTER);
        tv.setPadding(weighted ? dp(2) : dp(7), dp(5), weighted ? dp(2) : dp(7), dp(5));
        tv.setBackground(InkTheme.createPill(this, 0xFF283038, 0xFF47525E, 8f));
        LinearLayout.LayoutParams lp = weighted
                ? new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
                : new LinearLayout.LayoutParams(LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.rightMargin = weighted ? dp(3) : 0;
        tv.setLayoutParams(lp);
        InkTheme.attachSpringPress(tv, onClick);
        return tv;
    }

    private void nudgeDashFrame(int deltaYDp, float deltaHeightFrac, float deltaZoom) {
        config.dashOffsetYDp = Math.max(-140, Math.min(140, config.dashOffsetYDp + deltaYDp));
        config.dashHeightFrac = Math.max(0.38f, Math.min(0.84f, config.dashHeightFrac + deltaHeightFrac));
        config.dashCamZoom = Math.max(0.65f, Math.min(1.50f, config.dashCamZoom + deltaZoom));
        config.save();
        if (Math.abs(deltaZoom) > 0.001f) {
            hasProjectedDashRect = false;
            if (car3dView != null) {
                car3dView.setDashZoom(config.dashCamZoom);
            }
        }
        applyDashboardLayout();
    }

    private void applyDashboardLayout() {
        if (dashboardOuterContainer == null || dashboardBezelCard == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) dashboardBezelCard.getLayoutParams();
        if (!config.enable3dBackground) {
            lp.width = FrameLayout.LayoutParams.MATCH_PARENT;
            lp.height = FrameLayout.LayoutParams.MATCH_PARENT;
            lp.leftMargin = 0;
            lp.topMargin = 0;
            lp.gravity = Gravity.CENTER;
            dashboardBezelCard.setLayoutParams(lp);
            dashboardBezelCard.setTranslationY(0f);
            if (dashboardHudTop != null) dashboardHudTop.setVisibility(View.GONE);
            if (dashboardConsoleBottom != null) dashboardConsoleBottom.setVisibility(View.GONE);
            return;
        }
        int outerW = dashboardOuterContainer.getWidth();
        int outerH = dashboardOuterContainer.getHeight();
        if (outerW <= 0 || outerH <= 0 || rootFrame == null) return;

        int rootW = rootFrame.getWidth();
        int rootH = rootFrame.getHeight();
        if (rootW <= 0 || rootH <= 0) {
            rootW = outerW;
            rootH = outerH;
        }

        // Calcula deslocamento real do container de abas dentro da tela cheia onde o 3D e desenhado
        int[] rootLoc = new int[2];
        int[] outerLoc = new int[2];
        rootFrame.getLocationInWindow(rootLoc);
        dashboardOuterContainer.getLocationInWindow(outerLoc);
        int outerTopInRoot = Math.max(0, outerLoc[1] - rootLoc[1]);

        float lNorm, tNorm, rNorm, bNorm;
        if (hasProjectedDashRect) {
            lNorm = projDashLeft;
            tNorm = projDashTop;
            rNorm = projDashRight;
            bNorm = projDashBottom;
        } else {
            // Projecao matematica exata da tela 15" do Tesla (FOV=44, D=405/zoom, hw=72, hh=53)
            double dist = 405.0 / Math.max(0.65, Math.min(1.50, config.dashCamZoom));
            double tanV = Math.tan(Math.toRadians(22.0));
            double visH = 2.0 * dist * tanV;
            double visW = visH * ((double) rootW / (double) rootH);
            float fracH = (float) Math.min(0.68, (2.0 * 53.0) / visH);
            float fracW = (float) Math.min(0.96, (2.0 * 72.0) / visW);
            lNorm = 0.5f - fracW * 0.5f;
            rNorm = 0.5f + fracW * 0.5f;
            tNorm = 0.5f - fracH * 0.5f;
            bNorm = 0.5f + fracH * 0.5f;
        }

        // Permite ajuste fino proporcional em torno do centro real do touchscreen
        float heightScale = config.dashHeightFrac / 0.56f;
        float midY = (tNorm + bNorm) * 0.5f;
        float halfH = ((bNorm - tNorm) * 0.5f) * heightScale;
        tNorm = midY - halfH;
        bNorm = midY + halfH;

        int padEdge = dp(6);
        int hudReserve = dp(96);
        int consoleReserve = dp(104);

        int leftPx = Math.max(padEdge, Math.round(lNorm * rootW));
        int rightPx = Math.min(outerW - padEdge, Math.round(rNorm * rootW));
        int topPx = Math.round(tNorm * rootH) - outerTopInRoot + dp(config.dashOffsetYDp);
        int bottomPx = Math.round(bNorm * rootH) - outerTopInRoot + dp(config.dashOffsetYDp);

        int targetW = Math.max(dp(220), rightPx - leftPx);
        int targetH = Math.max(dp(210), bottomPx - topPx);

        // Garante respiro sem sobreposicao para o HUD no para-brisa e o Console abaixo
        int maxBezelH = Math.max(dp(200), outerH - hudReserve - consoleReserve);
        if (targetH > maxBezelH) targetH = maxBezelH;
        if (topPx < hudReserve) topPx = hudReserve;
        if (topPx + targetH > outerH - consoleReserve) {
            topPx = Math.max(hudReserve, outerH - consoleReserve - targetH);
        }

        boolean changed = lp.width != targetW || lp.height != targetH
                || lp.leftMargin != leftPx || lp.topMargin != topPx
                || lp.gravity != (Gravity.TOP | Gravity.START);
        if (changed) {
            lp.width = targetW;
            lp.height = targetH;
            lp.leftMargin = leftPx;
            lp.topMargin = topPx;
            lp.gravity = Gravity.TOP | Gravity.START;
            dashboardBezelCard.setLayoutParams(lp);
        }

        // Posiciona o HUD centralizado no espaco do para-brisa acima do painel
        int sideMargin = dp(14);
        if (dashboardHudTop != null) {
            dashboardHudTop.setVisibility(View.VISIBLE);
            FrameLayout.LayoutParams hLp = (FrameLayout.LayoutParams) dashboardHudTop.getLayoutParams();
            int hudH = dp(82);
            int hudTop = Math.max(dp(4), (topPx - hudH) / 2);
            if (hLp.width != (outerW - sideMargin * 2) || hLp.topMargin != hudTop || hLp.leftMargin != sideMargin) {
                hLp.width = outerW - sideMargin * 2;
                hLp.height = FrameLayout.LayoutParams.WRAP_CONTENT;
                hLp.leftMargin = sideMargin;
                hLp.topMargin = hudTop;
                hLp.gravity = Gravity.TOP | Gravity.START;
                dashboardHudTop.setLayoutParams(hLp);
            }
        }

        // Posiciona o Console de atalhos no espaco abaixo do painel central
        if (dashboardConsoleBottom != null) {
            dashboardConsoleBottom.setVisibility(View.VISIBLE);
            FrameLayout.LayoutParams cLp = (FrameLayout.LayoutParams) dashboardConsoleBottom.getLayoutParams();
            int consoleH = dp(90);
            int availBelow = outerH - (topPx + targetH);
            int consoleTop = (topPx + targetH) + Math.max(dp(6), (availBelow - consoleH) / 2);
            if (consoleTop + consoleH > outerH - dp(4)) {
                consoleTop = Math.max(topPx + targetH + dp(4), outerH - consoleH - dp(4));
            }
            if (cLp.width != (outerW - sideMargin * 2) || cLp.topMargin != consoleTop || cLp.leftMargin != sideMargin) {
                cLp.width = outerW - sideMargin * 2;
                cLp.height = FrameLayout.LayoutParams.WRAP_CONTENT;
                cLp.leftMargin = sideMargin;
                cLp.topMargin = consoleTop;
                cLp.gravity = Gravity.TOP | Gravity.START;
                dashboardConsoleBottom.setLayoutParams(cLp);
            }
        }
        updateDashboardCalibInfo();
    }

    private void updateDashboardCalibInfo() {
        if (dashboardCalibInfo != null) {
            dashboardCalibInfo.setText(String.format(Locale.US,
                    "%s • Y:%+ddp • Alt:%d%% • Zoom:%.2fx",
                    hasProjectedDashRect ? "AUTO 3D" : "CAL 3D",
                    config.dashOffsetYDp,
                    Math.round(config.dashHeightFrac * 100f),
                    config.dashCamZoom));
        }
    }

    // ==================== TRANSICAO ENTRE ABAS ====================

    private void switchToTab(int newIndex) {
        if (newIndex == currentTab || newIndex < 0 || newIndex >= tabPages.length) {
            return;
        }
        int dir = newIndex > currentTab ? 1 : -1;
        View oldView = tabPages[currentTab];
        View newView = tabPages[newIndex];
        currentTab = newIndex;
        savedTabIndex = newIndex;

        // Atualiza dados ANTES de criar o layer de GPU da animacao (evita engasgos/re-layout no meio!)
        refreshUi();

        // Dispara a transicao nativa de 60 FPS da GPU do Sketchfab para a nova aba
        if (car3dView != null && config.enable3dBackground) {
            car3dView.setTabCamera(newIndex);
        }

        oldView.animate().cancel();
        oldView.setVisibility(View.GONE);

        newView.animate().cancel();
        newView.setVisibility(View.VISIBLE);

        if (newIndex == 3 && config.enable3dBackground && dashboardBezelCard != null) {
            newView.setAlpha(1f);
            newView.setTranslationX(0f);
            newView.setScaleX(1f);
            newView.setScaleY(1f);

            applyDashboardLayout();

            dashboardBezelCard.animate().cancel();
            dashboardBezelCard.setAlpha(0f);
            dashboardBezelCard.setScaleX(0.42f);
            dashboardBezelCard.setScaleY(0.42f);
            dashboardBezelCard.setRotationY(-28f);
            dashboardBezelCard.setRotationX(4f);
            dashboardBezelCard.setTranslationX(InkTheme.dpf(this, 44f));
            dashboardBezelCard.setTranslationY(InkTheme.dpf(this, 14f));
            if (dashboardCamBadge != null) {
                dashboardCamBadge.setText("● ENTRANDO...");
                dashboardCamBadge.setTextColor(InkTheme.ACCENT_AMBER);
            }
            dashboardBezelCard.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .rotationY(0f)
                    .rotationX(0f)
                    .translationX(0f)
                    .translationY(0f)
                    .setStartDelay(160L)
                    .setDuration(720L)
                    .withLayer()
                    .setInterpolator(new DecelerateInterpolator(2.0f))
                    .start();

            if (dashboardHudTop != null) {
                dashboardHudTop.animate().cancel();
                dashboardHudTop.setAlpha(0f);
                dashboardHudTop.setTranslationY(-InkTheme.dpf(this, 14f));
                dashboardHudTop.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(280L)
                        .setDuration(420L)
                        .withLayer()
                        .setInterpolator(new DecelerateInterpolator(1.6f))
                        .start();
            }
            if (dashboardConsoleBottom != null) {
                dashboardConsoleBottom.animate().cancel();
                dashboardConsoleBottom.setAlpha(0f);
                dashboardConsoleBottom.setTranslationY(InkTheme.dpf(this, 18f));
                dashboardConsoleBottom.animate()
                        .alpha(1f)
                        .translationY(0f)
                        .setStartDelay(320L)
                        .setDuration(420L)
                        .withLayer()
                        .setInterpolator(new DecelerateInterpolator(1.6f))
                        .start();
            }
        } else {
            newView.setAlpha(0f);
            newView.setScaleX(1f);
            newView.setScaleY(1f);
            newView.setTranslationX(dir * InkTheme.dpf(this, 18f));
            newView.animate()
                    .alpha(1f)
                    .translationX(0f)
                    .setStartDelay(0L)
                    .setDuration(180L)
                    .withLayer()
                    .setInterpolator(new DecelerateInterpolator(1.6f))
                    .start();
            if (!config.enable3dBackground) {
                InkTheme.animateBentoEntrance(tabContents[newIndex]);
            }
        }
    }

    // ==================== RELOGIO / CRONOMETRO 7-SEGMENTOS ====================

    private void updateClockDisplay() {
        colonTick = !colonTick;
        if (BotState.capturing && BotState.captureStartedAtMs > 0L) {
            long sec = Math.max(0L, (SystemClock.elapsedRealtime() - BotState.captureStartedAtMs) / 1000L);
            long hh = (sec / 3600L) % 100L;
            long mm = (sec % 3600L) / 60L;
            long ss = sec % 60L;
            String formatted = String.format(Locale.US, "%02d:%02d:%02d", hh, mm, ss);
            sevenSegmentView.setAccentActive(true);
            sevenSegmentView.setDisplay(formatted, BotState.armed ? "ATIVO" : "PAUSA", colonTick);
            if (hudClockText != null) hudClockText.setText(formatted);
        } else {
            String nowStr = clockFmt.format(new Date());
            sevenSegmentView.setAccentActive(false);
            sevenSegmentView.setDisplay(nowStr, "HORA", false);
            if (hudClockText != null) hudClockText.setText(nowStr);
        }
    }

    // ==================== WIZARD & PERMISSOES ====================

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
        SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_OVERLAY);
        Toast.makeText(this, "Localize 'Urbano AutoAceite' e ative 'Aparecer sobre outros'.", Toast.LENGTH_LONG).show();
        PermissionHelper.openOverlaySettings(this);
    }

    private void triggerBatteryStep() {
        if (PermissionHelper.isIgnoringBatteryOptimizations(this)) {
            Toast.makeText(this, "Bateria já está sem restrições.", Toast.LENGTH_SHORT).show();
            return;
        }
        SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_BATTERY);
        PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_BATTERY);
        PermissionHelper.openBatterySettings(this);
    }

    private void triggerAccessibilityStep() {
        if (PermissionHelper.isAccessibilityRunning()) {
            Toast.makeText(this, "Acessibilidade já está conectada.", Toast.LENGTH_SHORT).show();
            return;
        }
        startActivity(new Intent(this, AccessibilityGuideActivity.class));
    }

    private void triggerRestrictedUnlockStep() {
        SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_ACCESS_UNLOCK);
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
        box.setPadding(dp(18), dp(18), dp(18), dp(18));
        box.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_DARK, 22f, 3f));

        TextView heading = new TextView(this);
        heading.setText("Compartilhamento de Tela (Android 14–16)");
        heading.setTextColor(InkTheme.INK_DARK);
        heading.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        heading.setTypeface(null, Typeface.BOLD);
        heading.setPadding(0, 0, 0, dp(12));
        box.addView(heading);

        TextView goodOption = new TextView(this);
        goodOption.setText("✓  Compartilhar a tela inteira");
        goodOption.setTextColor(InkTheme.ACCENT_GREEN);
        goodOption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        goodOption.setTypeface(null, Typeface.BOLD);
        goodOption.setPadding(dp(12), dp(10), dp(12), dp(10));
        goodOption.setBackground(InkTheme.createPill(this, InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN, 12f));
        LinearLayout.LayoutParams gLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        gLp.bottomMargin = dp(8);
        box.addView(goodOption, gLp);

        TextView badOption = new TextView(this);
        badOption.setText("✕  Nunca escolha \"Um aplicativo\"");
        badOption.setTextColor(InkTheme.ACCENT_RED);
        badOption.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        badOption.setTypeface(null, Typeface.BOLD);
        badOption.setPadding(dp(12), dp(8), dp(12), dp(8));
        badOption.setBackground(InkTheme.createPill(this, InkTheme.ACCENT_RED_BG, InkTheme.ACCENT_RED, 12f));
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.bottomMargin = dp(12);
        box.addView(badOption, bLp);

        TextView steps = new TextView(this);
        steps.setText("1. O app já solicita \"Tela inteira\" automaticamente.\n"
                + "2. Se aparecer um seletor, confirme \"Tela inteira\".\n"
                + "3. Toque em \"Iniciar\" / \"Iniciar agora\".");
        steps.setTextColor(InkTheme.INK_SOFT);
        steps.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        steps.setPadding(0, 0, 0, dp(10));
        box.addView(steps);

        CheckBox skipCheck = new CheckBox(this);
        skipCheck.setText("Não mostrar este guia nas próximas vezes");
        skipCheck.setTextColor(InkTheme.INK_DARK);
        skipCheck.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        skipCheck.setChecked(config.skipShareGuide);
        skipCheck.setPadding(0, dp(2), 0, dp(12));
        box.addView(skipCheck);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(box)
                .setCancelable(true)
                .create();
        if (dialog.getWindow() != null) {
            dialog.getWindow().setBackgroundDrawableResource(android.R.color.transparent);
        }

        TextView startShareBtn = InkTheme.makeButton(this, "ABRIR COMPARTILHAMENTO →",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, 46, () -> {
                    config.skipShareGuide = skipCheck.isChecked();
                    config.save();
                    dialog.dismiss();
                    launchScreenCaptureRequest();
                });
        box.addView(startShareBtn);

        TextView cancelBtn = InkTheme.makeButton(this, "Agora não",
                InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK, 40, dialog::dismiss);
        LinearLayout.LayoutParams cnLp = (LinearLayout.LayoutParams) cancelBtn.getLayoutParams();
        cnLp.topMargin = dp(8);
        box.addView(cancelBtn, cnLp);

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
                Toast.makeText(this, "Notificações liberadas!", Toast.LENGTH_SHORT).show();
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

    // ==================== SYNC & REFRESH ====================

    private void syncRuleControlsFromConfig() {
        updatingInputs = true;
        homeTurboToggle.setChecked(config.turboMode, false);
        rulesTurboToggle.setChecked(config.turboMode, false);
        filterContainer.setVisibility(config.turboMode ? View.GONE : View.VISIBLE);
        minPriceToggle.setChecked(config.filterMinPriceEnabled, false);
        minPriceInput.setText(String.format(Locale.US, "%.2f", config.minPrice));
        maxDistToggle.setChecked(config.filterMaxDistEnabled, false);
        maxDistInput.setText(String.format(Locale.US, "%.1f", config.maxDistKm));
        blockCashToggle.setChecked(config.blockCashEnabled, false);
        blockCategoriesToggle.setChecked(config.blockCategoriesEnabled, false);
        blockedCategoriesInput.setText(config.blockedCategoriesCsv);
        blockedCategoriesInput.setVisibility(config.blockCategoriesEnabled ? View.VISIBLE : View.GONE);
        autoDeclineToggle.setChecked(config.autoDeclineOnFilterFail, false);
        strictToggle.setChecked(config.strictFilterOnUnreadable, false);
        onlyUrbanoToggle.setChecked(config.onlyUrbanoPackage, false);
        autoCenterToggle.setChecked(config.autoCenterOnGreenRing, false);
        enable3dToggle.setChecked(config.enable3dBackground, false);
        yaw3dBtn.setVisibility(config.enable3dBackground ? View.VISIBLE : View.GONE);

        durationSlider.setProgress((config.swipeDurationMs - 80) / 370f, false);
        cooldownSlider.setProgress((config.cooldownMs - 1500) / 6500f, false);
        updateSliderLabels();
        updatePerfProfileButtons();
        updatingInputs = false;
    }

    private void updatePerfProfileButtons() {
        for (int i = 0; i < perfProfileButtons.length; i++) {
            TextView b = perfProfileButtons[i];
            if (b == null) continue;
            boolean selected = (config.perfProfile == i);
            b.setBackground(InkTheme.createBentoCard(this,
                    selected ? InkTheme.INK_DARK : InkTheme.CARD_WHITE,
                    InkTheme.INK_DARK, 12f, 2f));
            b.setTextColor(selected ? InkTheme.INK_ON_DARK : InkTheme.INK_DARK);
        }
        if (deviceProfileDetailsView != null && deviceProfile != null) {
            deviceProfileDetailsView.setText(String.format(Locale.US,
                    "Calibrado para %s (%dHz, %dGB RAM, %d núcleos): captura %dpx • %dms • limite borda %.0f%%.",
                    deviceProfile.model,
                    Math.round(deviceProfile.refreshRateHz),
                    deviceProfile.totalRamGb,
                    deviceProfile.cpuCores,
                    deviceProfile.captureWidth,
                    deviceProfile.captureIntervalMs,
                    deviceProfile.safeMaxEndXNorm * 100f));
        }
    }

    private void adjustMinPrice(float delta) {
        config.minPrice = Math.max(0f, Math.round((config.minPrice + delta) * 100f) / 100f);
        config.save();
        updatingInputs = true;
        minPriceInput.setText(String.format(Locale.US, "%.2f", config.minPrice));
        updatingInputs = false;
        InkTheme.pulseOnce(minPriceInput);
    }

    private void adjustMaxDist(float delta) {
        config.maxDistKm = Math.max(0.5f, Math.round((config.maxDistKm + delta) * 10f) / 10f);
        config.save();
        updatingInputs = true;
        maxDistInput.setText(String.format(Locale.US, "%.1f", config.maxDistKm));
        updatingInputs = false;
        InkTheme.pulseOnce(maxDistInput);
    }

    private void updateSliderLabels() {
        durationValueView.setText("Duração do arrasto: " + config.swipeDurationMs + " ms");
        cooldownValueView.setText(String.format(Locale.US, "Intervalo pós-arrasto: %.1f s", config.cooldownMs / 1000f));
    }

    private void refreshUi() {
        boolean hasNotif = PermissionHelper.hasNotificationPermission(this);
        boolean hasOverlay = PermissionHelper.hasOverlayPermission(this);
        boolean hasBattery = PermissionHelper.isIgnoringBatteryOptimizations(this);
        boolean hasAccess = PermissionHelper.isAccessibilityRunning();
        boolean accessEnabledInSettings = PermissionHelper.isAccessibilityEnabledInSettings(this);
        boolean isCapturing = BotState.capturing;

        int readyCount = PermissionHelper.countReadySteps(this);
        float readyFrac = readyCount / 5f;
        int pct = Math.round(readyFrac * 100f);

        bottomNav.setPermissionsPendingDot(readyCount < 4);

        // Header badge
        if (isCapturing) {
            if (!BotState.captureContentVisible) {
                InkTheme.updateBadge(this, headerStatusBadge, "⚠ PARCIAL", InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER);
            } else if (BotState.armed) {
                InkTheme.updateBadge(this, headerStatusBadge, "● ATIVO", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);
            } else {
                InkTheme.updateBadge(this, headerStatusBadge, "● PAUSA", InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER);
            }
        } else {
            InkTheme.updateBadge(this, headerStatusBadge, "PARADO", InkTheme.INK_DARK, InkTheme.INK_ON_DARK);
        }

        // Aba Inicio
        homeStepBigNum.setText(readyCount + "/5");
        if (isCapturing && BotState.armed) {
            homeStepTitle.setText("ATIVO");
            homeStepTitle.setTextColor(InkTheme.ACCENT_GREEN);
            homeStepSub.setText("Monitorando tela");
        } else if (readyCount >= 4) {
            homeStepTitle.setText("PRONTO");
            homeStepTitle.setTextColor(InkTheme.INK_DARK);
            homeStepSub.setText("Toque em ▷ abaixo");
        } else {
            homeStepTitle.setText("SETUP");
            homeStepTitle.setTextColor(InkTheme.ACCENT_AMBER);
            homeStepSub.setText("Faltam " + (5 - readyCount) + " etapas");
        }

        String modeStr = config.turboMode ? "Modo Turbo" : String.format(Locale.US, "Filtro R$ %.0f+", config.minPrice);
        homeSummaryText.setText(modeStr + "\n" + BotState.realLastSummary);

        playButton.setActive(isCapturing, true);
        statusNightCard.setReadinessPercent(pct);
        homeAcceptedDigits.setNumber(BotState.realAcceptedCount, true);
        homeSetupBar.setProgress(readyFrac, true);
        homeSetupLabel.setText("Setup: " + readyCount + "/5 etapas prontas");

        float b0 = Math.min(1f, 0.25f + readyFrac * 0.75f);
        float b1 = isCapturing ? (BotState.armed ? 0.95f : 0.55f) : 0.35f;
        float b2Real = Math.min(1f, 0.25f + Math.min(10, BotState.realAcceptedCount) * 0.075f);
        homeMiniBars.setBarValues(b0, b1, b2Real, true);

        // Aba Permissoes
        permProgressTitle.setText("Progresso geral: " + readyCount + " de 5 etapas (" + pct + "%)");
        permProgressBar.setProgress(readyFrac, true);

        InkTheme.updateBadge(this, notifBadge, hasNotif ? "OK" : "PENDENTE",
                hasNotif ? InkTheme.ACCENT_GREEN_BG : InkTheme.ACCENT_AMBER_BG,
                hasNotif ? InkTheme.ACCENT_GREEN : InkTheme.ACCENT_AMBER);
        InkTheme.updateBadge(this, overlayBadge, hasOverlay ? "OK" : "PENDENTE",
                hasOverlay ? InkTheme.ACCENT_GREEN_BG : InkTheme.ACCENT_AMBER_BG,
                hasOverlay ? InkTheme.ACCENT_GREEN : InkTheme.ACCENT_AMBER);
        InkTheme.updateBadge(this, batteryBadge, hasBattery ? "OK" : "IMPORTANTE",
                hasBattery ? InkTheme.ACCENT_GREEN_BG : InkTheme.ACCENT_AMBER_BG,
                hasBattery ? InkTheme.ACCENT_GREEN : InkTheme.ACCENT_AMBER);

        if (hasAccess) {
            InkTheme.updateBadge(this, accessBadge, "OK", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);
            accessSubText.setText("Acessibilidade ativa e conectada.");
            accessSubText.setTextColor(InkTheme.ACCENT_GREEN);
        } else if (accessEnabledInSettings) {
            InkTheme.updateBadge(this, accessBadge, "REATIVAR", InkTheme.ACCENT_RED_BG, InkTheme.ACCENT_RED);
            accessSubText.setText("A Samsung suspendeu — desligue e ligue a chave novamente.");
            accessSubText.setTextColor(InkTheme.ACCENT_RED);
        } else {
            InkTheme.updateBadge(this, accessBadge, "PENDENTE", InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER);
            accessSubText.setText("Guia em 3 etapas diretas para Android 16.");
            accessSubText.setTextColor(InkTheme.INK_SOFT);
        }

        if (isCapturing) {
            InkTheme.updateBadge(this, shareBadge, BotState.captureContentVisible ? "ATIVO" : "PARCIAL",
                    BotState.captureContentVisible ? InkTheme.ACCENT_GREEN_BG : InkTheme.ACCENT_AMBER_BG,
                    BotState.captureContentVisible ? InkTheme.ACCENT_GREEN : InkTheme.ACCENT_AMBER);
        } else {
            InkTheme.updateBadge(this, shareBadge, "AGUARDANDO", InkTheme.BG_PAPER, InkTheme.INK_SOFT);
        }

        if (!hasNotif) {
            permStatusHint.setText("Próximo: liberar Notificações (serviço em 1º plano).");
            wizardNextBtn.setText("CONFIGURAR ETAPA 1/5 →");
        } else if (!hasOverlay) {
            permStatusHint.setText("Próximo: permitir Sobreposição (botão flutuante).");
            wizardNextBtn.setText("CONFIGURAR ETAPA 2/5 →");
        } else if (!hasBattery) {
            permStatusHint.setText("Próximo: Bateria sem Restrições (evita fechar no S20).");
            wizardNextBtn.setText("CONFIGURAR ETAPA 3/5 →");
        } else if (!hasAccess) {
            permStatusHint.setText("Próximo: abrir Guia de Acessibilidade (3 passos diretos).");
            wizardNextBtn.setText("ABRIR GUIA ACESSIBILIDADE (4/5) →");
        } else if (!isCapturing) {
            permStatusHint.setText("Base pronta! Ative o Compartilhamento de Tela Inteira.");
            wizardNextBtn.setText("ATIVAR COMPARTILHAMENTO (5/5) →");
        } else {
            permStatusHint.setText("✓ Todas as 5 etapas estão ativas e funcionando.");
            wizardNextBtn.setText("✓ TUDO CONFIGURADO");
        }

        // Aba Atividade (100% isolada: Real vs Simulacao)
        if (viewingSimActivity) {
            activityTabRealBtn.setBackground(InkTheme.createPill(this, Color.TRANSPARENT, Color.TRANSPARENT, 12f));
            activityTabRealBtn.setTextColor(InkTheme.INK_SOFT);
            activityTabSimBtn.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 12f));
            activityTabSimBtn.setTextColor(InkTheme.INK_ON_DARK);
            activityAcceptedTitle.setText("Aceitas (Simulação)");
            activitySkippedTitle.setText("Ignoradas (Simulação)");
            activityHistoryTitle.setText("Histórico • Simulador (Testes)");
        } else {
            activityTabRealBtn.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 12f));
            activityTabRealBtn.setTextColor(InkTheme.INK_ON_DARK);
            activityTabSimBtn.setBackground(InkTheme.createPill(this, Color.TRANSPARENT, Color.TRANSPARENT, 12f));
            activityTabSimBtn.setTextColor(InkTheme.INK_SOFT);
            activityAcceptedTitle.setText("Aceitas (Real)");
            activitySkippedTitle.setText("Ignoradas (Real)");
            activityHistoryTitle.setText("Histórico • Urbano Norte (Real)");
        }

        int shownAccepted = viewingSimActivity ? BotState.simAcceptedCount : BotState.realAcceptedCount;
        int shownSkipped = viewingSimActivity ? BotState.simSkippedCount : BotState.realSkippedCount;
        String shownSummary = viewingSimActivity ? BotState.simLastSummary : BotState.realLastSummary;
        float b2Shown = Math.min(1f, 0.25f + Math.min(10, shownAccepted) * 0.075f);
        activityMiniBars.setBarValues(b0, b1, b2Shown, true);

        activityAcceptedDigits.setNumber(shownAccepted, true);
        activitySkippedDigits.setNumber(shownSkipped, true);
        activityLastSummary.setText(shownSummary);

        // Sincroniza HUD no para-brisa + Console central abaixo do painel (Aba 4)
        if (hudStatusText != null) {
            if (isCapturing && BotState.armed) {
                hudStatusText.setText("● ATIVO • MONITORANDO");
                hudStatusText.setTextColor(0xFF34D399);
            } else if (isCapturing) {
                hudStatusText.setText("● PAUSADO");
                hudStatusText.setTextColor(0xFFFBBF24);
            } else {
                hudStatusText.setText("○ PRONTO • " + readyCount + "/5");
                hudStatusText.setTextColor(0xFFD9E6F2);
            }
        }
        if (hudModeBadge != null) {
            hudModeBadge.setText(config.turboMode ? "TURBO" : String.format(Locale.US, "R$%.0f+", config.minPrice));
            hudModeBadge.setBackground(InkTheme.createPill(this,
                    config.turboMode ? 0xFF34D399 : 0xFFFBBF24, Color.TRANSPARENT, 99f));
        }
        if (hudAcceptedVal != null) hudAcceptedVal.setText(String.valueOf(shownAccepted));
        if (hudSkippedVal != null) hudSkippedVal.setText(String.valueOf(shownSkipped));
        if (hudRateVal != null) {
            int total = shownAccepted + shownSkipped;
            hudRateVal.setText(total > 0 ? Math.round((shownAccepted * 100f) / total) + "%" : "—");
        }
        if (consoleRealBtn != null && consoleSimBtn != null) {
            if (viewingSimActivity) {
                consoleRealBtn.setBackground(InkTheme.createPill(this, 0xFF232A32, 0xFF3B4550, 10f));
                consoleRealBtn.setTextColor(0xFFAAB6C2);
                consoleSimBtn.setBackground(InkTheme.createPill(this, 0xFF3461A8, 0xFF60A5FA, 10f));
                consoleSimBtn.setTextColor(0xFFFFFFFF);
            } else {
                consoleRealBtn.setBackground(InkTheme.createPill(this, 0xFF1F7A4A, 0xFF34D399, 10f));
                consoleRealBtn.setTextColor(0xFFFFFFFF);
                consoleSimBtn.setBackground(InkTheme.createPill(this, 0xFF232A32, 0xFF3B4550, 10f));
                consoleSimBtn.setTextColor(0xFFAAB6C2);
            }
        }
        if (consoleTurboBtn != null) {
            consoleTurboBtn.setText(config.turboMode ? "⚡ Turbo: ON" : "⚡ Filtros");
            consoleTurboBtn.setBackground(InkTheme.createPill(this,
                    config.turboMode ? 0xFF1A3A2B : 0xFF332917,
                    config.turboMode ? 0xFF34D399 : 0xFFFBBF24, 10f));
            consoleTurboBtn.setTextColor(config.turboMode ? 0xFF34D399 : 0xFFFBBF24);
        }

        List<String> logs = BotState.getLogsSnapshot(viewingSimActivity);
        if (logs.isEmpty()) {
            logView.setText(viewingSimActivity
                    ? "Nenhum teste de simulação registrado."
                    : "Nenhuma corrida real registrada ainda.");
        } else {
            StringBuilder sb = new StringBuilder();
            for (String line : logs) {
                sb.append(line).append('\n');
            }
            logView.setText(sb.toString().trim());
        }
    }

    // ==================== HELPERS DE LAYOUT PAPER & INK ====================

    private LinearLayout makeTabContainer() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(16), dp(6), dp(16), dp(18));
        return root;
    }

    private LinearLayout makeBentoContainer(int fillColor, float radiusDp) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setBackground(InkTheme.createBentoCard(this, InkTheme.cardSurface(fillColor), InkTheme.INK_DARK, radiusDp, 3f));
        return card;
    }

    private LinearLayout makeSectionCard(String heading) {
        LinearLayout card = makeBentoContainer(InkTheme.CARD_LIGHT, 22f);
        card.setPadding(dp(14), dp(14), dp(14), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(InkTheme.INK_DARK);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
        h.setTypeface(null, Typeface.BOLD);
        h.setPadding(0, 0, 0, dp(10));
        card.addView(h);
        return card;
    }

    private LinearLayout makeToggleRow(String title, String subtitle, InkToggleView toggle) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        row.setPadding(0, dp(6), 0, dp(6));

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(InkTheme.INK_DARK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        t.setTypeface(null, Typeface.BOLD);

        TextView s = new TextView(this);
        s.setText(subtitle);
        s.setTextColor(InkTheme.INK_SOFT);
        s.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        texts.addView(t);
        texts.addView(s);

        row.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        row.addView(toggle);
        return row;
    }

    private EditText makePaperDecimalInput() {
        EditText et = new EditText(this);
        et.setTextColor(InkTheme.INK_DARK);
        et.setHintTextColor(InkTheme.INK_MUTED);
        et.setGravity(Gravity.CENTER);
        et.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        et.setTypeface(null, Typeface.BOLD);
        et.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
        et.setBackground(InkTheme.createPill(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 12f));
        et.setPadding(dp(10), dp(6), dp(10), dp(6));
        return et;
    }

    private LinearLayout makeStepperRow(EditText input, Runnable onMinus, Runnable onPlus) {
        LinearLayout row = new LinearLayout(this);
        row.setOrientation(LinearLayout.HORIZONTAL);
        row.setGravity(Gravity.CENTER_VERTICAL);
        LinearLayout.LayoutParams rLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        rLp.bottomMargin = dp(8);
        row.setLayoutParams(rLp);

        TextView minus = InkTheme.makeButton(this, "−", InkTheme.CARD_WHITE, InkTheme.INK_DARK,
                InkTheme.INK_DARK, 42, onMinus);
        TextView plus = InkTheme.makeButton(this, "+", InkTheme.INK_DARK, InkTheme.INK_ON_DARK,
                InkTheme.INK_DARK, 42, onPlus);

        LinearLayout.LayoutParams mLp = new LinearLayout.LayoutParams(dp(46), dp(42));
        mLp.rightMargin = dp(8);
        LinearLayout.LayoutParams pLp = new LinearLayout.LayoutParams(dp(46), dp(42));
        pLp.leftMargin = dp(8);

        row.addView(minus, mLp);
        row.addView(input, new LinearLayout.LayoutParams(0, dp(40), 1f));
        row.addView(plus, pLp);
        return row;
    }

    private TextView makeSubLabel(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(InkTheme.INK_DARK);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12.5f);
        tv.setTypeface(null, Typeface.BOLD);
        tv.setPadding(0, dp(2), 0, dp(5));
        return tv;
    }

    private interface BadgeConsumer {
        void accept(TextView badge);
    }

    private LinearLayout buildPermStepCard(
            String num,
            String title,
            String desc,
            String btnText,
            Runnable onClick,
            BadgeConsumer badgeConsumer,
            View extraFooter) {
        LinearLayout card = makeBentoContainer(InkTheme.CARD_LIGHT, 20f);
        card.setPadding(dp(12), dp(11), dp(12), dp(13));
        LinearLayout.LayoutParams cLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        cLp.bottomMargin = dp(10);
        card.setLayoutParams(cLp);

        LinearLayout top = new LinearLayout(this);
        top.setOrientation(LinearLayout.HORIZONTAL);
        top.setGravity(Gravity.CENTER_VERTICAL);

        TextView numBox = new TextView(this);
        numBox.setText(num);
        numBox.setTextColor(InkTheme.INK_ON_DARK);
        numBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13f);
        numBox.setTypeface(null, Typeface.BOLD);
        numBox.setGravity(Gravity.CENTER);
        numBox.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 9f));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(dp(28), dp(28));
        nLp.rightMargin = dp(10);

        LinearLayout texts = new LinearLayout(this);
        texts.setOrientation(LinearLayout.VERTICAL);
        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(InkTheme.INK_DARK);
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        t.setTypeface(null, Typeface.BOLD);
        TextView d = new TextView(this);
        d.setText(desc);
        d.setTextColor(InkTheme.INK_SOFT);
        d.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11f);
        texts.addView(t);
        texts.addView(d);

        TextView badge = InkTheme.makeBadge(this, "PENDENTE", InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER);
        badgeConsumer.accept(badge);
        LinearLayout.LayoutParams bLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        bLp.rightMargin = dp(6);

        TextView actionBtn = InkTheme.makeCompactButton(this, btnText,
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, onClick);

        top.addView(numBox, nLp);
        top.addView(texts, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        top.addView(badge, bLp);
        top.addView(actionBtn);
        card.addView(top);

        if (extraFooter != null) {
            card.addView(extraFooter);
        }
        return card;
    }

    private Float parseFloatSafe(String raw) {
        if (raw == null || raw.trim().isEmpty()) return null;
        try {
            return Float.parseFloat(raw.trim().replace(',', '.'));
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private int dp(float v) {
        return InkTheme.dp(this, v);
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
