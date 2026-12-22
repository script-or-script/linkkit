# Changelog

## 1.0.0

First public release.

- Manager lists installed packages (filter by name or package, debounced) and
  stores the target on the device; no target package is embedded in the APK.
  Four vectors: deep links, WebView probe, WebView renderer and clipboard.
- **Deep links** are read from the binary `AndroidManifest.xml` of every
  installed APK: `ActivityInfo`/`PackageInfo` have no filter list and
  `GET_INTENT_FILTERS` is deprecated since API 31. Schemes, hosts and paths
  are combined the way the platform combines `<data>` elements; per entry the
  kit shows exported state, permission, declared categories, `autoVerify`,
  App Link verification (API 31+), custom-scheme collisions and the kind of
  match. The list is capped to the first 120 matches per filter (with a footer
  note) and a 180 ms debounce on the filter. Each card also shows the app the
  system would route the link to without `setPackage` (*system routes to …*);
  the action sheet adds *Open as the system routes it (no package)* and *Who
  resolves this link?* (the full list from `queryIntentActivities`), besides
  sending the link to the target with `setPackage`.
- **WebView probe** runs a loopback-only server on 127.0.0.1 (HTTP 8099–8111
  and HTTPS 8443–8455) and sends a URI template the target accepts for its
  WebView (e.g. `?url=`). The canary page reports: page loaded, JS executed,
  JS bridges on `window`, cookie, `localStorage`, and whether the WebView
  followed an `intent://` URL. The payload menu puts five options in the `url`
  parameter: `javascript:`, `data:text/html`, the self-signed HTTPS canary
  (`https://127.0.0.1:8443/canary` — a target WebView whose
  `onReceivedSslError` calls `SslErrorHandler.proceed()` loads it anyway and
  the hit comes back flagged as TLS), `file://` and `intent://`. The
  `javascript:` and `data:` payloads carry a beacon back to the loopback
  server; if the target's WebView runs them the log shows `EXECUTED`.
- **WebView renderer** loads a target URL inside the kit's own WebView, logs
  start/finish/error/HTTP status/title/console errors, captures any redirect
  to a non-http scheme (`CALLBACK`, e.g. an OAuth callback) instead of handing
  it to the app, and reads back the cookies, `localStorage` keys and the
  WebView history as the redirect chain. The log is collapsed to one bar
  (last event) by default so the WebView gets the screen for the page; tap
  the bar to expand the full log.
- **Clipboard** reads the current clip in the foreground and reports the text
  plus `EXTRA_IS_SENSITIVE` (API 33+), with a self-test that writes a marked
  clip on Android 13+.
- One theme (`Ui.java`): deep navy background, layered surface cards, live
  blue accent and white for the primary button — the same pair as the icon.
  Icons are drawn on a canvas (`Glyph.java`, no assets, no AndroidX); the
  manager has a target card, four vector cards in a 2×2 grid and the app list
  with initial tiles; deep-link cards carry status chips and a bottom sheet of
  actions; the probe and renderer logs are keyed rows colour-coded by result.
- Measured on Android 10 (API 29) and Android 15 (API 35): 362/362 and 337/337
  manifests parsed; InsecureShop's `WebViewActivity` loaded the canary from
  loopback and ran its JS. On Android 10: the self-signed TLS canary loaded on
  InsecureShop (`hit [tls] ev=loaded`); a remote 302 to `dvfa://app/transfer…`
  (DVFA's deep link) was captured by the renderer as `CALLBACK`; AndroGoat's
  clipboard lab copied an OTP that the kit read back; DVFA's `dvfa://app`
  appeared in the deep-link scan (exported, routes to its `MainActivity`).
- Runs from Android 5.0 (API 21) and up; measured on Android 10 (API 29),
  Android 15 (API 35) and Android 17 (API 37, manager and deep-link scan:
  390/390 manifests, 21,817 entries).
- README figures recaptured on one Android 10 (API 29) device, all against
  training apps: InsecureShop (deep links, probe), DVFA (the renderer's
  redirect target) and AndroGoat (clipboard OTP). Figure 2 shows the target's
  own WebView displaying the kit's page next to the probe log; Figure 3 shows
  the kit's WebView rendering a sign-in page and the `CALLBACK` line for its
  custom-scheme redirect.
- Build without Gradle: `javac`, `d8`, `aapt2`, `zipalign`, `apksigner`.
- Signing key kept outside the repository; the build falls back to unsigned
  when no key is present.
