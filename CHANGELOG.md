# Changelog

All notable changes to apps in the **Yorhal** monorepo are documented here.

## Qylak

### v1.1.5 (versionCode 10)
- **Home-screen one-tap copy:** Tapping any row on the `VAULT` home screen or in search/audit results now copies its primary secret directly (PIN, password, card number, key, or note) with haptic feedback and sensitive clipboard auto-clear.
- **Card PIN under `PINS` filter:** When the `PINS` chip is active on the home screen, card rows display `CARD PIN` and copy the card's PIN directly (respecting *Skip verification while unlocked*).
- **Dedicated Edit button:** Each row has a compact pencil icon button on the right to open the editor without accidental edits.

### v1.1.4 (versionCode 9)
- **Card CVV & PIN copy + reveal:** Tapping the `CVV` or `CARD PIN` footer cells on a card now copies the value (with sensitive auto-clear) and reveals it for 20s; tap again while visible to hide early.
- **In-app release notes:** Added offline `ReleaseNotesDialog` accessible from `SEC → MORE → RELEASE NOTES` and `About & Security → WHAT'S NEW`, plus a one-time summary popup after updating (`AppPrefs.lastSeenVersion`).

### v1.1.3 (versionCode 8)
- **Critical fix:** Fixed encrypted `.qylak.json` backup import falsely failing with *"Wrong backup passphrase or damaged file"* when the backup contained at least one `LOGIN` item (the single-line decrypted JSON contained `"url"`, `"username"`, and `"password"`, which erroneously triggered the CSV heuristic).
- Skipped CSV/Bitwarden heuristics completely for decrypted Qylak backups (`sourceEncrypted = true`) and guarded `InteropCodecs.isLikelyCsv()` against JSON inputs.
- Improved decrypt error messages so wrong passphrase, payload tampering, and format errors are reported distinctly.
- Added password visibility toggle and disabled autocorrect in both Export and Decrypt backup passphrase dialogs.
- Added end-to-end encrypted backup round-trip regression tests.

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

## Siqor

### v0.3.3 (versionCode 6)
- **First signed GitHub Release:** Added isolated `siqor-v*` release workflow and scoped `REQUIRE_RELEASE_SIGNING` per app module.

### v0.3.2 (versionCode 5)
- Added unified **Device Manager** across `NET → LAN` and `HOTSPOT → Connected Devices` with persistent per-network nicknames, trust flags (`TRUSTED` / `UNKNOWN` / `WATCH`), `NEW` badges, and OS-supported router/tethering actions.

### v0.3.1 (versionCode 4)
- Fixed Android 12+ SSID lookup (`FLAG_INCLUDE_LOCATION_INFO` + `"Turn On Location"` state), added Keystore-encrypted per-SSID saved Wi-Fi passwords (visible inside Share QR and Connection Details), and added tappable Link Health breakdown dialog.

### v0.3.0 (versionCode 3)
- Added 1-tap Speed Test shortcuts, BSSID roaming event log & channel congestion snapshots, ICMP Traceroute, Hotspot session tags & thermal/battery peaks, `4×1` `SiqorGlanceWidget`, and offline Diagnostics Report export.

### v0.2.0 (versionCode 2)
- Added `NET` diagnostics tab (LAN scanner + 10-port probe, Ping/Jitter sparkline, user-initiated Cloudflare Speed Test, raw UDP/53 DNS lookup, Wake-on-LAN) and Hotspot Tx/Rx rate sparkline.

### v0.1.0 (versionCode 1)
- Initial Wi-Fi analyzer (2.4 / 5 / 6 GHz channels, DFS/PSC, IE decoder, OUI lookup, security & health scoring), built-in ISO/IEC 18004 QR generator, and Hotspot workbench (Mode A watchdog + Quick Settings tile; Mode B local-only hotspot).
