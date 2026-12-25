package com.urbanonorte.autoaceite.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Barra em capsula no estilo das barras inferiores da referencia
 * ("This month left 03 days"). Funciona como barra de progresso animada
 * e tambem como Slider interativo fluido a 120Hz.
 */
public class InkCapsuleProgressView extends View {
    public interface OnProgressChangeListener {
        void onProgressChanged(float progress, boolean fromUser);
    }

    private float progress = 0f;
    private boolean interactive = false;
    private boolean greenWhenFull = true;
    private ValueAnimator animator;
    private OnProgressChangeListener listener;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint fillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint handlePaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF barRect = new RectF();
    private final RectF shadowRect = new RectF();
    private final Path clipPath = new Path();

    public InkCapsuleProgressView(Context ctx) {
        super(ctx);
        shadowPaint.setColor(InkTheme.SHADOW_COLOR);
        shadowPaint.setStyle(Paint.Style.FILL);

        bgPaint.setColor(InkTheme.CARD_WHITE);
        bgPaint.setStyle(Paint.Style.FILL);

        fillPaint.setColor(InkTheme.INK_DARK);
        fillPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(InkTheme.INK_DARK);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.8f));

        handlePaint.setColor(0xFFFFFFFF);
        handlePaint.setStyle(Paint.Style.FILL);
    }

    public void setInteractive(boolean interactive) {
        this.interactive = interactive;
        invalidate();
    }

    public void setGreenWhenFull(boolean greenWhenFull) {
        this.greenWhenFull = greenWhenFull;
        invalidate();
    }

    public void setOnProgressChangeListener(OnProgressChangeListener l) {
        this.listener = l;
    }

    public float getProgress() {
        return progress;
    }

    public void setProgress(float target, boolean animate) {
        float clamped = Math.max(0f, Math.min(1f, target));
        if (animator != null) animator.cancel();
        if (animate) {
            animator = ValueAnimator.ofFloat(progress, clamped);
            animator.setDuration(300L);
            animator.setInterpolator(new DecelerateInterpolator(1.5f));
            animator.addUpdateListener(a -> {
                progress = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            progress = clamped;
            invalidate();
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        if (!interactive || !isEnabled()) return false;
        int w = getWidth();
        if (w <= 0) return false;
        switch (event.getAction()) {
            case MotionEvent.ACTION_DOWN:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(true);
                performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
                updateFromTouch(event.getX(), w);
                return true;
            case MotionEvent.ACTION_MOVE:
                updateFromTouch(event.getX(), w);
                return true;
            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (getParent() != null) getParent().requestDisallowInterceptTouchEvent(false);
                return true;
            default:
                return false;
        }
    }

    private void updateFromTouch(float x, int w) {
        float pad = InkTheme.dpf(getContext(), 6f);
        float p = Math.max(0f, Math.min(1f, (x - pad) / Math.max(1f, w - pad * 2f)));
        progress = p;
        invalidate();
        if (listener != null) {
            listener.onProgressChanged(progress, true);
        }
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredH = InkTheme.dp(getContext(), interactive ? 28f : 24f);
        setMeasuredDimension(
                resolveSize(InkTheme.dp(getContext(), 200f), widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        shadowPaint.setColor(InkTheme.SHADOW_COLOR);
        bgPaint.setColor(InkTheme.CARD_WHITE);
        borderPaint.setColor(InkTheme.INK_DARK);
        handlePaint.setColor(InkTheme.INK_ON_DARK);

        float sh = InkTheme.dpf(getContext(), 2.5f);
        float halfS = borderPaint.getStrokeWidth() * 0.5f;
        shadowRect.set(halfS, sh + halfS, w - halfS, h - halfS);
        barRect.set(halfS, halfS, w - halfS, h - sh - halfS);
        float r = barRect.height() * 0.5f;

        canvas.drawRoundRect(shadowRect, r, r, shadowPaint);
        canvas.drawRoundRect(barRect, r, r, bgPaint);

        if (progress > 0.005f) {
            canvas.save();
            clipPath.reset();
            clipPath.addRoundRect(barRect, r, r, Path.Direction.CW);
            canvas.clipPath(clipPath);

            fillPaint.setColor((greenWhenFull && !interactive && progress >= 0.99f)
                    ? InkTheme.ACCENT_GREEN : InkTheme.INK_DARK);
            float minFill = interactive ? barRect.height() : barRect.height() * 0.6f;
            float fillW = Math.max(minFill, barRect.width() * progress);
            canvas.drawRoundRect(barRect.left, barRect.top, barRect.left + fillW, barRect.bottom, r, r, fillPaint);

            if (interactive) {
                float dotR = barRect.height() * 0.22f;
                float dotCx = Math.max(barRect.left + r, barRect.left + fillW - r * 0.65f);
                canvas.drawCircle(dotCx, barRect.centerY(), dotR, handlePaint);
            }
            canvas.restore();
        }

        canvas.drawRoundRect(barRect, r, r, borderPaint);
    }
}
