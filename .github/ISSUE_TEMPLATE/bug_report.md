---
name: Bug report
about: Something in the kit does not behave as the README says
title: "[bug] "
labels: bug
assignees: ''
---

**What happened**
A clear description of what went wrong.

**What you expected**
What the README or the docs say should happen.

**Steps to reproduce**
1. Target app: `<package>` (and whether it is in scope / your own)
2. Android version and API level: `adb shell getprop ro.build.version.release`
   and `ro.build.version.sdk`
3. Vector: deep links / webview probe / webview renderer / clipboard
4. Commands run, verbatim

**Logs**
```text
adb logcat -s POC-DEEPLINK
adb logcat -s POC-WEBVIEW
adb logcat -s POC-RENDER
adb logcat -s POC-CLIP
```
Paste the relevant lines only. Remove anything from a real engagement that you
are not allowed to share.

**Environment**
- Device or emulator:
- Build: `./build.ps1`
- Kit version (from the APK): `adb shell dumpsys package dev.linkkit | grep versionName`
