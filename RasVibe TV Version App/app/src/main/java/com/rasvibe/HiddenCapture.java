package com.rasvibe;

import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.net.Uri;
import android.os.Build;
import android.os.Handler;
import android.os.Looper;
import android.os.Message;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.PermissionRequest;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.webkit.ScriptHandler;
import androidx.webkit.ServiceWorkerClientCompat;
import androidx.webkit.ServiceWorkerControllerCompat;
import androidx.webkit.UserAgentMetadata;
import androidx.webkit.WebSettingsCompat;
import androidx.webkit.WebViewCompat;
import androidx.webkit.WebViewFeature;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Hidden capture browser (same rules as the Capture Link app), used for links that end with
 * &lt;Capture&gt;. It opens the web page muted and invisible behind the player, catches the first
 * playable video link the page loads and hands it to the player. No links or statuses are shown:
 * only a Cloudflare human check, when a site asks for one, is shown as a pop-up.
 */
public final class HiddenCapture {

    public interface Listener {
        /** The first playable video link was found. */
        void onFound(String url, Map<String, String> headers);
        /** Nothing playable was found (or the page could not be opened). */
        void onFailed();
    }

    private static final Pattern CAPTURE_MARK = Pattern.compile("<\\s*capture\\s*>", Pattern.CASE_INSENSITIVE);
    private static final Pattern PLAYABLE_PATH = Pattern.compile("\\.(mp4|m4v|mkv|webm|mov|flv)$");
    private static final long NO_LINK_MS = 60000L;
    private static final long KEEP_OPEN_MS = 30000L;

    /** true when the link carries the &lt;Capture&gt; marker. */
    public static boolean hasCaptureMark(String link) {
        return link != null && CAPTURE_MARK.matcher(link).find();
    }

    /** The link without the &lt;Capture&gt; marker. */
    public static String stripCaptureMark(String link) {
        return link == null ? "" : CAPTURE_MARK.matcher(link).replaceAll("").trim();
    }

    public static boolean isMediaUrl(String raw) {
        if (raw == null || raw.trim().isEmpty() || raw.startsWith("blob:") || raw.startsWith("data:")) return false;
        String value = raw.toLowerCase(Locale.ROOT);
        int h = value.indexOf('#'); if (h >= 0) value = value.substring(0, h);
        int p = value.indexOf('|'); if (p >= 0) value = value.substring(0, p);
        String path = value; int q = path.indexOf('?'); if (q >= 0) path = path.substring(0, q);
        if (path.endsWith(".ts")) return false;
        String[] ext = {".mp4", ".m4v", ".mov", ".mkv", ".webm", ".avi", ".mpg", ".mpeg", ".3gp", ".flv", ".m3u8", ".mpd", ".m4s", ".mp3", ".m4a"};
        for (String e : ext) if (path.endsWith(e)) return true;
        return value.contains(".m3u8?") || value.contains(".mpd?")
                || (value.contains("/manifest") && (value.contains("dash") || value.contains("hls")));
    }

    private final Activity act;
    private final FrameLayout holder;
    private final Listener listener;
    private final Handler ui = new Handler(Looper.getMainLooper());
    private final Object lock = new Object();
    private final LinkedHashMap<String, String> captured = new LinkedHashMap<>();

    private WebView webView;
    private volatile int session = 0;
    private volatile boolean acceptLinks = false;
    private volatile boolean hasManifest = false;
    private volatile String currentPageUrl = "";
    private volatile String allowedSite = "";
    private volatile int firstReported = -1;
    private String userAgent = "";
    private String chromeMajor = "131";
    private boolean documentStartHook = false;
    private boolean nativeMute = false;
    private boolean destroyed = false;
    private long noLinkDeadline = 0L;
    private ScriptHandler hookHandler;
    private String hookSrc, challengeJs, findBoxJs;

    // human check
    private Dialog verifyDialog;
    private boolean verifying = false;
    private boolean cleanCheck = false;
    private int cleanTried = -1;
    private int challengeKind = 0;
    private long lastProbeAt = 0L;
    private long widgetSeenAt = 0L;
    private String checkUrl = "";
    private Runnable verifyPoll;

    public HiddenCapture(Activity act, FrameLayout holder, Listener listener) {
        this.act = act;
        this.holder = holder;
        this.listener = listener;
        hookSrc = asset("capture_hook.js");
        challengeJs = asset("capture_challenge.js");
        findBoxJs = asset("capture_findbox.js");
        createWebView();
    }

    public boolean isRunning() { return acceptLinks; }

    // ================= public control =================

    /** Start a fresh capture of this web page (cookies / passed checks are kept). */
    public void start(String pageUrl) {
        if (destroyed) return;
        String url = pageUrl == null ? "" : pageUrl.trim();
        if (!url.regionMatches(true, 0, "http://", 0, 7) && !url.regionMatches(true, 0, "https://", 0, 8)) url = "https://" + url;
        String host = Uri.parse(url).getHost();
        if (host == null || host.trim().isEmpty()) { listener.onFailed(); return; }
        session++;
        acceptLinks = false;
        closeVerifyDialog();
        if (webView != null) restoreHooks(webView);
        synchronized (lock) { captured.clear(); }
        firstReported = -1;
        hasManifest = false;
        widgetSeenAt = 0L;
        currentPageUrl = url;
        allowedSite = baseDomain(host);
        if (webView == null) createWebView();
        final WebView wv = webView;
        applyIdentity(wv);
        try { wv.stopLoading(); wv.loadUrl("about:blank"); } catch (Throwable ignored) {}
        final int my = session;
        final String target = url;
        ui.postDelayed(() -> { if (my == session && webView != null) webView.loadUrl(target); }, 150);
        noLinkDeadline = System.currentTimeMillis() + NO_LINK_MS;
        ui.postDelayed(() -> finishCapture(my), NO_LINK_MS);
    }

    /** Stop capturing now and blank the hidden page. */
    public void stop() {
        session++;
        acceptLinks = false;
        closeVerifyDialog();
        if (webView != null) {
            try { webView.stopLoading(); webView.loadUrl("about:blank"); } catch (Throwable ignored) {}
        }
    }

    public void onPause() { if (webView != null) try { webView.onPause(); } catch (Throwable ignored) {} }
    public void onResume() { if (webView != null) try { webView.onResume(); } catch (Throwable ignored) {} }

    public void destroy() {
        destroyed = true;
        session++;
        acceptLinks = false;
        ui.removeCallbacksAndMessages(null);
        closeVerifyDialog();
        try { if (webView != null) webView.destroy(); } catch (Throwable ignored) {}
        webView = null;
        holder.removeAllViews();
    }

    // ================= browser =================

    private String asset(String name) {
        try (InputStream in = act.getAssets().open(name)) {
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] b = new byte[8192]; int n;
            while ((n = in.read(b)) > 0) out.write(b, 0, n);
            return new String(out.toByteArray(), StandardCharsets.UTF_8);
        } catch (Exception e) { return ""; }
    }

    private String frameHook() { return hookSrc.replace("__NATIVE_MUTE__", nativeMute ? "true" : "false"); }

    @SuppressWarnings("deprecation")
    private void createWebView() {
        WebView wv = new WebView(act);
        WebSettings s = wv.getSettings();
        cleanCheck = false;
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_ALWAYS_ALLOW);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setLoadsImagesAutomatically(true);
        s.setSupportMultipleWindows(true);
        s.setJavaScriptCanOpenWindowsAutomatically(false);
        CookieManager.getInstance().setAcceptCookie(true);
        CookieManager.getInstance().setAcceptThirdPartyCookies(wv, true);
        wv.setFocusable(false);
        wv.setFocusableInTouchMode(false);
        applyIdentity(wv);
        wv.addJavascriptInterface(new PageScanner(), "CaptureBridge");
        muteBrowser(wv);
        installFrameHook(wv);
        installServiceWorkerCapture();
        wv.setWebChromeClient(new Chrome());
        wv.setWebViewClient(new Client());
        holder.removeAllViews();
        holder.addView(wv, new FrameLayout.LayoutParams(-1, -1));
        webView = wv;
    }

    private final class Chrome extends WebChromeClient {
        @Override public void onReceivedTitle(WebView view, String title) {
            if (view != null && !"about:blank".equals(view.getUrl())) onTitleOrPage(title, view.getUrl());
        }
        @Override public void onProgressChanged(WebView view, int p) { if (p == 100) scanPage(); }
        @Override public boolean onCreateWindow(WebView v, boolean d, boolean g, Message m) { return false; }
        @Override public void onPermissionRequest(PermissionRequest request) {
            if (request == null) return;
            List<String> drm = new ArrayList<>();
            for (String r : request.getResources()) if (PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID.equals(r)) drm.add(r);
            act.runOnUiThread(() -> {
                try { if (!drm.isEmpty()) request.grant(drm.toArray(new String[0])); else request.deny(); } catch (Exception ignored) {}
            });
        }
        @Override public void onShowCustomView(View view, CustomViewCallback cb) {
            try { if (cb != null) cb.onCustomViewHidden(); } catch (Throwable ignored) {}
        }
    }

    private static String header(Map<String, String> h, String name) {
        if (h == null) return null;
        for (Map.Entry<String, String> e : h.entrySet()) if (name.equalsIgnoreCase(e.getKey())) return e.getValue();
        return null;
    }

    private final class Client extends WebViewClient {
        @Override public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest request) {
            if (request != null && request.getUrl() != null) {
                String host = request.getUrl().getHost() == null ? "" : request.getUrl().getHost();
                String path = request.getUrl().getPath() == null ? "" : request.getUrl().getPath();
                if (host.equalsIgnoreCase("challenges.cloudflare.com")
                        || (path.contains("/cdn-cgi/challenge-platform/") && !path.contains("/scripts/jsd/"))) {
                    ui.post(HiddenCapture.this::probeSoon);
                }
                if (acceptLinks) {
                    String url = request.getUrl().toString();
                    if (isMediaUrl(url)) {
                        String sent = header(request.getRequestHeaders(), "Referer");
                        addCaptured(session, url, sent != null && !sent.isEmpty() ? sent : currentPageUrl, "");
                    }
                }
            }
            return super.shouldInterceptRequest(view, request);
        }

        /** Keep the main page on the opened site: ad redirects to other sites / apps are blocked. */
        @Override public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest request) {
            if (request == null || request.getUrl() == null) return false;
            Uri uri = request.getUrl();
            String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase(Locale.ROOT);
            if (!scheme.equals("http") && !scheme.equals("https")) return true;
            if (!request.isForMainFrame()) return false;
            String target = baseDomain(uri.getHost());
            if (Build.VERSION.SDK_INT >= 24 && request.isRedirect() && !target.isEmpty()) { allowedSite = target; return false; }
            return !allowedSite.isEmpty() && !target.isEmpty() && !target.equals(allowedSite);
        }

        @Override public void onPageStarted(WebView view, String url, Bitmap favicon) {
            super.onPageStarted(view, url, favicon);
            if (url == null || url.isEmpty() || url.equals("about:blank")) return;
            currentPageUrl = url;
            acceptLinks = true;
            if (view != null) muteBrowser(view);
        }

        @Override public void onPageFinished(WebView view, String url) {
            super.onPageFinished(view, url);
            if (url == null || url.isEmpty() || url.equals("about:blank")) return;
            onTitleOrPage(view != null ? view.getTitle() : null, url);
            ui.post(HiddenCapture.this::probeSoon);
            if (cleanCheck) return;
            if (!documentStartHook && view != null) try { view.evaluateJavascript(frameHook(), null); } catch (Throwable ignored) {}
            scanPage();
            ui.postDelayed(HiddenCapture.this::scanPage, 3000);
        }

        /** Cloudflare marks its check page with "cf-mitigated: challenge". */
        @Override public void onReceivedHttpError(WebView view, WebResourceRequest request, WebResourceResponse resp) {
            super.onReceivedHttpError(view, request, resp);
            if (request == null || !request.isForMainFrame() || resp == null) return;
            String v = header(resp.getResponseHeaders(), "cf-mitigated");
            if (v != null && v.toLowerCase(Locale.ROOT).contains("challenge")) {
                final String u = request.getUrl() == null ? "" : request.getUrl().toString();
                act.runOnUiThread(() -> startChallenge(1, u));
            }
        }

        /** A crashing page must not take the app down: rebuild the hidden browser. */
        @Override public boolean onRenderProcessGone(WebView view, RenderProcessGoneDetail detail) {
            act.runOnUiThread(() -> {
                closeVerifyDialog();
                holder.removeAllViews();
                try { if (view != null) view.destroy(); } catch (Throwable ignored) {}
                webView = null;
                if (!destroyed) createWebView();
                boolean wasRunning = acceptLinks;
                acceptLinks = false;
                if (wasRunning && firstReported != session) listener.onFailed();
            });
            return true;
        }
    }

    private void installServiceWorkerCapture() {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_BASIC_USAGE)
                    && WebViewFeature.isFeatureSupported(WebViewFeature.SERVICE_WORKER_SHOULD_INTERCEPT_REQUEST)) {
                ServiceWorkerControllerCompat.getInstance().setServiceWorkerClient(new ServiceWorkerClientCompat() {
                    @Override public WebResourceResponse shouldInterceptRequest(WebResourceRequest request) {
                        if (acceptLinks && request != null && request.getUrl() != null) {
                            String url = request.getUrl().toString();
                            if (isMediaUrl(url)) {
                                String sent = header(request.getRequestHeaders(), "Referer");
                                addCaptured(session, url, sent != null && !sent.isEmpty() ? sent : currentPageUrl, "");
                            }
                        }
                        return null;
                    }
                });
            }
        } catch (Throwable ignored) {}
    }

    /** Mute only this browser (the app player and phone volume are untouched). */
    private void muteBrowser(WebView wv) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.MUTE_AUDIO)) { WebViewCompat.setAudioMuted(wv, true); nativeMute = true; }
            else nativeMute = false;
        } catch (Throwable t) { nativeMute = false; }
    }

    private void installFrameHook(WebView wv) {
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER)) {
                WebViewCompat.addWebMessageListener(wv, "CaptureLinkFrames", Collections.singleton("*"),
                        (view, message, origin, isMain, reply) -> { if (message.getData() != null) handleFrameMessage(message.getData()); });
            }
            if (WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)) {
                hookHandler = WebViewCompat.addDocumentStartJavaScript(wv, frameHook(), Collections.singleton("*"));
                documentStartHook = true;
            }
        } catch (Throwable ignored) {}
    }

    private void handleFrameMessage(String json) {
        if (!acceptLinks) return;
        int my = session;
        try {
            JSONObject o = new JSONObject(json);
            String url = o.optString("u");
            String kind = o.optString("k");
            String frameUrl = o.optString("r");
            if (!kind.isEmpty() || isMediaUrl(url)) {
                String path = Uri.parse(url).getPath();
                if (path != null && path.toLowerCase(Locale.ROOT).endsWith(".ts")) return;
                addCaptured(my, url, frameUrl.startsWith("http") ? frameUrl : currentPageUrl, kind);
            }
        } catch (Throwable ignored) {}
    }

    /** Identify as the real Chrome browser (desktop for normal sites, phone for sites that asked for a human check). */
    private void applyIdentity(WebView wv) {
        WebSettings s = wv.getSettings();
        String base;
        try { base = WebSettings.getDefaultUserAgent(act); } catch (Throwable t) { base = s.getUserAgentString(); }
        Matcher m = Pattern.compile("Chrome/(\\d+)").matcher(base == null ? "" : base);
        if (m.find()) chromeMajor = m.group(1);
        boolean desktop = allowedSite.isEmpty() || !phoneSites().contains(allowedSite);
        String ua = desktop
                ? "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chromeMajor + ".0.0.0 Safari/537.36"
                : "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/" + chromeMajor + ".0.0.0 Mobile Safari/537.36";
        s.setUserAgentString(ua);
        userAgent = ua;
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.REQUESTED_WITH_HEADER_ALLOW_LIST))
                WebSettingsCompat.setRequestedWithHeaderOriginAllowList(s, Collections.emptySet());
        } catch (Throwable ignored) {}
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.USER_AGENT_METADATA)) {
                String full = chromeMajor + ".0.0.0";
                List<UserAgentMetadata.BrandVersion> brands = Arrays.asList(
                        brand("Google Chrome", chromeMajor, full), brand("Chromium", chromeMajor, full), brand("Not_A Brand", "24", "24.0.0.0"));
                UserAgentMetadata.Builder b = new UserAgentMetadata.Builder().setBrandVersionList(brands).setFullVersion(full);
                if (desktop) b.setPlatform("Windows").setPlatformVersion("10.0.0").setArchitecture("x86").setBitness(64).setModel("").setMobile(false);
                else b.setPlatform("Android").setPlatformVersion(Build.VERSION.RELEASE == null ? "10" : Build.VERSION.RELEASE)
                        .setArchitecture("").setModel(Build.MODEL == null ? "" : Build.MODEL).setMobile(true);
                WebSettingsCompat.setUserAgentMetadata(s, b.build());
            }
        } catch (Throwable ignored) {}
    }

    private static UserAgentMetadata.BrandVersion brand(String n, String v, String f) {
        return new UserAgentMetadata.BrandVersion.Builder().setBrand(n).setMajorVersion(v).setFullVersion(f).build();
    }

    private Set<String> phoneSites() {
        Set<String> s = act.getSharedPreferences("capture", Context.MODE_PRIVATE).getStringSet("phone_sites", null);
        return s == null ? Collections.emptySet() : s;
    }

    private void rememberPhoneSite(String site) {
        Set<String> s = new HashSet<>(phoneSites());
        s.add(site);
        act.getSharedPreferences("capture", Context.MODE_PRIVATE).edit().putStringSet("phone_sites", s).apply();
    }

    // ================= Cloudflare human check =================

    private static boolean isChallenge(String title, String url) {
        String t = title == null ? "" : title.toLowerCase(Locale.ROOT);
        String u = url == null ? "" : url.toLowerCase(Locale.ROOT);
        return t.contains("just a moment") || t.contains("attention required") || t.contains("checking your browser")
                || t.contains("verify you are human") || t.contains("security check") || u.contains("__cf_chl") || u.contains("/cdn-cgi/challenge-platform");
    }

    private void onTitleOrPage(String title, String url) {
        act.runOnUiThread(() -> {
            if (destroyed) return;
            if (isChallenge(title, url)) startChallenge(1, "");
            else if (verifying && challengeKind == 1 && verifyDialog != null && title != null && !title.isEmpty() && !title.startsWith("http")
                    && webView != null && webView.getUrl() != null && !"about:blank".equals(webView.getUrl())) {
                webView.evaluateJavascript(challengeJs, r -> { if (r != null && "no".equals(unq(r))) finishChallenge(true); });
            }
        });
    }

    private static String unq(String r) { return r == null ? "" : r.replaceAll("^\"|\"$", ""); }

    private static String pickUrl(String... c) {
        for (String u : c) if (u != null && (u.regionMatches(true, 0, "http://", 0, 7) || u.regionMatches(true, 0, "https://", 0, 8))) return u;
        return "";
    }

    private void startChallenge(int kind, String atUrl) {
        if (destroyed || verifying || !acceptLinks && kind == 2) return;
        WebView wv = webView;
        if (wv == null) return;
        String target = pickUrl(atUrl, wv.getUrl(), currentPageUrl);
        if (target.isEmpty()) return;
        checkUrl = target;
        challengeKind = kind;
        if (kind == 1) enterCleanCheck(wv);
        verifying = true;
        showVerifyDialog();
        if (verifyDialog == null) verifying = false;
    }

    private void finishChallenge(boolean reload) {
        if (!verifying) return;
        verifying = false;
        if (webView != null) { if (reload) exitCleanCheck(webView); else restoreHooks(webView); }
        // Time spent on the check does not count: the page gets a fresh 45 s to deliver the video.
        noLinkDeadline = System.currentTimeMillis() + 45000;
        ui.postDelayed(() -> { if (!verifying) closeVerifyDialog(); }, 600);
    }

    private void openCheckPage(WebView wv) {
        String target = pickUrl(checkUrl, wv.getUrl(), currentPageUrl);
        if (target.isEmpty()) return;
        try { wv.stopLoading(); } catch (Throwable ignored) {}
        ui.postDelayed(() -> { if (!destroyed && webView == wv) try { wv.loadUrl(target); } catch (Throwable ignored) {} }, 120);
    }

    private void probeSoon() {
        long now = System.currentTimeMillis();
        if (now - lastProbeAt < 1200) return;
        lastProbeAt = now;
        probeChallenge();
        for (long ms : new long[]{1500, 3000, 5000, 8000}) ui.postDelayed(this::probeChallenge, ms);
    }

    private void probeChallenge() {
        if (destroyed || verifying || !acceptLinks) return;
        WebView wv = webView;
        if (wv == null || wv.getUrl() == null || "about:blank".equals(wv.getUrl())) return;
        try {
            wv.evaluateJavascript(challengeJs, r -> {
                String v = unq(r);
                if ("page".equals(v)) startChallenge(1, "");
                else if ("box".equals(v)) {
                    long now = System.currentTimeMillis();
                    if (widgetSeenAt == 0L || now - widgetSeenAt > 20000) widgetSeenAt = now;
                    else if (now - widgetSeenAt >= 1200) startChallenge(2, "");
                } else widgetSeenAt = 0L;
            });
        } catch (Throwable ignored) {}
    }

    /** Cloudflare rejects the check when the page carries our scripts: they are taken out for the check. */
    private void enterCleanCheck(WebView wv) {
        if (cleanCheck || cleanTried == session) return;
        cleanTried = session;
        cleanCheck = true;
        try { if (hookHandler != null) hookHandler.remove(); } catch (Throwable ignored) {}
        hookHandler = null;
        documentStartHook = false;
        try { wv.removeJavascriptInterface("CaptureBridge"); } catch (Throwable ignored) {}
        try {
            if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER))
                WebViewCompat.removeWebMessageListener(wv, "CaptureLinkFrames");
        } catch (Throwable ignored) {}
        if (!allowedSite.isEmpty()) rememberPhoneSite(allowedSite);
        applyIdentity(wv);
        openCheckPage(wv);
    }

    private boolean restoreHooks(WebView wv) {
        if (!cleanCheck) return false;
        cleanCheck = false;
        try { wv.addJavascriptInterface(new PageScanner(), "CaptureBridge"); } catch (Throwable ignored) {}
        installFrameHook(wv);
        return true;
    }

    private void exitCleanCheck(WebView wv) {
        if (restoreHooks(wv)) {
            String target = pickUrl(wv.getUrl(), checkUrl, currentPageUrl);
            if (!target.isEmpty()) try { wv.loadUrl(target); } catch (Throwable ignored) {}
        }
    }

    private int dp(int v) { return (int) (v * act.getResources().getDisplayMetrics().density); }

    /** Pop-up: only the Cloudflare check box is visible, with a short English + Bangla hint. Closes by itself. */
    private void showVerifyDialog() {
        final WebView wv = webView;
        if (wv == null || act.isFinishing() || verifyDialog != null) return;
        final Dialog d = new Dialog(act, android.R.style.Theme_Black_NoTitleBar_Fullscreen);
        FrameLayout root = new FrameLayout(act);
        root.setBackgroundColor(Color.rgb(10, 12, 18));
        if (wv.getParent() instanceof ViewGroup) ((ViewGroup) wv.getParent()).removeView(wv);
        wv.setFocusable(true);
        wv.setFocusableInTouchMode(true);
        wv.setBackgroundColor(Color.WHITE);
        root.addView(wv, new FrameLayout.LayoutParams(-1, -1));
        final VerifyMask mask = new VerifyMask(act, dp(10));
        root.addView(mask, new FrameLayout.LayoutParams(-1, -1));
        final TextView hint = new TextView(act);
        hint.setText("Click here to verify — the video will start automatically.\n\nএখানে ক্লিক করে ভেরিফিকেশন করুন — এরপর ভিডিও নিজে থেকেই চালু হবে।");
        hint.setTextColor(Color.WHITE);
        hint.setTextSize(15f);
        hint.setGravity(Gravity.CENTER);
        hint.setPadding(dp(16), 0, dp(16), 0);
        hint.setAlpha(0f);
        root.addView(hint, new FrameLayout.LayoutParams(-1, ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.TOP));
        final ProgressBar spinner = new ProgressBar(act);
        root.addView(spinner, new FrameLayout.LayoutParams(dp(40), dp(40), Gravity.CENTER));
        TextView close = new TextView(act);
        close.setText("✕");
        close.setTextColor(Color.rgb(170, 175, 185));
        close.setTextSize(20f);
        close.setGravity(Gravity.CENTER);
        close.setFocusable(true);
        close.setOnClickListener(v -> cancelByUser());
        FrameLayout.LayoutParams cl = new FrameLayout.LayoutParams(dp(48), dp(48), Gravity.TOP | Gravity.END);
        cl.topMargin = dp(8); cl.rightMargin = dp(8);
        root.addView(close, cl);
        d.setContentView(root);
        d.setOnCancelListener(x -> cancelByUser());
        d.setOnDismissListener(x -> {
            if (verifyPoll != null) ui.removeCallbacks(verifyPoll);
            verifyPoll = null;
            if (webView == wv && !destroyed) exitCleanCheck(wv);
            if (wv.getParent() instanceof ViewGroup) ((ViewGroup) wv.getParent()).removeView(wv);
            wv.setFocusable(false);
            wv.setFocusableInTouchMode(false);
            if (webView == wv && !destroyed) holder.addView(wv, new FrameLayout.LayoutParams(-1, -1));
            verifyDialog = null;
            verifying = false;
        });
        verifyDialog = d;
        try { d.show(); } catch (Throwable t) { verifyDialog = null; return; }
        wv.requestFocus();

        final long openedAt = System.currentTimeMillis();
        final boolean[] shown = {false};
        final boolean[] fallback = {false};
        final float pad = dp(8);
        verifyPoll = new Runnable() {
            @Override public void run() {
                if (verifyDialog != d || destroyed) return;
                if (challengeKind == 2) try {
                    wv.evaluateJavascript(challengeJs, r -> {
                        String v = unq(r);
                        if (verifyDialog == d && verifying && ("done".equals(v) || ("no".equals(v) && shown[0]))) finishChallenge(false);
                    });
                } catch (Throwable ignored) {}
                if (fallback[0]) { ui.postDelayed(this, 1000); return; }
                try {
                    wv.evaluateJavascript(findBoxJs, raw -> {
                        if (verifyDialog != d) return;
                        String res = unq(raw);
                        if (res.startsWith("ok:")) {
                            String[] p = res.substring(3).split(",");
                            if (p.length == 5) try {
                                float x = Float.parseFloat(p[0]), y = Float.parseFloat(p[1]), w = Float.parseFloat(p[2]), h = Float.parseFloat(p[3]), vw = Float.parseFloat(p[4]);
                                if (vw > 0 && wv.getWidth() > 0) {
                                    float k = wv.getWidth() / vw;
                                    mask.setHole(x * k - pad, y * k - pad, (x + w) * k + pad, (y + h) * k + pad);
                                    float above = mask.hole.top - hint.getHeight() - dp(14);
                                    hint.setTranslationY(above >= dp(56) ? above : mask.hole.bottom + dp(14));
                                    if (!shown[0]) { shown[0] = true; spinner.setVisibility(View.GONE); hint.animate().alpha(1f).setDuration(150).start(); }
                                }
                            } catch (NumberFormatException ignored) {}
                        } else if (shown[0]) {
                            shown[0] = false; mask.clearHole(); hint.setAlpha(0f); spinner.setVisibility(View.VISIBLE);
                        } else if (System.currentTimeMillis() - openedAt > 12000) {
                            // No standard check box: show the whole page so the user can still verify.
                            fallback[0] = true; spinner.setVisibility(View.GONE); mask.setVisibility(View.GONE); hint.setAlpha(0f);
                        }
                    });
                } catch (Throwable ignored) {}
                ui.postDelayed(this, 400);
            }
        };
        ui.postDelayed(verifyPoll, 300);
    }

    private void cancelByUser() {
        boolean wasRunning = acceptLinks && firstReported != session;
        stop();
        if (wasRunning) listener.onFailed();
    }

    private void closeVerifyDialog() {
        try { if (verifyDialog != null) verifyDialog.dismiss(); } catch (Throwable ignored) {}
    }

    /** Dark cover with a see-through, touchable window over the check box. */
    private static final class VerifyMask extends View {
        final RectF hole = new RectF();
        private boolean hasHole = false;
        private final float radius;
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();
        VerifyMask(Context c, float radius) { super(c); this.radius = radius; paint.setColor(Color.rgb(10, 12, 18)); }
        void setHole(float l, float t, float r, float b) {
            if (hasHole && hole.left == l && hole.top == t && hole.right == r && hole.bottom == b) return;
            hole.set(l, t, r, b); hasHole = true; invalidate();
        }
        void clearHole() { if (hasHole) { hasHole = false; invalidate(); } }
        @Override protected void onDraw(Canvas c) {
            path.reset();
            path.setFillType(Path.FillType.EVEN_ODD);
            path.addRect(0f, 0f, getWidth(), getHeight(), Path.Direction.CW);
            if (hasHole) path.addRoundRect(hole, radius, radius, Path.Direction.CW);
            c.drawPath(path, paint);
        }
        @Override public boolean onTouchEvent(MotionEvent e) { return !(hasHole && hole.contains(e.getX(), e.getY())); }
    }

    // ================= links =================

    private void finishCapture(int forSession) {
        if (forSession != session || !acceptLinks || destroyed) return;
        if (verifyDialog != null) { ui.postDelayed(() -> finishCapture(forSession), 4000); return; }
        long left = noLinkDeadline - System.currentTimeMillis();
        if (firstReported != forSession && left > 500) { ui.postDelayed(() -> finishCapture(forSession), left); return; }
        acceptLinks = false;
        if (webView != null) try { webView.stopLoading(); webView.loadUrl("about:blank"); } catch (Throwable ignored) {}
        if (firstReported != forSession) listener.onFailed();
    }

    private void scanPage() {
        final String js = "(function(){try{var out=[],seen={},ref=String(location.href);"
                + "function add(u){if(!u)return;u=String(u);if(seen[u])return;seen[u]=1;if(out.length<300)out.push(u);}"
                + "var m=document.querySelectorAll('video,source,audio');for(var i=0;i<m.length;i++){add(m[i].currentSrc||m[i].src||m[i].getAttribute('src'));}"
                + "try{var r=performance.getEntriesByType('resource');for(var j=r.length-1;j>=0&&j>r.length-400;j--)add(r[j].name);}catch(e){}"
                + "if(window.CaptureBridge)window.CaptureBridge.found(JSON.stringify(out),ref);}catch(e){}})();";
        ui.post(() -> { try { if (webView != null && !cleanCheck) webView.evaluateJavascript(js, null); } catch (Throwable ignored) {} });
    }

    private final class PageScanner {
        @JavascriptInterface public void frame(String json) { handleFrameMessage(json); }
        @JavascriptInterface public void found(String json, String pageUrl) {
            if (!acceptLinks) return;
            int my = session;
            try {
                JSONArray list = new JSONArray(json);
                for (int i = 0; i < list.length(); i++) {
                    String u = list.optString(i);
                    if (isMediaUrl(u)) addCaptured(my, u, pageUrl != null && !pageUrl.isEmpty() ? pageUrl : currentPageUrl, "");
                }
            } catch (Throwable ignored) {}
        }
    }

    private void addCaptured(int fromSession, String url, String referer, String kind) {
        if (fromSession != session) return;
        if (!url.regionMatches(true, 0, "http://", 0, 7) && !url.regionMatches(true, 0, "https://", 0, 8)) return;
        String lower = url.toLowerCase(Locale.ROOT);
        String path = lower;
        int h = path.indexOf('#'); if (h >= 0) path = path.substring(0, h);
        int q = path.indexOf('?'); if (q >= 0) path = path.substring(0, q);
        boolean isManifest = "m3u8".equals(kind) || "mpd".equals(kind) || path.endsWith(".m3u8") || path.endsWith(".mpd")
                || lower.contains(".m3u8?") || lower.contains(".mpd?");
        if (path.endsWith(".m4s") && hasManifest) return;
        if (isManifest) hasManifest = true;
        synchronized (lock) {
            if (fromSession != session || captured.containsKey(url) || captured.size() >= 150) return;
            captured.put(url, referer);
        }
        boolean playable = isManifest || "video".equals(kind) || PLAYABLE_PATH.matcher(path).find();
        if (!playable) return;
        final String ref = referer;
        ui.post(() -> {
            if (fromSession != session || firstReported == fromSession) return;
            firstReported = fromSession;
            // Keep the muted page open a little longer (some streams need the page alive), then blank it.
            ui.postDelayed(() -> {
                if (fromSession != session) return;
                acceptLinks = false;
                if (webView != null && !verifying) try { webView.stopLoading(); webView.loadUrl("about:blank"); } catch (Throwable ignored) {}
            }, KEEP_OPEN_MS);
            closeVerifyDialog();
            listener.onFound(url, playHeaders(url, ref));
        });
    }

    /** Headers the player sends: same browser identity, the page as Referer/Origin and the page's cookies. */
    private Map<String, String> playHeaders(String url, String referer) {
        Map<String, String> h = new LinkedHashMap<>();
        if (userAgent != null && !userAgent.isEmpty()) h.put("User-Agent", userAgent);
        if (referer != null && referer.startsWith("http")) {
            h.put("Referer", referer);
            Uri r = Uri.parse(referer);
            if (r.getScheme() != null && r.getHost() != null) {
                String origin = r.getScheme() + "://" + r.getHost() + (r.getPort() > 0 ? ":" + r.getPort() : "");
                Uri u = Uri.parse(url);
                if (u.getHost() != null && !u.getHost().equalsIgnoreCase(r.getHost())) h.put("Origin", origin);
            }
        }
        try {
            String c = CookieManager.getInstance().getCookie(url);
            if (c != null && !c.trim().isEmpty()) h.put("Cookie", c.trim());
        } catch (Throwable ignored) {}
        return h;
    }

    private static String baseDomain(String host) {
        String h = host == null ? "" : host.toLowerCase(Locale.ROOT);
        while (h.startsWith(".")) h = h.substring(1);
        while (h.endsWith(".")) h = h.substring(0, h.length() - 1);
        if (h.isEmpty() || h.matches("[0-9.]+") || h.contains(":")) return h;
        String[] p = h.split("\\.");
        if (p.length <= 2) return h;
        String second = p[p.length - 2];
        boolean shortSecond = Arrays.asList("com", "net", "org", "co", "gov", "edu", "ac", "info", "biz").contains(second);
        int take = (shortSecond && p[p.length - 1].length() == 2) ? 3 : 2;
        StringBuilder sb = new StringBuilder();
        for (int i = p.length - take; i < p.length; i++) { if (sb.length() > 0) sb.append('.'); sb.append(p[i]); }
        return sb.toString();
    }
}
