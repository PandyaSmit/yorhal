# Contributing to Yorhal

## Monorepo Rules

- **`main`** is the single permanent branch and stays releasable.
- Keep work on short-lived branches (`feat/<app>-<desc>`, `fix/<app>-<desc>`, `chore/<scope>-<desc>`) branched from and merged back into `main`.
- Apps release independently via `<app>-v<major>.<minor>.<patch>` tags (never by batching multiple apps onto a shared staging branch).
- Keep `:core:*` modules app-agnostic, backwards-compatible, and reusable across Yorhal apps.
  - `:core:crypto` and `:core:storage` stay pure Kotlin/JVM (no Android dependencies).
- Offline apps like **Qylak** must never add `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, or telemetry SDKs.

## Local Verification

```bash
# Qylak
./gradlew :core:crypto:test :core:storage:test :apps:qylak:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:qylak:assembleRelease --no-daemon --console=plain

# Siqor
./gradlew :core:storage:test :apps:siqor:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:siqor:assembleRelease --no-daemon --console=plain
```

Check APK permissions before submitting changes:

```bash
aapt2 dump permissions apps/qylak/build/outputs/apk/release/qylak-release.apk
aapt2 dump permissions apps/siqor/build/outputs/apk/release/siqor-release.apk
```

- **Qylak** allows only: `USE_BIOMETRIC`, `USE_FINGERPRINT`, `HIDE_OVERLAY_WINDOWS`, and AndroidX's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION`.
- **Siqor** allows only its CI-verified 13-permission list, with `NEARBY_WIFI_DEVICES` retaining `usesPermissionFlags='neverForLocation'`.
