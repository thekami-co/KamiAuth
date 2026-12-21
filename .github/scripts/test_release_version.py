import unittest

from prepare_signing import property_value
from release_version import AndroidVersion, allocate, next_tag, parse_android_version, read_automatic_tag, tag_message, validate


def release(tag, *, draft=False, prerelease=False):
    return {"tag_name": tag, "draft": draft, "prerelease": prerelease}


class ReleaseVersionTest(unittest.TestCase):
    def test_automatic_allocation_uses_history_and_rolls_over(self):
        previous = release("v1.0.9")
        self.assertEqual(allocate([], {}.__getitem__), ("v1.0.0", AndroidVersion("1.0.0", 10)))
        self.assertEqual(allocate([previous], {"v1.0.9": AndroidVersion("1.0.9", 27)}.__getitem__),
                         ("v2.0.0", AndroidVersion("2.0.0", 28)))

    def test_automatic_allocation_refuses_existing_draft(self):
        with self.assertRaisesRegex(ValueError, "already exists"):
            allocate([release("v1.0.0", draft=True)], {}.__getitem__)

    def test_automatic_tag_round_trip_and_validation(self):
        candidate = AndroidVersion("2.0.0", 31)
        self.assertEqual(read_automatic_tag("v2.0.0", tag_message(candidate)), candidate)
        self.assertIsNone(read_automatic_tag("v2.0.0", "Manual tag"))
        with self.assertRaisesRegex(ValueError, "Invalid version metadata"):
            read_automatic_tag("v2.0.1", tag_message(candidate))

    def check(self, tag, name, code, history=(), versions=None):
        validate(tag, AndroidVersion(name, code), history, (versions or {}).__getitem__)

    def test_baseline_with_legacy_history(self):
        legacy = "v0.2.7-46"
        self.check("v1.0.0", "1.0.0", 10, [release(legacy)], {legacy: AndroidVersion("0.2.8", 9)})
        with self.assertRaisesRegex(ValueError, "must exceed 9"):
            self.check("v1.0.0", "1.0.0", 9)

    def test_rollover_uses_numeric_order(self):
        self.assertEqual(next_tag([(9, 9), (10, 9)]), "v11.0.0")
        self.check("v2.0.0", "2.0.0", 25, [release("v1.0.9")], {"v1.0.9": AndroidVersion("1.0.9", 24)})

    def test_rejects_wrong_format_mismatch_and_skipped_version(self):
        for tag in ("v1.0.0-46", "v1.1.0", "v1.0.10", "v01.0.0", "1.0.0"):
            with self.subTest(tag=tag), self.assertRaisesRegex(ValueError, "stable tag"):
                self.check(tag, "1.0.0", 10)
        with self.assertRaisesRegex(ValueError, "match Gradle"):
            self.check("v1.0.0", "1.0.1", 10)
        with self.assertRaisesRegex(ValueError, "Expected next stable tag v1.0.0"):
            self.check("v1.0.1", "1.0.1", 11)

    def test_checks_highest_published_code_not_only_previous_version(self):
        history = [release("v1.0.1"), release("v1.0.0"), release("v2.0.0", prerelease=True)]
        versions = {"v1.0.1": AndroidVersion("1.0.1", 11), "v1.0.0": AndroidVersion("1.0.0", 10),
                    "v2.0.0": AndroidVersion("2.0.0", 30)}
        with self.assertRaisesRegex(ValueError, "must exceed 30"):
            self.check("v1.0.2", "1.0.2", 12, history, versions)
        self.check("v1.0.2", "1.0.2", 31, history, versions)

    def test_never_overwrites_stable_release_or_draft(self):
        for draft in (True, False):
            with self.subTest(draft=draft), self.assertRaisesRegex(ValueError, "already exists"):
                self.check("v1.0.0", "1.0.0", 10, [release("v1.0.0", draft=draft)])

    def test_fails_closed_on_unrecognized_published_tag(self):
        with self.assertRaisesRegex(ValueError, "Unrecognized published tag"):
            self.check("v1.0.0", "1.0.0", 10, [release("custom")])

    def test_reads_literal_gradle_inputs(self):
        source = '        versionCode = 10\n        versionName = "1.0.0"\n'
        self.assertEqual(parse_android_version(source), AndroidVersion("1.0.0", 10))
        for bad in (source + source, source.replace("10", "0"), source.replace("10", "2_100_000_001")):
            with self.assertRaises(ValueError):
                parse_android_version(bad)

    def test_escapes_signing_properties_without_losing_characters(self):
        self.assertEqual(property_value(" #=\\\n🔑"), r"\u0020\u0023\u003d\u005c\u000a\ud83d\udd11")


if __name__ == "__main__":
    unittest.main()
