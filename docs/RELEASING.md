# KamiAuth CI and releases

## Version baseline and release order

The first release under this policy is **1.0.0** with Android `versionCode = 10`.
At cutover, remote `main` and the highest recorded code across 21 legacy tagged
Gradle files were at code 9. The old `v0.x.y-N` releases and tags are unchanged.
Their tag suffix identifies a workflow run, not the Android code; their tag's
Gradle version can differ from the release name due to the old auto-bump job.

Stable version names are `1.0.0`, `1.0.1`, …, `1.0.9`, `2.0.0`, and so on.
The middle component is always zero. Update the two literals in
`app/build.gradle.kts` in a reviewed change. Allocate the next unused Android
integer higher than every distributed build and every code already reserved;
normally increment by one. Never reuse a code, including on a major rollover.
CI does not calculate codes from names, mutate Gradle files or push commits.

The tag guard checks the next stable name and requires a code greater than
every published release's tagged Gradle code, including published prereleases,
and the cutover floor. An unreadable or unrecognized published release blocks
publishing rather than risking a downgrade. Protect release tags so their
recorded build metadata stays authoritative. If a code was used outside this
GitHub release history, the maintainer must account for it when allocating.

## Normal validation

The **Android CI** workflow runs for pushes to `main`, pull requests targeting
`main`, and manual dispatch. It runs release-policy unit tests, Android/JVM
unit tests, and the Keystore and app instrumentation suites on API 29. It
uploads `kamiauth-debug` with a debug APK and a debug AAB. No release signing
secrets or repository write permission are used for these events. A manual
dispatch, even if invoked against a tag, does not publish a release.

## Publishing a stable release (maintainer only)

1. Review and merge the version pair and `docs/releases/<version>.md`. Write
   notes for the actual user-facing changes and limitations in that release.
2. Wait for successful normal CI on the exact commit. Ensure no other release
   run is pending; submit one tag at a time.
3. When ready to publish, create an annotated `v<version>` tag on that commit
   and push **only that tag**. Do not force-push or reuse a tag. For example,
   after approving 1.0.0:

   ```sh
   git tag -a v1.0.0 <validated-main-commit> -m 'KamiAuth v1.0.0'
   git push origin refs/tags/v1.0.0
   ```

4. Android CI checks the tag points to the checked-out commit in `main`
   history, the version matches, the code increases, and the release does not
   exist. It runs the required tests, builds/signs the APK and AAB, and
   verifies their signatures and the APK's version. The publish-only job
   revalidates the tag/history and uses the same signed build outputs. It
   uploads `KamiAuth-v<version>.apk` and `KamiAuth-v<version>.aab` to a draft,
   then publishes it as **KamiAuth v<version>** only after both uploads succeed.
   No Play Console delivery is configured.

If publishing fails after creating a draft, inspect it before taking action.
The guard will not overwrite an existing release or draft. A maintainer can
review the draft and the successful run's verified files, finish it manually
if appropriate, or remove **only the failed draft** before rerunning the same
tag. Do not delete or move published tags or releases. If the tagged source
needs a fix, do not rewrite the tag; escalate to a maintainer to resolve the
reserved version before the next stable release.

## GitHub settings

- Keep the existing `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and
  `KEY_PASSWORD` Actions secrets and the same signing identity. The workflow
  creates temporary local signing files on the runner and removes them.
- Require the normal build check and review on `main`. Use a tag ruleset for
  `v*` to limit tag creation to trusted maintainers and prevent updates and
  deletion. If available, enable immutable releases as an additional safeguard.
- Allow Actions to publish releases through the repository's `GITHUB_TOKEN`;
  the workflow requests `contents: write` only in the publish job. No PAT is
  required. Verify organization policies do not block that permission.
