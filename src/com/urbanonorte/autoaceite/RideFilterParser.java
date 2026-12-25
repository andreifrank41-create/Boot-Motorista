package com.urbanonorte.autoaceite;

import android.graphics.Rect;
import android.view.accessibility.AccessibilityNodeInfo;
import android.view.accessibility.AccessibilityWindowInfo;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public final class RideFilterParser {
    private static final Pattern PRICE_PATTERN = Pattern.compile("R\\$\\s*(\\d{1,4}(?:[.,]\\d{1,2})?)");
    private static final Pattern DIST_PATTERN = Pattern.compile("(?<!\\d)(\\d+(?:[.,]\\d+)?)\\s*(km|m)\\b", Pattern.CASE_INSENSITIVE);
    private static final Pattern SURGE_PATTERN = Pattern.compile("(?<!\\d)(\\d+[.,]\\d+)\\s*x\\b", Pattern.CASE_INSENSITIVE);
    private static final int MAX_NODES = 260;
    private static final int MAX_DEPTH = 28;

    public static final class TextItem {
        public final String text;
        public final float topNorm;
        public final float bottomNorm;

        public TextItem(String text, float topNorm, float bottomNorm) {
            this.text = text;
            this.topNorm = topNorm;
            this.bottomNorm = bottomNorm;
        }
    }

    public static final class RideInfo {
        public final Double priceReais;
        public final Double pickupDistKm;
        public final Double surgeMultiplier;
        public final String paymentMethod;
        public final boolean isCashPayment;
        public final List<String> normalizedTexts;
        public final boolean hasRequestKeywords;
        public final String rawSummary;

        public RideInfo(
                Double priceReais,
                Double pickupDistKm,
                Double surgeMultiplier,
                String paymentMethod,
                boolean isCashPayment,
                List<String> normalizedTexts,
                boolean hasRequestKeywords,
                String rawSummary) {
            this.priceReais = priceReais;
            this.pickupDistKm = pickupDistKm;
            this.surgeMultiplier = surgeMultiplier;
            this.paymentMethod = paymentMethod;
            this.isCashPayment = isCashPayment;
            this.normalizedTexts = normalizedTexts != null ? normalizedTexts : Collections.emptyList();
            this.hasRequestKeywords = hasRequestKeywords;
            this.rawSummary = rawSummary;
        }
    }

    public static final class FilterSettings {
        public final boolean turboMode;
        public final boolean filterMinPriceEnabled;
        public final double minPrice;
        public final boolean filterMaxDistEnabled;
        public final double maxDistKm;
        public final boolean blockCashEnabled;
        public final boolean blockCategoriesEnabled;
        public final String blockedCategoriesCsv;
        public final boolean strictFilterOnUnreadable;

        public FilterSettings(
                boolean turboMode,
                boolean filterMinPriceEnabled,
                double minPrice,
                boolean filterMaxDistEnabled,
                double maxDistKm,
                boolean strictFilterOnUnreadable) {
            this(turboMode, filterMinPriceEnabled, minPrice, filterMaxDistEnabled, maxDistKm,
                    false, false, "", strictFilterOnUnreadable);
        }

        public FilterSettings(
                boolean turboMode,
                boolean filterMinPriceEnabled,
                double minPrice,
                boolean filterMaxDistEnabled,
                double maxDistKm,
                boolean blockCashEnabled,
                boolean blockCategoriesEnabled,
                String blockedCategoriesCsv,
                boolean strictFilterOnUnreadable) {
            this.turboMode = turboMode;
            this.filterMinPriceEnabled = filterMinPriceEnabled;
            this.minPrice = minPrice;
            this.filterMaxDistEnabled = filterMaxDistEnabled;
            this.maxDistKm = maxDistKm;
            this.blockCashEnabled = blockCashEnabled;
            this.blockCategoriesEnabled = blockCategoriesEnabled;
            this.blockedCategoriesCsv = blockedCategoriesCsv != null ? blockedCategoriesCsv : "";
            this.strictFilterOnUnreadable = strictFilterOnUnreadable;
        }
    }

    private RideFilterParser() {}

    public static RideInfo parseItems(List<TextItem> items) {
        if (items == null || items.isEmpty()) {
            return new RideInfo(null, null, null, null, false, Collections.emptyList(), false, "sem textos");
        }

        List<TextItem> cardItems = new ArrayList<>();
        for (TextItem item : items) {
            if (item == null || item.text == null) continue;
            String trimmed = item.text.trim();
            if (trimmed.isEmpty()) continue;
            // Ignora qualquer texto acima de 36% (ex.: saldo R$ 35.00 no topo do mapa atras do card).
            if (item.topNorm < 0.36f) continue;
            cardItems.add(new TextItem(trimmed, item.topNorm, item.bottomNorm));
        }

        Collections.sort(cardItems, Comparator.comparingDouble(a -> a.topNorm));

        boolean hasKeywords = false;
        Double pricePrimary = null;
        Double priceFallback = null;
        Double distPrimary = null;
        Double distFallback = null;
        Double surge = null;
        String paymentMethod = null;
        boolean isCash = false;
        List<String> normalizedTexts = new ArrayList<>();

        for (TextItem item : cardItems) {
            String norm = normalize(item.text);
            normalizedTexts.add(norm);

            if (norm.contains("nova solicitacao")
                    || norm.contains("new request")
                    || norm.contains("aceitar")
                    || norm.contains("accept")
                    || norm.contains("recusar")
                    || norm.contains("decline")) {
                hasKeywords = true;
            }

            if (paymentMethod == null) {
                if (norm.equals("dinheiro") || norm.contains("dinheiro") || norm.equals("cash") || norm.contains("especie")) {
                    paymentMethod = "Dinheiro";
                    isCash = true;
                } else if (norm.contains("pix")) {
                    paymentMethod = "Pix";
                } else if (norm.contains("cartao") || norm.contains("credito") || norm.contains("debito") || norm.contains("card") || norm.contains("maquininha")) {
                    paymentMethod = "Cartão";
                } else if (norm.contains("online") || norm.contains("app") || norm.contains("voucher") || norm.contains("carteira")) {
                    paymentMethod = "Online";
                }
            }

            Matcher pm = PRICE_PATTERN.matcher(item.text);
            if (pm.find()) {
                Double val = parseDecimal(pm.group(1));
                if (val != null) {
                    if (pricePrimary == null && item.topNorm >= 0.38f && item.topNorm <= 0.65f) {
                        pricePrimary = val;
                    } else if (priceFallback == null) {
                        priceFallback = val;
                    }
                }
            }

            Matcher dm = DIST_PATTERN.matcher(item.text);
            if (dm.find()) {
                Double rawVal = parseDecimal(dm.group(1));
                String unit = dm.group(2).toLowerCase(Locale.ROOT);
                if (rawVal != null) {
                    double km = unit.equals("m") ? (rawVal / 1000.0) : rawVal;
                    if (distPrimary == null && item.topNorm <= 0.68f) {
                        distPrimary = km;
                    } else if (distFallback == null) {
                        distFallback = km;
                    }
                }
            }

            if (surge == null) {
                Matcher sm = SURGE_PATTERN.matcher(item.text);
                if (sm.find()) {
                    surge = parseDecimal(sm.group(1));
                }
            }
        }

        Double price = pricePrimary != null ? pricePrimary : priceFallback;
        Double dist = distPrimary != null ? distPrimary : distFallback;

        StringBuilder sb = new StringBuilder();
        if (price != null) {
            sb.append(String.format(Locale.US, "R$ %.2f", price).replace('.', ','));
        } else {
            sb.append("R$ ?");
        }
        sb.append(" | ");
        if (dist != null) {
            if (dist < 1.0) {
                sb.append(Math.round(dist * 1000.0)).append("m");
            } else {
                sb.append(String.format(Locale.US, "%.2f km", dist).replace('.', ','));
            }
        } else {
            sb.append("dist ?");
        }
        if (paymentMethod != null) {
            sb.append(" | ").append(paymentMethod);
        }
        if (surge != null) {
            sb.append(String.format(Locale.US, " | %.1fx", surge));
        }

        return new RideInfo(price, dist, surge, paymentMethod, isCash, normalizedTexts, hasKeywords, sb.toString());
    }

    public static boolean shouldAccept(RideInfo info, BotConfig cfg, StringBuilder reasonOut) {
        return shouldAccept(info, new FilterSettings(
                cfg.turboMode,
                cfg.filterMinPriceEnabled,
                cfg.minPrice,
                cfg.filterMaxDistEnabled,
                cfg.maxDistKm,
                cfg.blockCashEnabled,
                cfg.blockCategoriesEnabled,
                cfg.blockedCategoriesCsv,
                cfg.strictFilterOnUnreadable), reasonOut);
    }

    public static boolean shouldAccept(RideInfo info, FilterSettings cfg, StringBuilder reasonOut) {
        if (cfg.turboMode) {
            if (reasonOut != null) {
                reasonOut.append("Modo Turbo");
            }
            return true;
        }

        if (cfg.filterMinPriceEnabled) {
            if (info == null || info.priceReais == null) {
                if (cfg.strictFilterOnUnreadable) {
                    if (reasonOut != null) reasonOut.append("Valor não lido (modo seguro)");
                    return false;
                }
            } else if (info.priceReais < cfg.minPrice) {
                if (reasonOut != null) {
                    reasonOut.append(String.format(Locale.US, "R$ %.2f < mín R$ %.2f", info.priceReais, cfg.minPrice).replace('.', ','));
                }
                return false;
            }
        }

        if (cfg.filterMaxDistEnabled) {
            if (info == null || info.pickupDistKm == null) {
                if (cfg.strictFilterOnUnreadable) {
                    if (reasonOut != null) reasonOut.append("Distância não lida (modo seguro)");
                    return false;
                }
            } else if (info.pickupDistKm > cfg.maxDistKm) {
                if (reasonOut != null) {
                    reasonOut.append(String.format(Locale.US, "%.2fkm > máx %.2fkm", info.pickupDistKm, cfg.maxDistKm).replace('.', ','));
                }
                return false;
            }
        }

        if (cfg.blockCashEnabled) {
            if (info == null || info.paymentMethod == null) {
                if (cfg.strictFilterOnUnreadable) {
                    if (reasonOut != null) reasonOut.append("Pagamento não lido (modo seguro)");
                    return false;
                }
            } else if (info.isCashPayment) {
                if (reasonOut != null) reasonOut.append("Dinheiro bloqueado");
                return false;
            }
        }

        if (cfg.blockCategoriesEnabled && cfg.blockedCategoriesCsv != null && !cfg.blockedCategoriesCsv.trim().isEmpty()) {
            String[] terms = cfg.blockedCategoriesCsv.split("[,;\\n]");
            if (info != null && !info.normalizedTexts.isEmpty()) {
                for (String rawTerm : terms) {
                    String termNorm = normalize(rawTerm);
                    if (termNorm.isEmpty()) continue;
                    for (String cardText : info.normalizedTexts) {
                        if (cardText.contains(termNorm)) {
                            if (reasonOut != null) reasonOut.append("Bloqueado: ").append(rawTerm.trim());
                            return false;
                        }
                    }
                }
            }
        }

        if (reasonOut != null) {
            reasonOut.append("Aprovada nos filtros");
        }
        return true;
    }

    public static RideInfo extractFromAccessibility(UrbanoAccessibilityService svc, int screenHeight) {
        if (svc == null || screenHeight <= 0) {
            return new RideInfo(null, null, null, null, false, Collections.emptyList(), false, "acessibilidade indisponivel");
        }

        List<TextItem> items = new ArrayList<>();
        int[] counter = new int[]{0};

        List<AccessibilityWindowInfo> windows = null;
        try {
            windows = svc.getWindows();
        } catch (Throwable ignored) {
        }

        if (windows != null && !windows.isEmpty()) {
            for (AccessibilityWindowInfo win : windows) {
                if (win == null) continue;
                AccessibilityNodeInfo root = null;
                try {
                    if (win.getType() != AccessibilityWindowInfo.TYPE_APPLICATION) {
                        continue;
                    }
                    root = win.getRoot();
                    if (root != null) {
                        CharSequence pkg = root.getPackageName();
                        if (pkg != null && "com.android.systemui".contentEquals(pkg)) {
                            continue;
                        }
                        collectNodeTexts(root, screenHeight, 0, counter, items);
                    }
                } catch (Throwable ignored) {
                } finally {
                    if (root != null) {
                        try { root.recycle(); } catch (Throwable ignored) {}
                    }
                }
            }
        }

        if (items.isEmpty()) {
            AccessibilityNodeInfo activeRoot = null;
            try {
                activeRoot = svc.getRootInActiveWindow();
                if (activeRoot != null) {
                    collectNodeTexts(activeRoot, screenHeight, 0, counter, items);
                }
            } catch (Throwable ignored) {
            } finally {
                if (activeRoot != null) {
                    try { activeRoot.recycle(); } catch (Throwable ignored) {}
                }
            }
        }

        return parseItems(items);
    }

    private static void collectNodeTexts(
            AccessibilityNodeInfo node,
            int screenHeight,
            int depth,
            int[] counter,
            List<TextItem> out) {
        if (node == null || depth > MAX_DEPTH || counter[0] >= MAX_NODES) {
            return;
        }
        counter[0]++;

        try {
            Rect bounds = new Rect();
            node.getBoundsInScreen(bounds);
            float topNorm = (float) bounds.top / screenHeight;
            float bottomNorm = (float) bounds.bottom / screenHeight;

            CharSequence text = node.getText();
            if (text != null && text.length() > 0 && text.length() <= 120) {
                out.add(new TextItem(text.toString(), topNorm, bottomNorm));
            } else {
                CharSequence desc = node.getContentDescription();
                if (desc != null && desc.length() > 0 && desc.length() <= 120) {
                    out.add(new TextItem(desc.toString(), topNorm, bottomNorm));
                }
            }

            int childCount = node.getChildCount();
            for (int i = 0; i < childCount && counter[0] < MAX_NODES; i++) {
                AccessibilityNodeInfo child = null;
                try {
                    child = node.getChild(i);
                    if (child != null) {
                        collectNodeTexts(child, screenHeight, depth + 1, counter, out);
                    }
                } finally {
                    if (child != null) {
                        try { child.recycle(); } catch (Throwable ignored) {}
                    }
                }
            }
        } catch (Throwable ignored) {
        }
    }

    private static String normalize(String raw) {
        if (raw == null) return "";
        String n = Normalizer.normalize(raw.trim().toLowerCase(Locale.ROOT), Normalizer.Form.NFD);
        return n.replaceAll("\\p{InCombiningDiacriticalMarks}+", "");
    }

    private static Double parseDecimal(String raw) {
        if (raw == null) return null;
        String norm = raw.trim().replace(',', '.');
        try {
            return Double.parseDouble(norm);
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
