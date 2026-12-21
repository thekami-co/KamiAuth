# Offline upgrade and release checks

The application module no longer consumes `:auth`, `:backup`, or the Google
Services plugin. The legacy modules and service configuration are retained
for recovery work; no backend records or infrastructure were changed.

## Existing installations

The package ID, Room database name and schema, and Android Keystore alias
are unchanged. Upgrade in place with the same application signing identity.
**Do not uninstall or clear app data to perform this upgrade.** Local mode
and signed-in mode both used the same Room vault. Removing the login screen
does not move, delete, or assign ownership to those local accounts. The
offline app reports unreadable rows and does not replace the key during read.

Where the installed app can read its accounts, keep it intact until you have
verified that an in-place upgrade can still generate the expected codes. A
copy of the database alone does not replace its device-bound key. When
possible, create an encrypted backup and verify it on a separate test device
before switching devices. Test with synthetic accounts, not production seeds.

## Legacy personal cloud snapshots

The existing cloud snapshot restore function was not wired into the app UI.
The offline app cannot retrieve cloud-only snapshots. There was no public
user base, so there is no migration build or cloud recovery release gate.
Personal data should be recovered from the existing installation or an
authenticator export where available. No remote records were migrated or
deleted. Do not send keys or secrets to logs, CI artifacts, support messages,
or this repository.

## Verification before release

- Run the read-only **Offline app checks** workflow via an approved PR and
  inspect the merged manifest for network permissions and Firebase components.
  A push directly to `main` can trigger the existing release workflow.
- Test the signed upgrade from the existing release with encrypted rows,
  legacy privacy settings, device credentials, and uncommon URI labels.
- Verify app lock, SAF picker return with auto-lock enabled, screenshot
  protection, camera, and both Quick Settings tiles on supported API levels.
- Verify in airplane mode: add, edit, advance HOTP, search, reorder, export,
  restore and multi-frame transfers. Measure scrolling/countdowns with
  several hundred synthetic accounts. Check wrong-password and corrupt files.
- Do not promise third-party app interoperability from synthetic fixtures
  alone. The Google migration flow asks for user confirmation per QR;
  multi-QR Google exports are imported one QR at a time. Aegis and 2FAS imports preserve the
  supported OTP fields, not third-party groups, notes or artwork. Aegis
  encrypted vaults require a supported password slot. Native Microsoft
  Authenticator backups are not supported. See [import details](IMPORT_COMPATIBILITY.md).
