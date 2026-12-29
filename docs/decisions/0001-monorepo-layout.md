# ADR 0001 — Single-Branch Folder Monorepo & Pure-JVM Crypto

- **Status:** Accepted
- **Date:** 2026-12-28

## Context

Yorhal will house multiple personal Android applications sharing design tokens, encryption primitives, and local storage infrastructure. Branch-per-app models require merging shared fixes across permanent branches indefinitely.

## Decision

1. Use a **folder-per-app monorepo** under `apps/<app>/` with shared libraries under `core/*`.
2. Keep one Gradle version catalog at `gradle/libs.versions.toml` and commit the Gradle wrapper for reproducible builds.
3. Split cryptography into:
   - `:core:crypto` — pure Kotlin/JVM (no Android SDK dependency) for fast host tests and reuse outside Android.
   - `:core:crypto-android` — Android Keystore and `BiometricPrompt` (`BIOMETRIC_STRONG`) integration.
4. Keep `:core:storage` pure JVM so atomic writes, bounded JSON prefs, and monotonic lockout logic can be unit-tested on the host with injectable clocks.
5. Keep `:core:*` completely app-agnostic — apps may depend on `:core:*`, never vice versa, and apps never depend on one another.
6. *(Updated 2026-12-29)* Use **trunk-based development on `main`** with short-lived `feat/*`, `fix/*`, and `chore/*` branches so each app releases independently without blocking others (retiring the shared `development` branch).

## Consequences

- Shared bug fixes in `:core:*` immediately benefit every app.
- Path-filtered CI avoids rebuilding unaffected apps.
- If an app ever needs to be open-sourced independently, `git filter-repo --path apps/<name> --path core --path gradle` extracts it with history intact.
