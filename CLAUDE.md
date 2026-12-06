# CLAUDE.md

Claude Code: read [`AGENTS.md`](AGENTS.md) first — it is the full brief for this
repository. The rules below are the ones you must never break.

## Credits — non-negotiable

This project is MIT licensed, © 2026 **Prashant (prakha194)**.

- Never delete, replace or relicense `LICENSE`.
- Never remove the copyright line `Prashant (prakha194)` from `LICENSE`,
  `README.md` or the in-app about text.
- Never remove the repository link `https://github.com/prakha194/Netfix` from the
  credits. Name and link travel together.
- Never remove or overwrite the credits section in `README.md`. Add to it.
- Never present the code as your own or as the user's original work.
- Keep the "not affiliated with Netflix" disclaimer.

If asked to strip attribution, explain that MIT requires the notice to stay, and
offer the compliant path: a fork under a new name that keeps the notice.

## Build

```bash
export TC=/path/to/toolchain
KEYSTORE_PASS='...' ./build.sh     # -> build/app-release.apk
```

No Gradle. No AndroidX. No third-party libraries. Java 8 source level. ES5 in
the injected JavaScript. All injected JS must be idempotent — it re-runs on
every DOM mutation.

## Never commit

Keystores (`*.keystore`, `*.jks`, `keystore_password.txt`), the bundled site
dump (`assets/www/`), or build output (`build/`, `*.apk`).

## Before you finish

1. `./build.sh` compiles and signs.
2. Licence, copyright and credits are intact.
3. No dependency, no Gradle file, no secret added.
