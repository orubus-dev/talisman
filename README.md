# Talisman

**The self-healing app lock for Android.** Package: `app.orubus.talisman`. Chinese-talisman (符箓) branding, liquid-glass passcode screen with **live blur + refraction** (Rust + Kotlin), PIN / pattern / password / biometrics, silent intruder selfies, device-admin anti-uninstall, Shizuku-powered system permissions via wireless debugging - and an architecture built around one question: *what do we do when the OS quietly kills our detection?*

## Why Talisman exists

Every app lock you have ever used eventually "stops working". The pattern is always the same:

1. It relies on a single Accessibility Service for foreground-app detection
2. Your phone's OEM battery manager (MIUI, One UI, EMUI, ColorOS, FuntouchOS) freezes that service
3. You get "an error occurred" or nothing at all - and your apps sit unprotected

Talisman is built so that **no single component is load-bearing**:

| Layer | Role | If it dies |
| --- | --- | --- |
| `ForegroundWatcher` (UsageStatsManager polling) | Primary detector, runs inside the foreground service | Screen-off pauses it; screen-on restarts it |
| `AccessibilityWatcher` | Optional zero-latency detector | Talisman shrugs and keeps going |
| `LockEngineService` | Sticky foreground service (specialUse type) | `START_STICKY` restart + resurrection alarm via `onTaskRemoved` |
| `BootReceiver` | Restarts protection after reboot | - |
| **Keep-alive doctor** | Detects exactly which OEM switch is off, deep-links to it | This is the feature that keeps everything else alive |

## Features

- **Live blurred lock screen**: when a guarded app opens, the display is captured continuously (accessibility `takeScreenshot`, API 30+) and streamed through the native glass engine - content behind keeps moving, permanently blurred. Static glass backdrop on older devices.
- **Native glass engine**: Rust (`native/`) compiled via cargo-ndk to `libtalisman_native.so` (arm64-v8a, armeabi-v7a, x86_64) - three-pass gaussian-equivalent blur + radial refraction over JNI; pure-Kotlin fallback when the `.so` is absent.
- Passcode rules: **PIN 4-12 digits** (optional **shuffling pad**), **pattern: any route with 2+ dots**, **password: any word**.
- **PBKDF2-SHA256** (210k iterations, per-secret salt) inside **Keystore-backed EncryptedSharedPreferences** - plaintext never touches disk.
- **BiometricPrompt Class 3**: fingerprint + face, credential fallback; circular glass keys with letter hints per the passcode design.
- **Intruder selfie**: from the 2nd failed attempt onward, every failure silently captures the front camera; shots are AES-GCM encrypted with a Keystore key, decrypted only in memory.
- **Back/Cancel exits**: pressing back on the lock screen sends you home; the guarded app never stays unlocked behind you.
- **Device admin anchor**: while armed, Talisman cannot be uninstalled silently.
- **Shizuku bridge (wireless debugging)**: one tap grants `WRITE_SECURE_SETTINGS`, usage stats and overlay appops through a shell user service - system-level permissions without root.
- Re-lock delay, screenshot-blocked lock screen (`FLAG_SECURE`), **Keep-alive doctor** with OEM autostart deep-links (Xiaomi, Huawei, OPPO, vivo, Samsung).
- **CI**: GitHub Actions builds debug + release APKs on every push and signs release with repo secrets.

## Build

1. Open the repo root in **Android Studio** (Hedgehog/Koala or newer), JDK 17
2. Native engine: install Rust + `cargo install cargo-ndk` + NDK (Gradle runs cargo-ndk automatically during `preBuild`; skip Rust and it falls back to Kotlin blur)
3. Let Gradle sync (AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, minSdk 26)
4. Run the `app` configuration on a device

CI path: push to `main` -> Actions builds `talisman-debug` + `talisman-release` artifacts (release is signed via the repo's `ANDROID_KEYSTORE_*` secrets).

Grant these when prompted: usage access, battery exemption, (optional) accessibility, camera (for intruder selfies). For system-level hardening: install Shizuku, start it via wireless debugging, tap *Connect* + *Grant* in settings.

## Website

Landing page: **https://talismanapp.pages.dev** (static, Cloudflare Pages - source in `site/`, deployed with wrangler direct upload; `talisman.pages.dev` is taken, hence the `talismanapp` subdomain).

## Honest limitations

- **No app lock is unkillable.** Android/OEMs will always have final say; Talisman's pitch is *self-healing* + telling the user exactly which switch to flip, not magic immortality.
- `QUERY_ALL_PACKAGES` is Play-Store-policy-sensitive (fine for personal builds / sideloading).
- Foreground-service start restrictions on Android 12+ mean a few resurrection paths are best-effort by design; the sticky restart + reboot receiver + doctor screen cover the rest.

## Status

v0.3.0 - **Liquid Glass UI overhaul**: Material 3 red + yellow (switchable Crimson / Jade / Azure / Ink accents in Settings), liquid-glass bottom nav bar, glass search bar with settings gear, one-line glass cards with zero fluff, lock screen shows the guarded app's icon + unlock type, in-app glass PIN / QWERTY keyboards (no system IME), long-press the lock screen to edit its look (Frost / Clear / Ink, app-icon toggle, live-blur strength), Settings with app-update check, crash log viewer, GitHub + website (talismanapp.pages.dev) links, and a fully async app catalog that fixes the "not responding" hang when adding apps. Roadmap: fake-crash disguise, per-app custom secrets, dial-code stealth launch, delay-lock on instant re-entry, Room-backed intruder history.

*Built as a personal/educational project. Use it to protect your own devices.*
