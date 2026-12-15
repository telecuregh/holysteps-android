import importlib.util
import unittest
from pathlib import Path


MODULE_PATH = Path(__file__).resolve().parents[1] / "i18n_ios_inventory.py"
SPEC = importlib.util.spec_from_file_location("i18n_ios_inventory", MODULE_PATH)
inventory = importlib.util.module_from_spec(SPEC)
assert SPEC.loader is not None
SPEC.loader.exec_module(inventory)


class IosInventoryTest(unittest.TestCase):
    def test_extracts_plain_escaped_and_interpolated_translation_keys(self):
        source = r'''
            T("Simple")
            tr("Line one\nLine two")
            tr("A \(amount.formatted()) walk for \(flag ? "today" : "tomorrow")")
        '''
        self.assertEqual(
            {"Simple", "Line one\nLine two", "A {0} walk for {1}"},
            inventory.swift_keys(source),
        )

    def test_ignores_pretranslated_display_and_nonliteral_calls(self):
        source = '''
            D("Already translated")
            tr(value)
            T(dynamicTitle)
        '''
        self.assertEqual(set(), inventory.swift_keys(source))

    def test_inventory_line_encoding_preserves_newlines_and_trailing_spaces(self):
        self.assertEqual("one\\ntwo", inventory.encoded_line("one\ntwo"))
        self.assertEqual("join\\u0020\\u0020", inventory.encoded_line("join  "))


if __name__ == "__main__":
    unittest.main()
