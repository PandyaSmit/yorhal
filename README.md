# Yorhal

Android monorepo for personal, offline-first utilities under `io.github.pandyasmit.yorhal.*`.

## Layout

```text
yorhal/
├── apps/
│   └── qylak/             # Offline encrypted vault (io.github.pandyasmit.yorhal.qylak)
├── core/
│   ├── crypto/            # Pure Kotlin/JVM AES-256-GCM + Argon2id envelope primitives
│   ├── crypto-android/    # Android Keystore + Class 3 BiometricPrompt wrapper
│   ├── storage/           # Atomic file storage, bounded prefs, monotonic lockout tracker
│   └── design/            # Shared Yorhal Tactical UI v2 theme, motion, and components
├── docs/                  # Format specs, branching guide, ADRs, TODOs
├── site/                  # Static GitHub Pages site (all 8 Yorhal themes)
└── gradle/                # Single version catalog (libs.versions.toml) + wrapper
```

## Qylak

An offline vault for cards, logins (with live 2FA codes), PINs, keys, and notes.

- **Zero network permissions** (`INTERNET` and `ACCESS_NETWORK_STATE` removed in the manifest and verified in CI).
- **Strong local encryption:** Argon2id key derivation + AES-256-GCM authenticated encryption with a per-vault Data Encryption Key.
- **Biometric unlock & optional quick PIN** for viewing/copying CVVs and PINs (or skip extra prompts while already unlocked).
- **Tactical UI v2:** 8 WCAG AA+ themes (`MONO`, `CYAN`, `AMBER`, `MINT`, `LIGHT`, `OCEAN`, `LUX`, `TERRA`), switchable corner styles (`CHAMFER`, `SHARP`, `ROUNDED`), switchable home layouts (`COMPACT`, `GRID`), and full `1.586:1` card previews.
- **Local backup & interop:** Encrypted `.qylak.json` export/import plus Bitwarden JSON and Browser CSV support.
- **Everyday hardening:** `FLAG_SECURE` screenshot blocking, clipboard auto-clear timer, auto-lock timeout, and dirty-edit swipe guard in the editor.

See [SECURITY.md](SECURITY.md) for the security model and known limitations.

**Latest Release:** [`qylak-v1.1.3`](https://github.com/PandyaSmit/yorhal/releases/tag/qylak-v1.1.3) — Signing cert SHA-256: `8b89c3aa2c0aa34c048beaf23f156526ca3f9893ccf8e4821a15289b180236fa`.

## Build & Test

Requires **JDK 21** (or 17+) and the Android SDK (`compileSdk 35`, `minSdk 26`).

```bash
./gradlew :core:crypto:test :core:storage:test :apps:qylak:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:qylak:assembleRelease --no-daemon --console=plain
```

> **Note on signing:** Local builds without `YORHAL_KEYSTORE_*` environment variables fall back to debug signing for sideloading. Tagged CI releases set `REQUIRE_RELEASE_SIGNING=true` and fail if release keystore secrets are missing.

Verify Qylak permissions on the built APK:

```bash
aapt2 dump permissions apps/qylak/build/outputs/apk/release/qylak-release.apk
```

## GitHub Pages

The static website in [`site/`](site/) deploys via [`.github/workflows/pages.yml`](.github/workflows/pages.yml) to `https://pandyasmit.github.io/yorhal/` once the repository is public and **Settings → Pages → Source** is set to **GitHub Actions**.

## Branching & Documentation

- Active work lives on **`development`** (via short-lived `feat/*` and `fix/*` branches).
- **`main`** only receives milestone promotions.
- See [docs/branching-and-releases.md](docs/branching-and-releases.md), [docs/envelope-format.md](docs/envelope-format.md), [docs/todo.md](docs/todo.md), [CONTRIBUTING.md](CONTRIBUTING.md), and [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)
