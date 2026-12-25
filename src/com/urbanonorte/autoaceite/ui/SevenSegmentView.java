package com.urbanonorte.autoaceite.ui;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

/**
 * Display digital de 7 segmentos chanfrados no estilo do widget de relogio
 * (08:08:35 TIME) da referencia Paper & Ink.
 */
public class SevenSegmentView extends View {
    // Bitmask: A=0(top), B=1(top-right), C=2(bot-right), D=3(bot), E=4(bot-left), F=5(top-left), G=6(mid)
    private static final int[] DIGIT_MASKS = new int[]{
            0b0111111, // 0
            0b0000110, // 1
            0b1011011, // 2
            0b1001111, // 3
            0b1100110, // 4
            0b1101101, // 5
            0b1111101, // 6
            0b0000111, // 7
            0b1111111, // 8
            0b1101111  // 9
    };

    private String text = "00:00:00";
    private String tagLabel = "HORA";
    private boolean colonDimmed = false;

    private final Paint segOnPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint segOffPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint tagPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Path segPath = new Path();

    public SevenSegmentView(Context ctx) {
        super(ctx);
        segOnPaint.setColor(InkTheme.INK_DARK);
        segOnPaint.setStyle(Paint.Style.FILL);

        segOffPaint.setColor(0x1623272A);
        segOffPaint.setStyle(Paint.Style.FILL);

        tagPaint.setColor(InkTheme.INK_SOFT);
        tagPaint.setTextSize(InkTheme.dpf(ctx, 10.5f));
        tagPaint.setTypeface(Typeface.create(Typeface.MONOSPACE, Typeface.BOLD));
        tagPaint.setTextAlign(Paint.Align.RIGHT);
    }

    public void setDisplay(String newText, String newTag, boolean dimColon) {
        boolean changed = !text.equals(newText) || !tagLabel.equals(newTag) || colonDimmed != dimColon;
        this.text = newText != null ? newText : "00:00:00";
        this.tagLabel = newTag != null ? newTag : "";
        this.colonDimmed = dimColon;
        if (changed) {
            invalidate();
        }
    }

    private boolean accentActive = false;

    public void setAccentActive(boolean active) {
        this.accentActive = active;
        invalidate();
    }

    @Override
    protected void onMeasure(int widthMeasureSpec, int heightMeasureSpec) {
        int desiredH = InkTheme.dp(getContext(), 72f);
        int w = resolveSize(InkTheme.dp(getContext(), 220f), widthMeasureSpec);
        int h = resolveSize(desiredH, heightMeasureSpec);
        setMeasuredDimension(w, h);
    }

    @Override
    protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        int w = getWidth();
        int h = getHeight();
        if (w <= 0 || h <= 0) return;

        segOnPaint.setColor(InkTheme.INK_DARK);
        segOffPaint.setColor(InkTheme.isDarkMode() ? 0x18FFFFFF : 0x1623272A);
        tagPaint.setColor(accentActive ? InkTheme.ACCENT_GREEN : InkTheme.INK_SOFT);

        float padL = InkTheme.dpf(getContext(), 16f);
        float padR = InkTheme.dpf(getContext(), 14f);
        float padTop = InkTheme.dpf(getContext(), 16f);
        float padBot = InkTheme.dpf(getContext(), 14f);

        if (!tagLabel.isEmpty()) {
            canvas.drawText(tagLabel, w - padR, InkTheme.dpf(getContext(), 15f), tagPaint);
        }

        float availW = w - padL - padR - InkTheme.dpf(getContext(), 34f);
        float availH = h - padTop - padBot;
        if (availW <= 20 || availH <= 16) return;

        // Calcula largura proporcional para digitos e ':'
        float totalUnits = 0f;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            totalUnits += (c == ':' || c == '.') ? 0.42f : 1.0f;
            if (i < text.length() - 1) totalUnits += 0.22f;
        }
        if (totalUnits <= 0f) return;

        float maxDigitWByHeight = availH * 0.56f;
        float digitW = Math.min(availW / totalUnits, maxDigitWByHeight);
        float digitH = Math.min(availH, digitW / 0.54f);
        float gap = digitW * 0.22f;
        float colonW = digitW * 0.42f;
        float totalDrawW = totalUnits * digitW;

        float startX = padL + Math.max(0f, (availW - totalDrawW) * 0.35f);
        float startY = padTop + (availH - digitH) * 0.5f + InkTheme.dpf(getContext(), 2f);
        float thick = Math.max(3f, digitW * 0.20f);

        float cx = startX;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c == ':') {
                Paint p = colonDimmed ? segOffPaint : segOnPaint;
                float r = thick * 0.55f;
                float midX = cx + colonW * 0.5f;
                canvas.drawCircle(midX, startY + digitH * 0.30f, r, p);
                canvas.drawCircle(midX, startY + digitH * 0.70f, r, p);
                cx += colonW + gap;
            } else if (c == '.') {
                float r = thick * 0.55f;
                canvas.drawCircle(cx + colonW * 0.5f, startY + digitH - r, r, segOnPaint);
                cx += colonW + gap;
            } else if (c >= '0' && c <= '9') {
                drawDigit(canvas, cx, startY, digitW, digitH, thick, DIGIT_MASKS[c - '0']);
                cx += digitW + gap;
            } else if (c == '-') {
                drawDigit(canvas, cx, startY, digitW, digitH, thick, 0b1000000);
                cx += digitW + gap;
            } else {
                cx += digitW + gap;
            }
        }
    }

    private void drawDigit(Canvas canvas, float x, float y, float w, float h, float t, int mask) {
        float halfH = h * 0.5f;
        float cut = t * 0.5f;
        float g = Math.max(1.2f, t * 0.16f);

        // A - top
        drawHoriz(canvas, x + g, y, w - 2 * g, t, cut, (mask & 1) != 0);
        // B - top-right
        drawVert(canvas, x + w - t, y + g, halfH - 2 * g, t, cut, (mask & 2) != 0);
        // C - bot-right
        drawVert(canvas, x + w - t, y + halfH + g, halfH - 2 * g, t, cut, (mask & 4) != 0);
        // D - bottom
        drawHoriz(canvas, x + g, y + h - t, w - 2 * g, t, cut, (mask & 8) != 0);
        // E - bot-left
        drawVert(canvas, x, y + halfH + g, halfH - 2 * g, t, cut, (mask & 16) != 0);
        // F - top-left
        drawVert(canvas, x, y + g, halfH - 2 * g, t, cut, (mask & 32) != 0);
        // G - middle
        drawHoriz(canvas, x + g, y + halfH - t * 0.5f, w - 2 * g, t, cut, (mask & 64) != 0);
    }

    private void drawHoriz(Canvas c, float x, float y, float w, float t, float cut, boolean on) {
        segPath.reset();
        segPath.moveTo(x + cut, y);
        segPath.lineTo(x + w - cut, y);
        segPath.lineTo(x + w, y + t * 0.5f);
        segPath.lineTo(x + w - cut, y + t);
        segPath.lineTo(x + cut, y + t);
        segPath.lineTo(x, y + t * 0.5f);
        segPath.close();
        c.drawPath(segPath, on ? segOnPaint : segOffPaint);
    }

    private void drawVert(Canvas c, float x, float y, float h, float t, float cut, boolean on) {
        segPath.reset();
        segPath.moveTo(x + t * 0.5f, y);
        segPath.lineTo(x + t, y + cut);
        segPath.lineTo(x + t, y + h - cut);
        segPath.lineTo(x + t * 0.5f, y + h);
        segPath.lineTo(x, y + h - cut);
        segPath.lineTo(x, y + cut);
        segPath.close();
        c.drawPath(segPath, on ? segOnPaint : segOffPaint);
    }
}
