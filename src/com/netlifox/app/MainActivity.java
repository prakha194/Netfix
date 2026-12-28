package com.netlifox.app;

import android.app.Activity;
import android.app.AlertDialog;
import android.app.DownloadManager;
import android.app.PendingIntent;
import android.app.ProgressDialog;
import android.content.ActivityNotFoundException;
import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.SharedPreferences;
import android.content.Context;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageInstaller;
import android.content.res.Configuration;
import android.media.AudioManager;
import android.provider.Settings;
import android.graphics.Bitmap;
import android.net.ConnectivityManager;
import android.net.NetworkInfo;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Environment;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.animation.OvershootInterpolator;
import android.webkit.CookieManager;
import android.webkit.JavascriptInterface;
import android.webkit.DownloadListener;
import android.webkit.URLUtil;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebResourceResponse;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.BufferedReader;
import java.util.HashMap;
import java.util.Map;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.net.HttpURLConnection;
import java.net.URL;

import org.json.JSONArray;
import org.json.JSONObject;
import android.widget.Toast;

public class MainActivity extends Activity {

    private static final int REQ_FILE = 1001;

    /** Shared fix scripts, loaded from assets/www. */
    private String shellFixJs;
    private String profilesJs;

    private WebView web;
    private ProgressBar bar;
    private View errorView;
    private ValueCallback<Uri[]> pendingFileCallback;
    private View customView;
    private WebChromeClient.CustomViewCallback customCallback;

    /* brightness / volume swipe gestures, active only while a player is open */
    private boolean playerActive = false;
    private boolean gestureActive = false;
    private int gestureSide = 0;              // 1 = brightness, 2 = volume
    private float downX, downY, gestureStartValue;
    private ImageView lockBtn;
    private boolean orientationLocked = false;

    /* ---------------- update checker ---------------- */
    private static final String UPDATE_API =
            "https://api.github.com/repos/prakha194/Netfix/releases/latest";
    private static final String UPDATE_PREFS = "netfix_update";
    private boolean updateBusy = false;
    private ProgressDialog updateProgress;

    private View hud;
    private TextView hudLabel;
    private TextView hudPct;
    private View hudFill;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_main);

        web = (WebView) findViewById(R.id.web);
        bar = (ProgressBar) findViewById(R.id.bar);
        errorView = findViewById(R.id.error);
        lockBtn = (ImageView) findViewById(R.id.lock);
        if (lockBtn != null) {
            lockBtn.setOnClickListener(new View.OnClickListener() {
                public void onClick(View v) { toggleLock(); }
            });
        }
        hud = findViewById(R.id.hud);
        hudLabel = (TextView) findViewById(R.id.hud_label);
        hudPct = (TextView) findViewById(R.id.hud_pct);
        hudFill = findViewById(R.id.hud_fill);

        setupWebView();
        web.addJavascriptInterface(new NativeBridge(), "NLNative");
        shellFixJs = readAsset("www/shellfix.js");
        profilesJs = readAsset("www/profiles.js");
        setupShell();
        maybeAutoCheckUpdate();

        if (state != null) {
            web.restoreState(state);
        } else {
            loadHome();
        }
    }

    /* ------------------------------------------------------------------ */
    /* WebView                                                             */
    /* ------------------------------------------------------------------ */

    private void setupWebView() {
        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);
        s.setDatabaseEnabled(true);
        s.setLoadWithOverviewMode(true);
        s.setUseWideViewPort(true);
        s.setSupportZoom(false);
        s.setBuiltInZoomControls(false);
        s.setDisplayZoomControls(false);
        s.setMediaPlaybackRequiresUserGesture(false);
        s.setMixedContentMode(WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE);
        s.setAllowFileAccess(true);
        s.setAllowContentAccess(true);
        s.setAllowFileAccessFromFileURLs(true);
        s.setAllowUniversalAccessFromFileURLs(true);
        s.setCacheMode(WebSettings.LOAD_DEFAULT);
        s.setJavaScriptCanOpenWindowsAutomatically(true);
        s.setSupportMultipleWindows(false);
        // A plain Chrome UA: YouTube's embed player refuses to play inside a
        // WebView UA (the "; wv" marker), which is why trailers stayed blank.
        s.setUserAgentString("Mozilla/5.0 (Linux; Android 13; Pixel 7) AppleWebKit/537.36 "
                + "(KHTML, like Gecko) Chrome/122.0.0.0 Mobile Safari/537.36 " + Config.UA_SUFFIX);

        web.setBackgroundColor(0xFF000000);
        web.setOverScrollMode(View.OVER_SCROLL_NEVER);

        CookieManager cm = CookieManager.getInstance();
        cm.setAcceptCookie(true);
        cm.setAcceptThirdPartyCookies(web, true);

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView v, WebResourceRequest req) {
                return handleUrl(req.getUrl());
            }

            @Override
            @SuppressWarnings("deprecation")
            public boolean shouldOverrideUrlLoading(WebView v, String url) {
                return handleUrl(Uri.parse(url));
            }

            @Override
            public WebResourceResponse shouldInterceptRequest(WebView v, WebResourceRequest req) {
                Uri u = req.getUrl();
                if (isBlocked(u)) {
                    return new WebResourceResponse("text/plain", "utf-8",
                            new ByteArrayInputStream(new byte[0]));
                }
                if (Config.ENABLE_DISK_CACHE
                        && "GET".equalsIgnoreCase(req.getMethod())
                        && isCacheableAsset(u)) {
                    WebResourceResponse cached = cachedAsset(u);
                    if (cached != null) return cached;
                    WebResourceResponse fetched = fetchAndCache(u);
                    if (fetched != null) return fetched;
                }
                return null;
            }

            @Override
            public void onPageStarted(WebView v, String url, Bitmap favicon) {
                bar.setVisibility(View.VISIBLE);
            }

            @Override
            public void onPageFinished(WebView v, String url) {
                bar.setVisibility(View.GONE);
                if (web != null) {
                    String vq = JSONObject.quote(installedVersion());
                    web.evaluateJavascript("window.__nlSetVersion ? window.__nlSetVersion(" + vq
                            + ") : (window.__nlAppVersion = " + vq + ");", null);
                }
                if (url != null && url.contains("netout.pages.dev")) {
                    if (shellFixJs != null && shellFixJs.length() > 0) {
                        v.evaluateJavascript(shellFixJs, null);
                    }
                    if (profilesJs != null && profilesJs.length() > 0) {
                        v.evaluateJavascript(profilesJs, null);
                    }
                }
            }

            @Override
            public void onReceivedError(WebView v, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) {
                    bar.setVisibility(View.GONE);
                        showError();
                }
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onProgressChanged(WebView v, int p) {
                bar.setProgress(p);
                bar.setVisibility(p >= 100 ? View.GONE : View.VISIBLE);
            }

            @Override
            public void onShowCustomView(View view, CustomViewCallback cb) {
                if (customView != null) { cb.onCustomViewHidden(); return; }
                customView = view;
                customCallback = cb;
                FrameLayout root = (FrameLayout) findViewById(R.id.root);
                root.addView(view, new FrameLayout.LayoutParams(
                        FrameLayout.LayoutParams.MATCH_PARENT,
                        FrameLayout.LayoutParams.MATCH_PARENT));
                root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_FULLSCREEN
                        | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                        | View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY);
                if (hud != null) hud.bringToFront();
                setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
                getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
            }

            @Override
            public void onHideCustomView() {
                hideCustomView();
            }

            @Override
            public boolean onShowFileChooser(WebView v, ValueCallback<Uri[]> cb,
                                             FileChooserParams params) {
                if (pendingFileCallback != null) {
                    pendingFileCallback.onReceiveValue(null);
                }
                pendingFileCallback = cb;
                try {
                    startActivityForResult(params.createIntent(), REQ_FILE);
                } catch (ActivityNotFoundException e) {
                    pendingFileCallback = null;
                    toast("No file manager found");
                    return false;
                }
                return true;
            }
        });

        web.setDownloadListener(new DownloadListener() {
            @Override
            public void onDownloadStart(String url, String ua, String cd, String mime, long len) {
                startDownload(url, ua, cd, mime);
            }
        });
    }

    private boolean handleUrl(Uri u) {
        if (u == null) return false;
        if (isBlocked(u)) return true;   // ad / popunder: swallow it

        String scheme = u.getScheme() == null ? "" : u.getScheme().toLowerCase();

        if (scheme.equals("http") || scheme.equals("https")) {
            if (isInternal(u)) return false;              // keep it in the app
            if (isExternalAllowed(u)) openExternal(u);    // a known, wanted link
            return true;                                  // anything else: ignored
        }
        if (scheme.equals("intent")) {
            openIntentUrl(u.toString());
            return true;
        }
        openExternal(u);                       // tel:, mailto:, upi:, tg:, whatsapp:, market:
        return true;
    }

    private boolean isExternalAllowed(Uri u) {
        String host = u == null ? null : u.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        for (String d : Config.EXTERNAL_ALLOW_HOSTS) {
            String b = d.toLowerCase();
            if (host.equals(b) || host.endsWith("." + b)) return true;
        }
        return false;
    }

    private String readAsset(String path) {
        try {
            java.io.InputStream in = getAssets().open(path);
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            return new String(out.toByteArray(), "UTF-8");
        } catch (Exception e) {
            return null;
        }
    }

    private boolean isBlocked(Uri u) {
        String host = u == null ? null : u.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        for (String d : Config.BLOCKED_HOSTS) {
            String b = d.toLowerCase();
            if (host.equals(b) || host.endsWith("." + b)) return true;
        }
        return false;
    }

    private boolean isInternal(Uri u) {
        String host = u.getHost();
        if (host == null) return false;
        host = host.toLowerCase();
        for (String d : Config.INTERNAL_HOSTS) {
            String base = d.toLowerCase();
            if (host.equals(base) || host.endsWith("." + base)) return true;
        }
        return false;
    }

    private void openExternal(Uri u) {
        try {
            Intent i = new Intent(Intent.ACTION_VIEW, u);
            i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
            startActivity(i);
        } catch (ActivityNotFoundException e) {
            toast("No app on this phone can open that link");
        }
    }

    private void openIntentUrl(String url) {
        try {
            Intent i = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
            startActivity(i);
        } catch (Exception e) {
            try {
                Intent p = Intent.parseUri(url, Intent.URI_INTENT_SCHEME);
                String fb = p.getStringExtra("browser_fallback_url");
                if (fb != null) {
                    openExternal(Uri.parse(fb));
                    return;
                }
                String pkg = p.getPackage();
                if (pkg != null) {
                    startActivity(new Intent(Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=" + pkg)));
                    return;
                }
                toast("That app is not installed");
            } catch (Exception e2) {
                toast("That app is not installed");
            }
        }
    }

    private void startDownload(String url, String ua, String cd, String mime) {
        if (!URLUtil.isNetworkUrl(url)) return;
        String name = URLUtil.guessFileName(url, cd, mime);
        try {
            DownloadManager.Request r = new DownloadManager.Request(Uri.parse(url));
            r.setMimeType(mime);
            r.addRequestHeader("User-Agent", ua);
            String cookie = CookieManager.getInstance().getCookie(url);
            if (cookie != null) r.addRequestHeader("Cookie", cookie);
            r.setTitle(name);
            r.setDescription("Downloading…");
            r.setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED);
            r.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, name);
            DownloadManager dm = (DownloadManager) getSystemService(Context.DOWNLOAD_SERVICE);
            dm.enqueue(r);
            toast("Download started");
        } catch (Exception e) {
            toast("Download failed");
        }
    }


    /* ------------------------------------------------------------------ */
    /* Disk cache for static assets: images, css, js, fonts.              */
    /* Video and API calls are never cached here - they need range        */
    /* requests and fresh data.                                           */
    /* ------------------------------------------------------------------ */

    private static final long ASSET_MAX_BYTES = 3L * 1024 * 1024;
    private static final long CACHE_MAX_BYTES = 60L * 1024 * 1024;

    private boolean isCacheableAsset(Uri u) {
        if (u == null) return false;
        String p = u.getPath();
        if (p == null) return false;
        p = p.toLowerCase();
        return p.endsWith(".jpg") || p.endsWith(".jpeg") || p.endsWith(".png")
                || p.endsWith(".webp") || p.endsWith(".gif") || p.endsWith(".svg")
                || p.endsWith(".css") || p.endsWith(".js")
                || p.endsWith(".woff") || p.endsWith(".woff2") || p.endsWith(".ttf");
    }

    private String mimeFor(Uri u) {
        String p = u.getPath() == null ? "" : u.getPath().toLowerCase();
        if (p.endsWith(".png")) return "image/png";
        if (p.endsWith(".jpg") || p.endsWith(".jpeg")) return "image/jpeg";
        if (p.endsWith(".webp")) return "image/webp";
        if (p.endsWith(".gif")) return "image/gif";
        if (p.endsWith(".svg")) return "image/svg+xml";
        if (p.endsWith(".css")) return "text/css";
        if (p.endsWith(".js")) return "application/javascript";
        if (p.endsWith(".woff")) return "font/woff";
        if (p.endsWith(".woff2")) return "font/woff2";
        if (p.endsWith(".ttf")) return "font/ttf";
        return "application/octet-stream";
    }

    private File assetCacheFile(Uri u) {
        File dir = new File(getCacheDir(), "assets");
        if (!dir.exists()) dir.mkdirs();
        return new File(dir, Integer.toHexString(u.toString().hashCode()) + ".bin");
    }

    private WebResourceResponse cachedAsset(Uri u) {
        try {
            File f = assetCacheFile(u);
            if (!f.exists()) return null;
            if (System.currentTimeMillis() - f.lastModified() > Config.ASSET_TTL_MS) return null;
            WebResourceResponse r = new WebResourceResponse(mimeFor(u), null, new FileInputStream(f));
            Map<String, String> h = new HashMap<String, String>();
            h.put("Cache-Control", "public, max-age=604800");
            r.setResponseHeaders(h);
            return r;
        } catch (Exception e) {
            return null;
        }
    }

    private WebResourceResponse fetchAndCache(Uri u) {
        HttpURLConnection c = null;
        try {
            c = (HttpURLConnection) new URL(u.toString()).openConnection();
            c.setConnectTimeout(8000);
            c.setReadTimeout(15000);
            c.setInstanceFollowRedirects(true);
            c.setRequestProperty("User-Agent", Config.UA_SUFFIX);
            if (c.getResponseCode() != 200) return null;
            java.io.ByteArrayOutputStream out = new java.io.ByteArrayOutputStream();
            java.io.InputStream in = c.getInputStream();
            byte[] buf = new byte[8192];
            int n, total = 0;
            while ((n = in.read(buf)) > 0) {
                total += n;
                if (total > ASSET_MAX_BYTES) { in.close(); return null; }
                out.write(buf, 0, n);
            }
            in.close();
            byte[] data = out.toByteArray();
            if (data.length == 0) return null;
            try {
                FileOutputStream fo = new FileOutputStream(assetCacheFile(u));
                fo.write(data);
                fo.close();
                trimCache();
            } catch (Exception e) { }
            WebResourceResponse r = new WebResourceResponse(mimeFor(u), null,
                    new ByteArrayInputStream(data));
            Map<String, String> h = new HashMap<String, String>();
            h.put("Cache-Control", "public, max-age=604800");
            r.setResponseHeaders(h);
            return r;
        } catch (Exception e) {
            return null;
        } finally {
            if (c != null) c.disconnect();
        }
    }

    private void trimCache() {
        try {
            File dir = new File(getCacheDir(), "assets");
            File[] files = dir.listFiles();
            if (files == null) return;
            long total = 0;
            for (File f : files) total += f.length();
            if (total <= CACHE_MAX_BYTES) return;
            java.util.Arrays.sort(files, new java.util.Comparator<File>() {
                public int compare(File a, File b) {
                    return Long.compare(a.lastModified(), b.lastModified());
                }
            });
            for (File f : files) {
                if (total <= CACHE_MAX_BYTES) break;
                total -= f.length();
                f.delete();
            }
        } catch (Exception e) { }
    }

    /* ------------------------------------------------------------------ */
    /* Native feed fetch: the notification feed is fetched by Java, so the  */
    /* page's file:// origin never has to pass a CORS check. The body is    */
    /* cached on disk and served again when the phone is offline.          */
    /* ------------------------------------------------------------------ */

    private static final String[] BRIDGE_HOSTS = {
            "raw.githubusercontent.com/", "workers.dev/", "hls.lol/",
            "ipapi.co/", "themoviedb.org/", "cinewave.qzz.io/"
    };

    private boolean bridgeAllowed(String url) {
        if (url == null) return false;
        String u = url.toLowerCase();
        if (!u.startsWith("https://")) return false;
        for (String h : BRIDGE_HOSTS) {
            if (u.contains(h)) return true;
        }
        return false;
    }

    private class NativeBridge {

        @JavascriptInterface
        public void share(final String text) {
            runOnUiThread(new Runnable() {
                public void run() {
                    Intent i = new Intent(Intent.ACTION_SEND);
                    i.setType("text/plain");
                    i.putExtra(Intent.EXTRA_TEXT, text == null ? "" : text);
                    startActivity(Intent.createChooser(i, "Share via"));
                }
            });
        }

        @JavascriptInterface
        public void checkForUpdate() {
            runOnUiThread(new Runnable() {
                public void run() { MainActivity.this.checkForUpdate(true); }
            });
        }

        @JavascriptInterface
        public void setPlayerActive(final boolean active) {
            playerActive = active;
            runOnUiThread(new Runnable() {
                public void run() {
                    if (!active && !orientationLocked) {
                        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
                    }
                    updateLockVisibility();
                }
            });
        }

        @JavascriptInterface
        public void fetchJson(final String url, final String callback) {
            if (url == null || callback == null) return;
            if (!bridgeAllowed(url)) {
                reply(callback, null);
                return;
            }
            new Thread(new Runnable() {
                public void run() {
                    String body = null;
                    try {
                        HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
                        c.setConnectTimeout(12000);
                        c.setReadTimeout(12000);
                        c.setRequestProperty("User-Agent", Config.UA_SUFFIX);
                        int code = c.getResponseCode();
                        if (code >= 200 && code < 300) {
                            BufferedReader r = new BufferedReader(
                                    new InputStreamReader(c.getInputStream(), "UTF-8"));
                            StringBuilder sb = new StringBuilder();
                            String line;
                            while ((line = r.readLine()) != null) sb.append(line);
                            r.close();
                            body = sb.toString();
                        }
                        c.disconnect();
                    } catch (Exception e) {
                        body = null;
                    }
                    if (body != null && body.length() > 2) {
                        writeFeedCache(url, body);
                    } else {
                        body = readFeedCache(url);
                    }
                    reply(callback, body);
                }
            }).start();
        }

        private void reply(final String callback, final String body) {
            runOnUiThread(new Runnable() {
                public void run() {
                    if (web == null) return;
                    String js = "window." + callback + " && window." + callback + "("
                            + JSONObject.quote(body == null ? "" : body) + ");";
                    web.evaluateJavascript(js, null);
                }
            });
        }
    }

    private File feedCacheFile(String url) {
        return new File(getCacheDir(), "feed_" + Integer.toHexString(url.hashCode()) + ".json");
    }

    private void writeFeedCache(String url, String body) {
        try {
            FileOutputStream out = new FileOutputStream(feedCacheFile(url));
            out.write(body.getBytes("UTF-8"));
            out.close();
        } catch (Exception e) { }
    }

    private String readFeedCache(String url) {
        try {
            File f = feedCacheFile(url);
            if (!f.exists()) return null;
            FileInputStream in = new FileInputStream(f);
            byte[] buf = new byte[(int) f.length()];
            int n = in.read(buf);
            in.close();
            return n > 0 ? new String(buf, 0, n, "UTF-8") : null;
        } catch (Exception e) {
            return null;
        }
    }

    /* ------------------------------------------------------------------ */
    /* Native shell                                                        */
    /* ------------------------------------------------------------------ */

    private void setupShell() {
        findViewById(R.id.error_retry).setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                if (isOnline()) {
                    hideError();
                    loadHome();
                } else {
                    toast("Still offline");
                }
            }
        });
    }

    private void showMore() {
        final String[] items = {
                "Open in browser",
                "Copy link",
                "Clear cache",
                "About"
        };
        new AlertDialog.Builder(this)
                .setTitle(R.string.app_name)
                .setItems(items, new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int which) {
                        String url = web.getUrl() != null ? web.getUrl() : Config.HOME_URL;
                        if (which == 0) {
                            openExternal(Uri.parse(url));
                        } else if (which == 1) {
                            ClipboardManager cb = (ClipboardManager)
                                    getSystemService(Context.CLIPBOARD_SERVICE);
                            cb.setPrimaryClip(ClipData.newPlainText("link", url));
                            toast("Link copied");
                        } else if (which == 2) {
                            web.clearCache(true);
                            CookieManager.getInstance().removeAllCookies(null);
                            CookieManager.getInstance().flush();
                            toast("Cache cleared");
                        } else {
                            new AlertDialog.Builder(MainActivity.this)
                                    .setTitle("About")
                                    .setMessage(getString(R.string.app_name) + " 1.0\n\nA lightweight app shell around "
                                            + Config.HOME_URL)
                                    .setPositiveButton("OK", null)
                                    .show();
                        }
                    }
                })
                .show();
    }

    private void loadHome() {
        String start = startUrl();
        if (!start.startsWith("file:") && !isOnline()) {
            showError();
            return;
        }
        web.loadUrl(start);
    }

    /** Bundled copy of the site if present, otherwise the live URL. */
    private String startUrl() {
        if (Config.USE_LOCAL_SHELL && assetExists("www/index.html")) {
            return "file:///android_asset/www/index.html";
        }
        return Config.HOME_URL;
    }

    private boolean assetExists(String path) {
        try {
            getAssets().open(path).close();
            return true;
        } catch (Exception e) {
            return false;
        }
    }

    private void hideCustomView() {
        if (customView == null) return;
        FrameLayout root = (FrameLayout) findViewById(R.id.root);
        root.removeView(customView);
        root.setSystemUiVisibility(View.SYSTEM_UI_FLAG_VISIBLE);
        if (!orientationLocked) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
        customView = null;
        setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        getWindow().clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        if (customCallback != null) customCallback.onCustomViewHidden();
        customCallback = null;
    }

    private void showError() {
        errorView.setVisibility(View.VISIBLE);
    }

    private void hideError() {
        errorView.setVisibility(View.GONE);
    }

    private boolean isOnline() {
        try {
            ConnectivityManager cm = (ConnectivityManager)
                    getSystemService(Context.CONNECTIVITY_SERVICE);
            NetworkInfo ni = cm.getActiveNetworkInfo();
            return ni != null && ni.isConnected();
        } catch (Exception e) {
            return true;
        }
    }

    private void toast(String msg) {
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show();
    }


    /* ------------------------------------------------------------------ */
    /* Brightness (left half) and volume (right half) by vertical swipe,   */
    /* only while the site's player is on screen. The tap that opens the   */
    /* player still reaches the page - only a long vertical drag is taken. */
    /* ------------------------------------------------------------------ */

    private float dp(float v) {
        return v * getResources().getDisplayMetrics().density;
    }

    private float currentBrightness() {
        float b = getWindow().getAttributes().screenBrightness;
        if (b >= 0f) return b;
        try {
            int sys = Settings.System.getInt(getContentResolver(), Settings.System.SCREEN_BRIGHTNESS);
            return Math.max(0.05f, Math.min(1f, sys / 255f));
        } catch (Exception e) {
            return 0.5f;
        }
    }

    private void setBrightness(float v) {
        WindowManager.LayoutParams lp = getWindow().getAttributes();
        lp.screenBrightness = Math.max(0.05f, Math.min(1f, v));
        getWindow().setAttributes(lp);
    }

    private AudioManager audio() {
        return (AudioManager) getSystemService(Context.AUDIO_SERVICE);
    }

    private float volumeFraction() {
        try {
            AudioManager am = audio();
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            return max <= 0 ? 0.5f : am.getStreamVolume(AudioManager.STREAM_MUSIC) / (float) max;
        } catch (Exception e) {
            return 0.5f;
        }
    }

    private void setVolume(float v) {
        try {
            AudioManager am = audio();
            int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
            am.setStreamVolume(AudioManager.STREAM_MUSIC,
                    Math.round(Math.max(0f, Math.min(1f, v)) * max), 0);
        } catch (Exception e) { }
    }

    private void showHud(int side, float value) {
        if (hud == null) return;
        FrameLayout.LayoutParams lp = (FrameLayout.LayoutParams) hud.getLayoutParams();
        int m = (int) dp(18);
        lp.gravity = (side == 1)
                ? (Gravity.CENTER_VERTICAL | Gravity.START)
                : (Gravity.CENTER_VERTICAL | Gravity.END);
        lp.leftMargin = m;
        lp.rightMargin = m;
        hud.setLayoutParams(lp);
        hudLabel.setText(side == 1 ? "Brightness" : "Volume");
        hud.bringToFront();
        hud.setVisibility(View.VISIBLE);
        updateHud(side, value);
    }

    private void updateHud(int side, float value) {
        if (hudFill == null) return;
        int pct = Math.round(value * 100);
        int h = (int) (dp(170) * Math.max(0f, Math.min(1f, value)));
        ViewGroup.LayoutParams lp = hudFill.getLayoutParams();
        lp.height = h;
        hudFill.setLayoutParams(lp);
        if (hudPct != null) hudPct.setText(pct + "%");
    }

    @Override
    public void onConfigurationChanged(Configuration newConfig) {
        super.onConfigurationChanged(newConfig);
        if (newConfig.orientation == Configuration.ORIENTATION_LANDSCAPE
                && playerActive && !orientationLocked) {
            /* stay landscape - SENSOR_LANDSCAPE still flips between the two
               landscape sides, but refuses portrait */
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
        }
        if (newConfig.orientation != Configuration.ORIENTATION_LANDSCAPE) {
            gestureActive = false;
            hideHud();
        }
        updateLockVisibility();
    }

    private void hideHud() {
        if (hud != null) hud.setVisibility(View.GONE);
    }


    /* ------------------------------------------------------------------ */
    /* Orientation lock: freezes rotation and swallows every touch except  */
    /* the lock button itself.                                             */
    /* ------------------------------------------------------------------ */

    private void updateLockVisibility() {
        if (lockBtn == null) return;
        boolean show = playerActive && isLandscape();
        lockBtn.setVisibility(show ? View.VISIBLE : View.GONE);
        if (!show && orientationLocked) {
            orientationLocked = false;
            lockBtn.setImageResource(R.drawable.ic_lock_open);
            lockBtn.setAlpha(1f);
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
        }
        if (show) lockBtn.bringToFront();
    }

    private void toggleLock() {
        orientationLocked = !orientationLocked;
        if (lockBtn == null) return;
        if (orientationLocked) {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LOCKED);
            lockBtn.setImageResource(R.drawable.ic_lock);
            lockBtn.setAlpha(0.6f);
            hideHud();
        } else {
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR);
            lockBtn.setImageResource(R.drawable.ic_lock_open);
            lockBtn.setAlpha(1f);
        }
    }

    private boolean hitsLock(MotionEvent ev) {
        if (lockBtn == null || lockBtn.getVisibility() != View.VISIBLE) return false;
        int[] pos = new int[2];
        lockBtn.getLocationOnScreen(pos);
        float x = ev.getRawX(), y = ev.getRawY();
        int pad = (int) dp(8);
        return x >= pos[0] - pad && x <= pos[0] + lockBtn.getWidth() + pad
                && y >= pos[1] - pad && y <= pos[1] + lockBtn.getHeight() + pad;
    }

    private boolean isLandscape() {
        return getResources().getConfiguration().orientation
                == Configuration.ORIENTATION_LANDSCAPE;
    }

    @Override
    public boolean dispatchTouchEvent(MotionEvent ev) {
        updateLockVisibility();

        if (orientationLocked) {
            if (hitsLock(ev)) return super.dispatchTouchEvent(ev);
            return true;                    /* everything else is dead */
        }

        if (!playerActive || !isLandscape()) {
            if (gestureActive) { gestureActive = false; hideHud(); }
            return super.dispatchTouchEvent(ev);
        }

        switch (ev.getActionMasked()) {
            case MotionEvent.ACTION_DOWN:
                downX = ev.getX();
                downY = ev.getY();
                gestureActive = false;
                gestureSide = 0;
                break;

            case MotionEvent.ACTION_MOVE:
                float dy = ev.getY() - downY;
                float dx = ev.getX() - downX;
                if (!gestureActive) {
                    if (Math.abs(dy) > dp(48) && Math.abs(dy) > Math.abs(dx) * 1.6f) {
                        gestureActive = true;
                        int w = getWindow().getDecorView().getWidth();
                        gestureSide = downX < w / 2f ? 1 : 2;
                        gestureStartValue = gestureSide == 1 ? currentBrightness() : volumeFraction();
                        showHud(gestureSide, gestureStartValue);
                    }
                }
                if (gestureActive) {
                    float v = gestureStartValue + (downY - ev.getY()) / dp(320f);
                    v = Math.max(0f, Math.min(1f, v));
                    if (gestureSide == 1) setBrightness(v); else setVolume(v);
                    updateHud(gestureSide, v);
                    return true;
                }
                break;

            case MotionEvent.ACTION_UP:
            case MotionEvent.ACTION_CANCEL:
                if (gestureActive) {
                    gestureActive = false;
                    hideHud();
                    return true;
                }
                break;
        }
        return super.dispatchTouchEvent(ev);
    }


    /* ------------------------------------------------------------------ */
    /* Update checker: compares the installed versionName with the latest  */
    /* GitHub release (tag_name), downloads the APK and installs it.       */
    /* ------------------------------------------------------------------ */

    private String installedVersion() {
        try {
            PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
            return pi.versionName == null ? "0" : pi.versionName;
        } catch (Exception e) {
            return "0";
        }
    }

    private static int[] verParts(String v) {
        int[] out = new int[3];
        if (v == null) return out;
        String[] p = v.replaceAll("[^0-9.]", "").split("\\.");
        for (int i = 0; i < 3 && i < p.length; i++) {
            try { out[i] = Integer.parseInt(p[i]); } catch (Exception e) { }
        }
        return out;
    }

    private static boolean isNewer(String latest, String current) {
        int[] a = verParts(latest), b = verParts(current);
        for (int i = 0; i < 3; i++) {
            if (a[i] != b[i]) return a[i] > b[i];
        }
        return false;
    }

    private void maybeAutoCheckUpdate() {
        long last = getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE).getLong("last_check", 0L);
        if (System.currentTimeMillis() - last > 24L * 60 * 60 * 1000) {
            checkForUpdate(false);
        }
    }

    private void checkForUpdate(final boolean manual) {
        if (updateBusy) return;
        updateBusy = true;
        new Thread(new Runnable() {
            public void run() {
                String body = null;
                try {
                    HttpURLConnection c = (HttpURLConnection) new URL(UPDATE_API).openConnection();
                    c.setConnectTimeout(12000);
                    c.setReadTimeout(12000);
                    c.setRequestProperty("User-Agent", Config.UA_SUFFIX);
                    c.setRequestProperty("Accept", "application/vnd.github+json");
                    if (c.getResponseCode() == 200) {
                        BufferedReader r = new BufferedReader(
                                new InputStreamReader(c.getInputStream(), "UTF-8"));
                        StringBuilder sb = new StringBuilder();
                        String line;
                        while ((line = r.readLine()) != null) sb.append(line);
                        r.close();
                        body = sb.toString();
                    }
                    c.disconnect();
                } catch (Exception e) {
                    body = null;
                }

                String ver = null, apk = null;
                if (body != null) {
                    try {
                        JSONObject o = new JSONObject(body);
                        ver = o.optString("tag_name", "").replaceFirst("^[vV]", "");
                        JSONArray arr = o.optJSONArray("assets");
                        if (arr != null) {
                            for (int i = 0; i < arr.length(); i++) {
                                JSONObject a = arr.getJSONObject(i);
                                String n = a.optString("name", "");
                                if (n.toLowerCase().endsWith(".apk")) {
                                    apk = a.optString("browser_download_url", "");
                                    break;
                                }
                            }
                        }
                        if (ver != null && ver.length() == 0) ver = null;
                    } catch (Exception e) {
                        ver = null;
                    }
                }

                final String fVer = ver, fApk = apk;
                final boolean newer = ver != null && isNewer(ver, installedVersion());
                final String time = new java.text.SimpleDateFormat("d MMM, h:mm a",
                        java.util.Locale.getDefault()).format(new java.util.Date());

                runOnUiThread(new Runnable() {
                    public void run() {
                        updateBusy = false;
                        getSharedPreferences(UPDATE_PREFS, MODE_PRIVATE)
                                .edit().putLong("last_check", System.currentTimeMillis()).apply();
                        if (fVer == null) {
                            notifyUpdateJs("error", "", "");
                            return;
                        }
                        if (newer) {
                            notifyUpdateJs("update", fVer, time);
                            showUpdateDialog(fVer, fApk);
                        } else {
                            notifyUpdateJs("latest", fVer, time);
                        }
                    }
                });
            }
        }).start();
    }

    private void notifyUpdateJs(String status, String version, String time) {
        if (web == null) return;
        String js = "window.nlUpdateChecked && window.nlUpdateChecked("
                + JSONObject.quote(status) + "," + JSONObject.quote(version)
                + "," + JSONObject.quote(time) + ");";
        web.evaluateJavascript(js, null);
    }

    private void showUpdateDialog(final String version, final String apkUrl) {
        if (isFinishing() || apkUrl == null || apkUrl.length() == 0) return;
        new AlertDialog.Builder(this)
                .setTitle("Update available")
                .setMessage("Netfix " + version + " is available. Download and install now?")
                .setPositiveButton("Update", new DialogInterface.OnClickListener() {
                    public void onClick(DialogInterface d, int w) { startUpdateDownload(apkUrl, version); }
                })
                .setNegativeButton("Later", null)
                .show();
    }

    private void startUpdateDownload(final String url, final String version) {
        final ProgressDialog pd = new ProgressDialog(this);
        pd.setMessage("Downloading Netfix " + version + "…");
        pd.setProgressStyle(ProgressDialog.STYLE_HORIZONTAL);
        pd.setMax(100);
        pd.setCancelable(false);
        pd.show();
        updateProgress = pd;

        new Thread(new Runnable() {
            public void run() {
                File out = new File(getFilesDir(), "update.apk");
                boolean ok = false;
                try {
                    String current = url;
                    HttpURLConnection c = null;
                    for (int hop = 0; hop < 6; hop++) {
                        c = (HttpURLConnection) new URL(current).openConnection();
                        c.setConnectTimeout(15000);
                        c.setReadTimeout(30000);
                        c.setRequestProperty("User-Agent", Config.UA_SUFFIX);
                        c.setInstanceFollowRedirects(false);
                        int code = c.getResponseCode();
                        if (code == 301 || code == 302 || code == 303 || code == 307 || code == 308) {
                            String loc = c.getHeaderField("Location");
                            c.disconnect();
                            if (loc == null) break;
                            current = loc;
                            continue;
                        }
                        break;
                    }
                    if (c != null && c.getResponseCode() == 200) {
                        long total = c.getContentLengthLong();
                        java.io.InputStream in = c.getInputStream();
                        FileOutputStream fo = new FileOutputStream(out);
                        byte[] buf = new byte[16384];
                        long done = 0;
                        int n;
                        while ((n = in.read(buf)) > 0) {
                            fo.write(buf, 0, n);
                            done += n;
                            if (total > 0) {
                                final int pct = (int) (done * 100 / total);
                                runOnUiThread(new Runnable() {
                                    public void run() { if (updateProgress != null) updateProgress.setProgress(pct); }
                                });
                            }
                        }
                        fo.close();
                        in.close();
                        ok = true;
                    }
                    c.disconnect();
                } catch (Exception e) {
                    ok = false;
                }

                final boolean success = ok;
                final boolean looksApk = looksLikeApk(out);
                runOnUiThread(new Runnable() {
                    public void run() {
                        if (updateProgress != null) { updateProgress.dismiss(); updateProgress = null; }
                        if (success && looksApk) installUpdateApk(out);
                        else if (success) Toast.makeText(MainActivity.this,
                                "Downloaded file is not an APK", Toast.LENGTH_LONG).show();
                        else Toast.makeText(MainActivity.this, "Download failed", Toast.LENGTH_LONG).show();
                    }
                });
            }
        }).start();
    }

    private static boolean looksLikeApk(File f) {
        try {
            if (f == null || f.length() < 100000) return false;
            FileInputStream in = new FileInputStream(f);
            byte[] b = new byte[2];
            int n = in.read(b);
            in.close();
            return n == 2 && b[0] == 'P' && b[1] == 'K';
        } catch (Exception e) {
            return false;
        }
    }

    private void installUpdateApk(File apk) {
        try {
            if (Build.VERSION.SDK_INT >= 26 && !getPackageManager().canRequestPackageInstalls()) {
                Toast.makeText(this, "Allow installs from Netfix, then tap Update again", Toast.LENGTH_LONG).show();
                Intent i = new Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                        Uri.parse("package:" + getPackageName()));
                startActivity(i);
                return;
            }
            PackageInstaller pi = getPackageManager().getPackageInstaller();
            try {
                for (PackageInstaller.SessionInfo si : pi.getMySessions()) {
                    pi.abandonSession(si.getSessionId());
                }
            } catch (Exception ignored) { }
            PackageInstaller.SessionParams p = new PackageInstaller.SessionParams(
                    PackageInstaller.SessionParams.MODE_FULL_INSTALL);
            p.setSize(apk.length());
            int id = pi.createSession(p);
            PackageInstaller.Session s = pi.openSession(id);
            FileInputStream in = new FileInputStream(apk);
            OutputStream out = s.openWrite("base.apk", 0, apk.length());
            byte[] buf = new byte[16384];
            int n;
            while ((n = in.read(buf)) > 0) out.write(buf, 0, n);
            in.close();
            s.fsync(out);
            out.close();
            Intent intent = new Intent(this, InstallReceiver.class);
            int flags = PendingIntent.FLAG_UPDATE_CURRENT;
            if (Build.VERSION.SDK_INT >= 31) flags |= PendingIntent.FLAG_MUTABLE;
            PendingIntent pend = PendingIntent.getBroadcast(this, id, intent, flags);
            s.commit(pend.getIntentSender());
            s.close();
        } catch (Exception e) {
            Toast.makeText(this, "Install failed: " + e.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    /* ------------------------------------------------------------------ */
    /* Lifecycle                                                           */
    /* ------------------------------------------------------------------ */

    @Override
    protected void onActivityResult(int req, int res, Intent data) {
        if (req == REQ_FILE) {
            if (pendingFileCallback != null) {
                Uri[] result = null;
                if (res == Activity.RESULT_OK && data != null) {
                    result = WebChromeClient.FileChooserParams.parseResult(res, data);
                }
                pendingFileCallback.onReceiveValue(result);
                pendingFileCallback = null;
            }
            return;
        }
        super.onActivityResult(req, res, data);
    }

    @Override
    public void onBackPressed() {
        if (customView != null) {
            hideCustomView();
            return;
        }
        if (web.canGoBack()) {
            web.goBack();
            return;
        }
        if (errorView.getVisibility() == View.VISIBLE) {
            hideError();
            return;
        }
        super.onBackPressed();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    private long pausedAt = 0;

    @Override
    protected void onPause() {
        pausedAt = System.currentTimeMillis();
        web.onPause();
        super.onPause();
    }

    @Override
    protected void onResume() {
        maybeAutoCheckUpdate();
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onDestroy() {
        if (web != null) {
            web.setWebChromeClient(null);
            web.destroy();
        }
        super.onDestroy();
    }
}
