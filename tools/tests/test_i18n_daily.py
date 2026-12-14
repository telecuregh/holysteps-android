import hashlib
import importlib.util
import json
import sys
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

MODULE = Path(__file__).resolve().parents[1] / "i18n_daily.py"
SPEC = importlib.util.spec_from_file_location("hs_i18n_daily", MODULE)
daily = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = daily
SPEC.loader.exec_module(daily)


class DailyContinuationTests(unittest.TestCase):
    def test_current_certificate_matches_pack_bytes(self):
        with tempfile.TemporaryDirectory() as temp:
            work = Path(temp)
            locale_dir = work / "de"
            locale_dir.mkdir()
            pack = locale_dir / "de.json"
            pack.write_text('{"Hello":"Hallo"}\n', "utf-8")
            digest = hashlib.sha256(pack.read_bytes()).hexdigest()
            (locale_dir / "certificate.json").write_text(
                json.dumps({"pack_sha256": digest}), "utf-8"
            )
            with patch.object(daily, "WORK", work):
                self.assertTrue(daily.certificate_is_current("de"))
                pack.write_text('{"Hello":"Guten Tag"}\n', "utf-8")
                self.assertFalse(daily.certificate_is_current("de"))

    def test_generation_complete_requires_generated_with_zero_remaining(self):
        with tempfile.TemporaryDirectory() as temp:
            work = Path(temp)
            locale_dir = work / "fil"
            locale_dir.mkdir()
            state = locale_dir / "state.json"
            state.write_text(json.dumps({"status": "in_progress", "remaining": 5}), "utf-8")
            with patch.object(daily, "WORK", work):
                self.assertFalse(daily.generation_is_complete("fil"))
                state.write_text(json.dumps({"status": "generated", "remaining": 0}), "utf-8")
                self.assertTrue(daily.generation_is_complete("fil"))


if __name__ == "__main__":
    unittest.main()
