# assets/www

The app can run from a bundled copy of the site instead of loading it live.

Put your own site export here:

```
assets/www/index.html
assets/www/css/...
assets/www/js/...
```

Then rebuild. `MainActivity.startUrl()` uses `assets/www/index.html` when it
exists, and falls back to `Config.HOME_URL` when it does not.

Nothing in this folder is committed to the repository on purpose - the copy used
during development was a third-party site dump and is not ours to redistribute.
