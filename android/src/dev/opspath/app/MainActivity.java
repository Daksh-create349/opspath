package dev.opspath.app;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Display;
import android.view.HapticFeedbackConstants;
import android.view.View;
import android.view.ViewGroup;
import android.view.Window;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.webkit.JavascriptInterface;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Map;

public class MainActivity extends Activity {
    private static final String TAG = "OpsPath";
    private static final String ASSET_HOST = "appassets.androidplatform.net";
    private static final String START_URL = "https://" + ASSET_HOST + "/index.html";
    private static final int FILE_CHOOSER_REQ = 1001;

    private FrameLayout rootContainer;
    private WebView webView;
    private View customVideoView;
    private WebChromeClient.CustomViewCallback customViewCallback;
    private int savedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED;
    private ValueCallback<Uri[]> filePathCallback;
    private float density = 1f;
    private boolean currentDark = true;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        final Thread.UncaughtExceptionHandler defaultHandler = Thread.getDefaultUncaughtExceptionHandler();
        Thread.setDefaultUncaughtExceptionHandler((thread, throwable) -> {
            Log.e(TAG, "Uncaught exception", throwable);
            if (defaultHandler != null) {
                defaultHandler.uncaughtException(thread, throwable);
            }
        });

        try {
            density = Math.max(1f, getResources().getDisplayMetrics().density);

            rootContainer = new FrameLayout(this);
            rootContainer.setBackgroundColor(Color.parseColor("#0C0D0F"));

            webView = new WebView(this);
            webView.setBackgroundColor(Color.parseColor("#0C0D0F"));
            webView.setOverScrollMode(View.OVER_SCROLL_NEVER);
            webView.setVerticalScrollBarEnabled(false);
            webView.setHorizontalScrollBarEnabled(false);
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.KITKAT) {
                WebView.setWebContentsDebuggingEnabled(false);
            }

            WebSettings s = webView.getSettings();
            s.setJavaScriptEnabled(true);
            s.setDomStorageEnabled(true);
            try { s.setDatabaseEnabled(false); } catch (Throwable ignored) {}
            // Serve assets securely via https://appassets.androidplatform.net/ instead of file://
            s.setAllowFileAccess(false);
            s.setAllowContentAccess(false);
            s.setAllowFileAccessFromFileURLs(false);
            s.setAllowUniversalAccessFromFileURLs(false);
            try { s.setSaveFormData(false); } catch (Throwable ignored) {}
            s.setGeolocationEnabled(false);
            s.setCacheMode(WebSettings.LOAD_DEFAULT);
            s.setMediaPlaybackRequiresUserGesture(false);
            s.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
            try { s.setTextZoom(100); } catch (Throwable ignored) {}
            s.setLoadWithOverviewMode(true);
            s.setUseWideViewPort(true);
            s.setDisplayZoomControls(false);
            s.setBuiltInZoomControls(false);

            webView.addJavascriptInterface(new AndroidBridge(), "AndroidBridge");

            webView.setWebViewClient(new WebViewClient() {
                @Override
                public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                    try {
                        Uri uri = request.getUrl();
                        if (uri != null && "https".equalsIgnoreCase(uri.getScheme())
                                && ASSET_HOST.equalsIgnoreCase(uri.getHost())) {
                            String path = uri.getPath();
                            if (path == null || path.equals("/") || path.isEmpty()) {
                                path = "/index.html";
                            }
                            if (path.startsWith("/")) {
                                path = path.substring(1);
                            }
                            // Block path traversal and backslash tricks
                            if (path.contains("..") || path.contains("\\") || path.startsWith("/") || path.contains("\0")) {
                                return new WebResourceResponse("text/plain", "UTF-8", 403, "Forbidden", null, null);
                            }
                            InputStream is = getAssets().open(path);
                            String mime = guessMime(path);
                            Map<String, String> headers = new HashMap<>();
                            headers.put("Cache-Control", "public, max-age=3600");
                            headers.put("Referrer-Policy", "strict-origin-when-cross-origin");
                            headers.put("X-Content-Type-Options", "nosniff");
                            headers.put("X-Frame-Options", "DENY");
                            headers.put("Permissions-Policy", "camera=(), microphone=(), geolocation=(), payment=(), usb=()");
                            if ("text/html".equals(mime)) {
                                headers.put("Content-Security-Policy",
                                        "default-src 'self'; "
                                        + "script-src 'self' 'unsafe-inline' https://www.youtube.com; "
                                        + "style-src 'self' 'unsafe-inline'; "
                                        + "img-src 'self' data: https://i.ytimg.com https://img.youtube.com; "
                                        + "frame-src https://www.youtube-nocookie.com https://www.youtube.com; "
                                        + "connect-src 'self' https://www.youtube-nocookie.com https://www.youtube.com; "
                                        + "object-src 'none'; base-uri 'self'; form-action 'self'; frame-ancestors 'none';");
                            }
                            return new WebResourceResponse(mime, isTextMime(mime) ? "UTF-8" : null, 200, "OK", headers, is);
                        }
                    } catch (IOException ignored) {
                        return new WebResourceResponse("text/plain", "UTF-8", 404, "Not Found", null, null);
                    } catch (Throwable ignored) {
                    }
                    return super.shouldInterceptRequest(view, request);
                }

                @Override
                public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                    try {
                        Uri uri = request.getUrl();
                        if (uri == null) return false;
                        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
                        String host = uri.getHost() == null ? "" : uri.getHost().toLowerCase();
                        if ("https".equals(scheme) && ASSET_HOST.equals(host)) {
                            return false;
                        }
                        if ("https".equals(scheme) && (host.equals("www.youtube-nocookie.com")
                                || host.equals("youtube-nocookie.com")
                                || host.equals("www.youtube.com")
                                || host.equals("youtube.com"))) {
                            // Keep only embedded iframe playback inside the WebView
                            String path = uri.getPath() == null ? "" : uri.getPath();
                            if (path.startsWith("/embed/")) {
                                return false;
                            }
                        }
                        if ("http".equals(scheme) || "https".equals(scheme)) {
                            openExternalUrl(uri.toString());
                            return true;
                        }
                        // Block all other schemes (javascript:, file:, content:, intent:, etc.)
                        return true;
                    } catch (Throwable ignored) {
                    }
                    return false;
                }

                @Override
                public void onPageFinished(WebView view, String url) {
                    super.onPageFinished(view, url);
                    try {
                        webView.requestApplyInsets();
                    } catch (Throwable ignored) {}
                }
            });

            webView.setWebChromeClient(new WebChromeClient() {
                @Override
                public void onShowCustomView(View view, CustomViewCallback callback) {
                    if (customVideoView != null) {
                        if (callback != null) callback.onCustomViewHidden();
                        return;
                    }
                    try {
                        customVideoView = view;
                        customViewCallback = callback;
                        savedOrientation = getRequestedOrientation();
                        webView.setVisibility(View.GONE);
                        FrameLayout.LayoutParams fullLp = new FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT);
                        rootContainer.addView(view, fullLp);
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                        setFullscreenBars(true);
                    } catch (Throwable ignored) {
                        exitCustomView();
                    }
                }

                @Override
                public void onHideCustomView() {
                    exitCustomView();
                }

                @Override
                public boolean onShowFileChooser(
                        WebView view,
                        ValueCallback<Uri[]> callback,
                        FileChooserParams params) {
                    if (filePathCallback != null) {
                        filePathCallback.onReceiveValue(null);
                    }
                    filePathCallback = callback;
                    try {
                        Intent intent = new Intent(Intent.ACTION_GET_CONTENT);
                        intent.addCategory(Intent.CATEGORY_OPENABLE);
                        intent.setType("*/*");
                        intent.putExtra(Intent.EXTRA_MIME_TYPES, new String[]{"application/json", "text/plain"});
                        startActivityForResult(Intent.createChooser(intent, "Import OpsPath JSON backup"), FILE_CHOOSER_REQ);
                        return true;
                    } catch (ActivityNotFoundException e) {
                        filePathCallback = null;
                        return false;
                    }
                }
            });

            rootContainer.addView(webView, new FrameLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT));

            setContentView(rootContainer);

            setupWindowAfterAttach();
            applySystemBarTheme(true);

            webView.setOnApplyWindowInsetsListener((v, insets) -> {
                try {
                    int topPx;
                    int bottomPx;
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        topPx = insets.getInsets(WindowInsets.Type.statusBars() | WindowInsets.Type.displayCutout()).top;
                        bottomPx = insets.getInsets(WindowInsets.Type.navigationBars() | WindowInsets.Type.ime()).bottom;
                    } else {
                        topPx = insets.getSystemWindowInsetTop();
                        bottomPx = insets.getSystemWindowInsetBottom();
                    }
                    injectInsetVars(Math.round(topPx / density), Math.round(bottomPx / density));
                } catch (Throwable ignored) {}
                return insets;
            });

            webView.loadUrl(START_URL);
        } catch (Throwable t) {
            Log.e(TAG, "Failed to initialize OpsPath", t);
            showErrorScreen(t);
        }
    }

    private void exitCustomView() {
        try {
            if (customVideoView != null) {
                rootContainer.removeView(customVideoView);
                customVideoView = null;
            }
            if (webView != null) {
                webView.setVisibility(View.VISIBLE);
            }
            if (customViewCallback != null) {
                customViewCallback.onCustomViewHidden();
                customViewCallback = null;
            }
            setRequestedOrientation(savedOrientation);
            setFullscreenBars(false);
            applySystemBarTheme(currentDark);
        } catch (Throwable ignored) {}
    }

    private void setFullscreenBars(boolean fullscreen) {
        try {
            Window window = getWindow();
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                WindowInsetsController ctrl = window.getInsetsController();
                if (ctrl != null) {
                    if (fullscreen) {
                        ctrl.hide(WindowInsets.Type.systemBars());
                        ctrl.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                    } else {
                        ctrl.show(WindowInsets.Type.systemBars());
                    }
                }
            } else {
                View decor = window.getDecorView();
                if (fullscreen) {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                                    | View.SYSTEM_UI_FLAG_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
                } else {
                    decor.setSystemUiVisibility(
                            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                    | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
                }
            }
        } catch (Throwable ignored) {}
    }

    private String guessMime(String path) {
        String p = path.toLowerCase();
        if (p.endsWith(".html") || p.endsWith(".htm")) return "text/html";
        if (p.endsWith(".js") || p.endsWith(".mjs")) return "application/javascript";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".json")) return "application/json";
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".webp")) return "image/webp";
        return "application/octet-stream";
    }

    private boolean isTextMime(String mime) {
        return mime.startsWith("text/") || mime.equals("application/javascript")
                || mime.equals("application/json") || mime.equals("image/svg+xml");
    }

    private void openExternalUrl(String url) {
        try {
            Intent intent = new Intent(Intent.ACTION_VIEW, Uri.parse(url));
            startActivity(intent);
        } catch (Throwable ignored) {}
    }

    private void setupWindowAfterAttach() {
        try {
            Window window = getWindow();
            window.addFlags(WindowManager.LayoutParams.FLAG_HARDWARE_ACCELERATED);
            window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS);

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                window.setDecorFitsSystemWindows(false);
                final View decor = window.getDecorView();
                decor.post(() -> {
                    try {
                        Display display = getDisplay();
                        if (display == null) return;
                        Display.Mode current = display.getMode();
                        Display.Mode best = current;
                        for (Display.Mode m : display.getSupportedModes()) {
                            if (m.getPhysicalWidth() == current.getPhysicalWidth()
                                    && m.getPhysicalHeight() == current.getPhysicalHeight()
                                    && m.getRefreshRate() > best.getRefreshRate()) {
                                best = m;
                            }
                        }
                        if (best.getModeId() != current.getModeId()) {
                            WindowManager.LayoutParams lp = window.getAttributes();
                            lp.preferredDisplayModeId = best.getModeId();
                            window.setAttributes(lp);
                        }
                    } catch (Throwable ignored) {}
                });
            } else {
                window.getDecorView().setSystemUiVisibility(
                        View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                                | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                                | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
            }
        } catch (Throwable ignored) {}
    }

    private void injectInsetVars(int topDp, int bottomDp) {
        if (webView == null) return;
        final String js = "document.documentElement.style.setProperty('--safe-top','" + topDp
                + "px');document.documentElement.style.setProperty('--safe-bottom','" + bottomDp + "px');";
        webView.post(() -> {
            try {
                if (webView != null) {
                    webView.evaluateJavascript(js, null);
                }
            } catch (Throwable ignored) {}
        });
    }

    private void applySystemBarTheme(boolean isDark) {
        currentDark = isDark;
        runOnUiThread(() -> {
            try {
                Window window = getWindow();
                int bg = Color.parseColor(isDark ? "#0C0D0F" : "#F6F7F9");
                window.setStatusBarColor(Color.TRANSPARENT);
                window.setNavigationBarColor(Color.TRANSPARENT);
                if (rootContainer != null) rootContainer.setBackgroundColor(bg);
                if (webView != null) webView.setBackgroundColor(bg);
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    WindowInsetsController ctrl = window.getInsetsController();
                    if (ctrl != null) {
                        int lightFlags = WindowInsetsController.APPEARANCE_LIGHT_STATUS_BARS
                                | WindowInsetsController.APPEARANCE_LIGHT_NAVIGATION_BARS;
                        ctrl.setSystemBarsAppearance(isDark ? 0 : lightFlags, lightFlags);
                    }
                } else {
                    View decor = window.getDecorView();
                    int vis = decor.getSystemUiVisibility();
                    if (isDark) vis &= ~View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    else vis |= View.SYSTEM_UI_FLAG_LIGHT_STATUS_BAR;
                    decor.setSystemUiVisibility(vis);
                }
            } catch (Throwable ignored) {}
        });
    }

    private void showErrorScreen(Throwable t) {
        try {
            ScrollView sv = new ScrollView(this);
            sv.setBackgroundColor(Color.parseColor("#0B111C"));
            TextView tv = new TextView(this);
            int pad = Math.round(24 * density);
            tv.setPadding(pad, pad * 2, pad, pad);
            tv.setTextColor(Color.parseColor("#F8FAFC"));
            tv.setTextSize(14f);
            tv.setTextIsSelectable(true);
            tv.setText("OpsPath could not start.\n\nError: " + t.getClass().getSimpleName()
                    + "\nMessage: " + String.valueOf(t.getMessage())
                    + "\nAndroid SDK: " + Build.VERSION.SDK_INT + " (" + Build.MODEL + ")");
            sv.addView(tv);
            setContentView(sv);
        } catch (Throwable ignored) {}
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        if (customVideoView != null) {
            exitCustomView();
            return;
        }
        if (webView == null) {
            super.onBackPressed();
            return;
        }
        try {
            webView.evaluateJavascript(
                    "(window.__opspathBack && window.__opspathBack()) ? 'HANDLED' : 'EXIT'",
                    value -> {
                        if (!"\"HANDLED\"".equals(value)) {
                            finish();
                        }
                    });
        } catch (Throwable t) {
            finish();
        }
    }

    @Override
    protected void onPause() {
        super.onPause();
        try {
            if (webView != null) webView.onPause();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onResume() {
        super.onResume();
        try {
            if (webView != null) webView.onResume();
        } catch (Throwable ignored) {}
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == FILE_CHOOSER_REQ && filePathCallback != null) {
            Uri[] result = null;
            if (resultCode == RESULT_OK && data != null && data.getData() != null) {
                result = new Uri[]{data.getData()};
            }
            filePathCallback.onReceiveValue(result);
            filePathCallback = null;
        }
    }

    @Override
    protected void onDestroy() {
        try {
            if (customVideoView != null) exitCustomView();
            if (webView != null) {
                webView.destroy();
                webView = null;
            }
        } catch (Throwable ignored) {}
        super.onDestroy();
    }

    private class AndroidBridge {
        @JavascriptInterface
        public void haptic() {
            runOnUiThread(() -> {
                try {
                    if (webView != null) {
                        webView.performHapticFeedback(HapticFeedbackConstants.KEYBOARD_TAP);
                    }
                } catch (Throwable ignored) {}
            });
        }

        @JavascriptInterface
        public void setTheme(boolean isDark) {
            applySystemBarTheme(isDark);
        }

        @JavascriptInterface
        public void copyText(String text) {
            runOnUiThread(() -> {
                try {
                    ClipboardManager cm = (ClipboardManager) getSystemService(Context.CLIPBOARD_SERVICE);
                    if (cm != null && text != null && text.length() <= 65536) {
                        cm.setPrimaryClip(ClipData.newPlainText("OpsPath", text));
                    }
                } catch (Throwable ignored) {}
            });
        }

        @JavascriptInterface
        public void openExternal(String url) {
            runOnUiThread(() -> {
                try {
                    if (url == null || url.length() > 2048) return;
                    Uri parsed = Uri.parse(url.trim());
                    String scheme = parsed.getScheme() == null ? "" : parsed.getScheme().toLowerCase();
                    String host = parsed.getHost() == null ? "" : parsed.getHost();
                    if (("https".equals(scheme) || "http".equals(scheme)) && !host.isEmpty()) {
                        openExternalUrl(parsed.toString());
                    }
                } catch (Throwable ignored) {}
            });
        }

        @JavascriptInterface
        public void shareBackup(String filename, String jsonContent) {
            runOnUiThread(() -> {
                try {
                    if (jsonContent == null || jsonContent.length() > 2_000_000) return;
                    String safeName = (filename == null ? "opspath-backup.json" : filename)
                            .replaceAll("[^a-zA-Z0-9._-]", "_");
                    if (safeName.isEmpty()) safeName = "opspath-backup.json";
                    Intent share = new Intent(Intent.ACTION_SEND);
                    share.setType("application/json");
                    share.putExtra(Intent.EXTRA_SUBJECT, safeName);
                    share.putExtra(Intent.EXTRA_TEXT, jsonContent);
                    startActivity(Intent.createChooser(share, "Save / Share OpsPath Backup"));
                } catch (Throwable ignored) {}
            });
        }
    }
}
