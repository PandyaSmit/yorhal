# `yorhal-envelope-v1` Format Specification

Reusable encrypted file envelope implemented in `:core:crypto` for Yorhal applications.

## Design Goals

- **App-isolated encryption:** Every envelope declares a `schema` string (for example, `qylak-vault-v1`) that is bound into AES-256-GCM Associated Authenticated Data (AAD). An envelope created for one Yorhal app cannot be silently decrypted by another.
- **Zero plaintext metadata leaks:** Item counts, labels, notes, and app-specific settings remain strictly inside the encrypted `payload`.
- **Hostile-input resistance:** Streaming JSON nesting-depth checks, strict Base64/IV/tag lengths, and bounded Argon2id parameters protect devices from OOM or stack-overflow attacks during imports.

## Envelope Structure

```json
{
  "format": "yorhal-envelope-v1",
  "version": 1,
  "schema": "qylak-vault-v1",
  "kdf": {
    "algorithm": "argon2id",
    "saltB64": "<32 bytes Base64>",
    "memoryKiB": 47104,
    "iterations": 2,
    "parallelism": 1
  },
  "passwordSlot": {
    "ivB64": "<12 bytes Base64>",
    "wrappedDekB64": "<48 bytes Base64: 32-byte DEK + 16-byte GCM tag>"
  },
  "biometricSlot": {
    "keyAlias": "yorhal_bio_kek_<16 hex chars>",
    "ivB64": "<12 bytes Base64>",
    "wrappedDekB64": "<48 bytes Base64: 32-byte DEK + 16-byte GCM tag>"
  },
  "payload": {
    "ivB64": "<12 bytes Base64>",
    "ciphertextB64": "<>=16 bytes Base64: ciphertext + 16-byte GCM tag>"
  },
  "updatedAt": "2026-12-28T07:00:00Z"
}
```

`biometricSlot` is optional and omitted when biometric unlock is disabled or when exporting portable backups.

## Cryptographic Primitives

- **Cipher:** `AES/GCM/NoPadding`, 256-bit key, 96-bit (12-byte) random IV, 128-bit authentication tag.
- **DEK:** 32 random bytes per vault/backup envelope (`SecureRandom`).
- **Default KDF:** Argon2id v1.3 via BouncyCastle (`bcprov-jdk18on`, **never** registered globally as a JCA provider):
  - `memoryKiB = 47_104` (~46 MiB)
  - `iterations = 2`
  - `parallelism = 1`
  - `salt = 32 random bytes`
- **Accepted Import KDF Bounds:**
  - `argon2id`: salt `16..64` bytes, `memoryKiB` `8_192..98_304`, `iterations` `1..10`, `parallelism` `1..4`, `memoryKiB * iterations <= 524_288`.
  - `pbkdf2-sha256` (read-only legacy support if needed): salt `16..64` bytes, `iterations` `100_000..1_200_000`.
  - New envelopes always require `argon2id`.

## AAD Construction

- **Password slot:** `yorhal-envelope-v1|v1|<schema>|pw|<algorithm>|<saltB64>|<memoryKiB>|<iterations>|<parallelism>`
- **Biometric slot:** `yorhal-envelope-v1|v1|<schema>|bio|<keyAlias>`
- **Payload:** `yorhal-envelope-v1|v1|<schema>|payload|<saltB64>`

## Key & Memory Hygiene

- Passphrases are accepted as `CharArray`, converted to temporary UTF-8 byte buffers, and zeroed in `finally`.
- Derived KEKs, DEKs, and decrypted plaintext buffers are zeroed immediately after use where ownership ends.
- JSON nesting depth is capped at `32` before calling `org.json`.
