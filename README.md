# KamiAuth

**An offline-first two-factor authenticator for Android 8.0 and newer.** KamiAuth generates time-based (TOTP) and counter-based (HOTP) sign-in codes on your phone. You don't need a KamiAuth account, a network connection or a cloud service to use your vault.

[Download the APK](https://github.com/thekami-co/KamiAuth/releases/latest) · [Google Play](https://play.google.com/store/apps/details?id=com.auth.thekami) · [How to use KamiAuth](https://blog.thekami.tech/posts/kamiauth-how-to-use) · [Report a bug](https://github.com/thekami-co/KamiAuth/issues) · [Contribute](#contributing)

**Source available:** You can inspect the code, build it privately and submit improvements. The [license](LICENSE) restricts redistribution and reuse in other products.

**Moving from another authenticator?** [Check the supported formats](#import-compatibility) and keep your old authenticator until you have successfully signed in with KamiAuth.

## Install and update

| Where you installed it | How to update |
| --- | --- |
| Google Play | Use Google Play or the in-app update prompt. Play Store settings control automatic installation. |
| GitHub Releases | Open **Assets** on the [latest release](https://github.com/thekami-co/KamiAuth/releases/latest), download `KamiAuth-v<version>.apk` and open it on your phone. Install updates over the existing app. |

The `.aab` is an Android App Bundle for distribution. The source archives are for developers. Neither is a phone installer.

**If Android reports a signature mismatch, stop.** Don't uninstall the app or clear its data. Make an encrypted backup and check that the update came from the same distribution channel. Uninstalling can permanently remove your local vault.

## Add your first account

1. On the website or app you're protecting, open its security settings and choose **Authenticator app** for two-factor authentication. Save any recovery codes somewhere safe.
2. In KamiAuth, tap **Continue** and scan the setup QR, pick a saved QR image, or select **Enter manually** and enter the setup key. If you're migrating, choose **Import or restore** instead.
3. Check the service and account details, then save. Tap the account card to copy the current code and enter it on the service to finish enrollment.
4. [Make an encrypted backup](#back-up-and-restore) before relying on this phone as your only authenticator.

## Everyday use

| Task | What to do |
| --- | --- |
| Copy a code | Tap a card. TOTP codes refresh with time. Copying an HOTP code does not advance its counter; advance it explicitly when needed. |
| Manage accounts | Touch and hold a card to select it. Edit, share or show a QR for one account. Choose **More** or select multiple cards to pin, tag or move them to Trash together. |
| Find and organize | Search by service, account or tag. Sort by name, usage or date, or choose **Custom** to arrange cards yourself. Review duplicates in **Settings → Data & Backup**. |
| Change the layout | In **Settings → Theme**, choose Device, Dark or Light. All three support wallpaper colors on Android 12+. Adjust card spacing, labels and logos here too. Supported Android 13+ launchers can theme the Keytail app icon. |
| Control visibility | In **Settings → General**, choose whether to show usernames, current codes and next codes. Hiding the current code also hides the next one. Configure haptics, startup search and minimize-on-copy here. |
| Add accounts quickly | Edit Android Quick Settings and add **KamiAuth** (the cat with a plus). Tap the tile to scan a QR, choose an image or enter a setup key. |
| Open Settings | Swipe right on Home or tap the menu icon. Tap **Search settings** to type or pick a suggestion. Pull down from the top of the results or use Android Back to return to the menu. Swipe left on the menu to return to Home. |
| Go back one page | On a Settings subpage or account screen, drag right to preview the previous page. Drag back to cancel, or release past halfway to return. You can also use the Back button. |
| Reach Trash and Recovery | Scroll down the list to shrink the floating buttons, then reverse direction to bring them back. Hide the Trash shortcut in **Settings → General**. Open **Settings → Recovery** or search for Recovery in Settings. |
| Undo a deletion | Open **Settings → Data & Backup → Trash** and restore the account within 30 days. Emptying Trash or permanently deleting an entry cannot be undone in the app. |

## Back up and restore

KamiAuth has no automatic cloud backup. A backup is a **snapshot**: make a new one after adding accounts or changing important details.

1. Open **Settings → Data & Backup → Create secure backup**. Choose a strong backup password and save the encrypted Aegis vault. The `.json` extension describes the container; account data inside it is encrypted.
2. Keep a copy away from the phone and store the password separately. Large vaults use numbered files with a common set identifier. Save **every part** separately and keep them together. If you cancel or a part cannot be verified, keep your previous backup and start again.
3. On the destination device, choose **Import or restore** during setup, or **Settings → Data & Backup → Import accounts**. Select the file, enter the backup password and review the entries before saving. Older `.kami` backups still work here.
4. For a numbered backup, repeat import for each part using the same password. New sets display an identifier and session progress in review. Check the set even if files have been renamed. Verify sign-in before erasing the original device.

The file includes active OTP accounts, notes and tags. It does not include Trash, app preferences or custom icons. **The backup password is separate from the app lock.** There is no password reset for an encrypted backup. If you lose access to both the vault and its backup, use each service's recovery codes or contact that service.

## App PIN

In **Security → Unlock method**, choose **PIN** and confirm six digits or switch to four. Hold backspace to clear the keypad. Repeated mistakes increase the wait between attempts. If you enable biometric unlock, enrolled biometrics can also confirm exports and PIN changes. Android chooses the available biometric. Without a working unlock method, use your separate encrypted backup on another device.

## Import compatibility

**Import accounts** opens the file picker directly. KamiAuth reads the contents locally and asks for a password when needed. Encrypted andOTP files have no unique signature; confirm the source if prompted. Review skipped, invalid and duplicate entries before you retire the source app.

| Source | Supported input |
| --- | --- |
| KamiAuth | Encrypted `.kami` v1, KamiAuth JSON v1 and KamiAuth transfer QR codes |
| Standard OTP | `otpauth://` setup links, QR codes or text with one URI per line |
| Google Authenticator | Scan every QR in a transfer, in any order. Review all accounts together after the last missing part arrives. |
| Ente Auth | TXT, printable HTML with embedded QR images and encrypted JSON v1 |
| 2FAS | Plain JSON schemas 1–4 or password-protected v4 |
| Aegis | Vault v1 JSON with database versions 1–3; encrypted vaults need a password slot |
| Proton Authenticator | Version 1 exports, plain or encrypted |
| andOTP | Plain JSON and supported current or legacy encrypted binary backups |
| FreeOTP+ | JSON export |
| Bitwarden | Supported OTP fields in unencrypted JSON or CSV exports |

**Review next issue** takes you to ambiguous entries. If an export contains conflicting HOTP counters, choose the entry matching the original device or skip the group. Existing counters are never advanced by import. For an exact duplicate, you can opt in to merging new notes and tags; keeping existing details is the default.

Each imported file is limited to **4 MiB** and **2,000 entries**. Use **Create secure backup** for larger vaults: the app splits them into independently encrypted files that fit both limits. Direct Authy and Microsoft Authenticator vault imports, push approvals and passkeys aren't supported.

### Moving accounts to another app

In **Settings → Data & Backup → Export accounts**, choose the destination and review your selection. Aegis and Proton use an encrypted Aegis file. For 2FAS, FreeOTP+ and Bitwarden choose Aegis in the receiving app. Ente uses text links and andOTP uses its own plain backup. These unprotected files require confirmation. For Google Authenticator or another QR scanner, scan one setup code at a time. The animated multi-frame transfer is for KamiAuth only.

Compare the number of accounts, labels, codes and HOTP counters before retiring the original. In particular, Bitwarden Authenticator’s Aegis importer can reject a file with HOTP. The 2FAS Android Aegis importer can skip TOTP periods outside 10, 30, 60 and 90 seconds or digits outside 6–8. Support varies by version. Plaintext exports omit private notes, tags and logo settings.

**Setup links, transfer QR codes and plaintext exports can contain reusable secrets.** Anyone who obtains them may be able to generate future codes. A Bitwarden export can also contain passwords. Use a trusted device, avoid sharing screenshots and remove unneeded plaintext copies after migration.

## Security and privacy

- **Vault:** KamiAuth stores encrypted account data locally in Room. Android Keystore protects the device key used for AES-256-GCM encryption. New Aegis v1 backups use scrypt and AES-256-GCM. Legacy `.kami` v1 backups use PBKDF2-HMAC-SHA256 (600,000 iterations) and AES-GCM.
- **App lock:** On a new installation, app lock is off and screenshot protection is on. Choose **Settings → Security → Unlock method** to set an app password or a supported device authentication method. Configure auto-lock and recent-apps privacy there. Keep a backup before changing access settings.
- **Camera and files:** Camera access is for QR scanning. You can enter a key manually or select a QR image instead. Android's file picker lets you choose where to read and save backups.
- **Website logos:** Downloads are automatic. On first setup or upgrade, KamiAuth shows a notice before loading account logos. The previous download switch no longer applies. KamiAuth matches service names locally using [2FA Directory](https://2fa.directory/) data. For cards displaying logos, it requests missing images from `icons.bitwarden.net` for matched domains or the website domain you enter under advanced account options. This reveals the domain and your IP address to that service. The request does not include the account name, password, setup key or OTP. Downloaded images are kept in private app storage for offline use and survive clearing the cache. Clearing app data or uninstalling removes them. Domain overrides and downloaded logos are not part of `.kami` backups.
- **Network:** Automatic update checks are on by default. Play installations use Google Play; other installations check the public GitHub latest-release endpoint. These checks do not send vault entries, OTP codes or keys. Turn them off in **Settings → App updates**. External help and project links open outside KamiAuth.

[Privacy policy](https://blog.thekami.tech/posts/kamiauth-privacy-policy) · [Terms of service](https://blog.thekami.tech/posts/kamiauth-terms)

## Troubleshooting

| Problem | Try this |
| --- | --- |
| A time-based code is rejected | Enable automatic date and time on Android. Confirm the account, wait for a fresh code and check that enrollment was completed on the service. |
| An HOTP code is rejected | Check whether another device advanced the counter. Use the service's resynchronization or recovery process rather than repeatedly advancing it. |
| An Ente backup needs 1,024 MiB | Some files require that much RAM for password verification. Close other apps and retry, or use a trusted device with more RAM. Free disk space does not replace RAM. |
| A backup won't open | Check the source format, export version and **backup** password. Keep the original file and old authenticator. Do not send either your file or password to support. |

## Build from source

Use **JDK 17**, **Android SDK Platform 36** and the included Gradle wrapper. Install Android SDK command-line tools and accept the SDK licenses. The app pins **NDK 27.2.12479018** for native build tooling. Set `ANDROID_HOME` or configure the SDK location in Android Studio. Initial dependency downloads require internet access.

```sh
git clone https://github.com/thekami-co/KamiAuth.git
cd KamiAuth
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat`. The debug APK is under `app/build/outputs/apk/debug/`. Production signing credentials are not required. Use an emulator or a separate test device with synthetic accounts; don't replace a personal installation with a debug build.

### Code map

| Module or directory | Responsibility |
| --- | --- |
| [app](app/src/main/java/com/auth/thekami) | Kotlin, Jetpack Compose, Material 3, Hilt, app lifecycle, navigation, settings and updates |
| [app/fileio](app/src/main/java/com/auth/thekami/fileio) | Backup formats, vendor decoders, import review and file handling |
| [app/migration](app/src/main/java/com/auth/thekami/migration) | QR transfers and Google Authenticator migration |
| [otp](otp/src/main) | TOTP/HOTP generation, Base32 and OTP setup URI parsing |
| [storage](storage/src/main) | Room database, account repository, migrations and Trash |
| [core/crypto](core/crypto/src/main) | Android Keystore access and authenticated encryption |

The `auth` and `backup` Gradle modules have separate tests but are not dependencies of the Android app. The shipped app's local backups live in `app/fileio`.

### Run the tests

```sh
# JVM tests
./gradlew :otp:test :auth:testDebugUnitTest :backup:testDebugUnitTest :app:testDebugUnitTest

# Android tests: start an emulator or connect a test device first
./gradlew :core:crypto:connectedDebugAndroidTest :storage:connectedDebugAndroidTest :app:connectedDebugAndroidTest
```

The [Android CI workflow](.github/workflows/ci.yml) runs on pull requests and pushes to `main`. It runs JVM tests and Android instrumentation tests on API 29. Eligible pushes to `main` also build and publish signed APK and AAB assets to [GitHub Releases](https://github.com/thekami-co/KamiAuth/releases). Publishing to Google Play is separate.

## Contributing

Read the [contribution terms in section 4](LICENSE) before submitting a patch. You keep ownership of your work and grant TheKami permission to ship it as part of KamiAuth.

1. Search [existing issues](https://github.com/thekami-co/KamiAuth/issues) before opening a new one. For larger features or changes to file formats, discuss the proposal first.
2. Fork the repository and keep each pull request focused. Preserve existing vault data, backup compatibility and offline operation. Include regression tests for changes to OTP behavior, storage or imports.
3. Run the relevant checks above. For UI changes, try light and dark themes, larger text, a small screen and Android Back. Use only synthetic accounts in examples and screenshots.
4. Open a pull request against `main`. Explain the problem, the change, what you tested and any remaining limitations.

**Bug reports:** Include the KamiAuth version, Android version, device model, install channel, reproduction steps, expected behavior and actual result. Never attach real QR codes, account secrets, backups, passwords or unredacted logs.

**Sensitive reports:** Email [android@thekami.tech](mailto:android@thekami.tech) privately. For general inquiries, contact [info@thekami.tech](mailto:info@thekami.tech).

## License

KamiAuth uses the [KamiAuth Source-Available License 1.0](LICENSE). It allows private builds and contributions, including GitHub forks for pull requests. It is not an OSI open-source license. Do not publish fork builds, mirror the project, reuse it in another product or upload it to Google Play or other stores without separate permission. Share the official download links instead.

For permission requests, contact [info@thekami.tech](mailto:info@thekami.tech). Third-party components keep their [own licenses and credits](app/src/main/assets/third_party_notices.txt).

## Support KamiAuth

Help by testing releases, improving documentation, reporting reproducible bugs or starring the repository. In the app, open **Settings → Support** for [optional donations on SupportKori](https://supportkori.com/thekami) and [more ways to support TheKami](https://blog.thekami.tech/posts/support-thekami/support-thekami/).
