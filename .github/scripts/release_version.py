"""Read-only release guard; used before signing and again before publishing."""

import json
import os
import re
import subprocess
import sys
from dataclasses import dataclass
from pathlib import Path


GRADLE_FILE = "app/build.gradle.kts"
STABLE_TAG = re.compile(r"v([1-9][0-9]*)\.0\.([0-9])", re.ASCII)
LEGACY_TAG = re.compile(r"v0\.[0-9]+\.[0-9]+-[0-9]+", re.ASCII)
# Highest code recorded in the legacy release sources and remote main at cutover.
LEGACY_CODE_FLOOR = 9
MAX_ANDROID_CODE = 2_100_000_000


@dataclass(frozen=True)
class AndroidVersion:
    name: str
    code: int


def parse_android_version(source: str) -> AndroidVersion:
    names = re.findall(r'^\s*versionName\s*=\s*"([0-9]+\.[0-9]+\.[0-9]+)"[ \t]*$', source, re.M)
    codes = re.findall(r"^\s*versionCode\s*=\s*([1-9][0-9]*)[ \t]*$", source, re.M)
    if len(names) != 1 or len(codes) != 1 or int(codes[0]) > MAX_ANDROID_CODE:
        raise ValueError("Expected one literal Android versionName and valid versionCode")
    return AndroidVersion(names[0], int(codes[0]))


def next_tag(stable_versions: list[tuple[int, int]]) -> str:
    if not stable_versions:
        return "v1.0.0"
    major, patch = max(stable_versions)
    return f"v{major + 1}.0.0" if patch == 9 else f"v{major}.0.{patch + 1}"


def validate(tag, candidate, releases, load_version):
    if not STABLE_TAG.fullmatch(tag):
        raise ValueError("Expected a stable tag like v1.0.0 or v2.0.9")
    if candidate.name != tag[1:]:
        raise ValueError("Tag must match Gradle versionName")

    stable_versions = []
    highest_code = LEGACY_CODE_FLOOR
    for release in releases:
        previous = release["tag_name"]
        if previous == tag:
            raise ValueError(f"Release {tag} already exists; refusing to alter it")
        if release["draft"]:
            continue
        # Fail closed rather than silently ignoring a published app build.
        stable = STABLE_TAG.fullmatch(previous)
        if not stable and not LEGACY_TAG.fullmatch(previous):
            raise ValueError("Unrecognized published tag; review its Android versionCode first")
        version = load_version(previous)
        highest_code = max(highest_code, version.code)
        if stable:
            if version.name != previous[1:]:
                raise ValueError("Published stable tag does not match its Gradle version")
            if not release["prerelease"]:
                stable_versions.append(tuple(map(int, stable.groups())))

    expected = next_tag(stable_versions)
    if tag != expected:
        raise ValueError(f"Expected next stable tag {expected}, not {tag}")
    if candidate.code <= highest_code:
        raise ValueError(f"versionCode must exceed {highest_code}; got {candidate.code}")


def command(*args: str) -> str:
    return subprocess.check_output(args, text=True).strip()


def main() -> None:
    ref = os.environ.get("GITHUB_REF", "")
    tag = ref.removeprefix("refs/tags/")
    if os.environ.get("GITHUB_EVENT_NAME") != "push" or ref != f"refs/tags/{tag}" or not STABLE_TAG.fullmatch(tag):
        raise ValueError("Only a pushed stable version tag can enter this job")

    head = command("git", "rev-parse", "HEAD")
    remote_refs = dict(line.split("\t", 1)[::-1] for line in command(
        "git", "ls-remote", "--exit-code", "origin", ref, f"{ref}^{{}}", "refs/heads/main"
    ).splitlines())
    if remote_refs.get(f"{ref}^{{}}", remote_refs.get(ref)) != head:
        raise ValueError("The remote tag does not point at the checked-out commit")
    main_tip = remote_refs.get("refs/heads/main")
    # A concurrent push may have advanced main since checkout. Fetch it read-only.
    if not main_tip or subprocess.run(["git", "cat-file", "-e", main_tip], capture_output=True).returncode:
        command("git", "fetch", "--no-tags", "origin", "refs/heads/main")
    command("git", "merge-base", "--is-ancestor", head, main_tip or "FETCH_HEAD")

    candidate = parse_android_version(command("git", "show", f"HEAD:{GRADLE_FILE}"))
    pages = json.loads(command("gh", "api", "--paginate", "--slurp",
                               f"repos/{os.environ['GITHUB_REPOSITORY']}/releases?per_page=100"))
    releases = [release for page in pages for release in page]

    def load_version(previous: str) -> AndroidVersion:
        # Read each published tag live, not a potentially stale checkout ref.
        repo = os.environ["GITHUB_REPOSITORY"]
        return parse_android_version(command("gh", "api", f"repos/{repo}/contents/{GRADLE_FILE}?ref={previous}",
                                             "-H", "Accept: application/vnd.github.raw+json"))

    validate(tag, candidate, releases, load_version)
    notes = Path("docs/releases") / f"{candidate.name}.md"
    if not notes.is_file() or not notes.read_text().strip():
        raise ValueError(f"Missing release notes: {notes}")
    for key, value in {"TAG": tag, "VERSION": candidate.name, "CODE": str(candidate.code)}.items():
        if key in os.environ and os.environ[key] != value:
            raise ValueError("Release artifact metadata no longer matches the validated tag")
    if output := os.environ.get("GITHUB_OUTPUT"):
        with open(output, "a", encoding="utf-8") as file:
            file.write(f"tag={tag}\nversion={candidate.name}\ncode={candidate.code}\n")
    print(f"Release guard passed for {tag} (Android code {candidate.code})")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError, subprocess.CalledProcessError) as error:
        sys.exit(f"Release validation failed: {error}")
