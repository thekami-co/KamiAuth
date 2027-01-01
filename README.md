<h1 align="center">KamiAuth</h1>

<p align="center">
  An open-source two-factor authenticator for Android.<br>
  Your encrypted vault stays on your phone. Generate codes offline, without a KamiAuth account.
</p>

<p align="center">
  <a href="https://github.com/thekami-co/KamiAuth/releases/latest"><img alt="Latest release" src="https://img.shields.io/github/v/release/thekami-co/KamiAuth?label=release&amp;color=42651a"></a>
  <a href="https://github.com/thekami-co/KamiAuth/actions/workflows/ci.yml"><img alt="Android CI" src="https://github.com/thekami-co/KamiAuth/actions/workflows/ci.yml/badge.svg?branch=main"></a>
  <img alt="Android 8.0 or newer" src="https://img.shields.io/badge/Android-8.0%2B-42651a">
  <a href="LICENSE"><img alt="GPL-3.0-only" src="https://img.shields.io/badge/license-GPL--3.0--only-416277"></a>
</p>

<p align="center">
  <strong><a href="https://github.com/thekami-co/KamiAuth/releases/latest">Download the APK</a></strong> ·
  <a href="https://blog.thekami.tech/posts/kamiauth-how-to-use">User guide</a> ·
  <a href="#back-up-and-restore">Backup and recovery</a> ·
  <a href="#import-compatibility">Supported imports</a> ·
  <a href="#build-from-source">Build from source</a>
</p>

KamiAuth supports time-based (TOTP) and counter-based (HOTP) codes. Scan a setup QR code, enter a key manually or import existing accounts. When a site asks for a code, tap its card to copy it.

There is no automatic vault sync. You decide where to save your encrypted backups. See [Security and privacy](#security-and-privacy) for details on logo requests, update checks and scanner diagnostics.

## App previews

*Illustrations based on the v4.0.9 interface, with sample accounts and codes. Select any image to enlarge it.*

<p align="center">
  <a href="docs/screenshots/01-security.png"><img src="docs/screenshots/01-security.png" width="32%" alt="Security settings with a PIN, immediate locking and biometric unlock"></a>
  <a href="docs/screenshots/02-next-code.png"><img src="docs/screenshots/02-next-code.png" width="32%" alt="Home cards show the current code and a preview of the next time-based code"></a>
  <a href="docs/screenshots/03-import.png"><img src="docs/screenshots/03-import.png" width="32%" alt="Review an encrypted Aegis import with three new accounts and one duplicate"></a>
</p>
<p align="center">
  <a href="docs/screenshots/04-export.png"><img src="docs/screenshots/04-export.png" width="24%" alt="Choose another authenticator and check whether the transfer uses QR codes, encrypted files or plain files"></a>
  <a href="docs/screenshots/05-search.png"><img src="docs/screenshots/05-search.png" width="24%" alt="Search for the work tag to find matching accounts"></a>
  <a href="docs/screenshots/06-pin.png"><img src="docs/screenshots/06-pin.png" width="24%" alt="Select two accounts to pin them above the rest of the list"></a>
  <a href="docs/screenshots/07-open-source.png"><img src="docs/screenshots/07-open-source.png" width="24%" alt="About KamiAuth with the GitHub source code link and third-party credits"></a>
</p>

**Open source under [GPL-3.0-only](LICENSE).** Explore [how codes are generated](otp/src/main), inspect [local storage](storage/src/main) or [build KamiAuth yourself](#build-from-source). To find this repository from the app, open **About KamiAuth → Curious? Peek at our code!**

## Features

- **One-tap copy.** See when a time-based code expires and preview the next one. For HOTP, copying leaves the counter unchanged. Choose **Advance counter** only when the service needs the next code.
- **Account organization.** Search by service, account or tag. Pin favorites, sort by usage or date, or drag cards into a custom order. Long-press to select multiple accounts and tag them together.
- **App lock.** Choose a four- or six-digit PIN, an app password or supported Android authentication. Set how soon the vault locks after you leave.
- **Portable backups.** Save active accounts, notes and tags in password-encrypted Aegis JSON files. Review duplicates and counter conflicts before importing.
- **Display and shortcuts.** Choose Device, Light or Dark, adjust spacing and install ZIP icon packs. Android 12+ supports wallpaper colors. Add the KamiAuth Quick Settings tile for faster setup.
- **Trash.** Restore a deleted entry for up to 30 days. Deleting a card does not disable two-factor authentication at the service.

## Install and update

KamiAuth requires **Android 8.0 (API 26) or newer**. The application ID is `com.auth.thekami`.

1. Open the [latest GitHub release](https://github.com/thekami-co/KamiAuth/releases/latest) and expand **Assets**.
2. Download the file ending in `.apk` and open it on your phone. The `.aab` is for store distribution.
3. For updates, install the new APK over the existing app. If you installed through Google Play, update through that channel instead.

> [!IMPORTANT]
> If Android reports a signature mismatch, keep the working installation. Uninstalling or clearing storage removes your local vault. Verify the download source and make a secure backup before changing installations.

## Add your first account

1. In the service you want to protect, open its security settings and choose **Authenticator app** for two-factor authentication. Keep the setup page open.
2. In KamiAuth, tap **+ → Scan QR code**. If the QR is on this phone, choose **Import from gallery** or use **Enter details manually** with the service's setup key.
3. Check the service and account labels, then save. Tap the card and enter the current code on the service's setup page. Wait for the service to confirm that 2FA is enabled.
4. Store the service's recovery codes somewhere safe outside the phone. Then [back up your vault](#back-up-and-restore).

Already have an authenticator? Choose **Import or restore** during setup or **Import accounts** on empty Home. Keep the original authenticator until you've verified the new one.

### Everyday controls

| To… | Do this |
| --- | --- |
| Open Settings | Swipe right on Home or tap the menu. Use **Search settings** to jump to a control. Pull down from the top of the results or press Back to close search. |
| Edit or transfer one account | Long-press its card and choose **Edit**, **Share** or **Show QR**. A setup QR contains the reusable key. Keep it private. |
| Move cards | Open **Sort accounts → Reorder accounts**. Drag a handle or tap a row to enter a position. **Save order** switches to Custom. Pinned cards stay above other cards. |
| Hide details | In **Settings → General**, hide account names or codes. Hidden names no longer match searches on Home or in Trash. A masked card still copies its current code. |
| Change copy behavior | In **General**, configure copy vibration, focus search at startup or minimize after copying from Home. Usage-based sorting counts copies, not successful sign-ins. |
| Recover a deleted entry | Open **Settings → Data & Backup → Trash**. Permanent deletion and **Empty Trash** cannot be undone. |

## Back up and restore

KamiAuth has no automatic cloud sync. A backup is a snapshot. Make a new one after adding accounts, replacing setup keys or changing important details.

1. On the original phone, open **Settings → Data & Backup → Create secure backup**. Choose a unique password and store it separately from the file.
2. Save the encrypted Aegis JSON outside the phone. For large vaults, save **every numbered part** separately. Wait for verification to finish before replacing your previous backup.
3. On the destination phone, choose **Import accounts**. Open each part with the backup password. Check the set identifier and part numbers to avoid mixing backups.
4. Review the results, compare account labels and test sign-in while you still have the old phone. For HOTP, confirm the counter against the working device and use one copy going forward.

Backups include active account credentials, OTP settings, notes and tags. Trash, app lock settings, custom icons, logo domains, pinned status and usage history stay local. **Your app PIN does not unlock a backup.** TheKami cannot recover the backup password or a lost vault.

## Import compatibility

KamiAuth detects supported files locally and prompts for a password when needed. Each file can contain up to **2,000 entries** and must be **4 MiB or smaller**. Use the scanner for QR transfers.

| Source | Supported input |
| --- | --- |
| KamiAuth | Current encrypted Aegis backups, legacy encrypted `.kami` v1, KamiAuth JSON v1 and animated transfer QRs |
| Standard OTP | `otpauth://` setup links, QR codes and text files with one link per line |
| Google Authenticator | Transfer QRs, including multi-part batches. Scan every part from the same export. |
| Aegis | Plain or password-encrypted v1 JSON, database versions 1–3 |
| 2FAS | Plain JSON schemas 1–4 and password-protected v4 |
| Ente Auth | Text, printable HTML with embedded QR images and encrypted JSON v1 on devices with enough memory |
| Proton Authenticator | Plain or encrypted v1 exports |
| andOTP | Plain JSON and supported current or legacy encrypted binary backups. Confirm the source if prompted. |
| FreeOTP+ | JSON exports |
| Bitwarden password manager | OTP fields in unencrypted vault JSON or CSV. The source file can also contain passwords. |

Choose **Review next issue** to resolve ambiguous labels or conflicting copies. For differing HOTP counters, choose the matching entry or skip the group. Import does not overwrite an existing counter. For an exact duplicate, you can opt in to merging eligible notes and tags.

Direct Authy and Microsoft Authenticator vault imports, Steam codes, push approvals and passkeys are unsupported. If a service does not offer a compatible export, use its security settings to enroll a new authenticator.

### Moving accounts to another app

Under **Settings → Data & Backup**, choose **Export accounts** and select the destination. For another KamiAuth device, use **Transfer by QR → Send to KamiAuth** and scan the entire sequence.

| Destination | Format |
| --- | --- |
| Aegis, Proton Authenticator | Password-encrypted Aegis JSON |
| 2FAS, FreeOTP+, Bitwarden Authenticator | Unencrypted Aegis JSON |
| Ente Auth | Unencrypted setup links in a text file |
| andOTP | Unencrypted andOTP JSON |
| Google Authenticator, other authenticator apps | Individual setup QRs |

The Google destination supports six-digit SHA-1 TOTP with a 30-second period. Bitwarden Authenticator's Aegis importer excludes HOTP. For 2FAS, check for 6–8 digits, TOTP periods of 10, 30, 60 or 90 seconds and HOTP counters up to 2,147,483,647. Receiving app versions vary. Compare codes before retiring the source.

> [!WARNING]
> Setup links, transfer QRs and plain exports can expose reusable keys. A `.json` extension alone does not mean a file is encrypted. Delete temporary copies after verifying the transfer, including copies in synced folders and provider trash.

## Security and privacy

- **Local storage.** Account payloads in Room use AES-256-GCM with an Android Keystore key. Ordering, copy counts, timestamps, preferences and icon files are not covered by the same payload encryption. Secure backups use scrypt and AES-256-GCM.
- **Access controls.** App lock is off and screenshot protection is on by default. Open **Settings → Security → Unlock method** to enable a lock. Repeated incorrect PINs increase the wait between attempts. Biometric availability depends on Android and device enrollment.
- **Camera and clipboard.** Camera access is optional. QR recognition runs locally. The bundled Google ML Kit SDK can send technical diagnostics and usage metrics to Google. Copied codes are marked sensitive; clipboard clearing depends on Android and other software.
- **Website logos.** KamiAuth uses [2FA Directory](https://2fa.directory/) data to match services locally. Missing logos are requested automatically from `icons.bitwarden.net`. The provider sees the requested domain and IP address. Avoid private domains. Downloaded icons remain in private storage for offline use.
- **Updates and files.** Automatic update checks are on by default. Play installations use Google Play; others check GitHub Releases. Change this in **Settings → App updates**. A cloud folder selected in Android's file picker may sync your backup.

[Detailed user guide](https://blog.thekami.tech/posts/kamiauth-how-to-use) · [Privacy Policy](https://blog.thekami.tech/posts/kamiauth-privacy-policy) · [Terms of Service](https://blog.thekami.tech/posts/kamiauth-terms) · [How authenticator apps work](https://blog.thekami.tech/posts/how-authenticator-apps-work)

## Troubleshooting

| Problem | What to check |
| --- | --- |
| A time-based code is rejected | Enable automatic date and time in Android. Confirm the login and try a fresh code, including leading zeroes. |
| A counter-based code is rejected | Check whether another device advanced the counter. Follow the service's resynchronization instructions rather than repeatedly advancing it. |
| A backup won't open | Confirm the file format, password and part number. Some encrypted Ente files require 1,024 MiB of available memory. Keep the original file. |
| The phone is lost or the vault is inaccessible | Restore an encrypted backup on a trusted device or use each service's recovery process. Revoke access on the lost device and replace exposed setup keys. |

## Build from source

Use **JDK 17**, **Android SDK Platform 36**, **NDK 27.2.12479018** and the included Gradle wrapper. Accept the SDK licenses and set `ANDROID_HOME` or configure Android Studio's SDK location. The first build downloads dependencies.

```sh
git clone https://github.com/thekami-co/KamiAuth.git
cd KamiAuth
./gradlew :app:assembleDebug
```

On Windows, use `gradlew.bat`. Find the debug APK under `app/build/outputs/apk/debug/`. Production signing credentials are unnecessary. Use an emulator or separate test device with synthetic accounts.

### Project structure

| Module | Responsibility |
| --- | --- |
| [app](app/src/main/java/com/auth/thekami) | Kotlin, Jetpack Compose, Material 3, Hilt, navigation, app lock, settings and updates |
| [app/fileio](app/src/main/java/com/auth/thekami/fileio) | Backup formats, vendor decoders, import review and file handling |
| [app/migration](app/src/main/java/com/auth/thekami/migration) | QR transfers and Google Authenticator migration |
| [otp](otp/src/main) | TOTP, HOTP, Base32 and setup URI parsing |
| [storage](storage/src/main) | Room, account operations, migrations and Trash |
| [core/crypto](core/crypto/src/main) | Android Keystore access and authenticated encryption |

The `auth` and `backup` Gradle modules have separate tests and are not dependencies of the shipped Android app.

### Tests

```sh
# JVM tests
./gradlew :otp:test :auth:testDebugUnitTest :backup:testDebugUnitTest :app:testDebugUnitTest

# Instrumentation tests on a test device or emulator
./gradlew :core:crypto:connectedDebugAndroidTest :storage:connectedDebugAndroidTest :app:connectedDebugAndroidTest
```

[Android CI](.github/workflows/ci.yml) runs on pull requests and pushes to `main`, including instrumentation tests on API 29. Eligible pushes to `main` publish signed APK and AAB assets to [GitHub Releases](https://github.com/thekami-co/KamiAuth/releases). Google Play publication is separate.

## Contributing

Check [existing issues](https://github.com/thekami-co/KamiAuth/issues) before starting work. Discuss larger features and file format changes first. Keep pull requests focused, preserve existing vaults and backup compatibility, and include regression tests. For UI changes, check both themes, large text, a small screen and Android Back.

You retain copyright in your contributions. Submit original contributions under [GPL-3.0-only](LICENSE) and identify any third-party material and its license.

## Support and security reports

- **Bugs:** [Open an issue](https://github.com/thekami-co/KamiAuth/issues/new) with your KamiAuth and Android versions, device model, installation channel, steps to reproduce and expected and actual results.
- **Security:** Report sensitive issues privately to [android@thekami.tech](mailto:android@thekami.tech). Never send real QR images, codes, passwords, setup keys, backups or unredacted logs.
- **General questions:** [info@thekami.tech](mailto:info@thekami.tech). You can also support development by testing releases, improving documentation or [making a voluntary donation](https://supportkori.com/thekami).

## License and credits

Copyright (c) 2026–2027 TheKami and the respective KamiAuth contributors.

KamiAuth is licensed under the [GNU General Public License, version 3 only](LICENSE) (SPDX: `GPL-3.0-only`). You may use, modify and redistribute KamiAuth under those terms. If you distribute binaries, you must also make the corresponding source available as required by section 6 of the GPL.

KamiAuth is provided without warranty, to the extent permitted by law. Third-party components retain their [own licenses and credits](app/src/main/assets/third_party_notices.txt). Product names and trademarks belong to their respective owners.
