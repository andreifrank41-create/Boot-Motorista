package com.urbanonorte.autoaceite;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Replica visual fiel da tela "Nova solicitacao" do Urbano Norte - Motorista
 * (br.com.urbanonorte.taxi.drivermachine) para testes ao vivo do detector,
 * dos filtros e do gesto de arrasto automatico.
 */
public class SimulatorActivity extends Activity {
    public static volatile boolean isVisible = false;

    private TextView priceView;
    private TextView distView;
    private TextView surgeView;
    private TextView paymentChipView;
    private TextView sourceChipView;
    private TextView resultBanner;
    private MockSlideToAcceptView sliderView;
    private LinearLayout cardContainer;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private int secondsLeft = 15;
    private boolean settled = false;

    private final Runnable timerRunnable = new Runnable() {
        @Override
        public void run() {
            if (!isVisible || settled) return;
            secondsLeft--;
            if (secondsLeft <= 0) {
                secondsLeft = 15;
            }
            sliderView.setSecondsLeft(secondsLeft, 15);
            handler.postDelayed(this, 1000L);
        }
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        FrameLayout root = new FrameLayout(this);
        root.setBackgroundColor(Color.parseColor("#475569"));

        // Fundo simulando mapa escurecido
        View mapBg = new MapBackdropView(this);
        root.addView(mapBg, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT));

        // Badge falso de saldo no topo direito (para validar que o parser ignora R$ do topo!)
        TextView fakeBalance = new TextView(this);
        fakeBalance.setText("R$ 35.00  >");
        fakeBalance.setTextColor(Color.parseColor("#334155"));
        fakeBalance.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        fakeBalance.setTypeface(null, Typeface.BOLD);
        fakeBalance.setPadding(dp(14), dp(8), dp(14), dp(8));
        GradientDrawable balBg = new GradientDrawable();
        balBg.setColor(Color.parseColor("#AAFFFFFF"));
        balBg.setCornerRadius(dp(20));
        fakeBalance.setBackground(balBg);
        FrameLayout.LayoutParams balLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.WRAP_CONTENT, FrameLayout.LayoutParams.WRAP_CONTENT,
                Gravity.TOP | Gravity.END);
        balLp.setMargins(0, dp(36), dp(14), 0);
        root.addView(fakeBalance, balLp);

        // Barra superior de presets rapidos (acima de Y=36% para nao interferir no card)
        LinearLayout topControls = new LinearLayout(this);
        topControls.setOrientation(LinearLayout.VERTICAL);
        topControls.setPadding(dp(12), dp(92), dp(12), 0);

        TextView simTitle = new TextView(this);
        simTitle.setText("SIMULADOR URBANO NORTE");
        simTitle.setTextColor(Color.WHITE);
        simTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        simTitle.setTypeface(null, Typeface.BOLD);
        topControls.addView(simTitle);

        LinearLayout presetRow = new LinearLayout(this);
        presetRow.setOrientation(LinearLayout.HORIZONTAL);
        presetRow.setPadding(0, dp(8), 0, 0);
        presetRow.addView(makePresetBtn("R$ 35,90\n50m • Pix", v -> showOffer("R$ 35,90", "50m", "1.4x", "Pix", "App")));
        presetRow.addView(makePresetBtn("R$ 24,00\nDinheiro", v -> showOffer("R$ 24,00", "800m", "1.2x", "Dinheiro", "Via central")));
        presetRow.addView(makePresetBtn("R$ 8,50\n4,5 km", v -> showOffer("R$ 8,50", "4,5 km", "1.0x", "Cartão", "App")));
        presetRow.addView(makePresetBtn("Voltar", v -> finish()));
        topControls.addView(presetRow);

        resultBanner = new TextView(this);
        resultBanner.setVisibility(View.GONE);
        resultBanner.setTextColor(Color.WHITE);
        resultBanner.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        resultBanner.setTypeface(null, Typeface.BOLD);
        resultBanner.setGravity(Gravity.CENTER);
        resultBanner.setPadding(dp(12), dp(10), dp(12), dp(10));
        LinearLayout.LayoutParams resLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        resLp.topMargin = dp(10);
        resultBanner.setLayoutParams(resLp);
        topControls.addView(resultBanner);

        root.addView(topControls, new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.WRAP_CONTENT, Gravity.TOP));

        // Card branco inferior ocupando proporcao fiel (Y ~ 45% ate 96%)
        cardContainer = new LinearLayout(this);
        cardContainer.setOrientation(LinearLayout.VERTICAL);
        GradientDrawable cardBg = new GradientDrawable();
        cardBg.setColor(Color.WHITE);
        cardBg.setCornerRadii(new float[]{dp(12), dp(12), dp(12), dp(12), 0, 0, 0, 0});
        cardContainer.setBackground(cardBg);

        LinearLayout infoPart = new LinearLayout(this);
        infoPart.setOrientation(LinearLayout.VERTICAL);
        infoPart.setGravity(Gravity.CENTER_HORIZONTAL);
        infoPart.setPadding(dp(20), dp(18), dp(20), dp(10));

        TextView reqTitle = new TextView(this);
        reqTitle.setText("Nova solicitação");
        reqTitle.setTextColor(Color.parseColor("#00AEFC"));
        reqTitle.setTextSize(TypedValue.COMPLEX_UNIT_SP, 20);
        reqTitle.setTypeface(null, Typeface.BOLD);
        infoPart.addView(reqTitle);

        priceView = new TextView(this);
        priceView.setText("R$ 35,90");
        priceView.setTextColor(Color.parseColor("#111827"));
        priceView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 36);
        priceView.setTypeface(null, Typeface.BOLD);
        priceView.setPadding(0, dp(4), 0, dp(8));
        infoPart.addView(priceView);

        LinearLayout metricsRow = new LinearLayout(this);
        metricsRow.setOrientation(LinearLayout.HORIZONTAL);
        metricsRow.setGravity(Gravity.CENTER);
        distView = new TextView(this);
        distView.setText("50m");
        distView.setTextColor(Color.parseColor("#0F172A"));
        distView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        distView.setTypeface(null, Typeface.BOLD);
        distView.setPadding(0, 0, dp(28), 0);

        surgeView = new TextView(this);
        surgeView.setText("⚡ 1.4x");
        surgeView.setTextColor(Color.parseColor("#0284C7"));
        surgeView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 16);
        surgeView.setTypeface(null, Typeface.BOLD);

        metricsRow.addView(distView);
        metricsRow.addView(surgeView);
        infoPart.addView(metricsRow);

        View divider = new View(this);
        divider.setBackgroundColor(Color.parseColor("#E5E7EB"));
        LinearLayout.LayoutParams divLp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(1));
        divLp.setMargins(0, dp(14), 0, dp(12));
        infoPart.addView(divider, divLp);

        infoPart.addView(makeAddressLabel("Embarque", "Rua da Assembléia, 172"));
        infoPart.addView(makeAddressLabel("Destino", "Avenida Rio Branco, 174"));

        LinearLayout chips = new LinearLayout(this);
        chips.setOrientation(LinearLayout.HORIZONTAL);
        chips.setGravity(Gravity.CENTER);
        chips.setPadding(0, dp(12), 0, dp(6));
        chips.addView(makeChip("Comum"));
        paymentChipView = makeChip("Pix");
        sourceChipView = makeChip("App");
        chips.addView(paymentChipView);
        chips.addView(sourceChipView);
        infoPart.addView(chips);

        cardContainer.addView(infoPart, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f));

        sliderView = new MockSlideToAcceptView(this, new MockSlideToAcceptView.Listener() {
            @Override
            public void onAccepted() {
                settled = true;
                showBanner("CORRIDA ACEITA! (" + priceView.getText() + ")", "#16A34A");
                BotState.addSimLog("Simulador confirmou: corrida ACEITA por arrasto!");
            }

            @Override
            public void onDeclined() {
                settled = true;
                showBanner("CORRIDA RECUSADA (" + paymentChipView.getText() + ")", "#DC2626");
                BotState.addSimLog("Simulador confirmou: corrida RECUSADA por arrasto p/ esquerda!");
            }
        });
        cardContainer.addView(sliderView, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, dp(122)));

        FrameLayout.LayoutParams cardLp = new FrameLayout.LayoutParams(
                FrameLayout.LayoutParams.MATCH_PARENT, FrameLayout.LayoutParams.MATCH_PARENT, Gravity.BOTTOM);
        cardLp.setMargins(dp(12), 0, dp(12), dp(28));
        root.addView(cardContainer, cardLp);

        // Ajusta altura exata do card para começar em ~45% da tela
        root.post(() -> {
            int totalH = root.getHeight();
            if (totalH > 0) {
                FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) cardContainer.getLayoutParams();
                lp.topMargin = Math.round(totalH * 0.45f);
                lp.height = FrameLayout.LayoutParams.MATCH_PARENT;
                lp.bottomMargin = Math.round(totalH * 0.04f);
                cardContainer.setLayoutParams(lp);
            }
        });

        setContentView(root);
        showOffer("R$ 35,90", "50m", "1.4x", "Pix", "App");
    }

    @Override
    protected void onResume() {
        super.onResume();
        isVisible = true;
        BotState.activePackage = getPackageName();
        BotState.notifyChanged();
        if (!settled) {
            handler.removeCallbacks(timerRunnable);
            handler.postDelayed(timerRunnable, 1000L);
        }
    }

    @Override
    protected void onPause() {
        isVisible = false;
        BotState.notifyChanged();
        handler.removeCallbacks(timerRunnable);
        super.onPause();
    }

    private void showOffer(String price, String dist, String surge, String payment, String source) {
        settled = false;
        secondsLeft = 15;
        priceView.setText(price);
        distView.setText(dist);
        surgeView.setText("⚡ " + surge);
        paymentChipView.setText(payment);
        sourceChipView.setText(source);
        resultBanner.setVisibility(View.GONE);
        sliderView.reset();
        sliderView.setSecondsLeft(15, 15);
        handler.removeCallbacks(timerRunnable);
        if (isVisible) {
            handler.postDelayed(timerRunnable, 1000L);
        }
    }

    private void showBanner(String text, String colorHex) {
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor(colorHex));
        bg.setCornerRadius(dp(10));
        resultBanner.setBackground(bg);
        resultBanner.setText(text);
        resultBanner.setVisibility(View.VISIBLE);
    }

    private Button makePresetBtn(String text, View.OnClickListener click) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextColor(Color.WHITE);
        b.setTextSize(TypedValue.COMPLEX_UNIT_SP, 11);
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.parseColor("#CC1E293B"));
        bg.setCornerRadius(dp(8));
        bg.setStroke(dp(1), Color.parseColor("#64748B"));
        b.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, dp(48), 1f);
        lp.setMargins(dp(3), 0, dp(3), 0);
        b.setLayoutParams(lp);
        b.setOnClickListener(click);
        return b;
    }

    private LinearLayout makeAddressLabel(String title, String address) {
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.bottomMargin = dp(8);
        box.setLayoutParams(lp);

        TextView t = new TextView(this);
        t.setText(title);
        t.setTextColor(Color.parseColor("#111827"));
        t.setTextSize(TypedValue.COMPLEX_UNIT_SP, 13);
        t.setTypeface(null, Typeface.BOLD);

        TextView a = new TextView(this);
        a.setText(address);
        a.setTextColor(Color.parseColor("#374151"));
        a.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);

        box.addView(t);
        box.addView(a);
        return box;
    }

    private TextView makeChip(String label) {
        TextView tv = new TextView(this);
        tv.setText(label);
        tv.setTextColor(Color.parseColor("#374151"));
        tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 12);
        tv.setPadding(dp(14), dp(6), dp(14), dp(6));
        GradientDrawable bg = new GradientDrawable();
        bg.setColor(Color.WHITE);
        bg.setStroke(dp(1), Color.parseColor("#D1D5DB"));
        bg.setCornerRadius(dp(16));
        tv.setBackground(bg);
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT, LinearLayout.LayoutParams.WRAP_CONTENT);
        lp.setMargins(dp(4), 0, dp(4), 0);
        tv.setLayoutParams(lp);
        return tv;
    }

    private int dp(int v) {
        return Math.round(TypedValue.applyDimension(
                TypedValue.COMPLEX_UNIT_DIP, v, getResources().getDisplayMetrics()));
    }

    private static final class MapBackdropView extends View {
        private final Paint linePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint hexPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        MapBackdropView(Context ctx) {
            super(ctx);
            linePaint.setColor(Color.parseColor("#334155"));
            linePaint.setStrokeWidth(3f);
            hexPaint.setColor(Color.parseColor("#33D97706"));
            hexPaint.setStyle(Paint.Style.FILL);
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            canvas.drawColor(Color.parseColor("#525E6E"));
            for (int y = 0; y < h; y += 90) {
                canvas.drawLine(0, y, w, y + 40, linePaint);
            }
            for (int x = 0; x < w; x += 110) {
                canvas.drawLine(x, 0, x - 30, h, linePaint);
            }
            canvas.drawCircle(w * 0.5f, h * 0.36f, w * 0.24f, hexPaint);
        }
    }

    private static final class MockSlideToAcceptView extends View {
        interface Listener {
            void onAccepted();
            void onDeclined();
        }

        private final Listener listener;
        private int secondsLeft = 15;
        private int maxSeconds = 15;
        private float knobXNorm = 0.50f;
        private boolean dragging = false;
        private boolean finished = false;

        private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint redPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lightRedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint greenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint lightGreenPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint whitePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint darkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint trackRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

        MockSlideToAcceptView(Context ctx, Listener listener) {
            super(ctx);
            this.listener = listener;

            bgPaint.setColor(Color.parseColor("#F5F6F7"));
            redPaint.setColor(Color.rgb(217, 67, 68));
            redPaint.setStrokeWidth(11f);
            redPaint.setStrokeCap(Paint.Cap.ROUND);
            redPaint.setStyle(Paint.Style.STROKE);

            lightRedPaint.setColor(Color.rgb(235, 160, 161));
            lightRedPaint.setStrokeWidth(6f);
            lightRedPaint.setStrokeCap(Paint.Cap.ROUND);
            lightRedPaint.setStyle(Paint.Style.STROKE);

            greenPaint.setColor(Color.rgb(53, 182, 44));
            greenPaint.setStrokeWidth(11f);
            greenPaint.setStrokeCap(Paint.Cap.ROUND);
            greenPaint.setStyle(Paint.Style.STROKE);

            lightGreenPaint.setColor(Color.rgb(155, 218, 152));
            lightGreenPaint.setStrokeWidth(6f);
            lightGreenPaint.setStrokeCap(Paint.Cap.ROUND);
            lightGreenPaint.setStyle(Paint.Style.STROKE);

            whitePaint.setColor(Color.WHITE);
            whitePaint.setStyle(Paint.Style.FILL);

            darkPaint.setColor(Color.parseColor("#111827"));
            darkPaint.setStyle(Paint.Style.FILL);

            trackRingPaint.setColor(Color.parseColor("#1F2937"));
            trackRingPaint.setStrokeWidth(9f);
            trackRingPaint.setStyle(Paint.Style.STROKE);

            labelPaint.setTextAlign(Paint.Align.CENTER);
            labelPaint.setTextSize(30f);
        }

        void setSecondsLeft(int sec, int maxSec) {
            this.secondsLeft = sec;
            this.maxSeconds = Math.max(1, maxSec);
            invalidate();
        }

        void reset() {
            this.knobXNorm = 0.50f;
            this.dragging = false;
            this.finished = false;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            super.onDraw(canvas);
            int w = getWidth();
            int h = getHeight();
            canvas.drawRect(0, 0, w, h, bgPaint);

            float cy = h * 0.44f;

            // Esquerda: X vermelho "Recusar"
            float rx = w * 0.156f;
            float rSize = Math.min(w, h) * 0.16f;
            canvas.drawLine(rx - rSize, cy - rSize, rx + rSize, cy + rSize, redPaint);
            canvas.drawLine(rx + rSize, cy - rSize, rx - rSize, cy + rSize, redPaint);
            labelPaint.setColor(Color.rgb(217, 67, 68));
            canvas.drawText("Recusar", rx, cy + rSize + 44f, labelPaint);

            // Direita: check verde "Aceitar"
            float gx = w * 0.847f;
            Path check = new Path();
            check.moveTo(gx - rSize * 1.15f, cy);
            check.lineTo(gx - rSize * 0.25f, cy + rSize * 0.85f);
            check.lineTo(gx + rSize * 1.25f, cy - rSize * 0.85f);
            canvas.drawPath(check, greenPaint);
            labelPaint.setColor(Color.rgb(53, 182, 44));
            canvas.drawText("Aceitar", gx, cy + rSize + 44f, labelPaint);

            // Setas << e >>
            if (!finished) {
                float lx1 = w * 0.36f;
                drawChevron(canvas, lx1, cy, -1, lightRedPaint);
                drawChevron(canvas, lx1 + 22f, cy, -1, lightRedPaint);

                float gx1 = w * 0.64f;
                drawChevron(canvas, gx1 - 22f, cy, 1, lightGreenPaint);
                drawChevron(canvas, gx1, cy, 1, lightGreenPaint);
            }

            // Centro: botao circular do carro + anel verde regressivo
            float kx = w * knobXNorm;
            float radius = h * 0.31f;
            canvas.drawCircle(kx, cy, radius, whitePaint);
            RectF oval = new RectF(kx - radius, cy - radius, kx + radius, cy + radius);
            canvas.drawArc(oval, -90f, 360f, false, trackRingPaint);

            float sweep = Math.max(90f, 360f * (secondsLeft / (float) maxSeconds));
            canvas.drawArc(oval, -90f, sweep, false, greenPaint);

            // Icone de carro preto minimalista no centro
            RectF roof = new RectF(kx - radius * 0.36f, cy - radius * 0.28f, kx + radius * 0.36f, cy - radius * 0.02f);
            canvas.drawRoundRect(roof, 8f, 8f, darkPaint);
            RectF body = new RectF(kx - radius * 0.48f, cy - radius * 0.06f, kx + radius * 0.48f, cy + radius * 0.22f);
            canvas.drawRoundRect(body, 6f, 6f, darkPaint);
            canvas.drawRect(kx - radius * 0.42f, cy + radius * 0.20f, kx - radius * 0.22f, cy + radius * 0.32f, darkPaint);
            canvas.drawRect(kx + radius * 0.22f, cy + radius * 0.20f, kx + radius * 0.42f, cy + radius * 0.32f, darkPaint);

            labelPaint.setColor(Color.parseColor("#111827"));
            canvas.drawText(String.valueOf(secondsLeft), w * 0.50f, cy + radius + 34f, labelPaint);
        }

        private void drawChevron(Canvas canvas, float cx, float cy, int dir, Paint p) {
            Path path = new Path();
            path.moveTo(cx - dir * 10f, cy - 16f);
            path.lineTo(cx + dir * 10f, cy);
            path.lineTo(cx - dir * 10f, cy + 16f);
            canvas.drawPath(path, p);
        }

        @Override
        public boolean onTouchEvent(MotionEvent event) {
            if (finished) return false;
            int w = getWidth();
            if (w <= 0) return false;
            float normX = event.getX() / w;

            switch (event.getAction()) {
                case MotionEvent.ACTION_DOWN:
                    if (Math.abs(normX - knobXNorm) <= 0.16f) {
                        dragging = true;
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_MOVE:
                    if (dragging) {
                        knobXNorm = Math.max(0.14f, Math.min(0.88f, normX));
                        invalidate();
                        return true;
                    }
                    return false;
                case MotionEvent.ACTION_UP:
                case MotionEvent.ACTION_CANCEL:
                    if (dragging) {
                        dragging = false;
                        if (knobXNorm >= 0.78f) {
                            knobXNorm = 0.847f;
                            finished = true;
                            invalidate();
                            if (listener != null) listener.onAccepted();
                        } else if (knobXNorm <= 0.22f) {
                            knobXNorm = 0.156f;
                            finished = true;
                            invalidate();
                            if (listener != null) listener.onDeclined();
                        } else {
                            knobXNorm = 0.50f;
                            invalidate();
                        }
                        return true;
                    }
                    return false;
                default:
                    return false;
            }
        }
    }
}
