package com.urbanonorte.autoaceite;

import android.app.Activity;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.os.Bundle;
import android.util.TypedValue;
import android.view.Gravity;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import com.urbanonorte.autoaceite.ui.InkTheme;

/**
 * Tela dedicada (Paper & Ink Bento) para desbloquear e ativar a Acessibilidade
 * no Android 14, 15 e 16 (especialmente Samsung One UI) em 3 etapas diretas.
 */
public class AccessibilityGuideActivity extends Activity {
    private static final String PREFS = "urbano_setup_guide";
    private static final String KEY_STEP1 = "access_step1_done";
    private static final String KEY_STEP2 = "access_step2_done";

    private SharedPreferences prefs;
    private boolean step1Done;
    private boolean step2Done;

    private LinearLayout rootContainer;
    private LinearLayout card1;
    private LinearLayout card2;
    private LinearLayout card3;
    private TextView badge1;
    private TextView badge2;
    private TextView badge3;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        InkTheme.setDarkMode(new BotConfig(this).darkInkMode);
        InkTheme.applyLightSystemBars(this);

        prefs = getSharedPreferences(PREFS, MODE_PRIVATE);
        step1Done = prefs.getBoolean(KEY_STEP1, false);
        step2Done = prefs.getBoolean(KEY_STEP2, false);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(InkTheme.BG_PAPER);
        scroll.setFillViewport(true);

        rootContainer = new LinearLayout(this);
        rootContainer.setOrientation(LinearLayout.VERTICAL);
        rootContainer.setPadding(dp(16), dp(20), dp(16), dp(28));

        TextView title = new TextView(this);
        title.setText("Acessibilidade (Android 14–16)");
        title.setTextColor(InkTheme.INK_DARK);
        title.setTextSize(TypedValue.COMPLEX_UNIT_SP, 21);
        title.setTypeface(null, Typeface.BOLD);
        rootContainer.addView(title);

        TextView warningBox = new TextView(this);
        warningBox.setText("O Android 16 só libera o botão de desbloqueio DEPOIS que você tenta ativar 1 vez. "
                + "Cada botão abaixo abre a seção exata + coloca atalhos na barra de notificações no topo.");
        warningBox.setTextColor(InkTheme.INK_DARK);
        warningBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        warningBox.setPadding(dp(14), dp(11), dp(14), dp(13));
        warningBox.setBackground(InkTheme.createBentoCard(this, InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER, 16f, 2.5f));
        LinearLayout.LayoutParams wLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        wLp.topMargin = dp(10);
        wLp.bottomMargin = dp(14);
        rootContainer.addView(warningBox, wLp);

        // Card 1
        card1 = makeStepCard("1", "Acionar o aviso do Android 16");
        badge1 = (TextView) card1.getTag();
        String step1Text;
        if (PermissionHelper.isSamsung()) {
            step1Text = "1. Toque em \"Aplicativos instalados\" (se não abrir direto).\n"
                    + "2. Toque em \"Urbano AutoAceite\" e tente ligar a chave.\n"
                    + "3. No aviso \"Configuração restrita\", toque em OK.\n"
                    + "4. Puxe a notificação no topo → \"2. Abrir Infos do App\" (ou volte aqui).";
        } else if (PermissionHelper.isXiaomi()) {
            step1Text = "1. Toque em \"Apps baixados\" na tela de Acessibilidade.\n"
                    + "2. Toque em \"Urbano AutoAceite\" e tente ligar a chave.\n"
                    + "3. No aviso \"Configuração restrita\", toque em OK.\n"
                    + "4. Puxe a notificação no topo → \"2. Abrir Infos do App\" (ou volte aqui).";
        } else {
            step1Text = "1. Toque em \"Urbano AutoAceite\" e tente ligar a chave.\n"
                    + "2. No aviso \"Configuração restrita\", toque em OK.\n"
                    + "3. Puxe a notificação no topo → \"2. Abrir Infos do App\" (ou volte aqui).";
        }
        card1.addView(makeBodyText(step1Text));
        card1.addView(InkTheme.makeButton(this, "1. ABRIR ACESSIBILIDADE DIRETO →",
                InkTheme.INK_DARK, InkTheme.INK_ON_DARK, InkTheme.INK_DARK, 44, () -> {
                    step1Done = true;
                    prefs.edit().putBoolean(KEY_STEP1, true).apply();
                    updateHighlights();
                    SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_ACCESS_TRIGGER);
                    PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_ACCESSIBILITY);
                    PermissionHelper.openAccessibilitySettings(this);
                }));
        rootContainer.addView(card1);

        // Card 2
        card2 = makeStepCard("2", "Liberar \"Configurações Restritas\"");
        badge2 = (TextView) card2.getTag();
        String step2Text = "1. Toque nos 3 pontinhos (⋮) no topo direito → \"Permitir configurações restritas\" → confirme PIN/digital.\n"
                + "2. Se não houver ⋮ no topo, role até o final da tela e ative lá.\n"
                + "3. Toque em \"3. Ativar Acessibilidade\" na notificação no topo (ou volte aqui).";
        card2.addView(makeBodyText(step2Text));
        card2.addView(InkTheme.makeButton(this, "2. ABRIR INFOS DO APP DIRETO (⋮) →",
                InkTheme.ACCENT_AMBER, Color.WHITE, InkTheme.INK_DARK, 44, () -> {
                    step2Done = true;
                    prefs.edit().putBoolean(KEY_STEP2, true).apply();
                    updateHighlights();
                    SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_ACCESS_UNLOCK);
                    PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_RESTRICTED);
                    PermissionHelper.openAppDetailsSettings(this);
                }));
        rootContainer.addView(card2);

        // Card 3
        card3 = makeStepCard("3", "Ativar a chave liberada");
        badge3 = (TextView) card3.getTag();
        String step3Text = "Agora a chave estará destravada!\n"
                + "Toque em \"Urbano AutoAceite\" → ligue a chave → \"Permitir\".\n"
                + "O app voltará sozinho para concluir o compartilhamento de tela.";
        card3.addView(makeBodyText(step3Text));
        card3.addView(InkTheme.makeButton(this, "3. VOLTAR EM ACESSIBILIDADE E ATIVAR →",
                InkTheme.ACCENT_GREEN, Color.WHITE, InkTheme.INK_DARK, 44, () -> {
                    SetupNotificationHelper.showStepNotification(this, SetupNotificationHelper.STEP_ACCESS_ENABLE);
                    PermissionGuideOverlay.show(this, PermissionGuideOverlay.GUIDE_ACCESSIBILITY);
                    PermissionHelper.openAccessibilitySettings(this);
                }));
        rootContainer.addView(card3);

        // Card Extra Samsung
        LinearLayout extraCard = new LinearLayout(this);
        extraCard.setOrientation(LinearLayout.VERTICAL);
        extraCard.setPadding(dp(14), dp(14), dp(14), dp(16));
        extraCard.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_DARK, 20f, 3f));
        LinearLayout.LayoutParams exLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        exLp.bottomMargin = dp(12);
        extraCard.setLayoutParams(exLp);

        TextView exTitle = new TextView(this);
        exTitle.setText("Ainda aparece bloqueado / ⋮ não aparece?");
        exTitle.setTextColor(InkTheme.INK_DARK);
        exTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13.5f);
        exTitle.setTypeface(null, Typeface.BOLD);
        exTitle.setPadding(0, 0, 0, dp(6));
        extraCard.addView(exTitle);

        extraCard.addView(makeBodyText(
                "Na Samsung, o \"Bloqueador Automático\" impede liberar configurações restritas. "
                + "Desligue em Segurança e privacidade.\n"
                + "Também ajuda tocar em \"Forçar parada\" em Infos do App e tentar os 3 pontinhos (⋮) de novo."));

        extraCard.addView(InkTheme.makeButton(this, "Abrir Segurança (Bloqueador Automático)",
                InkTheme.CARD_WHITE, InkTheme.INK_DARK, InkTheme.INK_DARK, 42,
                () -> PermissionHelper.openSecuritySettings(this)));
        rootContainer.addView(extraCard);

        rootContainer.addView(InkTheme.makeButton(this, "← Voltar ao Início",
                InkTheme.CARD_LIGHT, InkTheme.INK_DARK, InkTheme.INK_DARK, 44, this::finish));

        scroll.addView(rootContainer);
        setContentView(scroll);
        updateHighlights();
        InkTheme.animateBentoEntrance(rootContainer);
    }

    @Override
    protected void onResume() {
        super.onResume();
        PermissionGuideOverlay.dismiss();
        updateHighlights();
        if (PermissionHelper.isAccessibilityRunning()) {
            prefs.edit().clear().apply();
            SetupNotificationHelper.cancel(this);
            Toast.makeText(this, "✓ Acessibilidade ativada com sucesso!", Toast.LENGTH_SHORT).show();
            finish();
        }
    }

    private void updateHighlights() {
        if (!step1Done) {
            card1.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.INK_DARK, 20f, 3.5f));
            InkTheme.updateBadge(this, badge1, "PRÓXIMO", InkTheme.INK_DARK, InkTheme.INK_ON_DARK);

            card2.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_MUTED, 20f, 2f));
            InkTheme.updateBadge(this, badge2, "AGUARDANDO", InkTheme.BG_PAPER, InkTheme.INK_SOFT);

            card3.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_MUTED, 20f, 2f));
            InkTheme.updateBadge(this, badge3, "AGUARDANDO", InkTheme.BG_PAPER, InkTheme.INK_SOFT);
        } else if (!step2Done) {
            card1.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.ACCENT_GREEN, 20f, 2f));
            InkTheme.updateBadge(this, badge1, "✓ FEITA", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);

            card2.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.ACCENT_AMBER, 20f, 3.5f));
            InkTheme.updateBadge(this, badge2, "PRÓXIMO", InkTheme.ACCENT_AMBER_BG, InkTheme.ACCENT_AMBER);

            card3.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.INK_MUTED, 20f, 2f));
            InkTheme.updateBadge(this, badge3, "AGUARDANDO", InkTheme.BG_PAPER, InkTheme.INK_SOFT);
        } else {
            card1.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.ACCENT_GREEN, 20f, 2f));
            InkTheme.updateBadge(this, badge1, "✓ FEITA", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);

            card2.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_LIGHT, InkTheme.ACCENT_GREEN, 20f, 2f));
            InkTheme.updateBadge(this, badge2, "✓ FEITA", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);

            card3.setBackground(InkTheme.createBentoCard(this, InkTheme.CARD_WHITE, InkTheme.ACCENT_GREEN, 20f, 3.5f));
            InkTheme.updateBadge(this, badge3, "ATIVAR AGORA", InkTheme.ACCENT_GREEN_BG, InkTheme.ACCENT_GREEN);
        }
    }

    private LinearLayout makeStepCard(String num, String heading) {
        LinearLayout card = new LinearLayout(this);
        card.setOrientation(LinearLayout.VERTICAL);
        card.setPadding(dp(14), dp(14), dp(14), dp(16));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(12);
        card.setLayoutParams(lp);

        LinearLayout header = new LinearLayout(this);
        header.setOrientation(LinearLayout.HORIZONTAL);
        header.setGravity(Gravity.CENTER_VERTICAL);
        header.setPadding(0, 0, 0, dp(8));

        TextView nBox = new TextView(this);
        nBox.setText(num);
        nBox.setTextColor(InkTheme.INK_ON_DARK);
        nBox.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        nBox.setTypeface(null, Typeface.BOLD);
        nBox.setGravity(Gravity.CENTER);
        nBox.setBackground(InkTheme.createPill(this, InkTheme.INK_DARK, Color.TRANSPARENT, 8f));
        LinearLayout.LayoutParams nLp = new LinearLayout.LayoutParams(dp(26), dp(26));
        nLp.rightMargin = dp(8);

        TextView h = new TextView(this);
        h.setText(heading);
        h.setTextColor(InkTheme.INK_DARK);
        h.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f);
        h.setTypeface(null, Typeface.BOLD);

        TextView badge = InkTheme.makeBadge(this, "AGUARDANDO", InkTheme.BG_PAPER, InkTheme.INK_SOFT);

        header.addView(nBox, nLp);
        header.addView(h, new LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f));
        header.addView(badge);
        card.addView(header);
        card.setTag(badge);
        return card;
    }

    private TextView makeBodyText(String text) {
        TextView tv = new TextView(this);
        tv.setText(text);
        tv.setTextColor(InkTheme.INK_SOFT);
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f);
        tv.setLineSpacing(dp(2), 1f);
        tv.setPadding(0, 0, 0, dp(10));
        return tv;
    }

    private int dp(float v) {
        return InkTheme.dp(this, v);
    }
}
