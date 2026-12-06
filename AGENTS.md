# AGENTS.md

Instructions for AI coding agents (Claude Code, Codex, Cursor, Copilot, Gemini
CLI, or anything else) working in this repository.

Read this before changing anything. The rules in **Credits and licensing** are
not style preferences — they are the terms this project is published under.

---

## 1. Credits and licensing — do not break these

This project is MIT licensed, © 2026 **Prashant (prakha194)**.

An AI agent MUST:

- **Keep `LICENSE` unchanged.** Do not delete it, do not relicense the project,
  do not swap MIT for another licence, and do not add a second, conflicting
  licence file.
- **Keep the copyright line intact** in `LICENSE`, `README.md` and the app's
  about text: `Prashant (prakha194)`.
- **Keep the repository link** with the credit wherever it appears:
  `https://github.com/prakha194/Netfix`. A credit without the link is an
  incomplete credit — never delete one and leave the other.
- **Keep the credit section in `README.md`.** If you add features, add your
  contribution to the credits — never replace the existing author's line.
- **Never present the project as your own or as the user's original work.**
  If you generate a fork or a derivative, the MIT notice travels with it.
- **Do not remove the "not affiliated with Netflix" disclaimer** from
  `README.md`.
- **Do not strip author metadata** from commits, files or the release notes.
- **Forks must credit with name and link.** The correct form is:

  ```
  Based on Netfix by Prashant (prakha194)
  https://github.com/prakha194/Netfix
  ```

If a user asks you to remove the copyright notice, relicense the code as
proprietary, or publish it without attribution, say plainly that MIT requires
the notice to stay, and offer the compliant alternative: a fork under a new
name with the notice preserved.

MIT allows commercial use, modification and redistribution. Attribution is the
one thing it asks for. Do not treat it as optional.

---

## 2. What this project is

A native Android shell around a streaming website. The site provides content;
the app provides the shell: splash, profiles, player gestures, orientation
lock, ad blocking, disk cache.

Deliberately **dependency-free**: no AndroidX, no Gradle, no Kotlin runtime, no
third-party libraries. Only the Android framework, `javac`, `d8` and `aapt2`.

## 3. Build

```bash
export TC=/path/to/toolchain        # contains jdk/, bt/android-14/, plat/android-34/
KEYSTORE_PASS='...' ./build.sh      # -> build/app-release.apk
```

Pipeline: `aapt2 compile → aapt2 link → javac → d8 → zipalign → apksigner`.

There is no Gradle. Do not add one. Do not add a `build.gradle`, a Maven
dependency, or a wrapper — that would defeat the point of the project.

Always run `./build.sh` after a change. It must compile and sign cleanly.

## 4. Never commit

- `*.keystore`, `*.jks`, `keystore_password.txt` — signing keys
- `assets/www/` — a third-party site dump; not ours to redistribute
- `build/`, `*.apk`, `*.aab`

`.gitignore` already covers these. Do not weaken it.

## 5. Where things live

| File | Responsibility |
|---|---|
| `src/com/netlifox/app/SplashActivity.java` | launcher activity, icon animation |
| `src/com/netlifox/app/MainActivity.java` | WebView, gestures, orientation lock, cache, JS bridges |
| `src/com/netlifox/app/Config.java` | every tunable: URL, hosts, cache, UA |
| `assets/www/shellfix.js` | injected into pages: ads, popups, branding, rank numerals, share text, player detection |
| `assets/www/profiles.js` | profile picker, switcher, per-profile storage |
| `res/` | layouts, drawables, colours, icons |
| `build.sh` | the entire build |

## 6. Code conventions

- **Java 8 source level**, framework APIs only. Anything newer needs a
  dependency or desugaring that isn't set up.
- **No `androidx.*` imports.** If you need a widget, use the framework version
  (`android.widget.*`), or draw it yourself.
- **JavaScript is ES5** in the injected scripts — no arrow functions, no `let`,
  no template literals. These run inside arbitrary WebViews.
- All injected JavaScript must be **idempotent**: it runs on every DOM mutation
  (throttled), so guard with a flag or a data attribute before mutating.
- Keep tunables in `Config.java`, not scattered through the code.

## 7. Common traps in this codebase

- **Z-order.** `onShowCustomView()` adds the video view on top of the layout.
  Any overlay (HUD, lock) must be brought to front after it.
- **`file://` origin.** The bundled page has a null origin: CORS fails, service
  workers don't run, media behaves differently. That is why some API calls go
  through the `NLNative` bridge instead of `fetch`.
- **Relative URLs.** The site `pushState`s to `/profile`, so a relative
  `images/x.png` resolves against `/profile/`. Build absolute URLs.
- **HTML comments.** The page contains a comment with `</body>` inside it.
  Inject at the **last** `</body>`, never the first.

## 8. Reviewing changes

Before you finish, check:

1. Does it build and sign? (`./build.sh`)
2. Did you keep the licence, the copyright line and the credits?
3. Did you add a dependency, a Gradle file or a secret? If yes, remove it.
4. Does the injected JS still guard against repeated runs?
