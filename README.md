# Talisman

**The self-healing app lock for Android.** Liquid-glass lock screen, PIN / pattern / password / biometric unlock, silent intruder selfies - and an architecture built around one question: *what do we do when the OS quietly kills our detection?*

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

- PIN (up to 6 digits, optional **shuffling pad**), pattern (min 4 dots), alphanumeric password
- **PBKDF2-SHA256** (210k iterations, per-secret salt) inside **Keystore-backed EncryptedSharedPreferences** - plaintext never touches disk
- **BiometricPrompt Class 3**: fingerprint + face on supporting devices, with credential fallback
- **Intruder selfie**: silent front-camera capture after N failures (configurable), encrypted with a Keystore AES-GCM key, decrypted only in memory
- **Liquid glass UI**: floating blurred orbs, frosted panels, Compose Material 3; `Modifier.blur` on API 31+, graceful fallback below
- Re-lock delay, screenshot-blocked lock screen (`FLAG_SECURE`), back button never reveals the guarded app
- **Keep-alive doctor**: battery exemption, usage access, overlay, notifications + OEM autostart deep-links (Xiaomi, Huawei, OPPO, vivo, Samsung)

## Build

1. Open the repo root in **Android Studio** (Hedgehog/Koala or newer), JDK 17
2. Let Gradle sync (AGP 8.7.3, Kotlin 2.0.21, compileSdk 35, minSdk 26)
3. Run the `app` configuration on a device

Grant these when prompted: usage access, battery exemption, (optional) accessibility, camera (for intruder selfies).

## Honest limitations

- **No app lock is unkillable.** Android/OEMs will always have final say; Talisman's pitch is *self-healing* + telling the user exactly which switch to flip, not magic immortality.
- `QUERY_ALL_PACKAGES` is Play-Store-policy-sensitive (fine for personal builds / sideloading).
- Foreground-service start restrictions on Android 12+ mean a few resurrection paths are best-effort by design; the sticky restart + reboot receiver + doctor screen cover the rest.

## Status

v0.1.0 - first working skeleton. Roadmap: fake-crash disguise, per-app custom secrets, dial-code stealth launch, delay-lock on instant re-entry, Room-backed intruder history, Watchdog over ADB pairing for power users.

*Built as a personal/educational project. Use it to protect your own devices.*
