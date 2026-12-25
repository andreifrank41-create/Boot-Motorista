package com.urbanonorte.autoaceite.ui;

import android.content.Context;
import android.graphics.Color;
import android.os.Handler;
import android.os.Looper;
import android.view.MotionEvent;
import android.view.View;
import android.webkit.JavascriptInterface;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

/**
 * Fundo 3D interativo usando a Sketchfab Viewer API oficial com o modelo
 * Tesla Model 3 (b881718c65cb48f093d620ba1396ff28).
 * - Opacidade ~65% nas abas 1..3 e ~88% na aba 4 (interior/painel)
 * - Transicao cinematografica de camera em cada troca de aba
 * - Pausa automatica da GPU/WebView em segundo plano
 */
public class Car3DBackgroundView extends FrameLayout {
    public interface Listener {
        void on3DReady();
        void on3DError(String reason);
        void onDashboardLocked();
        void onDashboardScreenRect(float left, float top, float right, float bottom);
    }

    private final WebView webView;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private Listener listener;

    private boolean loaded = false;
    private boolean viewerReady = false;
    private boolean enabled = true;
    private boolean darkTheme = false;
    private int pendingTab = 0;
    private int pendingYawDeg = 0;
    private float pendingDashZoom = 1.0f;

    public Car3DBackgroundView(Context ctx) {
        super(ctx.getApplicationContext());
        setBackgroundColor(Color.TRANSPARENT);

        webView = new WebView(ctx.getApplicationContext());
        webView.setBackgroundColor(Color.TRANSPARENT);
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null);
        webView.setVerticalScrollBarEnabled(false);
        webView.setHorizontalScrollBarEnabled(false);
        webView.setOverScrollMode(OVER_SCROLL_NEVER);
        webView.setAlpha(0f);

        WebSettings s = webView.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setUseWideViewPort(true);
        s.setLoadWithOverviewMode(true);

        webView.addJavascriptInterface(new Bridge(), "AndroidBridge");
        webView.setWebViewClient(new WebViewClient());

        // Nao consome toques para o scroll das abas ficar 100% livre e perspectiva fixa
        webView.setOnTouchListener((v, e) -> false);

        addView(webView, new LayoutParams(LayoutParams.MATCH_PARENT, LayoutParams.MATCH_PARENT));
    }

    @Override
    public boolean onInterceptTouchEvent(MotionEvent ev) {
        return true;
    }

    @Override
    public boolean onTouchEvent(MotionEvent event) {
        return false;
    }

    public void setListener(Listener listener) {
        this.listener = listener;
    }

    public void setDarkThemeMode(boolean dark) {
        this.darkTheme = dark;
        if (viewerReady && enabled) {
            webView.setAlpha(computeTargetAlpha(pendingTab));
        }
    }

    private float computeTargetAlpha(int tabIndex) {
        if (tabIndex == 3) return 0.95f;
        return darkTheme ? 0.78f : 0.65f;
    }

    public void setEnabled3D(boolean enable, int initialTab, int yawDeg, float dashZoom) {
        this.enabled = enable;
        this.pendingTab = initialTab;
        this.pendingYawDeg = yawDeg;
        this.pendingDashZoom = dashZoom;

        if (!enable) {
            pause3D();
            setVisibility(GONE);
            return;
        }
        setVisibility(VISIBLE);
        if (!loaded) {
            loadHtmlAsset();
        } else {
            resume3D();
            if (viewerReady) {
                webView.setAlpha(computeTargetAlpha(initialTab));
                evalJs("if(window.setTabCameraImmediate){window.setTabCameraImmediate("
                        + initialTab + "," + yawDeg + "," + dashZoom + ");}");
            }
        }
    }

    public boolean isViewerReady() {
        return viewerReady;
    }

    public void setDashZoom(float zoom) {
        pendingDashZoom = zoom;
        if (viewerReady && enabled) {
            evalJs("if(window.setDashZoom){window.setDashZoom(" + zoom + ");}");
        }
    }

    private void loadHtmlAsset() {
        loaded = true;
        try {
            InputStream is = getContext().getAssets().open("car_3d.html");
            ByteArrayOutputStream baos = new ByteArrayOutputStream();
            byte[] buf = new byte[4096];
            int n;
            while ((n = is.read(buf)) > 0) {
                baos.write(buf, 0, n);
            }
            is.close();
            String html = new String(baos.toByteArray(), StandardCharsets.UTF_8);
            webView.loadDataWithBaseURL("https://localhost/", html, "text/html", "UTF-8", null);
        } catch (Throwable ignored) {
            loaded = false;
        }
    }

    public void setTabCamera(int tabIndex) {
        pendingTab = tabIndex;
        if (!enabled) return;
        float targetAlpha = computeTargetAlpha(tabIndex);
        if (viewerReady) {
            webView.animate().alpha(targetAlpha).setDuration(380L).start();
            evalJs("if(window.setTabCamera){window.setTabCamera(" + tabIndex + ");}");
        }
    }

    public void setYawOffset(int deg) {
        pendingYawDeg = deg;
        if (viewerReady && enabled) {
            evalJs("if(window.setYawOffset){window.setYawOffset(" + deg + ");}");
        }
    }

    public void pause3D() {
        if (!loaded) return;
        evalJs("if(window.setViewerPaused){window.setViewerPaused(true);}");
        webView.onPause();
    }

    public void resume3D() {
        if (!loaded || !enabled) return;
        webView.onResume();
        evalJs("if(window.setViewerPaused){window.setViewerPaused(false);}");
    }

    public void destroy3D() {
        try {
            webView.stopLoading();
            webView.destroy();
        } catch (Throwable ignored) {
        }
    }

    private void evalJs(String js) {
        mainHandler.post(() -> {
            try {
                webView.evaluateJavascript(js, null);
            } catch (Throwable ignored) {
            }
        });
    }

    private final class Bridge {
        @JavascriptInterface
        public void onViewerReady() {
            mainHandler.post(() -> {
                viewerReady = true;
                evalJs("if(window.setTabCameraImmediate){window.setTabCameraImmediate("
                        + pendingTab + "," + pendingYawDeg + "," + pendingDashZoom + ");}"
                        + "else if(window.setTabCamera){window.setTabCamera(" + pendingTab + ");}");
                webView.setAlpha(computeTargetAlpha(pendingTab));
                if (listener != null) listener.on3DReady();
            });
        }

        @JavascriptInterface
        public void onDashboardLocked(boolean locked) {
            mainHandler.post(() -> {
                if (locked && listener != null) {
                    listener.onDashboardLocked();
                }
            });
        }

        @JavascriptInterface
        public void onDashboardScreenRect(float left, float top, float right, float bottom) {
            mainHandler.post(() -> {
                if (listener != null) {
                    listener.onDashboardScreenRect(left, top, right, bottom);
                }
            });
        }

        @JavascriptInterface
        public void onViewerError(String reason) {
            mainHandler.post(() -> {
                webView.animate().alpha(0f).setDuration(200L).start();
                if (listener != null) listener.on3DError(reason);
            });
        }
    }
}
