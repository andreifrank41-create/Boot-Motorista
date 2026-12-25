package com.urbanonorte.autoaceite.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.HapticFeedbackConstants;
import android.view.MotionEvent;
import android.view.View;
import android.view.animation.OvershootInterpolator;

/**
 * Barra de navegacao inferior flutuante em capsula Paper & Ink com 4 abas
 * (Inicio, Regras, Permissoes, Atividade) e indicador deslizante elastico.
 */
public class InkBottomNavView extends View {
    public interface OnTabSelectedListener {
        void onTabSelected(int index);
    }

    private static final String[] LABELS = new String[]{"Início", "Regras", "Permissões", "Atividade"};

    private int selectedIndex = 0;
    private float indicatorPos = 0f;
    private boolean showPermDot = false;
    private ValueAnimator slideAnim;
    private OnTabSelectedListener listener;

    private final Paint shadowPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint bgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint pillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint iconPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint textPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint dotPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF outerRect = new RectF();
    private final RectF shadowRect = new RectF();
    private final RectF pillRect = new RectF();
    private final Path iconPath = new Path();

    public InkBottomNavView(Context ctx) {
        super(ctx);
        shadowPaint.setColor(InkTheme.SHADOW_COLOR);
        shadowPaint.setStyle(Paint.Style.FILL);

        bgPaint.setColor(InkTheme.CARD_LIGHT);
        bgPaint.setStyle(Paint.Style.FILL);

        borderPaint.setColor(InkTheme.INK_DARK);
        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.8f));

        pillPaint.setColor(InkTheme.INK_DARK);
        pillPaint.setStyle(Paint.Style.FILL);

        iconPaint.setStyle(Paint.Style.STROKE);
        iconPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.9f));
        iconPaint.setStrokeCap(Paint.Cap.ROUND);
        iconPaint.setStrokeJoin(Paint.Join.ROUND);

        textPaint.setTextAlign(Paint.Align.CENTER);
        textPaint.setTextSize(InkTheme.dpf(ctx, 10f));
        textPaint.setTypeface(Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD));

        dotPaint.setColor(InkTheme.ACCENT_AMBER);
        dotPaint.setStyle(Paint.Style.FILL);
        setClickable(true);
    }

    public void setOnTabSelectedListener(OnTabSelectedListener l) {
        this.listener = l;
    }

    public void setPermissionsPendingDot(boolean pending) {
        if (this.showPermDot != pending) {
            this.showPermDot = pending;
            invalidate();
        }
    }

    public int getSelectedIndex() {
        return selectedIndex;
    }

    public void selectTab(int index, boolean animate, boolean notify) {
        int clamped = Math.max(0, Math.min(LABELS.length - 1, index));
        boolean changed = clamped != selectedIndex;
        selectedIndex = clamped;
        if (slideAnim != null) slideAnim.cancel();
        if (animate) {
            slideAnim = ValueAnimator.ofFloat(indicatorPos, (float) clamped);
            slideAnim.setDuration(260L);
            slideAnim.setInterpolator(new OvershootInterpolator(1.05f));
            slideAnim.addUpdateListener(a -> {
                indicatorPos = (float) a.getAnimatedValue();
                invalidate();
            });
            slideAnim.start();
        } else {
            indicatorPos = clamped;
            invalidate();
        }
        if (notify && changed && listener != null) {
            listener.onTabSelected(clamped);
        }
    }

    @Override
    protected void onDetachedFromWindow() {
        if (slideAnim != null) slideAnim.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        int w = getWidth();
        if (w <= 0) return false;
        if (event.getAction() == MotionEvent.ACTION_UP) {
            int idx = (int) (event.getX() / (w / (float) LABELS.length));
            idx = Math.max(0, Math.min(LABELS.length - 1, idx));
            performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY);
            selectTab(idx, true, true);
            return true;
        }
        return event.getAction() == MotionEvent.ACTION_DOWN;
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredH = InkTheme.dp(getContext(), 64f);
        setMeasuredDimension(
                resolveSize(InkTheme.dp(getContext(), 320f), widthMeasureSpec),
                resolveSize(desiredH, heightMeasureSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        shadowPaint.setColor(InkTheme.SHADOW_COLOR);
        bgPaint.setColor(InkTheme.CARD_LIGHT);
        borderPaint.setColor(InkTheme.INK_DARK);
        pillPaint.setColor(InkTheme.INK_DARK);
        dotPaint.setColor(InkTheme.ACCENT_AMBER);

        float sh = InkTheme.dpf(getContext(), 3f);
        float halfS = borderPaint.getStrokeWidth() * 0.5f;
        float r = InkTheme.dpf(getContext(), 24f);

        shadowRect.set(halfS, sh + halfS, w - halfS, h - halfS);
        outerRect.set(halfS, halfS, w - halfS, h - sh - halfS);

        canvas.drawRoundRect(shadowRect, r, r, shadowPaint);
        canvas.drawRoundRect(outerRect, r, r, bgPaint);

        float innerPad = InkTheme.dpf(getContext(), 5f);
        float tabW = (outerRect.width() - innerPad * 2f) / LABELS.length;
        float pillLeft = outerRect.left + innerPad + indicatorPos * tabW;
        pillRect.set(pillLeft, outerRect.top + innerPad, pillLeft + tabW, outerRect.bottom - innerPad);
        canvas.drawRoundRect(pillRect, InkTheme.dpf(getContext(), 19f), InkTheme.dpf(getContext(), 19f), pillPaint);

        for (int i = 0; i < LABELS.length; i++) {
            float cx = outerRect.left + innerPad + (i + 0.5f) * tabW;
            float iconCy = outerRect.top + outerRect.height() * 0.38f;
            float dist = Math.abs(indicatorPos - i);
            boolean active = dist < 0.45f;

            int color = active ? InkTheme.INK_ON_DARK : InkTheme.INK_SOFT;
            iconPaint.setColor(color);
            textPaint.setColor(color);

            drawTabIcon(canvas, i, cx, iconCy, InkTheme.dpf(getContext(), 8.5f));
            canvas.drawText(LABELS[i], cx, outerRect.bottom - InkTheme.dpf(getContext(), 9.5f), textPaint);

            if (i == 2 && showPermDot) {
                canvas.drawCircle(cx + InkTheme.dpf(getContext(), 11f),
                        iconCy - InkTheme.dpf(getContext(), 7f),
                        InkTheme.dpf(getContext(), 3.6f), dotPaint);
            }
        }

        canvas.drawRoundRect(outerRect, r, r, borderPaint);
    }

    private void drawTabIcon(Canvas c, int idx, float cx, float cy, float s) {
        if (idx == 0) {
            // Casa
            iconPath.reset();
            iconPath.moveTo(cx - s, cy + s * 0.1f);
            iconPath.lineTo(cx, cy - s * 0.9f);
            iconPath.lineTo(cx + s, cy + s * 0.1f);
            iconPath.moveTo(cx - s * 0.68f, cy);
            iconPath.lineTo(cx - s * 0.68f, cy + s * 0.9f);
            iconPath.lineTo(cx + s * 0.68f, cy + s * 0.9f);
            iconPath.lineTo(cx + s * 0.68f, cy);
            c.drawPath(iconPath, iconPaint);
        } else if (idx == 1) {
            // Sliders (Regras)
            c.drawLine(cx - s, cy - s * 0.45f, cx + s, cy - s * 0.45f, iconPaint);
            c.drawLine(cx - s, cy + s * 0.45f, cx + s, cy + s * 0.45f, iconPaint);
            c.drawCircle(cx - s * 0.35f, cy - s * 0.45f, s * 0.28f, iconPaint);
            c.drawCircle(cx + s * 0.35f, cy + s * 0.45f, s * 0.28f, iconPaint);
        } else if (idx == 2) {
            // Escudo (Permissoes)
            iconPath.reset();
            iconPath.moveTo(cx, cy - s);
            iconPath.lineTo(cx + s * 0.85f, cy - s * 0.55f);
            iconPath.lineTo(cx + s * 0.85f, cy + s * 0.1f);
            iconPath.quadTo(cx + s * 0.75f, cy + s * 0.8f, cx, cy + s);
            iconPath.quadTo(cx - s * 0.75f, cy + s * 0.8f, cx - s * 0.85f, cy + s * 0.1f);
            iconPath.lineTo(cx - s * 0.85f, cy - s * 0.55f);
            iconPath.close();
            c.drawPath(iconPath, iconPaint);
        } else {
            // Barras (Atividade)
            c.drawLine(cx - s * 0.65f, cy + s * 0.85f, cx - s * 0.65f, cy + s * 0.1f, iconPaint);
            c.drawLine(cx, cy + s * 0.85f, cx, cy - s * 0.75f, iconPaint);
            c.drawLine(cx + s * 0.65f, cy + s * 0.85f, cx + s * 0.65f, cy - s * 0.25f, iconPaint);
        }
    }
}
