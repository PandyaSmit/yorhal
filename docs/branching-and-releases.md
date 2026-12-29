# Branching & Releases

Yorhal uses **trunk-based development** on `main` so apps release independently without blocking each other.

## Branches

- **`main`**: The single permanent branch. Always kept releasable. Every app is released independently via tags (`<app>-v<major>.<minor>.<patch>`).
- **Short-lived work branches**: `feat/<app>-<desc>`, `fix/<app>-<desc>`, `chore/<scope>-<desc>` — branched from `main` and merged back into `main` via PR when ready.
- No long-lived `development` branch and no permanent per-app branches.

## Working on an Unreleased App Alongside Live Apps

- Keep in-progress work on its own branch (e.g., `feat/expense-tracker-phase1`), periodically merging/rebasing from `main`.
- Fixes or features for an existing app (e.g., `fix/siqor-scan`) branch from `main`, merge straight into `main`, and tag `siqor-v0.3.4` — completely independent of the unreleased app.
- If an unreleased app is merged into `main` early (so its branch doesn't go stale), **code on `main` does not mean released**: only tags trigger `.github/workflows/release.yml`, and only live apps appear on GitHub Pages and `README.md`.
- Keep changes to `:core:*` backwards-compatible. Path-filtered CI runs verification for every app whenever `core/**` changes.

## Early / Preview Builds (Before v1.0.0)

1. Build the APK from the feature branch for on-device testing.
2. Run unit tests and verify permissions.
3. Upload preview APKs to Google Drive (`Yorhal/<App>`) if desired.

## Tagged Releases

Once an app version is ready to ship:

- Application ID: `io.github.pandyasmit.yorhal.<app>`
- Tag format: `<app>-v<major>.<minor>.<patch>` (e.g. `qylak-v1.1.4`, `siqor-v0.3.3`)
- Per-app signing alias inside the release keystore (`yorhal-release.jks`)
- `.github/workflows/release.yml` builds **only** the tagged app, verifies its exact permission allowlist and signature, computes SHA-256, and attaches APK + `.sha256` to that GitHub Release.
- Release tags matching `*-v*` are protected from deletion, updates, and force-pushes.
