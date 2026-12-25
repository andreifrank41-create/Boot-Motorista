import com.urbanonorte.autoaceite.RideDetector;
import com.urbanonorte.autoaceite.RideFilterParser;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.List;

public class RideDetectorTest {
    private static int failures = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) {
            System.out.println("FAIL: " + msg);
            failures++;
        } else {
            System.out.println("PASS: " + msg);
        }
    }

    private static byte[] addRowPadding(byte[] tightlyPacked, int w, int h, int padBytes) {
        int srcStride = w * 4;
        int dstStride = srcStride + padBytes;
        byte[] padded = new byte[dstStride * h];
        for (int y = 0; y < h; y++) {
            System.arraycopy(tightlyPacked, y * srcStride, padded, y * dstStride, srcStride);
            for (int p = 0; p < padBytes; p++) {
                padded[y * dstStride + srcStride + p] = (byte) 0xFF;
            }
        }
        return padded;
    }

    private static byte[] extractSlice(byte[] fullRgba, int rowStride, int h, int startY, int sliceH) {
        int startByte = startY * rowStride;
        int len = Math.min(fullRgba.length - startByte, sliceH * rowStride);
        return Arrays.copyOfRange(fullRgba, startByte, startByte + len);
    }

    private static byte[] applyEyeComfortShield(byte[] rgba) {
        byte[] out = Arrays.copyOf(rgba, rgba.length);
        for (int i = 0; i + 3 < out.length; i += 4) {
            int g = out[i + 1] & 0xFF;
            int b = out[i + 2] & 0xFF;
            out[i + 1] = (byte) Math.round(g * 0.94);
            out[i + 2] = (byte) Math.round(b * 0.80);
        }
        return out;
    }

    public static void main(String[] args) throws Exception {
        String dir = args.length > 0 ? args[0] : "/data/user/0/ai.antigem/files/usr/tmp/urbano_research";

        // 1. Teste positivo em escala 360x802
        byte[] p6_360 = Files.readAllBytes(Path.of(dir, "play_6_360x802.rgba"));
        RideDetector.DetectionResult r6 = RideDetector.detectRgba(p6_360, 360, 802, 360 * 4, 4, 0.877f, 0.50f, 0.89f);
        System.out.println("play_6 (360x802): " + r6.debugInfo);
        check(r6.detected, "play_6 (360x802) deve ser detectada");
        check(r6.startXNorm >= 0.45f && r6.startXNorm <= 0.55f, "play_6 startXNorm em [0.45..0.55], obtido=" + r6.startXNorm);
        check(r6.startYNorm >= 0.85f && r6.startYNorm <= 0.91f, "play_6 startYNorm em [0.85..0.91], obtido=" + r6.startYNorm);
        check(r6.endXNorm >= 0.85f && r6.endXNorm <= 0.92f, "play_6 endXNorm em [0.85..0.92] (Edge Panel S20), obtido=" + r6.endXNorm);
        check(r6.declineXNorm >= 0.085f && r6.declineXNorm <= 0.22f, "play_6 declineXNorm seguro em [0.085..0.22], obtido=" + r6.declineXNorm);

        // 2. Teste positivo em resolucao S20 otimizada (320x704 multiplo de 16) + slice-copy
        byte[] p6_s20 = Files.readAllBytes(Path.of(dir, "play_6_320x704.rgba"));
        int[] bS20 = RideDetector.computeScanBounds(704, 0.877f);
        int sliceStart = Math.max(0, bS20[0] - 4);
        int sliceEnd = Math.min(703, bS20[1] + 4);
        int sliceH = sliceEnd - sliceStart + 1;
        byte[] p6_s20_slice = extractSlice(p6_s20, 320 * 4, 704, sliceStart, sliceH);
        RideDetector.DetectionResult r6s = RideDetector.detectRgbaSlice(
                p6_s20_slice, 320, 704, sliceStart, sliceH, 320 * 4, 4, 0.877f, 0.50f, 0.89f);
        System.out.println("play_6 S20 slice (320x704, sliceY=" + sliceStart + ".." + sliceEnd + "): " + r6s.debugInfo);
        check(r6s.detected, "play_6 S20 slice (320x704) deve ser detectada");
        check(r6s.endXNorm <= 0.92f, "play_6 S20 slice endXNorm <= 0.92f (Edge Panel), obtido=" + r6s.endXNorm);

        // 3. Mesmo passando hintEndX=0.96, deve respeitar teto 0.915 do Edge Panel S20
        RideDetector.DetectionResult rEdge = RideDetector.detectRgbaSlice(
                p6_s20_slice, 320, 704, sliceStart, sliceH, 320 * 4, 4, 0.877f, 0.50f, 0.96f);
        check(rEdge.detected && rEdge.endXNorm <= 0.92f, "Edge Panel protection deve limitar endXNorm <= 0.92f, obtido=" + rEdge.endXNorm);

        // 4. Teste positivo em resolucao original 575x1280
        byte[] p6_orig = Files.readAllBytes(Path.of(dir, "play_6_575x1280.rgba"));
        RideDetector.DetectionResult r6o = RideDetector.detectRgba(p6_orig, 575, 1280, 575 * 4, 4, 0.877f, 0.50f, 0.89f);
        System.out.println("play_6 (575x1280): " + r6o.debugInfo);
        check(r6o.detected, "play_6 (575x1280) deve ser detectada");
        check(r6o.startXNorm >= 0.45f && r6o.startXNorm <= 0.55f, "play_6 orig startXNorm ok=" + r6o.startXNorm);
        check(r6o.startYNorm >= 0.85f && r6o.startYNorm <= 0.91f, "play_6 orig startYNorm ok=" + r6o.startYNorm);

        // 5. Teste positivo com rowStride padding (+64 bytes) e slice-copy
        byte[] p6_pad = addRowPadding(p6_360, 360, 802, 64);
        int[] b360 = RideDetector.computeScanBounds(802, 0.877f);
        int s360Start = Math.max(0, b360[0] - 4);
        int s360H = Math.min(801, b360[1] + 4) - s360Start + 1;
        byte[] p6_pad_slice = extractSlice(p6_pad, 360 * 4 + 64, 802, s360Start, s360H);
        RideDetector.DetectionResult r6p = RideDetector.detectRgbaSlice(
                p6_pad_slice, 360, 802, s360Start, s360H, 360 * 4 + 64, 4, 0.877f, 0.50f, 0.89f);
        System.out.println("play_6 (padded +64 slice): " + r6p.debugInfo);
        check(r6p.detected, "play_6 com padding rowStride + slice deve ser detectada");
        check(Math.abs(r6p.startXNorm - r6.startXNorm) < 0.001f && Math.abs(r6p.startYNorm - r6.startYNorm) < 0.001f,
                "play_6 padded slice deve retornar mesmas coordenadas");

        // 6. Teste positivo com Filtro de Luz Azul / Conforto Ocular Samsung (G*0.94, B*0.80)
        byte[] p6_eye = applyEyeComfortShield(p6_s20_slice);
        RideDetector.DetectionResult r6e = RideDetector.detectRgbaSlice(
                p6_eye, 320, 704, sliceStart, sliceH, 320 * 4, 4, 0.877f, 0.50f, 0.89f);
        System.out.println("play_6 S20 Eye Comfort Shield: " + r6e.debugInfo);
        check(r6e.detected, "play_6 com Filtro de Luz Azul Samsung deve ser detectada");

        // 7. Testes negativos normais + Eye Comfort Shield (ZERO falsos positivos!)
        for (String neg : new String[]{"play_2", "play_4", "play_8"}) {
            byte[] buf = Files.readAllBytes(Path.of(dir, neg + "_320x704.rgba"));
            byte[] negSlice = extractSlice(buf, 320 * 4, 704, sliceStart, sliceH);
            RideDetector.DetectionResult res = RideDetector.detectRgbaSlice(
                    negSlice, 320, 704, sliceStart, sliceH, 320 * 4, 4, 0.877f, 0.50f, 0.89f);
            System.out.println(neg + " (320x704 slice): " + res.debugInfo);
            check(!res.detected, neg + " (tela negativa) NAO pode gerar falso positivo");

            byte[] negEye = applyEyeComfortShield(negSlice);
            RideDetector.DetectionResult resEye = RideDetector.detectRgbaSlice(
                    negEye, 320, 704, sliceStart, sliceH, 320 * 4, 4, 0.877f, 0.50f, 0.89f);
            check(!resEye.detected, neg + " (Eye Comfort Shield) NAO pode gerar falso positivo");
        }

        // 8. Teste RideFilterParser (valor, distancia, pagamento e categorias)
        List<RideFilterParser.TextItem> items = Arrays.asList(
                new RideFilterParser.TextItem("R$ 35.00", 0.06f, 0.10f),
                new RideFilterParser.TextItem("Nova solicitação", 0.47f, 0.51f),
                new RideFilterParser.TextItem("R$ 35,90", 0.51f, 0.56f),
                new RideFilterParser.TextItem("50m", 0.58f, 0.61f),
                new RideFilterParser.TextItem("1.4x", 0.58f, 0.61f),
                new RideFilterParser.TextItem("Comum", 0.77f, 0.80f),
                new RideFilterParser.TextItem("Dinheiro", 0.77f, 0.80f),
                new RideFilterParser.TextItem("Via central", 0.77f, 0.80f),
                new RideFilterParser.TextItem("Aceitar", 0.90f, 0.93f)
        );
        RideFilterParser.RideInfo info = RideFilterParser.parseItems(items);
        System.out.println("Parser info: " + info.rawSummary + " keywords=" + info.hasRequestKeywords + " cash=" + info.isCashPayment);
        check(info.priceReais != null && Math.abs(info.priceReais - 35.90) < 0.01, "Parser deve extrair 35.90 (nao 35.00)");
        check(info.pickupDistKm != null && Math.abs(info.pickupDistKm - 0.05) < 0.001, "Parser deve extrair 0.05 km de 50m");
        check(info.isCashPayment && "Dinheiro".equals(info.paymentMethod), "Parser deve detectar pagamento em Dinheiro");
        check(info.hasRequestKeywords, "Parser deve reconhecer keywords");

        StringBuilder reason = new StringBuilder();
        check(RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(true, true, 99.0, true, 0.01, true, true, "Via central", true), reason),
                "Modo turbo deve aceitar sempre");
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(false, true, 40.0, false, 3.0, true), reason),
                "Filtro minPrice=40.0 deve bloquear 35.90 (" + reason + ")");
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(false, false, 10.0, true, 0.03, true), reason),
                "Filtro maxDistKm=0.03 deve bloquear 0.05km (" + reason + ")");
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(false, false, 10.0, false, 5.0, true, false, "", true), reason),
                "Filtro blockCash deve bloquear Dinheiro (" + reason + ")");
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(false, false, 10.0, false, 5.0, false, true, "Via central, Entrega", true), reason),
                "Filtro blockCategories deve bloquear Via central (" + reason + ")");
        reason.setLength(0);
        check(RideFilterParser.shouldAccept(info,
                new RideFilterParser.FilterSettings(false, true, 20.0, true, 1.0, false, false, "", true), reason),
                "Filtro minPrice=20.0 e maxDistKm=1.0 deve aceitar (" + reason + ")");

        // Corrida em Pix sem Via central deve passar em blockCash + blockCategories
        RideFilterParser.RideInfo pixInfo = RideFilterParser.parseItems(Arrays.asList(
                new RideFilterParser.TextItem("R$ 28,00", 0.51f, 0.56f),
                new RideFilterParser.TextItem("400m", 0.58f, 0.61f),
                new RideFilterParser.TextItem("Comum", 0.77f, 0.80f),
                new RideFilterParser.TextItem("Pix", 0.77f, 0.80f)
        ));
        reason.setLength(0);
        check(RideFilterParser.shouldAccept(pixInfo,
                new RideFilterParser.FilterSettings(false, true, 15.0, true, 2.0, true, true, "Via central, Entrega", true), reason),
                "Corrida Pix deve passar nos filtros de Dinheiro + Categorias (" + reason + ")");

        RideFilterParser.RideInfo empty = RideFilterParser.parseItems(Arrays.asList(
                new RideFilterParser.TextItem("R$ 99,00", 0.08f, 0.11f)
        ));
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(empty,
                new RideFilterParser.FilterSettings(false, true, 10.0, false, 3.0, true), reason),
                "Modo seguro deve bloquear quando nao consegue ler valor do card");
        reason.setLength(0);
        check(!RideFilterParser.shouldAccept(empty,
                new RideFilterParser.FilterSettings(false, false, 0.0, false, 5.0, true, false, "", true), reason),
                "Modo seguro deve bloquear quando blockCash ativo e pagamento nao lido (" + reason + ")");

        if (failures > 0) {
            System.out.println("RESULTADO FINAL: " + failures + " falha(s).");
            System.exit(1);
        } else {
            System.out.println("RESULTADO FINAL: TODOS OS TESTES PASSARAM!");
        }
    }
}
