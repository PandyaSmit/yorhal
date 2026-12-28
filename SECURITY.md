# Security Policy

## Reporting a Vulnerability

Please **do not** open a public issue for security vulnerabilities.

Instead, report vulnerabilities privately through **GitHub Security Advisories** (`Security` → `Report a vulnerability` on this repository). Include:
- Affected app and version (for example, `Qylak v1.1.2`)
- Android version and device model
- Minimal reproduction steps and expected impact

## Supported Versions

| App | Version | Security Fixes |
| --- | --- | --- |
| Qylak | `1.1.x` | Yes |
| Qylak | `< 1.1.0` | No — please upgrade |

## Security Model & Known Limitations (Qylak)

- **Offline-only design:** `INTERNET`, `ACCESS_NETWORK_STATE`, and `CAMERA` permissions are stripped from the manifest and verified in CI.
- **No third-party audit:** Qylak is a personal utility project and has not undergone an independent cryptographic or penetration-testing audit.
- **No password recovery:** There is no server or reset link. If you lose both your master passphrase and all encrypted backups, your vault cannot be recovered.
- **Unencrypted exports:** Bitwarden JSON and Browser CSV exports contain plaintext secrets. Delete them immediately after migrating to another manager.
- **Optional verification bypass:** Enabling *Skip verification while unlocked* removes the extra PIN/biometric prompt for viewing, copying, and editing CVVs/PINs while the vault is already open. Leave it off if you hand your unlocked phone to others.
- **Device compromise:** On rooted devices or devices with OS-level malware, decrypted secrets held in memory while unlocked may be readable by privileged processes.
