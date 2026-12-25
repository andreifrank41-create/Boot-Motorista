package com.urbanonorte.autoaceite;

import java.util.Locale;

/**
 * Detector puro em Java (sem dependencias de android.*) para permitir testes
 * unitarios diretos na JVM com capturas reais do Urbano Norte - Motorista.
 *
 * Otimizado para Android 14-16 e Samsung linha S20:
 * - Suporta leitura por fatia (slice-copy) para reduzir ~75% de trafego de RAM
 * - Tolerancia ao Filtro de Luz Azul / Conforto Ocular em telas AMOLED
 * - Limite direito em 91.5% para evitar abrir o Painel Edge / gesto Voltar
 */
public final class RideDetector {
    public static final float MAX_EDGE_SAFE_END_X = 0.915f;
    public static final float MIN_EDGE_SAFE_DECLINE_X = 0.085f;

    public static final class DetectionResult {
        public final boolean detected;
        public final float startXNorm;
        public final float startYNorm;
        public final float endXNorm;
        public final float endYNorm;
        public final float declineXNorm;
        public final int redCount;
        public final int centerGreenCount;
        public final int rightGreenCount;
        public final float brightBgRatio;
        public final String debugInfo;

        public DetectionResult(
                boolean detected,
                float startXNorm,
                float startYNorm,
                float endXNorm,
                float endYNorm,
                float declineXNorm,
                int redCount,
                int centerGreenCount,
                int rightGreenCount,
                float brightBgRatio,
                String debugInfo) {
            this.detected = detected;
            this.startXNorm = startXNorm;
            this.startYNorm = startYNorm;
            this.endXNorm = endXNorm;
            this.endYNorm = endYNorm;
            this.declineXNorm = declineXNorm;
            this.redCount = redCount;
            this.centerGreenCount = centerGreenCount;
            this.rightGreenCount = rightGreenCount;
            this.brightBgRatio = brightBgRatio;
            this.debugInfo = debugInfo;
        }
    }

    private RideDetector() {}

    public static int[] computeScanBounds(int height, float hintYNorm) {
        int safeH = Math.max(2, height);
        int yMin = clampInt((int) (safeH * Math.max(0.72f, hintYNorm - 0.12f)), 0, safeH - 1);
        int yMax = clampInt((int) (safeH * Math.min(0.97f, hintYNorm + 0.09f)), yMin + 1, safeH - 1);
        return new int[]{yMin, yMax};
    }

    public static DetectionResult detectRgba(
            byte[] rgba,
            int width,
            int height,
            int rowStride,
            int pixelStride,
            float hintYNorm,
            float hintStartXNorm,
            float hintEndXNorm) {
        return detectRgbaSlice(rgba, width, height, 0, height, rowStride, pixelStride,
                hintYNorm, hintStartXNorm, hintEndXNorm);
    }

    public static DetectionResult detectRgbaSlice(
            byte[] rgbaSlice,
            int width,
            int height,
            int sliceStartY,
            int sliceHeight,
            int rowStride,
            int pixelStride,
            float hintYNorm,
            float hintStartXNorm,
            float hintEndXNorm) {

        if (rgbaSlice == null || width < 64 || height < 64 || sliceHeight <= 0
                || sliceStartY < 0 || sliceStartY >= height
                || pixelStride < 3 || rowStride < width * pixelStride) {
            return new DetectionResult(false, hintStartXNorm, hintYNorm,
                    Math.min(MAX_EDGE_SAFE_END_X, hintEndXNorm), hintYNorm, 0.12f,
                    0, 0, 0, 0f, "invalid_buffer");
        }

        int step = Math.max(1, width / 360);
        int[] bounds = computeScanBounds(height, hintYNorm);
        int sliceEndY = Math.min(height - 1, sliceStartY + sliceHeight - 1);
        int yMin = clampInt(bounds[0], sliceStartY, sliceEndY);
        int yMax = clampInt(bounds[1], yMin, sliceEndY);

        int redXMin = clampInt((int) (width * 0.06f), 0, width - 1);
        int redXMax = clampInt((int) (width * 0.28f), 0, width - 1);

        int centerXMin = clampInt((int) (width * Math.max(0.28f, hintStartXNorm - 0.13f)), 0, width - 1);
        int centerXMax = clampInt((int) (width * Math.min(0.72f, hintStartXNorm + 0.13f)), 0, width - 1);

        int rightXMin = clampInt((int) (width * 0.74f), 0, width - 1);
        int rightXMax = clampInt((int) (width * 0.95f), 0, width - 1);

        int redCount = 0;
        long redSumX = 0L, redSumY = 0L;

        int centerGreenCount = 0;
        long centerSumX = 0L, centerSumY = 0L;
        int centerMinX = width, centerMaxX = 0;

        int rightGreenCount = 0;
        long rightSumX = 0L, rightSumY = 0L;

        int brightCount = 0;
        int sampledArea = 0;

        for (int y = yMin; y <= yMax; y += step) {
            int rowBase = (y - sliceStartY) * rowStride;
            if (rowBase < 0 || rowBase >= rgbaSlice.length) {
                continue;
            }
            for (int x = 0; x < width; x += step) {
                int idx = rowBase + x * pixelStride;
                if (idx + 2 >= rgbaSlice.length) {
                    continue;
                }
                int r = rgbaSlice[idx] & 0xFF;
                int g = rgbaSlice[idx + 1] & 0xFF;
                int b = rgbaSlice[idx + 2] & 0xFF;

                sampledArea++;
                // Tolerante ao Filtro de Luz Azul / Conforto Ocular (Samsung AMOLED).
                if (r >= 195 && g >= 190 && b >= 165) {
                    brightCount++;
                }

                if (x >= redXMin && x <= redXMax) {
                    if (r >= 165 && (r - g) >= 70 && (r - b) >= 65) {
                        redCount++;
                        redSumX += x;
                        redSumY += y;
                    }
                } else if (x >= centerXMin && x <= centerXMax) {
                    if (g >= 120 && (g - r) >= 42 && (g - b) >= 40) {
                        centerGreenCount++;
                        centerSumX += x;
                        centerSumY += y;
                        if (x < centerMinX) centerMinX = x;
                        if (x > centerMaxX) centerMaxX = x;
                    }
                } else if (x >= rightXMin && x <= rightXMax) {
                    if (g >= 120 && (g - r) >= 42 && (g - b) >= 40) {
                        rightGreenCount++;
                        rightSumX += x;
                        rightSumY += y;
                    }
                }
            }
        }

        float safeHintEnd = Math.min(MAX_EDGE_SAFE_END_X, hintEndXNorm);
        if (sampledArea <= 0) {
            return new DetectionResult(false, hintStartXNorm, hintYNorm, safeHintEnd, hintYNorm, 0.12f,
                    0, 0, 0, 0f, "empty_area");
        }

        float invArea = 1f / sampledArea;
        float redRatio = redCount * invArea;
        float centerGreenRatio = centerGreenCount * invArea;
        float rightGreenRatio = rightGreenCount * invArea;
        float brightBgRatio = brightCount * invArea;

        boolean hasCounts = redRatio >= 0.0008f
                && centerGreenRatio >= 0.0010f
                && rightGreenRatio >= 0.0007f
                && brightBgRatio >= 0.45f;

        if (!hasCounts) {
            String info = String.format(Locale.US,
                    "miss counts red=%.4f cg=%.4f rg=%.4f bg=%.2f",
                    redRatio, centerGreenRatio, rightGreenRatio, brightBgRatio);
            return new DetectionResult(false, hintStartXNorm, hintYNorm, safeHintEnd, hintYNorm, 0.12f,
                    redCount, centerGreenCount, rightGreenCount, brightBgRatio, info);
        }

        float redMeanX = (float) redSumX / redCount;
        float redMeanY = (float) redSumY / redCount;
        float centerMeanX = (float) centerSumX / centerGreenCount;
        float centerMeanY = (float) centerSumY / centerGreenCount;
        float rightMeanX = (float) rightSumX / rightGreenCount;
        float rightMeanY = (float) rightSumY / rightGreenCount;

        float maxAlignDiff = height * 0.055f;
        float diffRC = Math.abs(redMeanY - centerMeanY);
        float diffCR = Math.abs(centerMeanY - rightMeanY);
        float diffRR = Math.abs(redMeanY - rightMeanY);

        if (diffRC > maxAlignDiff || diffCR > maxAlignDiff || diffRR > maxAlignDiff) {
            String info = String.format(Locale.US,
                    "miss align dRC=%.1f dCR=%.1f dRR=%.1f max=%.1f",
                    diffRC, diffCR, diffRR, maxAlignDiff);
            return new DetectionResult(false, hintStartXNorm, hintYNorm, safeHintEnd, hintYNorm, 0.12f,
                    redCount, centerGreenCount, rightGreenCount, brightBgRatio, info);
        }

        // Centro do botao nao pode ser um bloco verde macico (ha fundo branco + icone escuro do carro).
        int probeX = clampInt(Math.round((centerMinX + centerMaxX) * 0.5f), 0, width - 1);
        int probeY = clampInt(Math.round((redMeanY + rightMeanY) * 0.5f), sliceStartY, sliceEndY);
        int probeRadius = Math.max(2, Math.round(width * 0.03f));
        int probeNonGreen = 0;
        int probeTotal = 0;
        for (int dy = -1; dy <= 1; dy++) {
            for (int dx = -1; dx <= 1; dx++) {
                int px = clampInt(probeX + dx * probeRadius, 0, width - 1);
                int py = clampInt(probeY + dy * probeRadius, sliceStartY, sliceEndY);
                int idx = (py - sliceStartY) * rowStride + px * pixelStride;
                if (idx < 0 || idx + 2 >= rgbaSlice.length) continue;
                int r = rgbaSlice[idx] & 0xFF;
                int g = rgbaSlice[idx + 1] & 0xFF;
                int b = rgbaSlice[idx + 2] & 0xFF;
                probeTotal++;
                boolean isVividGreen = g >= 120 && (g - r) >= 42 && (g - b) >= 40;
                if (!isVividGreen) {
                    probeNonGreen++;
                }
            }
        }
        if (probeTotal > 0 && probeNonGreen < (probeTotal + 1) / 2) {
            String info = String.format(Locale.US, "miss hollow center nonGreen=%d/%d", probeNonGreen, probeTotal);
            return new DetectionResult(false, hintStartXNorm, hintYNorm, safeHintEnd, hintYNorm, 0.12f,
                    redCount, centerGreenCount, rightGreenCount, brightBgRatio, info);
        }

        float detectedYNorm = clampFloat(((centerMeanY + rightMeanY) * 0.5f) / height, 0.72f, 0.96f);

        float boxCenterXNorm = ((centerMinX + centerMaxX) * 0.5f) / width;
        float meanCenterXNorm = centerMeanX / width;
        float rawStartXNorm = (boxCenterXNorm * 0.65f + meanCenterXNorm * 0.35f);
        float detectedStartXNorm = clampFloat(rawStartXNorm, hintStartXNorm - 0.06f, hintStartXNorm + 0.06f);
        float rightIconXNorm = rightMeanX / width;
        float leftIconXNorm = redMeanX / width;
        // Protecao contra Painel Edge / gesto Voltar em ambas as bordas.
        float detectedEndXNorm = Math.min(MAX_EDGE_SAFE_END_X, Math.max(safeHintEnd, rightIconXNorm + 0.035f));
        float detectedDeclineXNorm = clampFloat(leftIconXNorm - 0.035f, MIN_EDGE_SAFE_DECLINE_X, 0.22f);

        String info = String.format(Locale.US,
                "HIT red=%.4f cg=%.4f rg=%.4f bg=%.2f start=(%.3f,%.3f) end=%.3f decl=%.3f",
                redRatio, centerGreenRatio, rightGreenRatio, brightBgRatio,
                detectedStartXNorm, detectedYNorm, detectedEndXNorm, detectedDeclineXNorm);

        return new DetectionResult(
                true,
                detectedStartXNorm,
                detectedYNorm,
                detectedEndXNorm,
                detectedYNorm,
                detectedDeclineXNorm,
                redCount,
                centerGreenCount,
                rightGreenCount,
                brightBgRatio,
                info);
    }

    private static int clampInt(int v, int min, int max) {
        return Math.max(min, Math.min(max, v));
    }

    private static float clampFloat(float v, float min, float max) {
        return Math.max(min, Math.min(max, v));
    }
}
