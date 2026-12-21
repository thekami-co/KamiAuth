"""Allocate and revalidate the next stable version for a main push."""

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
    if any(release["tag_name"] == tag for release in releases):
        raise ValueError(f"Release {tag} already exists; refusing to alter it")

    expected, highest_code = release_floor(releases, load_version)
    if tag != expected:
        raise ValueError(f"Expected next stable tag {expected}, not {tag}")
    if candidate.code <= highest_code:
        raise ValueError(f"versionCode must exceed {highest_code}; got {candidate.code}")


def release_floor(releases, load_version):
    stable_versions = []
    highest_code = LEGACY_CODE_FLOOR
    for release in releases:
        previous = release["tag_name"]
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

    return next_tag(stable_versions), highest_code


def allocate(releases, load_version):
    tag, highest_code = release_floor(releases, load_version)
    if any(release["tag_name"] == tag for release in releases):
        raise ValueError(f"Release {tag} already exists; review the blocked draft or prerelease")
    if highest_code >= MAX_ANDROID_CODE:
        raise ValueError("No Android versionCode remains above the published history")
    return tag, AndroidVersion(tag[1:], highest_code + 1)


def tag_message(candidate):
    return f"KamiAuth automatic release v{candidate.name}\nAndroid versionCode: {candidate.code}"


def read_automatic_tag(tag, message):
    if not message.startswith("KamiAuth automatic release "):
        return None
    match = re.fullmatch(r"KamiAuth automatic release (v[0-9]+\.0\.[0-9])\nAndroid versionCode: ([1-9][0-9]*)", message)
    if not match or match[1] != tag or int(match[2]) > MAX_ANDROID_CODE:
        raise ValueError(f"Invalid version metadata on {tag}")
    return AndroidVersion(tag[1:], int(match[2]))


def command(*args: str) -> str:
    return subprocess.check_output(args, text=True).strip()


def main() -> None:
    if os.environ.get("GITHUB_EVENT_NAME") != "push" or os.environ.get("GITHUB_REF") != "refs/heads/main":
        raise ValueError("Only a push to main can publish an automatic release")
    head = command("git", "rev-parse", "HEAD")
    if head != os.environ.get("GITHUB_SHA"):
        raise ValueError("Checkout does not match the pushed commit")
    command("git", "fetch", "--no-tags", "origin", "refs/heads/main")
    command("git", "merge-base", "--is-ancestor", head, "FETCH_HEAD")
    repo = os.environ["GITHUB_REPOSITORY"]
    pages = json.loads(command("gh", "api", "--paginate", "--slurp",
                               f"repos/{repo}/releases?per_page=100"))
    releases = [release for page in pages for release in page]
    # The workflow checkout fetches all tags. Refresh them under the release queue lock.
    command("git", "fetch", "--tags", "origin")

    def load_version(previous: str) -> AndroidVersion:
        ref = f"refs/tags/{previous}"
        if STABLE_TAG.fullmatch(previous) and command("git", "cat-file", "-t", ref) == "tag":
            message = command("git", "for-each-ref", "--format=%(contents)", ref)
            if version := read_automatic_tag(previous, message):
                return version
        return parse_android_version(command("git", "show", f"{ref}:{GRADLE_FILE}"))

    for item in releases:
        previous = item["tag_name"]
        if STABLE_TAG.fullmatch(previous) and not item["draft"] and not item["prerelease"]:
            if command("git", "rev-parse", f"refs/tags/{previous}^{{commit}}") == head:
                if "TAG" in os.environ:
                    raise ValueError(f"Commit was already published as {previous}")
                print(f"Commit was already published as {previous}; skipping duplicate release")
                return

    tag, candidate = allocate(releases, load_version)
    stable = [item["tag_name"] for item in releases if STABLE_TAG.fullmatch(item["tag_name"])
              and not item["draft"] and not item["prerelease"]]
    if stable:
        latest = max(stable, key=lambda value: tuple(map(int, STABLE_TAG.fullmatch(value).groups())))
        if subprocess.run(["git", "merge-base", "--is-ancestor", f"refs/tags/{latest}", head]).returncode:
            raise ValueError(f"Refusing to publish a commit older than or divergent from {latest}")
    for key, value in {"TAG": tag, "VERSION": candidate.name, "CODE": str(candidate.code)}.items():
        if key in os.environ and os.environ[key] != value:
            raise ValueError("Release artifact metadata no longer matches the validated tag")
    ref = f"refs/tags/{tag}"
    remote_tag = command("git", "ls-remote", "--refs", "origin", ref)
    if remote_tag:
        if (remote_tag != f"{command('git', 'rev-parse', ref)}\t{ref}" or
                command("git", "rev-parse", f"{ref}^{{commit}}") != head or
                command("git", "cat-file", "-t", ref) != "tag" or
                command("git", "for-each-ref", "--format=%(contents)", ref) != tag_message(candidate)):
            raise ValueError(f"Tag {tag} is already reserved for a different release")
    elif sys.argv[1:] == ["--create-tag"]:
        obj = json.loads(command("gh", "api", "--method", "POST", f"repos/{repo}/git/tags",
                                 "-f", f"tag={tag}", "-f", f"message={tag_message(candidate)}",
                                 "-f", f"object={head}", "-f", "type=commit"))
        command("gh", "api", "--method", "POST", f"repos/{repo}/git/refs", "-f", f"ref={ref}",
                "-f", f"sha={obj['sha']}")
    if output := os.environ.get("GITHUB_OUTPUT"):
        with open(output, "a", encoding="utf-8") as file:
            file.write(f"tag={tag}\nversion={candidate.name}\ncode={candidate.code}\n")
    print(f"Release guard passed for {tag} (Android code {candidate.code})")


if __name__ == "__main__":
    try:
        main()
    except (ValueError, OSError, KeyError, subprocess.CalledProcessError) as error:
        sys.exit(f"Release validation failed: {error}")
