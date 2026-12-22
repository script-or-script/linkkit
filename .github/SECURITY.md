# Security Policy

## What this repository is

LINK KIT is an attack tool, published so that testers can reproduce four Android
link and WebView attacks (deep-link enumeration and spawn, WebView probe, WebView
renderer callback capture, clipboard read). It is meant to be used against
training apps and against apps you are authorised to test. Reporting a
vulnerability that LINK KIT *finds* in another app is not what this policy is
for — report that to that app's owner.

## Reporting a problem in LINK KIT itself

If you find a security problem in the kit — something that could leak data it
should not touch, a build artefact that contains a key, a vector that affects
devices outside its target — report it privately:

**https://github.com/script-or-script/linkkit/security/advisories/new**

Please include the version (`adb shell dumpsys package dev.linkkit | grep
versionName`), the Android build, and the steps. Do not open a public issue
for it first.

## Signing key

The signing key is **not** in this repository and never was. `*.jks`,
`*.keystore` and `*.p12` are in `.gitignore` (the one exception is
`app/assets/selfsigned.p12`, a test certificate for 127.0.0.1 with the public
password `linkkit` — it signs nothing); the build takes the key from
`LINKKIT_KEYSTORE` outside the tree and falls back to an unsigned APK when it is
absent. See [docs/BUILD.md](../docs/BUILD.md#signing).

## Supported versions

Only the latest release receives fixes.
