# Branching & Releases

## Branches

- **`development`**: Primary integration branch for day-to-day work across apps and `:core:*`.
- **Short-lived work branches**: `feat/<scope>-<desc>`, `fix/<scope>-<desc>`, `chore/<scope>-<desc>` — branched from and merged back into `development`.
- **`main`**: Milestone branch only. Promoted from `development` when an app reaches a stable release point.
- No permanent per-app branches.

## APK Delivery (Early Development)

During active feature phases (before `v1.0.0`):
1. Build the APK locally/in CI from `development`.
2. Run unit tests and verify zero unexpected permissions (e.g. no `INTERNET` on offline apps).
3. Upload the build artifact to Google Drive (`Yorhal/Qylak`) for on-device testing.

## Tagged Releases (Planned for v1.0.0+)

Once an app reaches significant stability, add `.github/workflows/release.yml` using:
- Application ID: `io.github.pandyasmit.yorhal.<app>`
- Tag format: `<app>-v<major>.<minor>.<patch>` (e.g. `qylak-v1.0.0`)
- Per-app signing alias inside the release keystore
- Release workflow builds **only** the tagged app, verifies permissions + signature, computes SHA-256, and attaches APK + `.sha256` to that GitHub Release.
