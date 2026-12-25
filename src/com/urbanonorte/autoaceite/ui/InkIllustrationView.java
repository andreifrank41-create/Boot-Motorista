package com.urbanonorte.autoaceite.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.LinearInterpolator;

/**
 * Ilustracoes vetoriais minimalistas em traco Paper & Ink (0 KB de bitmap):
 * - MODE_DRIVER_HERO: carro minimalista na estrada com folhinhas flutuando
 * - MODE_STATUS_NIGHT: card vertical carvao (estilo "Battery 100%") com ceu estrelado + carro
 * - MODE_MINI_BARS: widget quadrado com 3 cilindros verticais animados
 */
public class InkIllustrationView extends View {
    public static final int MODE_DRIVER_HERO = 1;
    public static final int MODE_STATUS_NIGHT = 2;
    public static final int MODE_MINI_BARS = 3;

    private final int mode;
    private float floatPhase = 0f;
    private int readinessPct = 0;
    private final float[] barValues = new float[]{0.35f, 0.85f, 0.60f};
    private final float[] targetBars = new float[]{0.35f, 0.85f, 0.60f};

    private ValueAnimator idleAnim;
    private ValueAnimator barsAnim;

    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint strokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint whiteStrokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint whiteFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint accentPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Path path = new Path();
    private final RectF rect = new RectF();
    private final Rect srcRect = new Rect();
    private final Path clipPath = new Path();
    private Bitmap nightCardBmp;

    public InkIllustrationView(Context ctx, int mode) {
        super(ctx);
        this.mode = mode;

        if (mode == MODE_STATUS_NIGHT) {
            int id = ctx.getResources().getIdentifier("nb_card_night", "drawable", ctx.getPackageName());
            if (id != 0) {
                try {
                    nightCardBmp = BitmapFactory.decodeResource(ctx.getResources(), id);
                } catch (Throwable ignored) {
                }
            }
        }

        fillPaint.setColor(InkTheme.INK_DARK);
        fillPaint.setStyle(Paint.Style.FILL);

        strokePaint.setColor(InkTheme.INK_DARK);
        strokePaint.setStyle(Paint.Style.STROKE);
        strokePaint.setStrokeWidth(InkTheme.dpf(ctx, 1.8f));
        strokePaint.setStrokeCap(Paint.Cap.ROUND);
        strokePaint.setStrokeJoin(Paint.Join.ROUND);

        whiteStrokePaint.setColor(0xFFFFFFFF);
        whiteStrokePaint.setStyle(Paint.Style.STROKE);
        whiteStrokePaint.setStrokeWidth(InkTheme.dpf(ctx, 1.6f));
        whiteStrokePaint.setStrokeCap(Paint.Cap.ROUND);
        whiteStrokePaint.setStrokeJoin(Paint.Join.ROUND);

        whiteFillPaint.setColor(0xFFFFFFFF);
        whiteFillPaint.setStyle(Paint.Style.FILL);

        accentPaint.setColor(InkTheme.ACCENT_GREEN);
        accentPaint.setStyle(Paint.Style.FILL);

        textPaint.setColor(0xFFFFFFFF);
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));
    }

    public void setReadinessPercent(int pct) {
        int clamped = Math.max(0, Math.min(100, pct));
        if (readinessPct != clamped) {
            readinessPct = clamped;
            invalidate();
        }
    }

    public void setBarValues(float b0, float b1, float b2, boolean animate) {
        targetBars[0] = Math.max(0.18f, Math.min(1f, b0));
        targetBars[1] = Math.max(0.18f, Math.min(1f, b1));
        targetBars[2] = Math.max(0.18f, Math.min(1f, b2));
        if (barsAnim != null) barsAnim.cancel();
        if (animate) {
            final float s0 = barValues[0], s1 = barValues[1], s2 = barValues[2];
            barsAnim = ValueAnimator.ofFloat(0f, 1f);
            barsAnim.setDuration(360L);
            barsAnim.setInterpolator(new DecelerateInterpolator(1.5f));
            barsAnim.addUpdateListener(a -> {
                float t = (float) a.getAnimatedValue();
                barValues[0] = s0 + (targetBars[0] - s0) * t;
                barValues[1] = s1 + (targetBars[1] - s1) * t;
                barValues[2] = s2 + (targetBars[2] - s2) * t;
                invalidate();
            });
            barsAnim.start();
        } else {
            barValues[0] = targetBars[0];
            barValues[1] = targetBars[1];
            barValues[2] = targetBars[2];
            invalidate();
        }
    }

    private void updateIdleAnim() {
        boolean shouldRun = (mode == MODE_DRIVER_HERO || mode == MODE_STATUS_NIGHT)
                && isAttachedToWindow() && getVisibility() == VISIBLE;
        if (shouldRun) {
            if (idleAnim == null) {
                idleAnim = ValueAnimator.ofFloat(0f, (float) (Math.PI * 2.0));
                idleAnim.setDuration(3600L);
                idleAnim.setRepeatCount(ValueAnimator.INFINITE);
                idleAnim.setInterpolator(new LinearInterpolator());
                idleAnim.addUpdateListener(a -> {
                    floatPhase = (float) a.getAnimatedValue();
                    invalidate();
                });
                idleAnim.start();
            } else if (!idleAnim.isRunning()) {
                idleAnim.start();
            }
        } else if (idleAnim != null) {
            idleAnim.cancel();
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateIdleAnim();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (idleAnim != null) idleAnim.cancel();
        if (barsAnim != null) barsAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateIdleAnim();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        fillPaint.setColor(InkTheme.INK_DARK);
        strokePaint.setColor(InkTheme.INK_DARK);
        whiteFillPaint.setColor(InkTheme.isDarkMode() ? InkTheme.CARD_LIGHT : 0xFFFFFFFF);
        accentPaint.setColor(InkTheme.ACCENT_GREEN);

        if (mode == MODE_STATUS_NIGHT) {
            drawStatusNight(canvas, w, h);
        } else if (mode == MODE_MINI_BARS) {
            drawMiniBars(canvas, w, h);
        } else {
            drawDriverHero(canvas, w, h);
        }
    }

    private void drawStatusNight(Canvas canvas, int w, int h) {
        float pad = InkTheme.dpf(getContext(), 12f);

        if (nightCardBmp != null && !nightCardBmp.isRecycled()) {
            canvas.save();
            float sh = InkTheme.dpf(getContext(), 3f);
            float inset = InkTheme.dpf(getContext(), 1.8f);
            float r = InkTheme.dpf(getContext(), 20.5f);
            rect.set(inset, inset, w - inset, h - sh - inset);
            clipPath.reset();
            clipPath.addRoundRect(rect, r, r, Path.Direction.CW);
            canvas.clipPath(clipPath);

            int bw = nightCardBmp.getWidth();
            int bh = nightCardBmp.getHeight();
            float scale = Math.max(rect.width() / bw, rect.height() / bh);
            float dw = bw * scale;
            float dh = bh * scale;
            float left = rect.centerX() - dw * 0.5f;
            float top = rect.bottom - dh + InkTheme.dpf(getContext(), 10f);
            srcRect.set(0, 0, bw, bh);
            canvas.drawBitmap(nightCardBmp, srcRect, new RectF(left, top, left + dw, top + dh), bmpPaint);

            // Titulo e percentual sobre o ceu escuro da arte Nano Banana
            textPaint.setColor(0xFFD1D5DB);
            textPaint.setTextSize(InkTheme.dpf(getContext(), 11.5f));
            canvas.drawText("Prontidão", pad, InkTheme.dpf(getContext(), 22f), textPaint);

            textPaint.setColor(readinessPct >= 100 ? 0xFF6EE7B7 : 0xFFFFFFFF);
            textPaint.setTextSize(InkTheme.dpf(getContext(), 19f));
            canvas.drawText(readinessPct + "%", pad, InkTheme.dpf(getContext(), 44f), textPaint);
            canvas.restore();
            return;
        }

        // Titulo e percentual (fallback vetorial)
        textPaint.setColor(0xFFD1D5DB);
        textPaint.setTextSize(InkTheme.dpf(getContext(), 11.5f));
        canvas.drawText("Prontidão", pad, InkTheme.dpf(getContext(), 22f), textPaint);

        textPaint.setColor(readinessPct >= 100 ? 0xFF6EE7B7 : 0xFFFFFFFF);
        textPaint.setTextSize(InkTheme.dpf(getContext(), 19f));
        canvas.drawText(readinessPct + "%", pad, InkTheme.dpf(getContext(), 44f), textPaint);

        // Lua e estrelinhas
        float moonCx = w * 0.78f;
        float moonCy = h * 0.28f;
        float moonR = Math.min(w, h) * 0.13f;
        canvas.drawCircle(moonCx, moonCy, moonR, whiteStrokePaint);
        canvas.drawCircle(moonCx - moonR * 0.25f, moonCy - moonR * 0.15f, moonR * 0.18f, whiteStrokePaint);

        float twinkle = 0.6f + 0.4f * (float) Math.sin(floatPhase);
        whiteFillPaint.setAlpha(Math.round(twinkle * 220f));
        canvas.drawCircle(w * 0.25f, h * 0.42f, InkTheme.dpf(getContext(), 1.6f), whiteFillPaint);
        canvas.drawCircle(w * 0.52f, h * 0.36f, InkTheme.dpf(getContext(), 1.3f), whiteFillPaint);
        canvas.drawCircle(w * 0.38f, h * 0.50f, InkTheme.dpf(getContext(), 1.4f), whiteFillPaint);
        whiteFillPaint.setAlpha(255);

        // Estrada curva branca
        float roadY = h * 0.76f;
        path.reset();
        path.moveTo(0, roadY + InkTheme.dpf(getContext(), 12f));
        path.quadTo(w * 0.5f, roadY - InkTheme.dpf(getContext(), 8f), w, roadY + InkTheme.dpf(getContext(), 6f));
        canvas.drawPath(path, whiteStrokePaint);

        // Carrinho minimalista branco sobre a estrada
        float bob = (float) Math.sin(floatPhase * 2f) * InkTheme.dpf(getContext(), 1.2f);
        float cx = w * 0.48f;
        float cy = roadY - InkTheme.dpf(getContext(), 6f) + bob;
        float cw = w * 0.46f;
        float ch = InkTheme.dpf(getContext(), 14f);

        rect.set(cx - cw * 0.5f, cy - ch * 0.5f, cx + cw * 0.5f, cy + ch * 0.5f);
        canvas.drawRoundRect(rect, InkTheme.dpf(getContext(), 5f), InkTheme.dpf(getContext(), 5f), whiteStrokePaint);

        path.reset();
        path.moveTo(cx - cw * 0.32f, cy - ch * 0.5f);
        path.lineTo(cx - cw * 0.16f, cy - ch * 1.15f);
        path.lineTo(cx + cw * 0.18f, cy - ch * 1.15f);
        path.lineTo(cx + cw * 0.34f, cy - ch * 0.5f);
        canvas.drawPath(path, whiteStrokePaint);

        float wr = InkTheme.dpf(getContext(), 4.2f);
        fillPaint.setColor(0xFF23272A);
        canvas.drawCircle(cx - cw * 0.28f, cy + ch * 0.55f, wr, fillPaint);
        canvas.drawCircle(cx - cw * 0.28f, cy + ch * 0.55f, wr, whiteStrokePaint);
        canvas.drawCircle(cx + cw * 0.28f, cy + ch * 0.55f, wr, fillPaint);
        canvas.drawCircle(cx + cw * 0.28f, cy + ch * 0.55f, wr, whiteStrokePaint);
        fillPaint.setColor(InkTheme.INK_DARK);
    }

    private void drawMiniBars(Canvas canvas, int w, int h) {
        float padX = w * 0.16f;
        float padY = h * 0.17f;
        float availW = w - padX * 2f;
        float availH = h - padY * 2f;
        float gap = availW * 0.12f;
        float barW = (availW - gap * 2f) / 3f;
        float r = barW * 0.45f;

        for (int i = 0; i < 3; i++) {
            float bx = padX + i * (barW + gap);
            float bh = availH * barValues[i];
            float top = padY + (availH - bh);
            rect.set(bx, top, bx + barW, padY + availH);
            fillPaint.setColor(i == 1 ? InkTheme.INK_SOFT : InkTheme.BG_PAPER);
            canvas.drawRoundRect(rect, r, r, fillPaint);
            canvas.drawRoundRect(rect, r, r, strokePaint);
            // Bolinha caracteristica igual ao widget da referencia
            float dotY = i == 2 ? (top + barW * 0.55f) : (padY + availH - barW * 0.55f);
            canvas.drawCircle(bx + barW * 0.5f, dotY, barW * 0.22f, strokePaint);
        }
        fillPaint.setColor(InkTheme.INK_DARK);
    }

    private void drawDriverHero(Canvas canvas, int w, int h) {
        float roadY = h * 0.78f;

        // Folhinhas/brisas flutuantes estilo editorial da referencia
        float bob1 = (float) Math.sin(floatPhase) * InkTheme.dpf(getContext(), 3f);
        float bob2 = (float) Math.cos(floatPhase * 1.2f) * InkTheme.dpf(getContext(), 2.5f);
        drawLeaf(canvas, w * 0.18f, h * 0.24f + bob1, InkTheme.dpf(getContext(), 7f), -25f);
        drawLeaf(canvas, w * 0.82f, h * 0.20f + bob2, InkTheme.dpf(getContext(), 6f), 30f);

        // Pin de destino minimalista
        float pinX = w * 0.78f;
        float pinY = h * 0.46f + bob2 * 0.5f;
        float pinR = InkTheme.dpf(getContext(), 7f);
        canvas.drawCircle(pinX, pinY, pinR, strokePaint);
        canvas.drawCircle(pinX, pinY, pinR * 0.38f, accentPaint);

        // Estrada curva
        path.reset();
        path.moveTo(w * 0.06f, roadY + InkTheme.dpf(getContext(), 6f));
        path.quadTo(w * 0.52f, roadY - InkTheme.dpf(getContext(), 8f), w * 0.94f, roadY + InkTheme.dpf(getContext(), 4f));
        canvas.drawPath(path, strokePaint);

        // Carrinho em traco carvao preenchido branco/carvao
        float carBob = (float) Math.sin(floatPhase * 2f) * InkTheme.dpf(getContext(), 1.3f);
        float cx = w * 0.44f;
        float cy = roadY - InkTheme.dpf(getContext(), 9f) + carBob;
        float cw = w * 0.46f;
        float ch = InkTheme.dpf(getContext(), 16f);

        // Cabine preenchida carvao
        path.reset();
        path.moveTo(cx - cw * 0.30f, cy - ch * 0.35f);
        path.lineTo(cx - cw * 0.14f, cy - ch * 1.15f);
        path.lineTo(cx + cw * 0.18f, cy - ch * 1.15f);
        path.lineTo(cx + cw * 0.34f, cy - ch * 0.35f);
        path.close();
        fillPaint.setColor(InkTheme.INK_DARK);
        canvas.drawPath(path, fillPaint);

        // Carroceria branca com contorno carvao
        rect.set(cx - cw * 0.5f, cy - ch * 0.45f, cx + cw * 0.5f, cy + ch * 0.45f);
        canvas.drawRoundRect(rect, InkTheme.dpf(getContext(), 6f), InkTheme.dpf(getContext(), 6f), whiteFillPaint);
        canvas.drawRoundRect(rect, InkTheme.dpf(getContext(), 6f), InkTheme.dpf(getContext(), 6f), strokePaint);

        // Farol verde discreto
        canvas.drawCircle(cx + cw * 0.38f, cy, InkTheme.dpf(getContext(), 2.5f), accentPaint);

        // Rodas
        float wr = InkTheme.dpf(getContext(), 5.2f);
        canvas.drawCircle(cx - cw * 0.28f, cy + ch * 0.48f, wr, fillPaint);
        canvas.drawCircle(cx - cw * 0.28f, cy + ch * 0.48f, wr * 0.4f, whiteFillPaint);
        canvas.drawCircle(cx + cw * 0.28f, cy + ch * 0.48f, wr, fillPaint);
        canvas.drawCircle(cx + cw * 0.28f, cy + ch * 0.48f, wr * 0.4f, whiteFillPaint);
    }

    private void drawLeaf(Canvas canvas, float cx, float cy, float size, float deg) {
        canvas.save();
        canvas.rotate(deg, cx, cy);
        path.reset();
        path.moveTo(cx - size, cy);
        path.quadTo(cx, cy - size * 0.7f, cx + size, cy);
        path.quadTo(cx, cy + size * 0.7f, cx - size, cy);
        path.close();
        fillPaint.setColor(0xFF5D646B);
        canvas.drawPath(path, fillPaint);
        canvas.drawPath(path, strokePaint);
        canvas.restore();
        fillPaint.setColor(InkTheme.INK_DARK);
    }
}
