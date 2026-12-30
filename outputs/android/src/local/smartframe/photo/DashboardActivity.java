package local.smartframe.photo;

import android.app.Activity;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.view.WindowManager;
import android.webkit.CookieManager;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.ServiceWorkerClient;
import android.webkit.ServiceWorkerController;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import java.io.ByteArrayInputStream;
import java.util.Collections;

public final class DashboardActivity extends Activity {
    private static final String DASHBOARD_HOST = "192.168.0.119";
    private static final int DASHBOARD_PORT = 8123;
    private static final String DASHBOARD_URL = "http://" + DASHBOARD_HOST + ":" + DASHBOARD_PORT + "/home-hub/home";

    private FrameLayout page;
    private TextView status;
    private WebView browser;
    private boolean loadFailed;

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        createDisplay();
        loadDashboard();
    }

    private void createDisplay() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        layout.setBackgroundColor(Color.BLACK);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setPadding(dp(12), 0, dp(12), 0);
        layout.addView(toolbar, new LinearLayout.LayoutParams(-1, dp(52)));
        Button photos = new Button(this);
        photos.setText("Photos");
        photos.setAllCaps(false);
        photos.setOnClickListener(view -> finish());
        toolbar.addView(photos, new LinearLayout.LayoutParams(-2, -1));

        TextView title = new TextView(this);
        title.setText("Home Assistant");
        title.setTextSize(18);
        title.setTextColor(Color.WHITE);
        title.setGravity(Gravity.CENTER);
        toolbar.addView(title, new LinearLayout.LayoutParams(0, -1, 1));

        Button retry = new Button(this);
        retry.setText("Reload");
        retry.setAllCaps(false);
        retry.setOnClickListener(view -> loadDashboard());
        toolbar.addView(retry, new LinearLayout.LayoutParams(-2, -1));

        page = new FrameLayout(this);
        layout.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        status = new TextView(this);
        status.setGravity(Gravity.CENTER);
        status.setPadding(dp(24), dp(16), dp(24), dp(16));
        status.setTextColor(Color.WHITE);
        status.setTextSize(20);
        status.setBackgroundColor(Color.BLACK);
        page.addView(status, new FrameLayout.LayoutParams(-1, -1));
        setContentView(layout);
    }

    private void loadDashboard() {
        loadFailed = false;
        showStatus("Opening Home Assistant…");
        try {
            if (browser == null) {
                attachWebView();
            }
            browser.loadUrl(DASHBOARD_URL);
        } catch (RuntimeException unavailable) {
            releaseWebView();
            loadFailed = true;
            showStatus("The Android browser could not open Home Assistant.");
        }
    }

    private void attachWebView() {
        browser = new WebView(this);
        WebSettings settings = browser.getSettings();
        settings.setJavaScriptEnabled(true);
        settings.setDomStorageEnabled(true);
        settings.setAllowFileAccess(false);
        settings.setAllowContentAccess(false);
        settings.setMixedContentMode(WebSettings.MIXED_CONTENT_NEVER_ALLOW);
        settings.setSupportMultipleWindows(false);
        settings.setJavaScriptCanOpenWindowsAutomatically(false);
        browser.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO_EXCLUDE_DESCENDANTS);
        CookieManager.getInstance().setAcceptThirdPartyCookies(browser, false);

        // Apply the same fetch policy to service workers. UniFi enforces the actual network boundary.
        ServiceWorkerController workers = ServiceWorkerController.getInstance();
        workers.getServiceWorkerWebSettings().setAllowFileAccess(false);
        workers.getServiceWorkerWebSettings().setAllowContentAccess(false);
        workers.setServiceWorkerClient(new ServiceWorkerClient() {
            @Override
            public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                return allowOrigin(request.getUrl()) ? null : blockedResponse();
            }
        });
        browser.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
                return !allowOrigin(request.getUrl());
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
                return allowOrigin(request.getUrl()) ? null : blockedResponse();
            }

            @Override
            public void onPageFinished(WebView view, String url) {
                if (view == browser && !loadFailed && allowOrigin(Uri.parse(url))) {
                    status.setVisibility(View.GONE);
                }
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest request, WebResourceError error) {
                if (view == browser && request.isForMainFrame()) {
                    loadFailed = true;
                    showStatus("Home Assistant is unavailable.\nConnect to Isolated IoT, then tap Reload.");
                }
            }

            @Override
            public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
                if (view == browser) {
                    releaseWebView();
                    loadFailed = true;
                    showStatus("The dashboard closed. Tap Reload to open it again.");
                }
                return true;
            }
        });
        page.addView(browser, 0, new FrameLayout.LayoutParams(-1, -1));
    }

    private static boolean allowOrigin(Uri url) {
        return "http".equalsIgnoreCase(url.getScheme())
                && DASHBOARD_HOST.equals(url.getHost())
                && url.getPort() == DASHBOARD_PORT
                && url.getUserInfo() == null;
    }

    private static WebResourceResponse blockedResponse() {
        return new WebResourceResponse("text/plain", "UTF-8", 403, "Blocked",
                Collections.emptyMap(), new ByteArrayInputStream(new byte[0]));
    }

    private void showStatus(String message) {
        status.setText(message);
        status.setVisibility(View.VISIBLE);
    }

    private void releaseWebView() {
        if (browser != null) {
            WebView previous = browser;
            browser = null;
            page.removeView(previous);
            previous.destroy();
        }
    }

    @Override
    protected void onDestroy() {
        releaseWebView();
        super.onDestroy();
    }

    private int dp(int pixels) {
        return Math.round(pixels * getResources().getDisplayMetrics().density);
    }
}
