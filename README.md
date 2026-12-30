# Yorhal

Android monorepo for personal, local-first utilities under `io.github.pandyasmit.yorhal.*`.

## Layout

```text
yorhal/
├── apps/
│   ├── qylak/             # Offline encrypted vault (io.github.pandyasmit.yorhal.qylak)
│   └── siqor/             # Wi-Fi analyzer & hotspot workbench (io.github.pandyasmit.yorhal.siqor)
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
- **Tactical UI v2:** 8 WCAG AA+ themes (`MONO`, `CYAN`, `AMBER`, `MINT`, `LIGHT`, `OCEAN`, `LUX`, `TERRA`), switchable corner styles (`CHAMFER`, `SHARP`, `ROUNDED`), switchable home layouts (`COMPACT`, `GRID`), and full `1.586:1` card previews with tap-to-copy + reveal CVV & PIN.
- **Local backup & interop:** Encrypted `.qylak.json` export/import plus Bitwarden JSON and Browser CSV support.
- **Everyday hardening:** `FLAG_SECURE` screenshot blocking, clipboard auto-clear timer, auto-lock timeout, dirty-edit swipe guard in the editor, and in-app release notes.

See [SECURITY.md](SECURITY.md) for the security model and known limitations.

**Latest Release:** [`qylak-v1.1.5`](https://github.com/PandyaSmit/yorhal/releases/tag/qylak-v1.1.5)
- APK SHA-256: `9048831ad22becdcdf9b3b61385126f37193cc8bc471a52dd699d063eb0023d0`
- Signing cert SHA-256: `8b89c3aa2c0aa34c048beaf23f156526ca3f9893ccf8e4821a15289b180236fa`

## Siqor

A local-first Wi-Fi analyzer, network diagnostics kit, and dependable hotspot workbench.

- **Wi-Fi Analyzer:** 2.4 / 5 / 6 GHz channels, DFS/PSC awareness, overlap scoring, IE decoder (`RSN`, `PMF`, `11r/11k/11v`, WPS, BSS Load), 150+ OUI vendor lookup, Link Health breakdown, BSSID roaming log, and congestion snapshots.
- **Hotspot Workbench:** Watchdog foreground service, Quick Settings tile, live Tx/Rx sparkline, session tags with thermal/battery peaks, local-only hotspot mode, built-in ISO/IEC 18004 QR generator, and Keystore-encrypted saved Wi-Fi/hotspot passwords.
- **Network Tools & Device Manager:** LAN scanner + 10-port probe with persistent nicknames & trust flags (`TRUSTED`/`UNKNOWN`/`WATCH`), Ping/Jitter sparkline, ICMP Traceroute, raw UDP/53 DNS lookup, Wake-on-LAN, user-initiated Cloudflare Speed Test (`speed.cloudflare.com`), `4×1` home-screen widget, and offline diagnostics export.
- **Honest OS limits:** No fake single-client kick buttons on unrooted stock Android; provides router admin (`http://<gateway>`) and Tethering Settings shortcuts instead.

**Latest Release:** [`siqor-v0.3.3`](https://github.com/PandyaSmit/yorhal/releases/tag/siqor-v0.3.3)
- APK SHA-256: `498d5ddf33b3b1662983392c1527d2adc603058048bcb0ac3a63e29425d720e3`
- Signing cert SHA-256: `4997331f614a7ed2bd202f063cf8a61efbc2395bc32ece6e3ae0103843a383a0`

## Build & Test

Requires **JDK 21** (or 17+) and the Android SDK (`compileSdk 35`, `minSdk 26`).

```bash
# Qylak
./gradlew :core:crypto:test :core:storage:test :apps:qylak:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:qylak:assembleRelease --no-daemon --console=plain

# Siqor
./gradlew :core:storage:test :apps:siqor:testDebugUnitTest --no-daemon --console=plain
./gradlew :apps:siqor:assembleRelease --no-daemon --console=plain
```

> **Note on signing:** Local builds without `YORHAL_KEYSTORE_*` environment variables fall back to debug signing for sideloading. Tagged CI releases set `REQUIRE_RELEASE_SIGNING=true` (scoped per app module) and fail if that app's release keystore secrets are missing.

Verify permissions on built APKs:

```bash
aapt2 dump permissions apps/qylak/build/outputs/apk/release/qylak-release.apk
aapt2 dump permissions apps/siqor/build/outputs/apk/release/siqor-release.apk
```

## GitHub Pages

The static website in [`site/`](site/) deploys automatically via [`.github/workflows/pages.yml`](.github/workflows/pages.yml) to `https://pandyasmit.github.io/yorhal/`.

## Branching & Documentation

- **`main`** is the single permanent branch (always releasable) and triggers GitHub Pages deployments on `site/**` changes.
- Features, fixes, and unreleased apps live on short-lived branches (`feat/<app>-*`, `fix/<app>-*`, `chore/*`) merged independently into `main`.
- Releases are triggered per app by `<app>-v<major>.<minor>.<patch>` tags.
- See [docs/branching-and-releases.md](docs/branching-and-releases.md), [docs/envelope-format.md](docs/envelope-format.md), [docs/todo.md](docs/todo.md), [CONTRIBUTING.md](CONTRIBUTING.md), and [CHANGELOG.md](CHANGELOG.md).

## License

[MIT](LICENSE)
