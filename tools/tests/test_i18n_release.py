import hashlib
import importlib.util
import json
import sys
import tempfile
import unittest
from pathlib import Path


MODULE = Path(__file__).resolve().parents[1] / "i18n_release.py"
SPEC = importlib.util.spec_from_file_location("hs_i18n_release", MODULE)
release = importlib.util.module_from_spec(SPEC)
sys.modules[SPEC.name] = release
SPEC.loader.exec_module(release)


class IntegrationTests(unittest.TestCase):
    def test_integration_refreshes_required_inventory_hash(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            required = root / "i18n-required.txt"
            packs = root / "packs.json"
            assets = root / "assets"
            source = root / "I18n.kt"
            locales = root / "locales_config.xml"
            required.write_text("One\nTwo\n", "utf-8")
            packs.write_text(json.dumps({
                "schema": 1,
                "required_keys_sha256": "stale",
                "packs": {"en": {"status": "source"}, "de": {"status": "blocked"}},
            }), "utf-8")
            source.write_text('        DE("de", "Deutsch", "de", assetTag = null, contentReady = false),\n', "utf-8")

            original = {name: getattr(release, name) for name in
                        ("REQUIRED", "PACKS", "ASSETS", "I18N", "LOCALES_XML", "certified")}
            try:
                release.REQUIRED = required
                release.PACKS = packs
                release.ASSETS = assets
                release.I18N = source
                release.LOCALES_XML = locales
                pack_bytes = b'{"One":"Eins","Two":"Zwei"}\n'
                cert_bytes = b'{"locale":"de"}\n'
                release.certified = lambda _locale: (pack_bytes, cert_bytes, {
                    "strings": 2, "review_batches": 1,
                })
                release.integrate(["de"], apply=True)
            finally:
                for name, value in original.items():
                    setattr(release, name, value)

            manifest = json.loads(packs.read_text("utf-8"))
            self.assertEqual(
                hashlib.sha256(required.read_bytes()).hexdigest(),
                manifest["required_keys_sha256"],
            )


class HumanReviewTests(unittest.TestCase):
    def test_human_review_is_recorded_as_not_machine_certified(self):
        cert = {"review": {"method": "human-specialist", "machine_certified": False}}
        self.assertEqual("human-specialist", release.review_kind(cert))
        self.assertEqual("certificate-gated-local-ai", release.review_kind({"review_batches": 3}))

    def test_named_placeholders_are_part_of_the_release_check(self):
        self.assertNotEqual(release.placeholders("Bless {name}"), release.placeholders("Benedici {nome}"))
        self.assertNotEqual(release.placeholders("%,d steps"), release.placeholders("%d passi"))
        self.assertEqual(release.placeholders("{name} and {name}"), release.placeholders("{name} y él"))

    def test_pending_review_closes_only_when_every_complete_pack_is_certified_for_this_inventory(self):
        with tempfile.TemporaryDirectory() as directory:
            required = Path(directory) / "req.txt"; required.write_text("One\n", "utf-8")
            original = release.REQUIRED
            try:
                release.REQUIRED = required
                inventory = hashlib.sha256(required.read_bytes()).hexdigest()
                manifest = {"pending_review": {"keys": ["One"]},
                            "packs": {"en": {"status": "source"}, "de": {"status": "complete", "asset_sha256": "a"}}}
                release.close_pending_review(manifest, {"de": (b"", b"", {"required_keys_sha256": "old", "pack_sha256": "a"})})
                self.assertEqual(["One"], manifest["pending_review"]["keys"])
                release.close_pending_review(manifest, {"de": (b"", b"", {"required_keys_sha256": inventory, "pack_sha256": "a"})})
                self.assertEqual([], manifest["pending_review"]["keys"])
            finally:
                release.REQUIRED = original


if __name__ == "__main__":
    unittest.main()
