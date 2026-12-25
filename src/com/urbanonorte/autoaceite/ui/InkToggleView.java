package com.urbanonorte.autoaceite.ui;

import android.animation.ArgbEvaluator;
import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Toggle customizado em capsula Paper & Ink com deslizamento elastico
 * e efeito squash-and-stretch na bolinha.
 */
public class InkToggleView extends View {
    public interface OnCheckedChangeListener {
        void onCheckedChanged(InkToggleView toggle, boolean isChecked);
    }

    private boolean checked = false;
    private boolean useGreenAccent = false;
    private float animPos = 0f;
    private ValueAnimator animator;
    private OnCheckedChangeListener listener;

    private final ArgbEvaluator argbEvaluator = new ArgbEvaluator();
    private final Paint trackFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackBorderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint thumbPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF trackRect = new RectF();
    private final RectF thumbRect = new RectF();

    public InkToggleView(Context ctx) {
        super(ctx);
        trackFillPaint.setStyle(Paint.Style.FILL);
        trackBorderPaint.setStyle(Paint.Style.STROKE);
        trackBorderPaint.setColor(InkTheme.INK_DARK);
        trackBorderPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.8f));
        thumbPaint.setStyle(Paint.Style.FILL);
        setClickable(true);
    }

    public void setUseGreenAccent(boolean useGreen) {
        this.useGreenAccent = useGreen;
        invalidate();
    }

    public void setOnCheckedChangeListener(OnCheckedChangeListener l) {
        this.listener = l;
    }

    public boolean isChecked() {
        return checked;
    }

    public void setChecked(boolean value, boolean animate) {
        if (this.checked == value && (!animate || Math.abs(animPos - (value ? 1f : 0f)) < 0.01f)) {
            return;
        }
        this.checked = value;
        float target = value ? 1f : 0f;
        if (animator != null) animator.cancel();
        if (animate) {
            animator = ValueAnimator.ofFloat(animPos, target);
            animator.setDuration(220L);
            animator.setInterpolator(new OvershootInterpolator(1.5f));
            animator.addUpdateListener(a -> {
                animPos = (float) a.getAnimatedValue();
                invalidate();
            });
            animator.start();
        } else {
            animPos = target;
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
        if (!isEnabled()) return false;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            setChecked(!checked, true);
            if (listener != null) {
                listener.onCheckedChanged(this, checked);
            }
            return true;
        }
        return event.getAction() == MotionEvent.ACTION_DOWN;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int w = InkTheme.dp(getContext(), 54f);
        int h = InkTheme.dp(getContext(), 30f);
        setMeasuredDimension(resolveSize(w, widthMeasureSpec), resolveSize(h, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        float clamped = Math.max(0f, Math.min(1f, animPos));
        trackBorderPaint.setColor(InkTheme.INK_DARK);
        float halfStroke = trackBorderPaint.getStrokeWidth() * 0.5f;
        trackRect.set(halfStroke, halfStroke, w - halfStroke, h - halfStroke);
        float radius = trackRect.height() * 0.5f;

        int activeBg = useGreenAccent ? InkTheme.ACCENT_GREEN : InkTheme.INK_DARK;
        int trackColor = (int) argbEvaluator.evaluate(clamped, InkTheme.BG_PAPER, activeBg);
        trackFillPaint.setColor(trackColor);
        canvas.drawRoundRect(trackRect, radius, radius, trackFillPaint);
        canvas.drawRoundRect(trackRect, radius, radius, trackBorderPaint);

        float pad = InkTheme.dpf(getContext(), 4.5f);
        float baseDiameter = trackRect.height() - pad * 2f;
        // Squash-and-stretch horizontal suave no meio da transicao
        float midStretch = (float) Math.sin(clamped * Math.PI) * baseDiameter * 0.28f;
        float thumbW = baseDiameter + midStretch;
        float minCx = trackRect.left + pad + baseDiameter * 0.5f;
        float maxCx = trackRect.right - pad - baseDiameter * 0.5f;
        float cx = minCx + (maxCx - minCx) * animPos;
        float cy = trackRect.centerY();

        int onThumbColor = useGreenAccent ? 0xFFFFFFFF : InkTheme.INK_ON_DARK;
        int thumbColor = (int) argbEvaluator.evaluate(clamped, InkTheme.INK_DARK, onThumbColor);
        thumbPaint.setColor(thumbColor);
        thumbRect.set(cx - thumbW * 0.5f, cy - baseDiameter * 0.5f, cx + thumbW * 0.5f, cy + baseDiameter * 0.5f);
        canvas.drawRoundRect(thumbRect, baseDiameter * 0.5f, baseDiameter * 0.5f, thumbPaint);
    }
}
