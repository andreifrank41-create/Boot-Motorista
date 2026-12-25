package com.urbanonorte.autoaceite.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.CornerPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Botao quadrado arredondado de Play/Stop com morfismo animado (▷ <-> ■),
 * legenda "INICIAR" / "PARAR" logo abaixo do icone e pulso verde quando ativo.
 */
public class InkPlayButtonView extends View {
    private boolean active = false;
    private float morphProgress = 0f; // 0 = Play (INICIAR), 1 = Stop (PARAR)
    private float pulsePhase = 0f;

    private ValueAnimator morphAnim;
    private ValueAnimator pulseAnim;
    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pulseRingPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint labelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF cardRect = new RectF();
    private final RectF shadowRect = new RectF();
    private final Path playPath = new Path();

    public InkPlayButtonView(Context ctx) {
        super(ctx);
        shadowPaint.setStyle(Paint.Style.FILL);
        fillPaint.setStyle(Paint.Style.FILL);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.9f));

        iconStrokePaint.setStyle(Paint.Style.STROKE);
        iconStrokePaint.setStrokeWidth(InkTheme.dpf(ctx, 3.0f));
        iconStrokePaint.setStrokeJoin(Paint.Join.ROUND);
        iconStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        iconStrokePaint.setPathEffect(new CornerPathEffect(InkTheme.dpf(ctx, 3.5f)));

        iconFillPaint.setStyle(Paint.Style.FILL);

        pulseRingPaint.setStyle(Paint.Style.STROKE);
        pulseRingPaint.setStrokeWidth(InkTheme.dpf(ctx, 2.2f));

        labelPaint.setTextAlign(Paint.Align.CENTER);
        labelPaint.setTextSize(InkTheme.dpf(ctx, 10f));
        labelPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    public void setActive(boolean isActive, boolean animate) {
        if (this.active == isActive && animate) {
            updatePulseState();
            return;
        }
        this.active = isActive;
        float target = isActive ? 1f : 0f;
        if (morphAnim != null) morphAnim.cancel();
        if (animate) {
            morphAnim = ValueAnimator.ofFloat(morphProgress, target);
            morphAnim.setDuration(280L);
            morphAnim.setInterpolator(new OvershootInterpolator(1.3f));
            morphAnim.addUpdateListener(a -> {
                morphProgress = Math.max(0f, Math.min(1f, (float) a.getAnimatedValue()));
                invalidate();
            });
            morphAnim.start();
        } else {
            morphProgress = target;
            invalidate();
        }
        updatePulseState();
    }

    private void updatePulseState() {
        boolean shouldRun = active && isAttachedToWindow() && getVisibility() == VISIBLE;
        if (shouldRun) {
            if (pulseAnim == null) {
                pulseAnim = ValueAnimator.ofFloat(0f, 1f);
                pulseAnim.setDuration(1500L);
                pulseAnim.setRepeatCount(ValueAnimator.INFINITE);
                pulseAnim.setInterpolator(new LinearInterpolator());
                pulseAnim.addUpdateListener(a -> {
                    pulsePhase = (float) a.getAnimatedValue();
                    invalidate();
                });
                pulseAnim.start();
            } else if (!pulseAnim.isRunning()) {
                pulseAnim.start();
            }
        } else if (pulseAnim != null) {
            pulseAnim.cancel();
            pulsePhase = 0f;
            invalidate();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updatePulseState();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (morphAnim != null) morphAnim.cancel();
        if (pulseAnim != null) pulseAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updatePulseState();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int size = InkTheme.dp(getContext(), 82f);
        setMeasuredDimension(resolveSize(size, widthMeasureSpec), resolveSize(size, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        shadowPaint.setColor(InkTheme.SHADOW_COLOR);
        borderPaint.setColor(InkTheme.INK_DARK);
        iconStrokePaint.setColor(InkTheme.INK_DARK);
        iconFillPaint.setColor(InkTheme.INK_ON_DARK);
        pulseRingPaint.setColor(InkTheme.ACCENT_GREEN);

        float sh = InkTheme.dpf(getContext(), 3f);
        float halfStroke = borderPaint.getStrokeWidth() * 0.5f;
        float radius = InkTheme.dpf(getContext(), 22f);

        shadowRect.set(halfStroke, sh + halfStroke, w - halfStroke, h - halfStroke);
        cardRect.set(halfStroke, halfStroke, w - halfStroke, h - sh - halfStroke);

        canvas.drawRoundRect(shadowRect, radius, radius, shadowPaint);

        int bgColor = (int) argbEvaluator.evaluate(morphProgress, InkTheme.CARD_LIGHT, InkTheme.INK_DARK);
        fillPaint.setColor(bgColor);
        canvas.drawRoundRect(cardRect, radius, radius, fillPaint);
        canvas.drawRoundRect(cardRect, radius, radius, borderPaint);

        float cx = cardRect.centerX();
        float iconCy = cardRect.top + cardRect.height() * 0.40f;

        // Anel pulsante verde discreto enquanto ativo
        if (morphProgress > 0.5f) {
            float ringAlpha = (1f - pulsePhase) * 0.75f * morphProgress;
            float ringR = Math.min(cardRect.width(), cardRect.height()) * (0.20f + pulsePhase * 0.14f);
            pulseRingPaint.setAlpha(Math.round(ringAlpha * 255f));
            canvas.drawCircle(cx, iconCy, ringR, pulseRingPaint);
        }

        // Play outline (▷) desaparece enquanto Stop (■) aparece
        float playAlpha = 1f - morphProgress;
        if (playAlpha > 0.02f) {
            canvas.save();
            float s = 1f - morphProgress * 0.25f;
            canvas.scale(s, s, cx, iconCy);
            float sz = Math.min(cardRect.width(), cardRect.height()) * 0.175f;
            playPath.reset();
            playPath.moveTo(cx - sz * 0.55f, iconCy - sz);
            playPath.lineTo(cx + sz * 0.95f, iconCy);
            playPath.lineTo(cx - sz * 0.55f, iconCy + sz);
            playPath.close();
            iconStrokePaint.setAlpha(Math.round(playAlpha * 255f));
            canvas.drawPath(playPath, iconStrokePaint);
            canvas.restore();
        }

        if (morphProgress > 0.02f) {
            canvas.save();
            float s = 0.65f + morphProgress * 0.35f;
            canvas.scale(s, s, cx, iconCy);
            float halfBox = Math.min(cardRect.width(), cardRect.height()) * 0.125f;
            iconFillPaint.setAlpha(Math.round(morphProgress * 255f));
            float br = InkTheme.dpf(getContext(), 4f);
            canvas.drawRoundRect(cx - halfBox, iconCy - halfBox, cx + halfBox, iconCy + halfBox, br, br, iconFillPaint);
            canvas.restore();
        }

        // Legenda INICIAR / PARAR logo abaixo do icone
        float textY = cardRect.bottom - InkTheme.dpf(getContext(), 11f);
        int textColor = (int) argbEvaluator.evaluate(morphProgress, InkTheme.INK_DARK, InkTheme.INK_ON_DARK);
        labelPaint.setColor(textColor);
        String label = morphProgress < 0.5f ? "INICIAR" : "PARAR";
        float labelAlpha = Math.abs(morphProgress - 0.5f) * 2f;
        labelPaint.setAlpha(Math.max(70, Math.round(labelAlpha * 255f)));
        canvas.drawText(label, cx, textY, labelPaint);
    }
}
