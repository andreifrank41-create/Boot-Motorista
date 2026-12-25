package com.urbanonorte.autoaceite.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.animation.OvershootInterpolator;
import android.widget.LinearLayout;
import android.widget.TextView;

/**
 * Contador em bloquinhos quadrados escuros ([0] [1] [2] ✓)
 * inspirado no widget "Left That day still 1 2 3 D" da referencia.
 */
public class InkDigitBlocksView extends LinearLayout {
    private final TextView[] blocks;
    private final TextView suffixView;
    private String lastDigits = "";

    public InkDigitBlocksView(Context ctx, int digitCount, String suffix, int suffixColor) {
        super(ctx);
        setOrientation(HORIZONTAL);
        setGravity(Gravity.CENTER_VERTICAL);

        blocks = new TextView[Math.max(1, digitCount)];
        int boxSize = InkTheme.dp(ctx, 30f);
        int gap = InkTheme.dp(ctx, 5f);

        for (int i = 0; i < blocks.length; i++) {
            TextView tv = new TextView(ctx);
            tv.setText("0");
            tv.setTextColor(InkTheme.INK_ON_DARK);
            tv.setTextSize(TypedValue.COMPLEX_UNIT_SP, 15);
            tv.setTypeface(null, Typeface.BOLD);
            tv.setGravity(Gravity.CENTER);
            tv.setBackground(InkTheme.createPill(ctx, InkTheme.INK_DARK, Color.TRANSPARENT, 9f));
            LayoutParams lp = new LayoutParams(boxSize, boxSize);
            if (i > 0) lp.leftMargin = gap;
            addView(tv, lp);
            blocks[i] = tv;
        }

        suffixView = new TextView(ctx);
        suffixView.setText(suffix != null ? suffix : "");
        suffixView.setTextColor(suffixColor);
        suffixView.setTextSize(TypedValue.COMPLEX_UNIT_SP, 14);
        suffixView.setTypeface(null, Typeface.BOLD);
        LayoutParams sLp = new LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT);
        sLp.leftMargin = InkTheme.dp(ctx, 6f);
        addView(suffixView, sLp);
    }

    public void setNumber(int value, boolean animate) {
        int clamped = Math.max(0, value);
        String fmt = "%0" + blocks.length + "d";
        String raw = String.format(java.util.Locale.US, fmt, clamped);
        if (raw.length() > blocks.length) {
            raw = raw.substring(raw.length() - blocks.length);
        }

        for (int i = 0; i < blocks.length; i++) {
            char ch = raw.charAt(i);
            boolean changed = i >= lastDigits.length() || lastDigits.charAt(i) != ch;
            blocks[i].setText(String.valueOf(ch));
            if (animate && changed && !lastDigits.isEmpty()) {
                blocks[i].animate().cancel();
                blocks[i].setTranslationY(-InkTheme.dpf(getContext(), 5f));
                blocks[i].setScaleX(1.12f);
                blocks[i].setScaleY(1.12f);
                blocks[i].animate()
                        .translationY(0f)
                        .scaleX(1f)
                        .scaleY(1f)
                        .setDuration(260L)
                        .setInterpolator(new OvershootInterpolator(2.0f))
                        .start();
            }
        }
        lastDigits = raw;
    }
}
