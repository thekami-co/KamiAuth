# KamiAuth

**An offline two-factor authenticator for Android.** KamiAuth generates time-based (TOTP) and counter-based (HOTP) verification codes on your device. No KamiAuth account, internet connection, or cloud sync is needed to use the vault.

**Updates:** Automatic checks are enabled by default and can be disabled under **Settings → App updates**. Play installations use Google Play; other installations check the public GitHub latest-release endpoint. These checks don't send vault records, codes or keys. GitHub APK updates require user installation. Play Store auto-update follows the device's Play settings.

[Download for Android](https://github.com/thekami-co/KamiAuth/releases/latest) · [App guide](docs/APP_GUIDE.md) · [Import compatibility](IMPORT_COMPATIBILITY.md) · [Support the project](#support-kamiauth)

## Download and install

KamiAuth requires **Android 8.0 (API 26) or newer**.

1. Open the [latest stable release](https://github.com/thekami-co/KamiAuth/releases/latest) and expand **Assets**.
2. Download **`KamiAuth-v<version>.apk`** and open it on your Android device. If Android prompts you, allow installation from the app you used to open the APK.
3. For updates, install the new official APK over the existing app. Create an encrypted backup first. **If Android reports a signature mismatch, do not uninstall KamiAuth or clear its data** to force the update.

The signed `.aab` is also available as a separate download for distribution tooling; it is not the file to open on your phone. GitHub's “Source code” ZIP and TAR files are not installers.

## What you can do

| Feature | How it works |
| --- | --- |
| Add and use codes | Scan a setup QR with the camera, pick a QR image from your gallery, or enter a setup key manually. Tap an account card to copy its code. HOTP counters advance explicitly, not when you copy. |
| Organize your vault | Search accounts by issuer, label, or tag. Add notes and tags, choose a sort order, review duplicates, and restore entries from Trash for up to 30 days. Known issuers show bundled logos without fetching them online. |
| Lock the app | Set an app password or use supported device authentication, configure auto-lock, and manage screenshot protection. Device-authentication options depend on your Android setup. |
| Back up and move accounts | Create and restore password-protected `.kami` backups, review supported imports before saving, or transfer accounts between KamiAuth devices by QR. |
| Customize the layout | Choose from five named themes or follow Android, and adjust card density, code visibility, and copy feedback. |

## Backups, migration, and privacy

- **Create a backup before switching phones.** In **Settings → Data & Backup**, export an encrypted `.kami` file, keep a copy off the original phone, and store the password separately. Verify the restore before wiping or retiring the old device. Backups cover active accounts, notes, and tags—not Trash or app preferences. There is no automatic backup or backup-password reset.
- **Check the exact format before migrating.** KamiAuth accepts standard `otpauth://` setup data, Google Authenticator transfer QR codes, and supported export formats from apps such as Aegis, 2FAS, and Ente Auth. The [compatibility guide](IMPORT_COMPATIBILITY.md) lists supported versions, device limits, and what has been tested. Direct vault import from Authy or Microsoft Authenticator is not supported. Push approvals and passkeys are outside the scope of KamiAuth.
- **Treat plaintext exports and setup QR codes like passwords.** They can contain reusable setup keys, not just the current six-digit code. Don't upload them to issue trackers, paste them into chats, or commit them to a repository.
- **The vault stays on your device unless you export or share it.** KamiAuth stores encrypted account data in Room using Android Keystore-backed encryption. Support links open outside the app and are optional.

## Build and contribute

The Android app uses **Kotlin, Jetpack Compose, Material 3, Hilt, and Room**. The active modules are `app/` (UI and import/export), `otp/` (code generation and setup URIs), `storage/` (vault and Trash), and `core/crypto/` (local encryption).

Use **JDK 17** and **Android SDK Platform 35** with Android Studio or the included Gradle wrapper. Debug builds do not require the production signing key.

```sh
git clone https://github.com/thekami-co/KamiAuth.git
cd KamiAuth
./gradlew :app:assembleDebug
./gradlew :otp:test :app:testDebugUnitTest
```

On Windows, use `gradlew.bat` in place of `./gradlew`. The debug APK is written to `app/build/outputs/apk/debug/`. Test on a separate device or emulator rather than replacing your production installation.

- [Report a bug or request a feature](https://github.com/thekami-co/KamiAuth/issues). Include the app version, Android version, device model, and steps to reproduce. Use synthetic accounts and redact sensitive details from screenshots and logs.
- For sensitive reports, email [android@thekami.tech](mailto:android@thekami.tech) instead of posting a public issue. For general inquiries, contact [info@thekami.tech](mailto:info@thekami.tech).
- See the [device testing checklist](DEVICE_TEST_CHECKLIST.md), [third-party notices](app/src/main/assets/third_party_notices.txt), and [release policy](docs/RELEASING.md). [GitHub Actions](https://github.com/thekami-co/KamiAuth/actions/workflows/ci.yml) validates pull requests; successful pushes to `main` can publish a signed stable release automatically.

## Support KamiAuth

KamiAuth works without a donation. If you'd like to support development and maintenance, you can [donate to TheKami on SupportKori](https://www.supportkori.com/thekami). For more ways to help, read [How to support TheKami](https://blog.thekami.tech/posts/support-thekami/support-thekami/).

Feedback, reproducible bug reports, and sharing KamiAuth are welcome too.
