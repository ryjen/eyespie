from __future__ import annotations

import argparse
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

from scripts import stage_android_model_artifact as stager


class UnavailableExperimentalStagingTest(unittest.TestCase):
    def test_absent_or_invalid_descriptor_fails_before_mutation(self) -> None:
        for descriptor in (None, "unrelated Kotlin source"):
            with self.subTest(descriptor=descriptor), tempfile.TemporaryDirectory() as directory:
                root = Path(directory)
                model_dir = root / "models"
                model_dir.mkdir()
                existing = model_dir / "existing.task"
                existing.write_bytes(b"retained fixture")
                manifest = model_dir / "manifest.json"
                manifest.write_bytes(b"retained manifest")
                source = root / "new.task"
                source.write_bytes(b"new fixture")
                module = root / "Module.android.kt"
                if descriptor is not None:
                    module.write_text(descriptor, encoding="utf-8")
                args = argparse.Namespace(
                    artifact=source, model_id="experiment", version="v1",
                    minimum_runtime_version="0.10.35", minimum_model_abi=1,
                )
                before = {path.name: path.read_bytes() for path in model_dir.iterdir()}
                with patch.multiple(
                    stager, MODEL_DIR=model_dir, MANIFEST_PATH=manifest, MODULE_PATH=module
                ):
                    with self.assertRaisesRegex(SystemExit, "Experimental model staging unavailable"):
                        stager.stage(args)
                    with self.assertRaisesRegex(SystemExit, "Experimental model staging unavailable"):
                        stager.verify(require_artifact=False)
                    with self.assertRaisesRegex(SystemExit, "Experimental model staging unavailable"):
                        stager.verify(require_artifact=True)
                self.assertEqual({path.name: path.read_bytes() for path in model_dir.iterdir()}, before)
                self.assertEqual(source.read_bytes(), b"new fixture")
                if descriptor is None:
                    self.assertFalse(module.exists())
                else:
                    self.assertEqual(module.read_text(encoding="utf-8"), descriptor)


if __name__ == "__main__":
    unittest.main()
