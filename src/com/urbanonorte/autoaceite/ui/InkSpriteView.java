package com.urbanonorte.autoaceite.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Rect;
import android.graphics.RectF;
import android.os.Handler;
import android.os.Looper;
import android.view.View;

import java.util.ArrayList;
import java.util.List;

/**
 * Componente pronto para exibir sprites animados frame-a-frame ou ilustracoes
 * geradas no Nano Banana 3 (res/drawable-nodpi/nb_*.webp).
 * Se os assets ainda nao estiverem presentes no APK, faz fallback automatico
 * para o InkIllustrationView vetorial.
 */
public class InkSpriteView extends View {
    private final List<Bitmap> frames = new ArrayList<>();
    private final InkIllustrationView fallbackView;
    private final Handler animHandler = new Handler(Looper.getMainLooper());
    private final Paint bmpPaint = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
    private final Rect srcRect = new Rect();
    private final RectF dstRect = new RectF();

    private int currentFrame = 0;
    private long frameIntervalMs = 140L; // ~7 FPS estilo anime editorial
    private boolean running = false;

    private final Runnable tickRunnable = new Runnable() {
        @Override
        public void run() {
            if (!running || frames.size() <= 1) return;
            currentFrame = (currentFrame + 1) % frames.size();
            invalidate();
            animHandler.postDelayed(this, frameIntervalMs);
        }
    };

    public InkSpriteView(Context ctx, String[] drawableNames, int fallbackMode) {
        super(ctx);
        loadBitmaps(ctx, drawableNames);
        fallbackView = frames.isEmpty() ? new InkIllustrationView(ctx, fallbackMode) : null;
    }

    public boolean hasNanoBananaAssets() {
        return !frames.isEmpty();
    }

    public InkIllustrationView getFallbackView() {
        return fallbackView;
    }

    public void setFrameIntervalMs(long ms) {
        this.frameIntervalMs = Math.max(60L, ms);
    }

    private void loadBitmaps(Context ctx, String[] names) {
        if (names == null) return;
        String pkg = ctx.getPackageName();
        for (String name : names) {
            if (name == null || name.isEmpty()) continue;
            int id = ctx.getResources().getIdentifier(name, "drawable", pkg);
            if (id != 0) {
                try {
                    Bitmap b = BitmapFactory.decodeResource(ctx.getResources(), id);
                    if (b != null) {
                        frames.add(b);
                    }
                } catch (Throwable ignored) {
                }
            }
        }
    }

    private void updateAnim() {
        boolean shouldRun = frames.size() > 1 && isAttachedToWindow() && getVisibility() == VISIBLE;
        if (shouldRun && !running) {
            running = true;
            animHandler.removeCallbacks(tickRunnable);
            animHandler.postDelayed(tickRunnable, frameIntervalMs);
        } else if (!shouldRun && running) {
            running = false;
            animHandler.removeCallbacks(tickRunnable);
        }
    }

    @Override
    protected void onAttachedToWindow() {
        super.onAttachedToWindow();
        updateAnim();
    }

    @Override
    protected void onDetachedFromWindow() {
        running = false;
        animHandler.removeCallbacks(tickRunnable);
        super.onDetachedFromWindow();
    }

    @Override
    protected void onVisibilityChanged(View changedView, int visibility) {
        super.onVisibilityChanged(changedView, visibility);
        updateAnim();
    }

    @Override
    protected void onLayout(boolean changed, int left, int top, int right, int bottom) {
        super.onLayout(changed, left, top, right, bottom);
        if (fallbackView != null) {
            fallbackView.layout(0, 0, right - left, bottom - top);
        }
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        if (frames.isEmpty()) {
            if (fallbackView != null) {
                fallbackView.draw(canvas);
            }
            return;
        }
        Bitmap bmp = frames.get(currentFrame % frames.size());
        if (bmp == null || bmp.isRecycled()) return;

        int vw = getWidth();
        int vh = getHeight();
        int bw = bmp.getWidth();
        int bh = bmp.getHeight();
        if (vw <= 0 || vh <= 0 || bw <= 0 || bh <= 0) return;

        float scale = Math.min(vw / (float) bw, vh / (float) bh);
        float dw = bw * scale;
        float dh = bh * scale;
        float left = (vw - dw) * 0.5f;
        float top = (vh - dh) * 0.5f;
        srcRect.set(0, 0, bw, bh);
        dstRect.set(left, top, left + dw, top + dh);
        canvas.drawBitmap(bmp, srcRect, dstRect, bmpPaint);
    }
}
