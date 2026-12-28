# Contributing to Yorhal

## Monorepo Rules

- **`development`** is the primary integration branch.
- **`main`** only receives milestone promotions.
- Keep work on short-lived branches (`feat/<scope>-<desc>`, `fix/<scope>-<desc>`, `chore/<scope>-<desc>`).
- Keep `:core:*` modules app-agnostic and reusable across Yorhal apps.
  - `:core:crypto` and `:core:storage` stay pure Kotlin/JVM (no Android dependencies).
- Offline apps like **Qylak** must never add `INTERNET`, `ACCESS_NETWORK_STATE`, `CAMERA`, or telemetry SDKs.

## Local Verification

```bash
./gradlew :core:crypto:test :core:storage:test :apps:qylak:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:qylak:assembleRelease --no-daemon --console=plain
```

Check APK permissions before submitting changes to `apps/qylak`:

```bash
aapt2 dump permissions apps/qylak/build/outputs/apk/release/qylak-release.apk
```

Only `USE_BIOMETRIC`, `USE_FINGERPRINT`, `HIDE_OVERLAY_WINDOWS`, and AndroidX's `DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION` should appear.
