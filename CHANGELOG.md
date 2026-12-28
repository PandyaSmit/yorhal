# Changelog

All notable changes to apps in the **Yorhal** monorepo are documented here.

## Qylak

### v1.1.2 (versionCode 7)
- Added opt-in **Skip verification while unlocked** toggle in `SEC → UNLOCK & PASSWORDS` (off by default) to view, copy, and edit CVVs/PINs directly once the vault is open. High-risk actions (exports, passphrase change, PIN management) still require verification.
- Added public-readiness hygiene: `LICENSE` (MIT), `SECURITY.md`, `CONTRIBUTING.md`, `CHANGELOG.md`, stricter CI permission allowlist, tag-triggered `release.yml`, and `REQUIRE_RELEASE_SIGNING=true` build guard.
- Scrubbed personal placeholder data from sample items and unit tests.

### v1.1.1 (versionCode 6)
- Renamed home layout options to plain-English **`COMPACT`** and **`GRID`**, and corner options to **`CHAMFER`**, **`SHARP`**, and **`ROUNDED`**.
- Renamed ecosystem Ocean Dark theme to **`OCEAN`** and removed all legacy naming references.
- Applied active theme colors cohesively across category grid tiles and credit card faces (classic vibrant gradients apply only when `OCEAN` is selected).
- Removed technical jargon from everyday screens and added an **`About & Security`** dialog for crypto, offline, and hardware-security specs.

### v1.1.0 (versionCode 5)
- Shipped Yorhal Tactical UI v2 across `:core:design` and `:apps:qylak` with 8 WCAG AA+ themes, docked 4-tab navigation (`VAULT`, `CARDS`, `GEN`, `SEC`), full `1.586:1` card faces with scramble-reveal, integrated Backup & Interop in `SEC`, and the `EditorSheet` dirty-edit swipe guard.

### v1.0.2 (versionCode 4)
- Matched launcher icon shield to in-app emblem, fixed category tile gradient rendering, and hardened Android Keystore TEE biometric unlock + `saveMutex` concurrency fixes.
