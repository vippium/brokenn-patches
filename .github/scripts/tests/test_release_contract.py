import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
import tempfile
import unittest

REPO = Path(__file__).resolve().parents[3]
SCRIPTS = REPO / ".github" / "scripts"


class ReleaseNotesContract(unittest.TestCase):
    def setUp(self):
        self.temp = tempfile.TemporaryDirectory()
        self.addCleanup(self.temp.cleanup)
        self.repo = Path(self.temp.name)
        self.script = self.repo / ".github" / "scripts" / "release_notes.py"
        self.script.parent.mkdir(parents=True)
        shutil.copy(SCRIPTS / "release_notes.py", self.script)
        self.git("init", "-q")
        self.git("config", "user.email", "test@example.invalid")
        self.git("config", "user.name", "Test")
        (self.repo / "README.md").write_text("test\n", encoding="utf-8")
        self.git("add", "README.md")
        self.git("commit", "-qm", "feat: a feature from commits")
        self.git("tag", "v1.0.0")

    def git(self, *args):
        return subprocess.run(
            ["git", *args], cwd=self.repo, check=True, text=True,
            stdout=subprocess.PIPE, stderr=subprocess.PIPE,
        ).stdout

    def run_notes(self, version, cache=None):
        env = os.environ.copy()
        env.pop("BROKENN_RELEASE_NOTES_CACHE", None)
        if cache is not None:
            env["BROKENN_RELEASE_NOTES_CACHE"] = str(cache)
        return subprocess.check_output(
            [sys.executable, str(self.script), "v1.0.0", version],
            cwd=self.repo, env=env, text=True,
        )

    def commit_notes_last(self, text):
        (self.repo / "NOTES.md").write_text(text, encoding="utf-8")
        self.git("add", "NOTES.md")
        self.git("commit", "-qm", "docs: notes for next release")

    def test_custom_notes_are_used_across_release_regeneration(self):
        (self.repo / "feature.txt").write_text("new\n", encoding="utf-8")
        self.git("add", "feature.txt")
        self.git("commit", "-qm", "feat: another feature")
        notes = "### My custom release\n\n* My own words ✨\n"
        self.commit_notes_last(notes)
        cache = self.repo / "release-private" / "notes"
        cache.parent.mkdir()
        first = self.run_notes("1.1.0", cache)
        self.assertIn(notes, first)
        self.assertNotIn("another feature", first)
        (self.repo / "NOTES.md").write_text("", encoding="utf-8")
        self.assertEqual(first, self.run_notes("1.1.0", cache))
        later = self.run_notes("1.2.0", cache)
        self.assertIn("another feature", later)
        self.assertNotIn("My custom release", later)

    def test_standalone_calls_keep_custom_notes_after_file_is_cleared(self):
        self.commit_notes_last("### Standalone custom notes\n")
        first = self.run_notes("1.1.0")
        (self.repo / "NOTES.md").write_text("", encoding="utf-8")
        self.assertEqual(first, self.run_notes("1.1.0"))
        self.assertTrue((self.repo / ".git" / "brokenn-release-notes.cache").is_file())

    def test_missing_empty_and_comment_only_notes_use_commit_messages(self):
        (self.repo / "feature.txt").write_text("new\n", encoding="utf-8")
        self.git("add", "feature.txt")
        self.git("commit", "-qm", "fix: fallback from commits")
        notes = self.repo / "NOTES.md"
        for content in (None, "", "  \n", "<!-- private comment -->\n"):
            with self.subTest(content=content):
                if content is None:
                    notes.unlink(missing_ok=True)
                else:
                    notes.write_text(content, encoding="utf-8")
                text = self.run_notes("1.1.0")
                self.assertIn("fallback from commits", text)
                self.assertNotIn("private comment", text)


class ReadmeContract(unittest.TestCase):
    def test_patch_table_keeps_layout_and_escapes_content(self):
        with tempfile.TemporaryDirectory() as temp:
            root = Path(temp)
            metadata = root / "patches.json"
            metadata.write_text(json.dumps({
                "version": "1.0.0",
                "patches": [{
                    "name": "A patch",
                    "description": r"Path C:\test | text",
                    "options": [{"title": "First | second"}],
                    "compatiblePackages": [{"packageName": "com.example", "targets": [
                        {"version": None, "description": "not shown"},
                        {"version": "1", "description": "actual version"},
                    ]}],
                }],
            }), encoding="utf-8")
            readme = root / "README.md"
            readme.write_text("Before\n<!-- PATCHES_START EXPANDED -->\nold\n"
                              "<!-- PATCHES_END -->\nAfter\n", encoding="utf-8")
            args = [sys.executable, str(SCRIPTS / "generate_patches_readme.py"),
                    "owner/repo", "main", str(metadata), str(readme)]
            subprocess.run(args, check=True, capture_output=True)
            text = readme.read_text(encoding="utf-8")
            self.assertIn("| Patch | Description |\n|:----------|:----------------:|", text)
            self.assertNotIn("| Patch | Description | Options |", text)
            self.assertIn(r"Path C:\test \| text | • First \| second |", text)
            self.assertIn("| actual version |", text)
            self.assertNotIn("not shown", text)
            self.assertTrue(text.startswith("Before\n<!-- PATCHES_START EXPANDED -->\n"))
            self.assertTrue(text.endswith("<!-- PATCHES_END -->\nAfter\n"))
            subprocess.run(args, check=True, capture_output=True)
            self.assertEqual(text, readme.read_text(encoding="utf-8"))


if __name__ == "__main__":
    unittest.main()
