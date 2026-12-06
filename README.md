<p align="center">
  <img src="docs/icon.png" width="120" alt="Netfix icon">
</p>

<h1 align="center">Netfix</h1>

<p align="center">
  A native Android shell for a streaming website — built without Gradle, without
  third-party libraries, and with the player fixes that a plain WebView wrapper
  never gets right.
</p>

<p align="center">
  <img alt="Platform" src="https://img.shields.io/badge/platform-Android%207.0%2B-3DDC84">
  <img alt="Target" src="https://img.shields.io/badge/target%20SDK-34-blue">
  <img alt="License" src="https://img.shields.io/badge/license-MIT-green">
  <img alt="Size" src="https://img.shields.io/badge/apk-~2.9%20MB-lightgrey">
</p>

---

## Screenshots

<table>
  <tr>
    <td align="center"><img src="docs/screenshots/profiles.jpg" width="200" alt="Profile picker"><br><sub><b>Profiles</b><br>Person 1, Kids, add your own</sub></td>
    <td align="center"><img src="docs/screenshots/home.jpg" width="200" alt="Home"><br><sub><b>Home</b><br>hero, rows, own bottom nav</sub></td>
    <td align="center"><img src="docs/screenshots/trending.jpg" width="200" alt="Top 10 rows"><br><sub><b>Top 10</b><br>rank numerals on trending</sub></td>
    <td align="center"><img src="docs/screenshots/my-list.jpg" width="200" alt="Continue watching"><br><sub><b>My List</b><br>continue watching, per profile</sub></td>
  </tr>
</table>

## What this is

Netfix wraps a streaming website in a small Android app. The site supplies the
content; the app supplies everything a browser tab can't: a splash, profile
switching, an orientation lock, brightness/volume gestures, a disk cache, and
ad/popup suppression.

It is deliberately dependency-free. No AndroidX, no Gradle, no Kotlin runtime —
just the Android framework, `javac`, `d8` and `aapt2`.

## Features

**App shell**
- Animated splash screen (own activity, ~2.3 s, icon pops in and fades out)
- Red/black theme, no action bar, edge-to-edge web content
- Offline screen with retry
- Native download handling through `DownloadManager`
- File-upload picker wired to `<input type="file">`

**Profiles**
- First run: `Person 1` + `Kids`, add your own
- Edit name and picture (four built-in avatars or a photo from the gallery,
  centre-cropped and stored as a 256×256 JPEG)
- Each profile keeps its own `myList`, `continueWatching` and `videoProgress`
- Compact switcher popup in the header on the profile page

**Player**
- Swipe up/down on the **left half** for brightness, **right half** for volume,
  with a live vertical indicator
- Orientation lock button — freezes rotation and blocks stray taps
- Landscape hold: once a video is landscape, portrait is refused until the
  player closes, but the two landscape sides still flip
- Fullscreen video, YouTube embeds play (a plain Chrome UA is sent, because
  YouTube's embed player refuses a WebView UA)

**Web layer**
- Ads and popunders blocked by host allowlist at both the navigation and the
  `window.open` level
- Install-popup suppression, notification-bell removal, brand replacement
- Top-10 rank numerals on trending rows
- Disk cache for images, CSS, JS and fonts (30-day TTL, 60 MB cap)
- Site API calls routed through a native bridge, which avoids the `file://`
  origin CORS problems that cause "Failed to fetch"

## Requirements

| Tool | Version |
|---|---|
| JDK | 17 |
| Android build-tools | 34.0.0 |
| Android platform | android-34 (`android.jar`) |

No Gradle, no Maven, no network access needed at build time.

## Build

```bash
# 1. point TC at a directory containing jdk/, bt/android-14/ and plat/android-34/
export TC=/path/to/toolchain

# 2. build and sign
KEYSTORE_PASS='your-keystore-password' ./build.sh

# output
build/app-release.apk
```

`build.sh` runs the whole pipeline:

```
aapt2 compile  →  aapt2 link  →  javac  →  d8  →  zipalign  →  apksigner
```

If you don't have a keystore yet:

```bash
keytool -genkeypair -keystore release.keystore -alias netfix \
  -keyalg RSA -keysize 2048 -validity 10950
```

> Keep `release.keystore` safe and out of git. Lose it and you can never update
> an installed copy — every build must be signed with the same key.

## Configuration

Almost everything you'd want to change lives in
[`src/com/netlifox/app/Config.java`](src/com/netlifox/app/Config.java):

| Constant | Meaning |
|---|---|
| `HOME_URL` | The site the app opens |
| `USE_LOCAL_SHELL` | Prefer `assets/www/index.html` when present |
| `INTERNAL_HOSTS` | Hosts that stay inside the app |
| `BLOCKED_HOSTS` | Ad/popunder hosts, dropped silently |
| `EXTERNAL_ALLOW_HOSTS` | The only hosts allowed to leave the app |
| `ENABLE_DISK_CACHE` | Toggle the asset cache |
| `ASSET_TTL_MS` | How long a cached asset stays fresh |
| `UA_SUFFIX` | Appended to the Chrome user agent |

Visuals: `res/values/colors.xml`, `res/values/strings.xml`,
`res/mipmap-*/ic_launcher.png`.

### Bundling the site

The app can run from a local copy instead of the live site. Put your export at
`assets/www/index.html` and rebuild — see [`assets/README.md`](assets/README.md).
Nothing is committed there, because the copy used during development was a
third-party site dump.

## Project structure

```
AndroidManifest.xml          two activities: SplashActivity (launcher) + MainActivity
build.sh                     the whole build, no Gradle
src/com/netlifox/app/
  SplashActivity.java        animated splash
  MainActivity.java          WebView, gestures, lock, cache, bridges
  Config.java                every tunable in one place
res/                         layouts, drawables, colours, icons
assets/www/                  optional bundled site (not committed)
assets/www/shellfix.js       injected into every page: ads, popups, branding,
                             rank numerals, share text, player detection
assets/www/profiles.js       profile picker, switcher, per-profile storage
docs/icon.png                app icon
```

### How the web layer is patched

The site is not modified on its server. Two scripts are loaded by the bundled
page and injected into live pages after load:

- **`shellfix.js`** — hides the install modal and notification bell, rewrites the
  Telegram link, wraps `window.open` against popunders, numbers the trending
  rows, formats the share text, and reports when a player appears.
- **`profiles.js`** — builds the profile picker and switcher, stores profiles,
  and scopes `myList` / `continueWatching` / `videoProgress` per profile by
  wrapping `Storage.prototype`.

Both are inlined into the page at build time (`build.sh`), so nothing is fetched
at runtime.

## License

[MIT](LICENSE) © 2026 Prashant (prakha194) —
[github.com/prakha194/Netfix](https://github.com/prakha194/Netfix).

Use it, fork it, modify it, ship it — commercial use included. The only
condition is that the copyright notice and this licence stay with the code, so
credit stays with the original author.

If you fork this, credit the original with the name **and** the repository link:

```
Based on Netfix by Prashant (prakha194)
https://github.com/prakha194/Netfix
```

## Credits and third-party notes

- **Code:** Prashant ([@prakha194](https://github.com/prakha194)) —
  repository: [github.com/prakha194/Netfix](https://github.com/prakha194/Netfix)
- **Built with:** the Android framework only. No third-party libraries.
- **Icon artwork:** the app author's own artwork.
- **Site content:** not included in this repository. Whoever operates the site
  is responsible for the media it serves.

Netfix is not affiliated with, endorsed by, or connected to Netflix. The name and
icon are the author's own; if you fork this for public distribution, use your own
branding — a red "N" invites a trademark complaint.

## Contributing

Issues and pull requests are welcome. Keep the "no dependencies" rule: if a fix
can be done with the Android framework or a few lines of JavaScript, it should
be. Run `./build.sh` before opening a PR — it must compile and sign cleanly.

---

## Support

If this saved you time, you can buy me a coffee or sponsor the work:

<p align="center">
  <a href="https://github.com/sponsors/prakha194"><img src="https://img.shields.io/badge/Sponsor-GitHub-EA4AAA?style=for-the-badge&logo=githubsponsors&logoColor=white" alt="Sponsor on GitHub"></a>
  &nbsp;&nbsp;
  <a href="https://prakha194.github.io/buy-me-a-coffee/"><img src="https://img.shields.io/badge/Buy%20Me%20a%20Coffee-FFDD00?style=for-the-badge&logo=buymeacoffee&logoColor=black" alt="Buy me a coffee"></a>
</p>

<p align="center"><sub>Sponsorship is optional — the code stays MIT either way.</sub></p>
