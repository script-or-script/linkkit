# Architecture

## One manager, four vectors

`ManagerActivity` lists every package with a launcher activity and stores the
choice in `SharedPreferences` (`dev.linkkit` / `alvo_pkg`). Every vector reads
that value at run time — no target-specific build, no target package in the
APK.

```
ManagerActivity  ──writes──▶  SharedPreferences
                                   │
     ┌──────────────┬──────────────┼──────────────┐
     ▼              ▼              ▼              ▼
DeepLinksActivity  WebViewProbeActivity  RendererActivity  ClipboardActivity
 (AxmParser per     (LocalServer on        (kit WebView,     (ClipboardManager,
  APK → list →       127.0.0.1 + canary     redirect capture)  EXTRA_IS_SENSITIVE)
  spawn)             → target's WebView)
```

## Why each vector looks the way it does

**Deep links.** The platform does not give another app's intent filters:
`PackageManager.GET_INTENT_FILTERS` is deprecated since API 31, and the filter is
only returned (`ResolveInfo.filter`, with `GET_RESOLVED_FILTER`) when you already
know the intent that matches. So the kit reads the binary `AndroidManifest.xml`
from each installed APK itself. `AxmParser` walks the AXML chunk stream: string
pool (UTF-8 or UTF-16), resource map (string-index → `android:attr` resource id)
and start/end element chunks with typed attributes. `DeepLinkScanner` then
reconstructs what the platform does with `<data>`: `<data>` children of one
`intent-filter` are alternatives per attribute and cross-combined (scheme × host
× path), and filters that only register `http`/`https`/`content`/`file` without a
host or path are browser declarations and are dropped. Sending uses the entry's
own categories, because a filter only matches when the intent carries the
categories the filter declares, and `setPackage` so a colliding handler cannot
win the disambiguation. The send is `ACTION_VIEW` with the entry URI.

The card also shows *system routes to …*: the same intent **without**
`setPackage`, resolved with `MATCH_DEFAULT_ONLY` the way `startActivity` would
route it — so a custom scheme that another app wins, or an http(s) App Link
that is not verified, is visible at a glance. The sheet's *Open as the system
routes it* sends it that way and *Who resolves this link?* lists every matching
activity from `queryIntentActivities`. On API 31+ the App Link state per host
comes from `DomainVerificationManager`; below that the manifest `autoVerify`
is shown instead.

**WebView probe.** `LocalServer` binds only to `127.0.0.1` — plain HTTP from
port 8099 and, with the test certificate `app/assets/selfsigned.p12` (CN
127.0.0.1, password `linkkit`), HTTPS from port 8443 — and serves
`app/assets/canary.html` plus a `/hit` endpoint from both listeners. The probe
screen sends an `ACTION_VIEW` intent built from the URI template; a typical
template is a deep link that passes a URL parameter to a WebView activity
(`myapp://host/web?url=SENTINEL`). *Add ?url=canary* replaces the query with
`url=<encoded http://127.0.0.1:<port>/canary>`; the payload menu replaces it
with `javascript:location.href='<beacon>'`, `data:text/html,<script>…beacon`,
the HTTPS canary `https://127.0.0.1:8443/canary` (self-signed), a `file://` path
or an `intent://` URL. The target opens its own WebView and requests the
canary; each observation is a hit and is shown in the log. The `intent://` probe
is a navigation followed by a heartbeat check: the page beats every 1.5 s; if a
beat does not arrive after the intent URL is sent, the target's WebView
navigated away. A TLS hit is flagged (`hit [tls]`): the target's WebView got a
certificate error and called `SslErrorHandler.proceed()` — the
MASTG-TEST-0284 / MASWE-0027 weakness. The default WebView cancels on a
certificate error, so no hit is the normal result.

**WebView renderer.** A plain `android.webkit.WebView` in the kit, JS on,
mixed content never. `shouldOverrideUrlLoading` lets `http`/`https`/`about`/
`data`/`javascript` through and captures everything else — that is the OAuth /
magic-link callback pattern: a page that redirects to `myapp://callback?code=…`
inside any WebView hands the code to whoever owns that WebView. Load, finish,
error, HTTP status, title and console messages are logged; console lines that
look like a missing bridge (`undefined`, `not a function`, `is not defined`) are
flagged. After FINISH the kit reports the session the page left in its WebView:
`COOKIES` from `CookieManager`, `STORAGE` (`localStorage` keys and
`document.cookie` via `evaluateJavascript`) and `HISTORY` from
`copyBackForwardList()` when the WebView followed more than one URL.

**Clipboard.** Reads the primary clip with the kit in the foreground (since
Android 10 only the foreground app reads the clipboard). Reports label, MIME
types, items, text/URI/intent and the `EXTRA_IS_SENSITIVE` extra on API 33+.
The self-test writes a clip marked sensitive on API 33+ so the flag can be seen.

## What it deliberately does not do

- No root requirement and no attempt to evade root or RASP detection.
- No hiding from the package manager — the kit is visible as an installed app.
- No exfiltration, no third-party network access, no persistence beyond the
  stored target. Both servers (HTTP 8099, HTTPS 8443) are bound to `127.0.0.1`;
  the renderer only loads the URL the tester enters.
- The self-signed certificate in `app/assets/selfsigned.p12` is a test fixture for
  127.0.0.1 with a public password (`linkkit`). It signs nothing and is not a
  release key.
- No screenshot, notification, accessibility or overlay vector — those are the
  job of a different kit.
