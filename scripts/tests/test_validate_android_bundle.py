from __future__ import annotations

import hashlib
import json
import shutil
import subprocess
import tempfile
import unittest
import warnings
import zipfile
from dataclasses import replace
from pathlib import Path
from unittest.mock import patch

from scripts.stage_image_embedder_model import DEFAULT_MANIFEST, ModelArtifactError, load_manifest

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

    def test_rejects_noncanonical_bundle_entries(self) -> None:
        for entry in (
            "./model_pack/manifest/AndroidManifest.xml",
            "base/assets/./model/gemma.gguf",
            "base/assets//model/gemma.gguf",
            "base/assets/../model/gemma.gguf",
            "/model_pack/manifest/AndroidManifest.xml",
            "model_pack\\manifest\\AndroidManifest.xml",
        ):
            with self.subTest(entry=entry):
                with self.assertRaisesRegex(ValidationError, "noncanonical App Bundle entry"):
                    validate_core_inventory({"base/manifest/AndroidManifest.xml", entry})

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


CORE_BYTES = b"synthetic embedder fixture"
CORE_MANIFEST = replace(
    load_manifest(), byte_size=len(CORE_BYTES), sha256=hashlib.sha256(CORE_BYTES).hexdigest()
)
CORE_ENTRY = f"base/assets/{CORE_MANIFEST.file_name}"


def write_core_bundle(aab: Path, payloads: list[tuple[str, bytes]]) -> None:
    with zipfile.ZipFile(aab, "w") as archive:
        archive.writestr("base/manifest/AndroidManifest.xml", b"base")
        for entry, data in payloads:
            archive.writestr(entry, data)


class BundleValidationTest(unittest.TestCase):
    def test_writes_core_inventory_report(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            aab = root / "core.aab"
            report = root / "report.md"
            write_core_bundle(aab, [(CORE_ENTRY, CORE_BYTES)])
            with patch("scripts.validate_android_bundle.load_manifest", return_value=CORE_MANIFEST):
                validate_bundle(aab, None, report)
            content = report.read_text(encoding="utf-8")
            self.assertIn("absent from archive inventory", content)
            self.assertIn(CORE_MANIFEST.sha256, content)
            self.assertIn(hashlib.sha256(aab.read_bytes()).hexdigest(), content)
            self.assertNotIn("dist:on-demand", content)

    def test_core_failures_invalidate_previous_report(self) -> None:
        cases = [
            ([], ValidationError, "exactly one packaged image embedder"),
            ([("base/assets/wrong.tflite", CORE_BYTES)], ValidationError, "exactly one"),
            ([(CORE_ENTRY, b"short")], ValidationError, "byte-size mismatch"),
            ([(CORE_ENTRY, b"x" * len(CORE_BYTES))], ModelArtifactError, "SHA-256 mismatch"),
            ([(CORE_ENTRY, CORE_BYTES), (CORE_ENTRY, CORE_BYTES)], ValidationError, "exactly one"),
            ([(f"other/assets/{CORE_MANIFEST.file_name}", CORE_BYTES)], ValidationError, "exactly one"),
            ([(CORE_ENTRY, CORE_BYTES), (f"other/assets/{CORE_MANIFEST.file_name}", CORE_BYTES)], ValidationError, "exactly one"),
            ([(CORE_ENTRY, CORE_BYTES), ("model_pack/assets/model/model.task", b"x")],
             ValidationError, "optional semantic-model payload"),
        ]
        for payloads, error, message in cases:
            with self.subTest(payloads=payloads), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                aab = root / "core.aab"
                report = root / "report.md"
                report.write_text("old success", encoding="utf-8")
                with warnings.catch_warnings():
                    warnings.simplefilter("ignore", UserWarning)
                    write_core_bundle(aab, payloads)
                original = aab.read_bytes()
                with patch("scripts.validate_android_bundle.load_manifest", return_value=CORE_MANIFEST):
                    with self.assertRaisesRegex(error, message):
                        validate_bundle(aab, None, report)
                self.assertFalse(report.exists())
                self.assertEqual(aab.read_bytes(), original)

    def test_report_cannot_overwrite_bundle(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            aab = Path(directory) / "core.aab"
            write_core_bundle(aab, [(CORE_ENTRY, CORE_BYTES)])
            original = aab.read_bytes()
            with self.assertRaisesRegex(ValidationError, "report destination"):
                validate_bundle(aab, None, aab)
            self.assertEqual(aab.read_bytes(), original)

    def test_existing_aab_wrapper_qualifies_without_build_or_download(self) -> None:
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory)
            source_root = DEFAULT_MANIFEST.parents[1]
            for relative in (
                "scripts/ci/verify_android_bundle.sh",
                "scripts/validate_android_bundle.py",
                "scripts/stage_image_embedder_model.py",
            ):
                destination = root / relative
                destination.parent.mkdir(parents=True, exist_ok=True)
                shutil.copyfile(source_root / relative, destination)
            fixture = json.loads(DEFAULT_MANIFEST.read_text(encoding="utf-8"))
            fixture.update(byte_size=CORE_MANIFEST.byte_size, sha256=CORE_MANIFEST.sha256)
            (root / "models").mkdir()
            (root / "models/image-embedder.json").write_text(json.dumps(fixture), encoding="utf-8")
            aab = root / "core.aab"
            write_core_bundle(aab, [(CORE_ENTRY, CORE_BYTES)])
            original = aab.read_bytes()
            command = ["bash", "scripts/ci/verify_android_bundle.sh", "--aab", str(aab)]
            completed = subprocess.run(command, cwd=root, capture_output=True, text=True)
            self.assertEqual(completed.returncode, 0, completed.stderr)
            report = root / "build/reports/android-bundle/topology.md"
            self.assertIn(CORE_MANIFEST.sha256, report.read_text(encoding="utf-8"))
            self.assertEqual(aab.read_bytes(), original)
            self.assertFalse((root / "eyespie").exists())
            write_core_bundle(aab, [])
            failed = subprocess.run(command, cwd=root, capture_output=True, text=True)
            self.assertNotEqual(failed.returncode, 0)
            self.assertFalse(report.exists())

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
