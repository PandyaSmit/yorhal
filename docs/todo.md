# Yorhal TODOs

## Qylak — Next Release

- [ ] **In-app release notes** — Show release notes for the installed/updated version inside Qylak (e.g., accessible from `SEC → About & Security` and/or shown once after upgrading to a new version).
  - *Status:* Queued — **do not implement until explicitly requested.**
- [ ] **Copy + reveal when tapping Card PIN / CVV** — Tapping the `CVV` or `CARD PIN` footer cells on a card should both reveal and copy the value to the clipboard (currently they only call `onRevealCvv` / `onRevealPin` instead of `onCopyCvv` / `onCopyPin` in `CardVisuals.kt`).
  - *Status:* Queued — **do not implement until explicitly requested.**
