# Authenticator migration compatibility

Scope: export files and QR payloads the user can legitimately open, not private app storage, cloud-account extraction, or bypassing backup passwords. “Baseline” is the state before this pass. OTP fields are imported; other vendors’ icons, folders, notes, passkeys and push credentials are not.

| Authenticator | Available route and structure | Baseline | This pass / blocker |
| --- | --- | --- | --- |
| [Google Authenticator](https://support.google.com/accounts/answer/1066447) | In-app transfer QR, `otpauth-migration://` protobuf; service enrollment uses standard `otpauth://` | Standard URI and one migration batch per confirmation | Keep both; no direct access to synced Google vaults |
| [Microsoft Authenticator](https://support.microsoft.com/en-us/authenticator/back-up-your-accounts-in-microsoft-authenticator) | Platform-matched app recovery; no documented portable OTP-seed file found | Service enrollment QR only | Re-enroll at the original service or use a retained enrollment QR; password CSV is not an OTP export |
| [Aegis](https://github.com/beemdevelopment/Aegis/blob/master/docs/vault.md) | JSON v1 with plaintext `db` or password slot (scrypt plus AES-GCM) | Plain supported | Add password-slot vaults; biometric-only/device-bound slots cannot be transferred |
| [2FAS](https://github.com/twofas/2fas-android) | `.2fas` JSON v4, `services` or password-protected `servicesEncrypted` | Both supported by fixtures | Keep v4 only; no claim for future schemas |
| [Authy](https://help.twilio.com/articles/19753631228315) | Authy backup/device sync; no documented portable OTP-seed export found | Unsupported | Re-enroll at original service; no device scraping or undocumented API |
| [andOTP](https://github.com/andOTP/andOTP) | Plain JSON array; password-encrypted binary and legacy/OpenPGP variants | Unsupported | Plain JSON and both binary versions tested. Choose the version explicitly for binary files. OpenPGP remains unsupported. |
| [FreeOTP](https://github.com/freeotp/freeotp-android) / [FreeOTP+](https://github.com/helloworld1/FreeOTPPlus) | FreeOTP Android backup varies by version; FreeOTP+ documented JSON `tokens` with signed-byte secrets | Unsupported | Add FreeOTP+ JSON; no Java object deserialization or support for FreeOTP encrypted/native containers |
| [Ente Auth](https://ente.com/help/auth/migration/export) | Official TXT (`otpauth` URI per line), HTML printable export, or encrypted JSON v1 (Argon2id + libsodium secretstream). No native unencrypted JSON export in the inspected [exporter](https://github.com/ente-io/ente/blob/main/mobile/apps/auth/lib/ui/settings/data/export_widget.dart). | TXT and encrypted JSON v1 | Adds embedded PNG QR decoding for the printable HTML layout. Extraction tested on the JVM; Android image decoding and real Ente HTML still need device verification. No document rendering or network requests. |
| [Proton Authenticator](https://github.com/ProtonMail/proton-authenticator) | Plain JSON v1 `entries[].content.uri`; password-protected JSON v1; [reference fixtures](https://github.com/ente-io/ente/tree/main/mobile/apps/auth/test/ui/settings/data/import/fixtures) | Only standard URIs/QR | Add plain and password-protected v1 where schema matches |
| [Bitwarden](https://bitwarden.com/help/export-your-data/) | Password Manager export: unencrypted vault JSON `items[].login.totp` and CSV `login_totp` | Unsupported | Add these extract-only routes; encrypted vaults and separate Authenticator app formats are not implied |
| Other Android/iOS/desktop apps | Standard enrollment QR, `otpauth://`, newline TXT, or an app-specific export | Standards supported | Files are detected by content; only listed schemas are recognized. Password-manager exports contain unrelated sensitive data. |

Upstream cross-checks: [Aegis importer implementations](https://github.com/beemdevelopment/Aegis/tree/master/app/src/main/java/com/beemdevelopment/aegis/importers), [Ente CLI decryption](https://github.com/ente-io/ente/blob/main/cli/pkg/authenticator/decrypt.go), and the [OTP URI format](https://github.com/google/google-authenticator/wiki/Key-Uri-Format). No cloud connection or account is needed to import into KamiAuth.

## Evidence and bounds

Checked against the [Aegis public importer fixtures at d5b5246](https://github.com/beemdevelopment/Aegis/tree/d5b5246efee1fa2c0cf2466e3df87a4f8b33a2f8/app/src/test/resources/com/beemdevelopment/aegis/importers), using the passwords from the corresponding DatabaseImporterTest. These counts are decoded records in a standalone JVM harness, before duplicate checks or Android storage:

| Fixture | Decoded | Reported unsupported/invalid |
| --- | ---: | ---: |
| `ente_auth.txt` | 6 | 1 Steam |
| `aegis_encrypted.json` | 6 | 1 |
| `andotp_plain.json` and `andotp_encrypted.bin` | 6 each | 1 each |
| `andotp_encrypted_old.bin` | 6 | 0 |
| `freeotp_plus.json` | 6 | 0 |
| `proton_authenticator.json` | 3 | 0 |
| `proton_authenticator_encrypted.json` | 3 | 1 |

`VendorImportTest.kt` and `TransferTest.kt` exercise representative fixtures including malformed records, repeated rows, and 2FAS v4. Bitwarden tests use synthetic login records in the documented layouts. Ente v1 encrypted JSON was tested with an independently generated Argon2id/secretstream fixture (native JVM test opt-in `kamiauth.testSodium=true`). A native Ente-generated encrypted export, large memory settings, Android ABI loading, and full UI imports still need verification. Ente stores the secretstream header in `encryptionNonce`; raw XChaCha20-Poly1305 AEAD is not an interchangeable decoder.

The file picker limits input to 4 MiB and 2,000 records. Ente’s [export KDF](https://github.com/ente/ente_crypto_dart/blob/b3f17aac6973b630aff663e4d9f7c6ee92334a62/lib/src/crypto_util.dart#L714-L765) starts at 1 GiB / 4 operations or 256 MiB / 16 operations on low-spec devices and may halve memory and double operations when deriving a key for a new export. Import uses the exact saved pair, never weaker substitutes. It accepts up to 1 GiB, 512 operations, and a 4 GiB memory-times-operations budget. On Android it also checks available native RAM before derivation and caps the budget at 256 MiB for low-RAM devices or 32-bit processes. A synthetic 64 MiB / 64-operations fixture exercises a profile the old policy rejected. Acceptance of the 1 GiB profile by the parser does not guarantee enough RAM, and Android execution of that profile is not yet verified.

Aegis imports allow up to four password slots and 64 MiB per scrypt working set; andOTP allows up to two million iterations. If the phone cannot unlock the Ente backup, use Ente Auth to export TXT, or use Ente’s official CLI on a trusted computer. TXT contains reusable provisioning URIs; protect it like the original secrets. Never commit personal test exports.
