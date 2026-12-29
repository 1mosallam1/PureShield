# PureShield (درع الحماية)

Offline-first Android application designed to block adult content at the device level and support addiction recovery. Built with Kotlin, Jetpack Compose (Material 3 Dark Mode), Arabic RTL + English localization, Room Database, and `EncryptedSharedPreferences`.

## Architecture (Multi-Module Clean Architecture / MVVM)
- **`:app`** — Compose UI, Navigation, Theme, Localization (`values/` + `values-ar/`), Onboarding Permissions Wizard, and `assets/blocked_keywords.txt`.
- **`:core:common`** — Shared models, `PermissionStatusChecker`, and `ArabicTextNormalizer`.
- **`:core:database`** — Offline Room Database (`blocked_domains`, `blocked_keywords`, `blocked_apps`, `urge_journal`, `protection_events`).
- **`:core:security`** — `EncryptedSharedPreferences` and salted SHA-256 `PinHasher`.
- **`:protection`** — Isolated module for System Protection Services (Phases 2 & 3).

## Roadmap & Status
- [x] **Phase 1 (`v0.1.0-phase1`)** — Project setup, Gradle config (`compileSdk 35`, `targetSdk 35`, `minSdk 26`), Room DB, `EncryptedSharedPreferences`, Navigation, Arabic RTL + English strings, Onboarding Permissions Wizard UI, and user keyword blocklist asset.
- [x] **Phase 2** — Local `VpnService` DNS filter (`1.1.1.3` / `185.228.168.168`), SafeSearch, blocklist loader, `BootReceiver`, `ForegroundService`, and `WorkManager` watchdog.
- [x] **Phase 3 (`v0.3.0-phase3`)** — `AccessibilityService` (keyword/URL blocking, App Blocker, Incognito guard, Settings anti-tamper), `DeviceAdminReceiver`, and full-screen blocking overlay.
- [x] **Phase 4 (`v0.4.0-phase4`)** — Strict Mode (24h/48h/72h cooldown & Partner PIN), Recovery Dashboard, Streak Counter, Panic Button (4-7-8 breathing + 10-min cooldown lock), App Blocker & Night Schedule, and Urge Journal.
- [x] **Phase 5 (`v1.0.0`)** — In-app GitHub Release update checker + notification (`UpdateCheckWorker`), long-press Arabic/English help tooltips, final ProGuard/R8 rules, and release APK build documentation.

## Building a Signed Release APK
1. Generate a keystore once (keep it safe & never commit it):
   ```bash
   keytool -genkey -v -keystore pureshield-release.jks -keyalg RSA -keysize 2048 -validity 10000 -alias pureshield
   ```
2. Build the release APK:
   ```bash
   gradle assembleRelease
   ```
3. Output location: `app/build/outputs/apk/release/app-release-unsigned.apk` (sign with `apksigner` or Android Studio **Build → Generate Signed Bundle / APK**).

## Incremental Updates via GitHub (تحديث الملفات المعدّلة فقط)
Each phase is committed and tagged separately. To download **only the files that changed** between versions:

```bash
git pull origin main
```

To inspect what changed between two versions:

```bash
git diff --name-only v0.1.0-phase1 HEAD
```
