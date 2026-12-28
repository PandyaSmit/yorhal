# Yorhal

Private Android monorepo for personal, offline-first applications under `io.github.pandyasmit.yorhal.*`.

## Layout

```text
yorhal/
├── apps/
│   └── qylak/             # Offline encrypted vault (io.github.pandyasmit.yorhal.qylak)
├── core/
│   ├── crypto/            # Pure Kotlin/JVM AES-256-GCM + Argon2id envelope primitives
│   ├── crypto-android/    # Android Keystore + Class 3 BiometricPrompt wrapper
│   ├── storage/           # Atomic file storage, bounded prefs, monotonic lockout tracker
│   └── design/            # Material 3 Expressive theme, motion, backdrop, shared components
├── docs/                  # Format specs, branching guide, ADRs
└── gradle/                # Single version catalog (libs.versions.toml) + wrapper
```

## Branching

- Active work lives on **`development`** (via short-lived `feat/*` and `fix/*` branches).
- **`main`** only receives milestone promotions.
- No permanent per-app branches — every app is a folder sharing `:core:*` instantly.

See `docs/` once populated on `development`.
