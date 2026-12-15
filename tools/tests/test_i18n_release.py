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


if __name__ == "__main__":
    unittest.main()
