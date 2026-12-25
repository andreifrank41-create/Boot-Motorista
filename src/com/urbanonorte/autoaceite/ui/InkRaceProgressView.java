package com.urbanonorte.autoaceite.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.DashPathEffect;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Barra de progresso Paper & Ink com um mini carro esportivo correndo
 * da esquerda para a direita ate a linha de chegada quadriculada,
 * preenchendo a pista atras dele conforme o modelo 3D carrega.
 */
public class InkRaceProgressView extends View {
    private float progress = 0.08f;
    private float wheelAngleDeg = 0f;
    private ValueAnimator animator;

    private final Paint trackBgPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trackFillPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint borderPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint roadDashPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkerDarkPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint checkerLightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint carBodyPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint carGlassPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint carOutlinePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint wheelPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint spokePaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint headlightPaint = new Paint(Paint.ANTI_ALIAS_FLAG);

    private final RectF trackRect = new RectF();
    private final RectF fillRect = new RectF();
    private final Path carPath = new Path();
    private final Path glassPath = new Path();
    private final Path clipPath = new Path();

    public InkRaceProgressView(Context ctx) {
        super(ctx);

        trackBgPaint.setStyle(Paint.Style.FILL);
        trackBgPaint.setColor(InkTheme.CARD_LIGHT);

        trackFillPaint.setStyle(Paint.Style.FILL);
        trackFillPaint.setColor(InkTheme.INK_DARK);

        borderPaint.setStyle(Paint.Style.STROKE);
        borderPaint.setColor(InkTheme.INK_DARK);
        borderPaint.setStrokeWidth(InkTheme.dpf(ctx, 2.2f));

        roadDashPaint.setStyle(Paint.Style.STROKE);
        roadDashPaint.setColor(InkTheme.INK_MUTED);
        roadDashPaint.setStrokeWidth(InkTheme.dpf(ctx, 1.5f));
        roadDashPaint.setPathEffect(new DashPathEffect(
                new float[]{InkTheme.dpf(ctx, 6f), InkTheme.dpf(ctx, 5f)}, 0f));

        checkerDarkPaint.setStyle(Paint.Style.FILL);
        checkerDarkPaint.setColor(InkTheme.INK_DARK);

        checkerLightPaint.setStyle(Paint.Style.FILL);
        checkerLightPaint.setColor(InkTheme.CARD_WHITE);

        carBodyPaint.setStyle(Paint.Style.FILL);
        carBodyPaint.setColor(0xFFC82828); // Vermelho esportivo estilo Tesla Model 3

        carGlassPaint.setStyle(Paint.Style.FILL);
        carGlassPaint.setColor(0xFF232B34);

        carOutlinePaint.setStyle(Paint.Style.STROKE);
        carOutlinePaint.setColor(InkTheme.INK_DARK);
        carOutlinePaint.setStrokeWidth(InkTheme.dpf(ctx, 1.6f));
        carOutlinePaint.setStrokeJoin(Paint.Join.ROUND);

        wheelPaint.setStyle(Paint.Style.FILL);
        wheelPaint.setColor(0xFF1A1D21);

        spokePaint.setStyle(Paint.Style.STROKE);
        spokePaint.setColor(0xFFD8DEE4);
        spokePaint.setStrokeWidth(InkTheme.dpf(ctx, 1.2f));

        headlightPaint.setStyle(Paint.Style.FILL);
        headlightPaint.setColor(0xFFFFF4C2);
    }

    public void setProgress(float target, boolean animate) {
        float clamped = Math.max(0f, Math.min(1f, target));
        if (!animate) {
            if (animator != null) animator.cancel();
            float delta = clamped - progress;
            progress = clamped;
            wheelAngleDeg = (wheelAngleDeg + delta * 1080f) % 360f;
            invalidate();
            return;
        }
        if (animator != null) animator.cancel();
        float start = progress;
        float startWheel = wheelAngleDeg;
        float wheelDelta = (clamped - start) * 1440f;
        animator = ValueAnimator.ofFloat(0f, 1f);
        animator.setDuration(clamped >= 0.99f ? 260L : 340L);
        animator.setInterpolator(new DecelerateInterpolator(1.6f));
        animator.addUpdateListener(va -> {
            float f = (float) va.getAnimatedValue();
            progress = start + (clamped - start) * f;
            wheelAngleDeg = (startWheel + wheelDelta * f) % 360f;
            invalidate();
        });
        animator.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animator != null) animator.cancel();
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float w = getWidth();
        float h = getHeight();
        if (w <= 0f || h <= 0f) return;

        float dp = getResources().getDisplayMetrics().density;
        float padX = 6f * dp;
        float trackH = 16f * dp;
        float trackTop = h - trackH - 4f * dp;
        float trackBottom = trackTop + trackH;
        float radius = trackH * 0.5f;

        trackRect.set(padX, trackTop, w - padX, trackBottom);

        // Sombra solida Paper & Ink sob a pista
        Paint shadow = new Paint(Paint.ANTI_ALIAS_FLAG);
        shadow.setColor(InkTheme.INK_DARK);
        canvas.drawRoundRect(trackRect.left, trackRect.top + 2.5f * dp,
                trackRect.right, trackRect.bottom + 2.5f * dp, radius, radius, shadow);

        // Fundo da pista
        canvas.drawRoundRect(trackRect, radius, radius, trackBgPaint);

        // Linha central tracejada da pista (a frente do carro)
        float midY = (trackTop + trackBottom) * 0.5f;
        canvas.drawLine(trackRect.left + radius, midY, trackRect.right - 18f * dp, midY, roadDashPaint);

        // Area da linha de chegada quadriculada na extremidade direita
        float finishW = 14f * dp;
        float finishLeft = trackRect.right - finishW - 3f * dp;

        // Posicao do mini carro ao longo da pista (da esquerda ate cruzar a linha de chegada)
        float carW = 42f * dp;
        float carH = 19f * dp;
        float startCenterX = trackRect.left + carW * 0.52f;
        float endCenterX = finishLeft + finishW * 0.55f;
        float carCenterX = startCenterX + (endCenterX - startCenterX) * progress;

        // Preenchimento da barra ATRAS do mini carro (clipped na capsula da pista)
        canvas.save();
        clipPath.reset();
        clipPath.addRoundRect(trackRect, radius, radius, Path.Direction.CW);
        canvas.clipPath(clipPath);

        float fillRight = Math.max(trackRect.left + radius, carCenterX - carW * 0.25f);
        if (progress >= 0.99f) {
            fillRight = finishLeft;
        }
        fillRect.set(trackRect.left, trackRect.top, fillRight, trackRect.bottom);
        trackFillPaint.setColor(progress >= 0.99f ? InkTheme.ACCENT_GREEN : InkTheme.INK_DARK);
        canvas.drawRect(fillRect, trackFillPaint);

        // Quadriculado da linha de chegada dentro da pista (2 colunas x 4 linhas)
        int cols = 2;
        int rows = 4;
        float cellW = finishW / cols;
        float cellH = trackH / rows;
        for (int r = 0; r < rows; r++) {
            for (int c = 0; c < cols; c++) {
                float cx = finishLeft + c * cellW;
                float cy = trackTop + r * cellH;
                canvas.drawRect(cx, cy, cx + cellW + 0.5f, cy + cellH + 0.5f,
                        ((r + c) % 2 == 0) ? checkerDarkPaint : checkerLightPaint);
            }
        }
        canvas.restore();

        // Contorno da pista
        canvas.drawRoundRect(trackRect, radius, radius, borderPaint);

        // Bandeirinha quadriculada erguida na linha de chegada
        float poleX = finishLeft + finishW * 0.5f;
        float poleBottom = trackTop;
        float poleTop = Math.max(2f * dp, trackTop - 20f * dp);
        canvas.drawLine(poleX, poleBottom, poleX, poleTop, borderPaint);

        float flagW = 12f * dp;
        float flagH = 8f * dp;
        float fx = poleX;
        float fy = poleTop;
        for (int r = 0; r < 2; r++) {
            for (int c = 0; c < 3; c++) {
                float qx = fx + c * (flagW / 3f);
                float qy = fy + r * (flagH / 2f);
                canvas.drawRect(qx, qy, qx + flagW / 3f, qy + flagH / 2f,
                        ((r + c) % 2 == 0) ? checkerDarkPaint : checkerLightPaint);
            }
        }
        canvas.drawRect(fx, fy, fx + flagW, fy + flagH, carOutlinePaint);

        // Mini carro esportivo sobre a pista (com leve balanco de suspensao)
        float bounce = (progress > 0.01f && progress < 0.99f)
                ? (float) Math.sin(wheelAngleDeg * Math.PI / 90.0) * (0.9f * dp)
                : 0f;
        float carBottom = trackTop + 5f * dp + bounce;
        drawMiniTesla(canvas, carCenterX, carBottom, carW, carH, dp);
    }

    private void drawMiniTesla(Canvas canvas, float cx, float bottomY, float carW, float carH, float dp) {
        float left = cx - carW * 0.5f;
        float right = cx + carW * 0.5f;
        float wheelR = 4.6f * dp;
        float bodyBottom = bottomY - wheelR * 0.72f;
        float roofTop = bodyBottom - carH * 0.76f;

        // Linhas de velocidade atras do carro enquanto carrega
        if (progress > 0.04f && progress < 0.98f) {
            Paint speedPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
            speedPaint.setColor(InkTheme.INK_SOFT);
            speedPaint.setStrokeWidth(1.4f * dp);
            speedPaint.setStrokeCap(Paint.Cap.ROUND);
            canvas.drawLine(left - 9f * dp, bodyBottom - 5f * dp, left - 2f * dp, bodyBottom - 5f * dp, speedPaint);
            canvas.drawLine(left - 6f * dp, bodyBottom - 9.5f * dp, left - 1.5f * dp, bodyBottom - 9.5f * dp, speedPaint);
        }

        // Silhueta fastback do mini Tesla Model 3
        carPath.reset();
        carPath.moveTo(left + 2f * dp, bodyBottom);
        carPath.lineTo(left, bodyBottom - 4f * dp);
        carPath.lineTo(left + 3f * dp, bodyBottom - 9.5f * dp);
        // Traseira fastback subindo para o teto panoramico
        carPath.quadTo(left + carW * 0.30f, roofTop - 1f * dp, left + carW * 0.52f, roofTop);
        // Para-brisa descendo para o capo aerodinamico
        carPath.lineTo(left + carW * 0.72f, bodyBottom - 9.2f * dp);
        carPath.quadTo(right - 2f * dp, bodyBottom - 8.2f * dp, right, bodyBottom - 3.5f * dp);
        carPath.lineTo(right - 1.5f * dp, bodyBottom);
        carPath.close();

        canvas.drawPath(carPath, carBodyPaint);

        // Janela / teto de vidro
        glassPath.reset();
        glassPath.moveTo(left + carW * 0.22f, bodyBottom - 9.2f * dp);
        glassPath.quadTo(left + carW * 0.42f, roofTop + 1.8f * dp, left + carW * 0.51f, roofTop + 2.0f * dp);
        glassPath.lineTo(left + carW * 0.68f, bodyBottom - 9.2f * dp);
        glassPath.close();
        canvas.drawPath(glassPath, carGlassPaint);

        // Contorno Paper & Ink da carroceria
        canvas.drawPath(carPath, carOutlinePaint);

        // Farol dianteiro aceso
        canvas.drawCircle(right - 2.6f * dp, bodyBottom - 5.2f * dp, 1.8f * dp, headlightPaint);

        // Rodas girando conforme o progresso
        float rearWheelX = left + carW * 0.24f;
        float frontWheelX = left + carW * 0.77f;
        float wheelY = bottomY - wheelR * 0.45f;
        drawWheel(canvas, rearWheelX, wheelY, wheelR);
        drawWheel(canvas, frontWheelX, wheelY, wheelR);
    }

    private void drawWheel(Canvas canvas, float wx, float wy, float r) {
        canvas.drawCircle(wx, wy, r, wheelPaint);
        canvas.drawCircle(wx, wy, r, carOutlinePaint);
        float innerR = r * 0.55f;
        double rad1 = Math.toRadians(wheelAngleDeg);
        double rad2 = Math.toRadians(wheelAngleDeg + 90.0);
        canvas.drawLine(
                wx - (float) Math.cos(rad1) * innerR, wy - (float) Math.sin(rad1) * innerR,
                wx + (float) Math.cos(rad1) * innerR, wy + (float) Math.sin(rad1) * innerR,
                spokePaint);
        canvas.drawLine(
                wx - (float) Math.cos(rad2) * innerR, wy - (float) Math.sin(rad2) * innerR,
                wx + (float) Math.cos(rad2) * innerR, wy + (float) Math.sin(rad2) * innerR,
                spokePaint);
    }
}
