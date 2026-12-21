# KamiAuth: app guide

KamiAuth is an offline Android authenticator. It stores account setup keys on the device and generates time-based (TOTP) or counter-based (HOTP) codes locally. It does not need a KamiAuth login, server, or network connection. The app currently requires Android 8.0 (API 26) or newer.

## Where to find things

| Area | What you can do |
| --- | --- |
| Home | Search issuer, account label or tags; tap a card to copy its current code; long-press for Edit, Share, QR, Delete or Details. The `+` menu opens camera, gallery or manual entry. Known issuers can display bundled logos; the logo is a label, not proof of identity. |
| Add or edit | Review a single setup QR before saving. Enter TOTP/HOTP parameters, notes, and tags. In Account details, advance HOTP explicitly and change position for Custom sorting. Copying does not advance the counter. |
| Data & Backup | Create and restore encrypted `.kami` files; import from file, camera, gallery or a setup link; review duplicates and invalid records before saving; export OTP text or KamiAuth JSON; transfer to another KamiAuth device by QR. See [supported formats and evidence](../IMPORT_COMPATIBILITY.md). |
| Duplicate accounts and Trash | Review exact duplicate setups without merging them automatically. Deleted entries can be restored for 30 days; expired entries are removed while the app runs. Trash does not show codes. |
| Settings → Security | Choose app lock and lock timing. Biometric/device options depend on Android enrollment. Screenshot protection and, where supported, a separate Recents-preview control are available. |
| Settings → Appearance and General | Pick from five themes or follow Android, configure card identity/density and OTP visibility, change sorting or enable copy haptics. Quick Settings tile instructions are under General. Hiding a code does not disable copy. |
| Settings → Support and About | Find contact emails, issues, community links, optional external support pages, version information, privacy information and attribution. KamiAuth does not collect payment itself. |

## Vault and backup boundaries

- Room stores encrypted account payloads. Android Keystore backs local encryption; DataStore saves app preferences. Neither is an external backup.
- Encrypted KamiAuth backups contain active accounts, notes and tags. They do not include Trash, app preferences or usage counts. Keep the backup password separately and test restore with non-sensitive data first. A successful write is not a promise of a provider's sync or durability.
- Plaintext exports, shared setup links, and QR codes contain reusable setup secrets, not just the code currently shown on Home. Use them only with a trusted recipient. Clipboard sensitivity flags do not prevent all clipboard access.
- There is no automatic/cloud backup, password reset, Steam code support, Android 7 support, or universal import from Microsoft Authenticator/Authy. Sign-in methods that are not TOTP/HOTP (push approval, passkeys, etc.) are outside the app's scope.
- Update with the same signing identity. Do not uninstall or clear app data to work around a signature mismatch. See the [device checklist](../DEVICE_TEST_CHECKLIST.md).

## Code map

`app/` owns Compose UI, navigation, settings, app lock, camera/QR and file interoperability. `otp/` owns the provisioning model and OTP generation. `storage/` owns the Room vault, duplicate checks and Trash, and `core/crypto/` owns Keystore-backed encryption. The legacy `auth/` and `backup/` modules are not linked into the app. `.github/workflows/ci.yml` builds, tests, signs and publishes; see [release policy](RELEASING.md).
