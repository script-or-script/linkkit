<div align="center">

<img src="assets/banner.png" alt="LINK KIT — Android link & WebView testing kit" width="100%">

**Android link & WebView testing kit**

[![License](https://img.shields.io/badge/license-MIT-blue.svg)](LICENSE)
[![minSdk](https://img.shields.io/badge/minSdk-21%20(Android%205.0)-green.svg)](#android-versions)
[![tested](https://img.shields.io/badge/tested-API%2029%20%C2%B7%2035%20%C2%B7%2037-orange.svg)](CHANGELOG.md)

</div>

**A word on use.** LINK KIT is an attack tool. Run it only on devices you own
or on apps you have written permission to test — see [Authorised testing
only](#authorised-testing-only).

---

## What it is

LINK KIT is one Android app that attacks the **link and WebView surface** of
any other app on the same phone. You pick the target from a list on the
device; no target package appears in the APK. It reads every deep link on the
phone straight from each app's manifest, can send any of them from inside the
kit, can make the target's own WebView load a page the kit controls, can render
a target URL inside the kit's own WebView and capture the callback, and can
read the clipboard a target leaves behind.

I wrote it because the hand work is the same every engagement: `adb shell am
start -a android.intent.action.VIEW -d …` for each deep link, a throwaway app
to test whether a WebView activity takes an arbitrary URL, a Host-header or
custom-scheme redirect to see if an OAuth callback returns to whoever loads the
page. LINK KIT puts those in one install and lets you pick the target on the
phone.

<div align="center">
<a id="fig-1"></a>
<img src="assets/screens/01-deeplinks.png" width="46%" alt="Figure 1 — deep-link scan filtered to InsecureShop">
<a id="fig-3"></a>
<img src="assets/screens/03-webview-renderer.png" width="46%" alt="Figure 3 — the kit's WebView rendering a sign-in page that redirects to a custom scheme; the kit logs CALLBACK">
</div>

<div align="center">
<a id="fig-2"></a>
<img src="assets/screens/02-webview-probe.png" width="90%" alt="Figure 2 — the kit's canary page displayed inside InsecureShop's own WebView, and the probe log">
</div>

<div align="center">
<a id="fig-4"></a>
<img src="assets/screens/04-clipboard.png" width="90%" alt="Figure 4 — the target copied an OTP to the clipboard and the kit read it back">
</div>

**Every figure is a live capture.** Nothing is mocked up. Each one is a
screenshot of a real run on a device, and each carries its own caption inside
the image.

| Figure | What you are looking at | The vector | Android |
|---|---|---|---|
| **1** | Deep-link list filtered by `shop`: the Google `shoppinglist` App Link and InsecureShop's custom-scheme entry with its component, `exported` and where the system routes it. | Deep links | 10 (API 29) |
| **2** | Left: the target's own WebView (InsecureShop's `Webview` screen) displaying the page the kit served over loopback. Right: the kit's probe log for the same run — `LOADED`, `JS`, `BRIDGES (none found)`, `intent://` followed. | WebView probe | 10 (API 29) |
| **3** | The kit's own WebView rendering a partner sign-in page; the log shows `CALLBACK dvfa://app/transfer?to=Attacker_1337&amount=9999` — the page redirected to a custom scheme and the kit stopped the navigation. | WebView renderer | 10 (API 29) |
| **4** | The target's clipboard on the left (AndroGoat's lab copied an OTP) and the kit's readback on the right (same OTP, label `CC Card`, no sensitivity flag on API 29). | Clipboard | 10 (API 29) |

All four figures were captured on one Android device running Android 10
(API 29). Figures 1 to 3 use training apps — [InsecureShop](https://github.com/hax0rgb/InsecureShop)
as the target and [DVFA](https://github.com/Schmiemandev/dvfa) for the deep
link the redirect points at; Figure 4 uses [AndroGoat](https://github.com/satishpatnayak/AndroGoat),
whose Clipboard lab generates and copies an OTP. No production app was used.

- **Figure 2 in one line:** the probe took InsecureShop's deep link
  `insecureshop://com.insecureshop/web?url=http%3A%2F%2F127.0.0.1%3A8099%2Fcanary`
  and sent it to the target. InsecureShop's own `WebViewActivity` requested the
  canary page from the kit's loopback server and displayed it (left) — the
  target's WebView loaded content the tester controls. The kit's log (right)
  records what came back: `LOADED`, `JS`, `BRIDGES (none found)`, `COOKIE
  (none)`, `STORAGE localStorage blocked`, and that the WebView followed
  `intent://` and left the page. The same screen was run with the `javascript:`
  and `data:text/html` payloads in the `url=` parameter, which executed inside
  the target WebView (beacons `jsurl` and `dataurl`); see "What was measured".
- **Figure 3 in one line:** the kit's own WebView loaded a partner sign-in page
  (`http://127.0.0.1:8131/login.html`, served for the test through `adb
  reverse`). The page rendered, set a cookie, and then redirected to
  `dvfa://app/transfer?to=Attacker_1337&amount=9999` — DVFA's transfer deep
  link. The kit's `shouldOverrideUrlLoading` captured it as `CALLBACK` and
  stopped the navigation, so the redirect never reached DVFA.
- **Figure 4 in one line:** AndroGoat's Clipboard lab generated OTP `5470` and
  copied it to the clipboard; LINK KIT, in the foreground, read the same clip
  back — label `CC Card`, item `5470`, `sensitive: n/a below API 33`.

<a id="authorised-testing-only"></a>

> **Authorised testing only.** Use it on devices you control and on apps you
> have written permission to test. Every vector here is an attack that a real
> adversary uses; running them against an app you do not own may be a crime.

## Vectors

| Vector | In plain words | What it answers | Figure |
|---|---|---|---|
| **Deep links** | Every intent filter that accepts `ACTION_VIEW` with a `<data>` URI, read from each installed APK's manifest — and a button to send it from inside the kit. | Which deep links does the app expose to the whole phone? Is the handler exported, does it require a permission, is an App Link verified, is a custom scheme claimed by more than one app, and — for custom schemes — which app does the system route the link to when no package is set? | [Figure 1](#fig-1) |
| **WebView probe** | The kit runs a loopback HTTP server and sends a URI that makes the target's WebView load the kit's canary page — or a scheme payload (`javascript:`, `data:`, an HTTPS URL with a self-signed cert, `file:`, `intent:`) in the same `url` parameter. | Did the target's WebView load a URL the tester controls? Did JS run? Are JS bridges exposed to it? Does it follow `intent://`? Does it execute an injected `javascript:` / `data:` URL, or load the self-signed HTTPS canary (SSL errors ignored)? Both carry a beacon back to the kit. | [Figure 2](#fig-2) |
| **WebView renderer** | The kit loads a target URL inside its own WebView. | Does the target's web content accept being loaded by another app's WebView (no origin/signature check)? Does a login or magic-link redirect to a custom scheme land in the kit — a captured callback? What session state (cookies, `localStorage`) and redirect chain did the page leave in the kit? | [Figure 3](#fig-3) |
| **Clipboard** | Reads the clip the target left behind, with the kit in the foreground. | Does the target copy secrets to the clipboard, and does it mark them `EXTRA_IS_SENSITIVE` (API 33+)? | [Figure 4](#fig-4) |

**How the deep-link list is built.** The `PackageManager` does not hand over
another app's intent filters: `GET_INTENT_FILTERS` was deprecated in API 31
("the platform does not support getting `IntentFilter`s for the package"), and
`ActivityInfo`/`PackageInfo` have no filter field. `queryIntentActivities` with
`GET_RESOLVED_FILTER` only returns the filter that matched an intent you
already built. LINK KIT therefore opens each installed APK (`sourceDir`, world
readable on the devices tested) and parses its binary `AndroidManifest.xml` in
process (`AxmParser`): string pool, resource map and typed attributes. The
combinations the platform makes between `<data>` elements are rebuilt here:
scheme × host × path. Bare `http`/`https`/`content`/`file` registrations with
no host or path are dropped — they are browser declarations, not app deep
links. For each entry the kit shows the component, `exported`, the permission,
the declared categories (so the send matches the filter), `autoVerify`, the
App Link state on Android 12+ (`DomainVerificationManager`), and whether
another package claims the same custom scheme.

**Scheme payloads, link resolution, session.** The probe menu *Put a scheme
payload in the url parameter* replaces the `url=` value with one of five
payloads. `javascript:` and `data:text/html` carry a beacon to the kit's
loopback `/hit?ev=schema`; if the target's WebView runs the value (it calls
`loadUrl()` on the parameter without an allowlist), the log shows `EXECUTED`.
The third payload is `https://127.0.0.1:8443/canary`, served by the kit's
second loopback listener with a **self-signed certificate** (`app/assets/selfsigned.p12`,
CN=127.0.0.1, public test password): a WebView that calls
`SslErrorHandler.proceed()` in `onReceivedSslError` — the MASTG-TEST-0284 /
MASWE-0027 weakness — loads it anyway, and the hit comes back flagged as TLS.
A WebView that cancels (the Android default) shows no hit. `file://` and
`intent://` are blind — whether anything happens is visible on the device,
not in the log. On the deep-link screen, a custom-scheme entry
shows *system routes to …* — the result of `resolveActivity` without
`setPackage`, highlighted when the system picks another app — and the action
sheet adds *Open as the system routes it (no package)* and *Who resolves this
link?* (all matching activities from `queryIntentActivities`). In the
renderer, after `FINISH` the kit logs `COOKIES` (the domain's cookies in the
kit's `CookieManager`), `STORAGE` (`localStorage` keys and `document.cookie`)
and `HISTORY` (the WebView back/forward list as the redirect chain).

**What the probe log means.** The canary page (`app/assets/canary.html`) is served
by the kit on `127.0.0.1` — plain HTTP on 8099 and, with the self-signed cert,
HTTPS on 8443; nothing leaves the device. It calls `/hit?ev=…`
for each observation: `loaded` (the target WebView requested the page),
`js` (JavaScript executed), `bridges` (objects injected by `addJavascriptInterface`
that are not built-ins — the kit compares against a hidden iframe), `cookie`,
`storage` and `intent`. The `intent://` probe navigates the page to an
`intent://` URL and watches the heartbeat: if the beats stop, the target's
WebView followed the intent and left the page; if they continue, the WebView
ignored it. "Bridges — (none found)" is what the page could see, not a proof
that no interface exists.

## Android versions

**`minSdkVersion 21`, `targetSdkVersion 34` — built for Android 5.0 (API 21) and up; measured on Android 10 (API 29) and Android 15 (API 35), and on Android 17 (API 37) the manager and the deep-link scan (390/390 manifests).** The
compatibility work is in the code:

| API level | Handling |
|---|---|
| App Link verification (`DomainVerificationManager`) | guarded, API 31+; below that the list shows `autoVerify` from the manifest |
| `EXTRA_IS_SENSITIVE` on the clipboard | guarded, API 33+; below that the row says n/a |
| No `Notification`, `MediaProjection` or accessibility use | none of it is declared or requested by this kit |

## What was measured

| Vector | Figure | Result | What it means for a finding |
|---|---|---|---|
| Deep links | [1](#fig-1) | 362/362 manifests read on Android 10, 337/337 on Android 15, 390/390 on Android 17; 13,607, 21,501 and 21,817 entries. Sending a deep link to InsecureShop opened its `WebViewActivity`; without `setPackage` the system routes `insecureshop://com.insecureshop` to the same activity (1 app); DVFA's `dvfa://app` is exported and routes to `com.schmiemandev.dvfa.MainActivity`. | If a custom scheme is claimed by more than one app, any of them can receive the links meant for the target. An unverified http(s) App Link can be claimed by another app on Android 11 and below. |
| WebView probe | [2](#fig-2) | InsecureShop's `WebViewActivity` loaded the canary from `127.0.0.1:8099` (`?url=` taken from the deep link), JS ran, no bridge exposed, `localStorage` blocked, and it followed `intent://` and left the page. The injected `javascript:` and `data:text/html` payloads both executed inside its WebView (beacons `jsurl` and `dataurl`). Its WebView also loaded the self-signed HTTPS canary on 8443 (`hit [tls] ev=loaded`): its `onReceivedSslError` calls `proceed()`. | A finding when the target's WebView loads a URL parameter from a deep link with no allowlist — content the tester controls runs inside the target's process. |
| WebView renderer | [3](#fig-3) | A sign-in page rendered in the kit's WebView redirected to `dvfa://app/transfer?to=Attacker_1337&amount=9999` (DVFA's deep link); the kit's `shouldOverrideUrlLoading` captured it as `CALLBACK` and it never reached DVFA. A remote URL that answered `302` with the same `Location` was also captured, and the page's cookie and `localStorage` were read back (`COOKIES`, `STORAGE`). | A finding when a login / callback flow completes inside any WebView that loads the page — the custom-scheme callback can be received by the kit, not only the official app. |
| Clipboard | [4](#fig-4) | On API 35 the marked clip read back `sensitive=true`; on API 29 the flag row shows n/a. On Android 10, AndroGoat's lab copied OTP `5470` (label `CC Card`, no sensitivity flag possible below API 33) and the kit, in the foreground, read it back. | Only a finding when the target copies secrets without `EXTRA_IS_SENSITIVE`. The platform limits reads to the foreground app since Android 10. |

## Known limitations

- **The manifest read can fail on some OEMs.** Reading another app's APK works
  on the devices tested; if an OEM restricts it, the entry is counted as
  unreadable ("N unreadable" in the summary). Fallback on a host:
  `aapt2 dump xmltree <apk> --file AndroidManifest.xml`.
- **The probe needs a URI the target accepts.** A deep link with a URL
  parameter (`?url=`) is the common case; a WebView activity that takes the URL
  only from an extra or from its own code is not reached by `ACTION_VIEW`.
  The tester can type any URI template.
- **Cleartext to 127.0.0.1 can be blocked.** A target whose network security
  config forbids cleartext will refuse an `http://127.0.0.1` URL (InsecureShop
  sets `usesCleartextTraffic="true"`, so it loads). A negative "no hits" can be
  the target's network policy, not its WebView. The TLS canary is the fallback:
  it only fires when the target's WebView proceeds on the certificate error (the
  default is to cancel).
- **TLS is a self-signed cert for 127.0.0.1 only.** The certificate is a test
  fixture (`app/assets/selfsigned.p12`, password `linkkit`), valid for IP
  127.0.0.1; it is not a secret and not used for signing anything.
- **The renderer is a WebView.** It makes the request the tester asks for and
  loads external pages only on demand — same as a browser. No traffic is sent
  anywhere by itself.
- **The clipboard is a weak vector.** Since Android 10 only the foreground app
  reads it; the kit only reports what a target left behind.
- **The kit does not bypass root or RASP detection.** It does not hide itself;
  an app that enumerates installed packages may notice it.
- **No target package is embedded in the APK.** The URI you type in the probe
  or renderer exists only in memory.

## Why this shape, and not the obvious one

The usual way is `adb shell am start -a android.intent.action.VIEW -d <uri>`
for every link, plus a throwaway WebView app per engagement to see whether an
activity accepts an arbitrary URL. That works, but the throwaway app carries
the target package, and the deep-link list comes from statically grepping the
APK with `aapt` on a laptop. LINK KIT does both on the phone, with the scan run
against every installed app and the spawn from inside the kit.

The alternative for the WebView probe is Frida hooks on `loadUrl` in the
target process. That needs root and a resumed target; the probe here uses
nothing but a loopback server and the target's own deep link.

## Install

```bash
adb install -r linkkit.apk
adb shell am start -n dev.linkkit/.ManagerActivity
```

Then: pick a target, choose a vector.

### Deep links

Tap the **Deep links** card. Filter by package, scheme or host. Tap an entry to
send it, render an http/https URI in the kit WebView, or use a custom scheme as
the WebView-probe template; *Who resolves this link?* lists every matching
activity.

```bash
adb logcat -s POC-DEEPLINK
```

### WebView probe

Takes the chosen target (or the one from the deep-link entry that opened it).
The kit prints the canary URLs it is serving — `http://127.0.0.1:8099/canary`
and the TLS one, `https://127.0.0.1:8443/canary` (self-signed). Append `?url=`
with the canary URL, then **Send to target**; or use *Put a scheme payload in
the url parameter* for `javascript:`, `data:text/html`, the self-signed HTTPS
canary, `file://` or `intent://`.

```bash
adb logcat -s POC-WEBVIEW
```

### WebView renderer

Type a URL (or open an http/https deep link entry and choose *Render … in the
kit WebView*). The log is collapsed to one bar by default — it shows the last
event — so the WebView keeps most of the screen for the page itself; tap the
bar to expand the full log. The log shows load events, HTTP status, title,
console errors and `CALLBACK <uri>` when a non-http redirect is captured; after
FINISH it adds `COOKIES`, `STORAGE` (localStorage) and `HISTORY`.

```bash
adb logcat -s POC-RENDER
```

### Clipboard

Copy in the target, bring LINK KIT to the front, tap **Read clipboard**. The
self-test button writes a clip (marked sensitive on Android 13+) so the screen
can be exercised on any device.

```bash
adb logcat -s POC-CLIP
```

## Build

No Gradle: `javac` + `d8` + `aapt2` + `zipalign` + `apksigner`.

```powershell
./build.ps1
# out/linkkit.apk
```

Requirements: a JDK 17+ (`JAVA_HOME` or `javac` on `PATH`), and an Android SDK
with build-tools and a platform. The script picks the highest installed version
of each. See [docs/BUILD.md](docs/BUILD.md) for the signing key, the
environment traps and how to reproduce a release.

## Cleanup

```bash
adb uninstall dev.linkkit
```

## Layout

```
app/
  AndroidManifest.xml          QUERY_ALL_PACKAGES, INTERNET (loopback + renderer)
  assets/canary.html           the page served to the target's WebView
  assets/selfsigned.p12        HTTPS cert for 127.0.0.1 (test fixture, public password)
  res/mipmap-*/ic_launcher.png icon, five densities
  src/dev/linkkit/
    ManagerActivity.java       package list and target choice
    DeepLinksActivity.java     scan, list, send / render / template
    DeepLinkScanner.java       filters from each APK manifest, collisions, App Links
    AxmParser.java             binary AndroidManifest.xml reader
    WebViewProbeActivity.java  loopback server + canary + probe log
    LocalServer.java           HTTP + HTTPS servers bound to 127.0.0.1
    RendererActivity.java      kit WebView, redirect capture
    ClipboardActivity.java     clip read + EXTRA_IS_SENSITIVE
    Ui.java                    theme (navy + blue), cards, buttons, bottom sheet
    Glyph.java                 drawn vector icons (link, globe, render, clip, …)
build.ps1
docs/ARCHITECTURE.md
docs/BUILD.md
```

## Interface

The screens share one theme (`Ui.java`): deep navy background, layered
surface cards with a thin stroke, a live blue accent for actions and icons, and
white for the primary button — the same pair as the icon. Icons are drawn in
`Glyph.java` on a 24-unit canvas (no assets, no AndroidX): the chain link, a
globe for the probe, a code window for the renderer, a clipboard, and a bolt
for the selected target. The manager is [UI 1](#ui-1): a target card, four
vector cards in a 2×2 grid and the app list with initial tiles; deep links show
status chips (exported, permission, App Link verified/unverified, custom-scheme
collision, match kind) and a bottom sheet with the actions ([UI 2](#ui-2));
the probe's payload menu is [UI 3](#ui-3); the probe and renderer logs are keyed
rows (key, time, value) colour-coded by result. In the renderer the log is
collapsed to a single bar (last event) so the WebView gets the screen; tapping
the bar expands it.

| Figure | Screen |
|---|---|
| [UI 1](#ui-1) | Manager — chosen target, four vector cards (2×2), app list |
| [UI 2](#ui-2) | Deep-link action sheet — send, open as the system routes it, Who resolves this link?, probe template |
| [UI 3](#ui-3) | Probe `?url=` payload menu — `javascript:`, `data:text/html`, self-signed HTTPS, `file://`, `intent://` |

All three were captured on the same Android 10 (API 29) device as the PoC
figures.

<div align="center">
<a id="ui-1"></a>
<img src="assets/screens/ui-1-manager.png" width="46%" alt="UI 1 — the LINK KIT manager">
<a id="ui-2"></a>
<img src="assets/screens/ui-2-actions.png" width="46%" alt="UI 2 — deep-link action sheet">
</div>

<div align="center">
<a id="ui-3"></a>
<img src="assets/screens/ui-3-payload-sheet.png" width="46%" alt="UI 3 — probe payload menu">
</div>

## License

MIT — see [LICENSE](LICENSE).
