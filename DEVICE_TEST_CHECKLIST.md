# KamiAuth physical-device checklist

Run this after **Android CI** passes and GitHub publishes the release. From
**Releases → Assets**, download `KamiAuth-v<version>.apk` directly. The release signing
key may differ from the key on your personal build. If Android refuses the
upgrade, **do not uninstall the personal build or clear its storage**. Use a
different test device/profile for the fresh-install checks, or arrange an APK
signed with the original key for the in-place test. Use synthetic entries first;
never attach real export files, seeds, passwords, or screenshots of codes to a
GitHub issue.

| # | What to do | Expected result |
|---|---|---|
| 1 | Install the signed release APK in a clean profile and launch it. | Welcome appears without a login prompt, network request prerequisite, or camera permission prompt. |
| 2 | Continue through Welcome and skip import, preferred name, app lock, and backup; tap **Go to home**. | Home shows an empty vault. Relaunch does not repeat onboarding. |
| 3 | Tap **+ → Enter manually**; add issuer `Test`, name `fixture`, seed `GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ`, SHA1, six digits, 30 seconds. Try a bad seed or zero period first. | Invalid input is rejected. The valid entry appears exactly once with the expected issuer and name. |
| 4 | Set automatic device time. Configure the same synthetic entry in a known-good authenticator and compare across two boundaries. Tap the code. Add the same seed as HOTP, counter zero, and advance once. | TOTP values match; the countdown resets with the code, and copying shows feedback. HOTP starts at `755224`, then `287082`; it does not count down. |
| 5 | From another app, export a plaintext Aegis JSON or a 2FAS v4 backup with synthetic entries. In **Drawer → Data & Backup → Import or restore from file**, select it. Review, then confirm. | The format and account labels appear before writes. An encrypted 2FAS v4 file asks for its password. Results identify each imported, duplicate, or rejected row. Compare supported OTP fields to the source. |
| 6 | Select a UTF-8 `.txt` file with `otpauth://totp/Example:TextTest?secret=GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ&issuer=Example` on line 1, a blank line, and a second distinct valid URI on line 3. Cancel once, then reselect and confirm. | Preview references lines 1 and 3. Cancel changes nothing. On confirmation both new accounts are listed in the results. |
| 7 | Try unrelated JSON and a malformed JSON file. Then add a bad-secret line to the valid TXT file and import it. | Unsupported or malformed files show specific errors, with no writes. The mixed TXT preview identifies the bad line; the result does not count it as imported. |
| 8 | Repeat an exact account in a TXT file and include an account that already exists in the vault. Import it twice. | Preview distinguishes an existing account from another copy in the same file. A second import adds no copies. |
| 9 | Open **+ → Scan QR**, tap **Start camera**, and try a standard QR and a Google transfer QR. Open an account’s QR and scan it in another authenticator. With a second KamiAuth installation, scan a bulk transfer large enough for multiple frames. | Scanning needs your action; previews precede saves. The individual QR provisions the same account. Bulk transfer shows frame progress and only offers import after complete reassembly. |
| 10 | Create a `.kami` backup using the Android document picker. In a clean test vault, open it, try a wrong password, then the correct one and confirm. Also try document picking with **Immediately** lock enabled. | The wrong password adds nothing. The correct one leads to review and matching OTPs after confirmation. Returning from the picker must not bypass app lock; report any interrupted or lost picker result. |
| 11 | In **Settings**, test an offered biometric option, device credential, and a custom app password. Set **Immediately**, send the app to the background, then return. | Only supported methods appear. Incorrect or cancelled authentication keeps the vault locked. Successful authentication unlocks it. The custom password cannot be reset from the lock screen. |
| 12 | Turn on screenshot protection. Attempt a screenshot on Home and inspect the recent-app preview; turn it off and repeat. | Android blocks or blanks supported captures when protection is enabled; turning it off allows ordinary capture where the OS permits it. |
| 13 | In system Quick Settings edit mode, add **Add New Account** and **Scan QR**. Tap each with KamiAuth backgrounded, then repeat with its app lock active. | The correct screen opens after any required unlock. Scan does not start the camera until you tap its control. |
| 14 | Search by issuer, username/email, tag and OTP type. Long-press an entry, edit the name, then use **Account details** to reorder it. Copy a different entry twice and try Recently/Frequently Used. | Edits and manual order persist; copying updates usage without advancing HOTP. |
| 15 | Enable airplane mode and turn Wi-Fi off. Relaunch and repeat local creation, OTP, local document import, and local `.kami` export. | Core functions work with no connectivity. A remote document provider may be unavailable; choose local storage. |
| 16 | Force stop and reopen the app, then reboot the phone and reopen. For a separately prepared, same-signature test installation, also upgrade in place over the prior build. | Existing accounts still generate the same codes at the same time/counter, and lock settings persist. The in-place upgrade retains readable existing accounts. Unreadable rows are reported, not erased. |

## Evidence boundaries

- **Local automated:** OTP vectors, import/validation fixtures, per-row review
  and result mapping, password checks, encrypted backup, animated QR integrity.
  These are JVM tests with synthetic data, not device tests.
- **GitHub Actions:** check the run itself for app compile, unit-test and APK
  artifact results. Android CI runs Keystore and app instrumentation on an
  API 29 emulator. A successful build is not a physical-device result.
- **Physical-device:** all steps above, including camera, actual third-party
  export files, Android Keystore, lock lifecycle, upgrade and airplane mode.

For the redesign and migration changes, also test:

- Resize the app around the 680 dp content breakpoint: verify one column on
  compact widths and two on larger windows. Enter and exit toolbar search with
  Back, rotate, and make sure drawer destinations and FAB actions work.
- Compare a visible next code to the current code at the very next boundary.
  Verify HOTP doesn't preview or advance when copied. Test code visibility,
  spacing, identity and wallpaper color controls in Settings.
- Export Ente's printable HTML and import it through the file picker. Verify
  that each embedded QR produces a review row, a broken PNG is reported, and
  unsupported Steam entries do not appear as imported. Confirm the HTML is
  never displayed in a browser.

- At large font sizes and in landscape, open search with the keyboard visible,
  operate the FAB menu, scroll settings categories, and finish manual entry.
  Controls should stay readable and reachable. Toggle light, dark and system
  themes; check brand/fallback icons and text contrast in each.
- In Ente, export TXT and encrypted JSON from the same test vault. With
  airplane mode on, compare issuer, username, algorithm, digit count, period
  and HOTP counter in the import review. Use a wrong password first for JSON;
  expect no writes. A Steam row should be reported rather than silently lost.
- Try a synthetic Ente export with the 1 GiB / 4-operations profile on a
  64-bit test device with sufficient free RAM, and on a device that cannot
  meet the requirement. Expect review on the first device and a memory-specific
  error with no writes on the second. Check that a completed encrypted `.kami`
  export updates the date in Data & Backup, while cancellation and plaintext
  export do not.
- Import password-protected Aegis, Proton and andOTP backups. Try the old
  andOTP file with its explicit legacy option. Check export of standard OTP
  URI text by importing it in another compatible authenticator.
- Upgrade a disposable same-signature Room v1 install containing TOTP and HOTP.
  Verify the IDs/order and OTP settings remain intact. Move one entry to Trash,
  confirm no OTP is visible there, then restore it and check notes, tags, and
  counter. Confirm that permanent deletion and Empty Trash require a warning.
- Open Settings search and select **Color theme**, **Screenshot protection**,
  and **Create encrypted backup**. Verify each result reaches the actual
  control. Set a fresh app password, restart, verify a wrong password is
  rejected, and test changing it with the current password.

Import references: [OTP URI format](https://github.com/google/google-authenticator/wiki/Key-Uri-Format),
[Aegis vault](https://github.com/beemdevelopment/Aegis/blob/master/docs/vault.md),
[2FAS v4 envelope reference](https://github.com/beemdevelopment/Aegis/blob/master/app/src/main/java/com/beemdevelopment/aegis/importers/TwoFASImporter.java),
and [Ente's newline-delimited OTP URI format](https://ente.com/help/auth/migration/import).
KamiAuth JSON is the application's own `accounts` schema; arbitrary JSON/TXT,
  unsupported Aegis slots, older/newer 2FAS schemas and native Microsoft cloud backups
are not supported. The tests do not certify compatibility with every version of
another app.
