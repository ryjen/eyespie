from __future__ import annotations

import tempfile
import unittest
import zipfile
from pathlib import Path

from scripts.validate_android_bundle import (
    ValidationError,
    validate_bundle,
    validate_core_inventory,
    validate_inventory,
)

DIST = "http://schemas.android.com/apk/distribution"


def manifest(mode: str = "on-demand") -> str:
    return f'''<?xml version="1.0" encoding="utf-8"?>
<manifest xmlns:dist="{DIST}">
  <dist:module dist:type="asset-pack">
    <dist:delivery><dist:{mode} /></dist:delivery>
  </dist:module>
</manifest>
'''


VALID_ENTRIES = {
    "base/manifest/AndroidManifest.xml",
    "base/dex/classes.dex",
    "model_pack/manifest/AndroidManifest.xml",
    "model_pack/assets/model/manifest.json",
}


class InventoryValidationTest(unittest.TestCase):
    def test_accepts_valid_topology(self) -> None:
        validate_inventory(VALID_ENTRIES, manifest())

    def test_rejects_missing_model_pack(self) -> None:
        with self.assertRaisesRegex(ValidationError, "model_pack is absent"):
            validate_inventory({"base/manifest/AndroidManifest.xml"}, manifest())

    def test_rejects_missing_model_manifest(self) -> None:
        with self.assertRaisesRegex(ValidationError, "required model manifest is absent"):
            validate_inventory(
                {
                    "base/manifest/AndroidManifest.xml",
                    "model_pack/manifest/AndroidManifest.xml",
                },
                manifest(),
            )

    def test_rejects_base_model_leakage(self) -> None:
        with self.assertRaisesRegex(ValidationError, "leaked into the base module"):
            validate_inventory(
                VALID_ENTRIES | {"base/assets/model/model.task"},
                manifest(),
            )

    def test_rejects_install_time_delivery(self) -> None:
        with self.assertRaisesRegex(ValidationError, "found install-time"):
            validate_inventory(VALID_ENTRIES, manifest("install-time"))

    def test_rejects_fast_follow_delivery(self) -> None:
        with self.assertRaisesRegex(ValidationError, "found fast-follow"):
            validate_inventory(VALID_ENTRIES, manifest("fast-follow"))

    def test_rejects_missing_delivery(self) -> None:
        missing_delivery = f'''<manifest xmlns:dist="{DIST}">
  <dist:module dist:type="asset-pack" />
</manifest>'''
        with self.assertRaisesRegex(ValidationError, "missing dist:delivery"):
            validate_inventory(VALID_ENTRIES, missing_delivery)

    def test_rejects_ambiguous_delivery(self) -> None:
        ambiguous = f'''<manifest xmlns:dist="{DIST}">
  <dist:module dist:type="asset-pack">
    <dist:delivery>
      <dist:on-demand />
      <dist:fast-follow />
    </dist:delivery>
  </dist:module>
</manifest>'''
        with self.assertRaisesRegex(ValidationError, "exactly one delivery mode"):
            validate_inventory(VALID_ENTRIES, ambiguous)

    def test_rejects_non_asset_pack_module(self) -> None:
        feature_module = manifest().replace('dist:type="asset-pack"', 'dist:type="feature"')
        with self.assertRaisesRegex(ValidationError, "must be asset-pack"):
            validate_inventory(VALID_ENTRIES, feature_module)


class CoreInventoryValidationTest(unittest.TestCase):
    def test_core_embedder_is_permitted(self) -> None:
        validate_core_inventory({
            "base/manifest/AndroidManifest.xml",
            "base/assets/mobilenet_v3.tflite",
            "BundleConfig.pb",
        })

    def test_rejects_missing_base_manifest(self) -> None:
        with self.assertRaisesRegex(ValidationError, "base module manifest is absent"):
            validate_core_inventory({"base/dex/classes.dex"})

    def test_rejects_optional_model_payloads(self) -> None:
        for entry in (
            "model_pack/manifest/AndroidManifest.xml",
            "base/assets/model/manifest.json",
            "base/assets/gemma.TASK",
            "other/assets/model/gemma.gguf",
        ):
            with self.subTest(entry=entry):
                with self.assertRaisesRegex(ValidationError, "optional semantic-model payload"):
                    validate_core_inventory({"base/manifest/AndroidManifest.xml", entry})


class BundleValidationTest(unittest.TestCase):
    def test_writes_core_inventory_report(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            aab = root / "core.aab"
            report = root / "report.md"
            with zipfile.ZipFile(aab, "w") as archive:
                archive.writestr("base/manifest/AndroidManifest.xml", b"base")
                archive.writestr("base/assets/embedder.tflite", b"core")
            validate_bundle(aab, None, report)
            content = report.read_text(encoding="utf-8")
            self.assertIn("absent from archive inventory", content)
            self.assertNotIn("dist:on-demand", content)


    def test_writes_stable_size_report(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            aab = root / "app-debug.aab"
            decoded_manifest = root / "model-pack-manifest.xml"
            report = root / "bundle-report.md"
            decoded_manifest.write_text(manifest(), encoding="utf-8")
            with zipfile.ZipFile(aab, "w", compression=zipfile.ZIP_DEFLATED) as archive:
                archive.writestr("base/manifest/AndroidManifest.xml", b"base")
                archive.writestr("model_pack/manifest/AndroidManifest.xml", b"pack")
                archive.writestr("model_pack/assets/model/manifest.json", b"{}")

            validate_bundle(aab, decoded_manifest, report)

            content = report.read_text(encoding="utf-8")
            self.assertIn("# Android App Bundle topology", content)
            self.assertIn("`base`", content)
            self.assertIn("`model_pack`", content)
            self.assertIn("Total archive size", content)
            self.assertIn("structurally configured", content)


if __name__ == "__main__":
    unittest.main()
