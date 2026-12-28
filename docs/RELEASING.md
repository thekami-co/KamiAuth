# KamiAuth automatic GitHub releases

An ordinary push to `main` requests a **stable** release. Pull requests and
manual runs validate only. Do not push a version tag yourself. Consecutive
pushes queue; a failed run does not publish or consume a version before tag
creation. GitHub limits the queue to 100 waiting runs and does not guarantee
push order for runs that enter the queue out of order. The workflow refuses
to publish an ancestor of the last release as a new version.

The first version is `1.0.0` / Android `versionCode` 10, followed by `1.0.1`,
… `1.0.9`, `2.0.0`, and so on. The build code increments independently
from the largest published code. Legacy tags are read without modification.
CI passes the allocated pair to Gradle and records it in an annotated release
tag. Local Gradle defaults are not the current published version, and CI never
commits a version bump to `main`.

After JVM tests, Android instrumentation, and both signed builds pass, the
publisher revalidates the version and uses the same outputs. It uploads
`KamiAuth-v<version>.apk` and `KamiAuth-v<version>.aab` as separate assets,
then makes the release public as **KamiAuth v<version>**. Write a descriptive
commit body for each change. Group user-facing changes under Added, Updated
and Removed as applicable. Keep sensitive details out of commit messages.
Put the complete release summary in `docs/releases/<version>.md`. If absent,
CI uses the subjects and bodies of all commits since the last public release.
Download directly
from **Releases → Assets**; do not download the automatic source archive or
the internal Actions handoff artifact. No debug builds are uploaded, and
nothing is sent to Google Play.

If publishing fails after creating the tag, re-run the workflow for the same
commit. It can reuse its own annotated tag, but will not overwrite a draft
or existing assets. If a draft already exists, inspect its assets before
finishing it manually or removing only the failed draft and retrying. Do not
move or delete published tags. Fix or resolve a blocked publication before
sending the next release.

Keep the existing `KEYSTORE_BASE64`, `KEYSTORE_PASSWORD`, `KEY_ALIAS`, and
`KEY_PASSWORD` Actions secrets. The publishing job requires `contents: write`
for `GITHUB_TOKEN` and any tag ruleset must allow the publishing workflow to
create new `v*` tags. Protect existing tags from changes and deletion. Ordinary
build jobs have read-only repository access.
