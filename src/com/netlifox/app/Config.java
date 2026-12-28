package com.netlifox.app;

/** Everything you are likely to change lives here. */
public final class Config {

    /** The live site. Used for streaming and anything not bundled. */
    public static final String HOME_URL = "https://netout-app.pages.dev/home";

    /**
     * true  -> if assets/www/index.html exists, the app opens that bundled
     *          copy first (works offline); links to the live site still open
     *          in the app.
     * false -> always open HOME_URL.
     */
    public static final boolean USE_LOCAL_SHELL = true;


    /**
     * Hosts that stay inside the app. Anything else (t.me, youtube.com,
     * payment pages...) opens in the real app or browser instead.
     */
    public static final String[] INTERNAL_HOSTS = { "netout-app.pages.dev", "netout.pages.dev" };

    /**
     * Ad / popunder hosts. Any navigation or sub-resource request to these is
     * dropped silently - the user never leaves the player.
     */
    public static final String[] BLOCKED_HOSTS = { "hai8g.com" };

    /**
     * Only these hosts may leave the app and open in the browser / another app.
     * Anything else - ad popunders, redirect traps - is swallowed silently.
     */
    public static final String[] EXTERNAL_ALLOW_HOSTS = {
            "t.me", "telegram.me", "telegram.org",
            "whatsapp.com", "wa.me", "instagram.com", "facebook.com", "x.com", "twitter.com",
            "youtube.com", "youtu.be", "play.google.com",
            "rpmplay.me", "rpmvid.com", "vidrift.net", "vidy.st", "vidout.pages.dev",
            "workers.dev", "github.com", "githubusercontent.com",
            "themoviedb.org", "tmdb.org"
    };

    /**
     * Disk cache for images / css / js / fonts: served straight from the phone
     * on repeat visits instead of re-downloading. Video is never cached here.
     */
    public static final boolean ENABLE_DISK_CACHE = true;

    /** How long a cached asset stays fresh (7 days). */
    public static final long ASSET_TTL_MS = 30L * 24 * 60 * 60 * 1000;

    /** Appended to the WebView user agent, so your server can detect the app. */
    public static final String UA_SUFFIX = "Netfix/2.6";

    private Config() { }
}
