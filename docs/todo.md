# Yorhal TODOs

## Qylak — Next Release (`v1.1.4` — Complete)

- [x] **In-app release notes** — Added `ReleaseNotesDialog` accessible from `SEC → MORE → RELEASE NOTES` and `About & Security → WHAT'S NEW`, plus a one-time summary popup after updating (`AppPrefs.lastSeenVersion`).
  - *Status:* Done in `v1.1.4`.
- [x] **Copy + reveal when tapping Card PIN / CVV** — Tapping the `CVV` or `CARD PIN` footer cells in `CardVisuals.kt` now calls `onCopyCvv()` / `onCopyPin()`, which copies to the clipboard (sensitive auto-clear) and reveals for 20s (tap again while shown to hide early).
  - *Status:* Done in `v1.1.4`.
