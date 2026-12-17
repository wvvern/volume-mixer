import unittest

from tools.release_notes import notes, section
from tools.report import ToolError
from tools.tests.fixtures import temp_dir

CHANGELOG = """# Changelog

## 1.2.0

- feat: Add a sky

- fix: Keep the sheep red

## 1.1.0
- fix: Show water
"""


class SectionTest(unittest.TestCase):
    def test_gives_the_lines_of_one_version_with_no_empty_lines_around_them(self):
        self.assertEqual("- feat: Add a sky\n\n- fix: Keep the sheep red", section(CHANGELOG, "1.2.0"))

    def test_the_last_section_ends_with_the_file(self):
        self.assertEqual("- fix: Show water", section(CHANGELOG, "1.1.0"))

    def test_a_version_with_no_section_gives_nothing(self):
        self.assertEqual("", section(CHANGELOG, "1.2"))
        self.assertEqual("", section(CHANGELOG, "9.9.9"))


class NotesTest(unittest.TestCase):
    def setUp(self):
        self.changelog = temp_dir(self) / "CHANGELOG.md"

    def test_gives_the_section_of_the_changelog_file(self):
        self.changelog.write_text(CHANGELOG, encoding="utf-8")
        self.assertEqual("- fix: Show water", notes(self.changelog, "1.1.0"))

    def test_a_version_with_no_section_is_an_error_of_the_tool(self):
        self.changelog.write_text(CHANGELOG, encoding="utf-8")
        with self.assertRaisesRegex(ToolError, "CHANGELOG.md has no section '## 9.9.9'"):
            notes(self.changelog, "9.9.9")

    def test_a_repository_with_no_changelog_is_an_error_of_the_tool(self):
        with self.assertRaisesRegex(ToolError, "CHANGELOG.md has no section '## 1.2.0'"):
            notes(self.changelog, "1.2.0")
