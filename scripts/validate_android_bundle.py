#!/usr/bin/env python3
"""Validate the packaged Android App Bundle module and model-pack topology."""

from __future__ import annotations

import argparse
import hashlib
import html
import os
import shutil
import sys
import tempfile
import xml.etree.ElementTree as ET
import zipfile
from dataclasses import dataclass
from pathlib import Path, PurePosixPath
from typing import BinaryIO

# Support direct script execution and package imports by tests.
if __package__:
    from .stage_image_embedder_model import DEFAULT_MANIFEST, ModelArtifactError, load_manifest, verify_file
else:
    from stage_image_embedder_model import DEFAULT_MANIFEST, ModelArtifactError, load_manifest, verify_file

BASE_MODULE = "base"
MODEL_PACK_MODULE = "model_pack"
MODEL_MANIFEST = f"{MODEL_PACK_MODULE}/assets/model/manifest.json"
BASE_MODEL_PREFIX = f"{BASE_MODULE}/assets/model/"
DIST_NAMESPACE = "http://schemas.android.com/apk/distribution"
DELIVERY_MODES = {"install-time", "fast-follow", "on-demand"}


class ValidationError(RuntimeError):
    """Raised when an App Bundle violates the expected topology."""


@dataclass(frozen=True)
class ModuleSize:
    compressed: int = 0
    uncompressed: int = 0
    files: int = 0


def module_for_entry(name: str) -> str | None:
    path = PurePosixPath(name)
    if not path.parts or name.endswith("/"):
        return None
    return path.parts[0]


def inventory(archive: zipfile.ZipFile) -> tuple[set[str], dict[str, ModuleSize]]:
    modules: set[str] = set()
    sizes: dict[str, ModuleSize] = {}
    for entry in archive.infolist():
        module = module_for_entry(entry.filename)
        if module is None:
            continue
        modules.add(module)
        current = sizes.get(module, ModuleSize())
        sizes[module] = ModuleSize(
            compressed=current.compressed + entry.compress_size,
            uncompressed=current.uncompressed + entry.file_size,
            files=current.files + 1,
        )
    return modules, sizes


def parse_asset_pack_delivery_mode(manifest_xml: str) -> str:
    try:
        root = ET.fromstring(manifest_xml)
    except ET.ParseError as error:
        raise ValidationError(f"invalid decoded model_pack manifest XML: {error}") from error

    module = root.find(f"{{{DIST_NAMESPACE}}}module")
    if module is None:
        raise ValidationError("model_pack manifest is missing dist:module")

    module_type = module.get(f"{{{DIST_NAMESPACE}}}type")
    if module_type != "asset-pack":
        raise ValidationError(
            f"model_pack dist:module type must be asset-pack, found {module_type!r}"
        )

    delivery = module.find(f"{{{DIST_NAMESPACE}}}delivery")
    if delivery is None:
        raise ValidationError("model_pack manifest is missing dist:delivery")

    modes = [
        child.tag.rsplit("}", 1)[-1]
        for child in delivery
        if child.tag.startswith(f"{{{DIST_NAMESPACE}}}")
        and child.tag.rsplit("}", 1)[-1] in DELIVERY_MODES
    ]
    if len(modes) != 1:
        raise ValidationError(
            "model_pack dist:delivery must contain exactly one delivery mode; "
            f"found {modes or 'none'}"
        )
    return modes[0]


def validate_inventory(entries: set[str], manifest_xml: str) -> None:
    modules = {
        PurePosixPath(entry).parts[0]
        for entry in entries
        if PurePosixPath(entry).parts
    }
    if BASE_MODULE not in modules:
        raise ValidationError("base module is absent from the App Bundle")
    if MODEL_PACK_MODULE not in modules:
        raise ValidationError("model_pack is absent from the App Bundle")
    if MODEL_MANIFEST not in entries:
        raise ValidationError(f"required model manifest is absent: {MODEL_MANIFEST}")

    leaked = sorted(
        entry
        for entry in entries
        if entry.startswith(BASE_MODEL_PREFIX)
        or (entry.startswith(f"{BASE_MODULE}/") and entry.endswith("/model/manifest.json"))
        or (entry.startswith(f"{BASE_MODULE}/") and entry.lower().endswith(".task"))
    )
    if leaked:
        raise ValidationError(
            "model-pack assets leaked into the base module: " + ", ".join(leaked)
        )

    delivery_mode = parse_asset_pack_delivery_mode(manifest_xml)
    if delivery_mode != "on-demand":
        raise ValidationError(
            f"model_pack delivery mode must be on-demand, found {delivery_mode}"
        )


def validate_core_inventory(entries: set[str]) -> None:
    # Reject ambiguous ZIP names before checking known model paths. Inventory
    # and path predicates must agree on the same canonical POSIX entry names.
    for entry in sorted(entries):
        path = PurePosixPath(entry)
        if not path.parts or path.is_absolute() or ".." in path.parts or "\\" in entry or path.as_posix() != entry:
            raise ValidationError(f"noncanonical App Bundle entry: {entry!r}")
    if "base/manifest/AndroidManifest.xml" not in entries:
        raise ValidationError("base module manifest is absent from the App Bundle")

    unexpected = sorted(
        entry
        for entry in entries
        if entry.startswith(f"{MODEL_PACK_MODULE}/")
        or "/assets/model/" in entry
        or entry.endswith("/model/manifest.json")
        or entry.lower().endswith(".task")
    )
    if unexpected:
        raise ValidationError(
            "optional semantic-model payload in core bundle: " + ", ".join(unexpected)
        )


def verify_packaged_embedder(archive: zipfile.ZipFile) -> str:
    manifest = load_manifest()
    entry = f"{BASE_MODULE}/assets/{manifest.file_name}"
    matches = [info for info in archive.infolist() if PurePosixPath(info.filename).name == manifest.file_name]
    if len(matches) != 1 or matches[0].filename != entry:
        raise ValidationError(f"expected exactly one packaged image embedder at {entry}, found {len(matches)} matching filename entries")
    info = matches[0]
    if info.file_size != manifest.byte_size:
        raise ValidationError(
            f"packaged image embedder byte-size mismatch: expected {manifest.byte_size}, got {info.file_size}"
        )
    # Copy only this fixed, size-bounded entry to reuse the existing verifier.
    with tempfile.TemporaryDirectory() as directory:
        model_path = Path(directory) / manifest.file_name
        with archive.open(info) as source, model_path.open("wb") as destination:
            shutil.copyfileobj(source, destination, length=1024 * 1024)
        verify_file(model_path, manifest)
    return manifest.sha256


def archive_identity(stream: BinaryIO) -> tuple[int, str]:
    stream.seek(0)
    digest = hashlib.sha256()
    size = 0
    for chunk in iter(lambda: stream.read(1024 * 1024), b""):
        size += len(chunk)
        digest.update(chunk)
    return size, digest.hexdigest()


def file_identity(stat: os.stat_result) -> tuple[int, int, int, int, int]:
    return (stat.st_dev, stat.st_ino, stat.st_size, stat.st_mtime_ns, stat.st_ctime_ns)


def human_bytes(value: int) -> str:
    units = ("B", "KiB", "MiB", "GiB")
    number = float(value)
    for unit in units:
        if number < 1024 or unit == units[-1]:
            return f"{number:.1f} {unit}" if unit != "B" else f"{int(number)} B"
        number /= 1024
    raise AssertionError("unreachable")


def render_report(
    aab: Path,
    sizes: dict[str, ModuleSize],
    archive_size: int,
    archive_sha256: str,
    *,
    embedder_sha256: str | None = None,
) -> str:
    rows = []
    for module in sorted(sizes):
        size = sizes[module]
        rows.append(
            f"| `{html.escape(module)}` | {size.files} | {human_bytes(size.compressed)} | "
            f"{human_bytes(size.uncompressed)} |"
        )
    return "\n".join(
        [
            "# Android App Bundle topology",
            "",
            f"- Bundle: `{html.escape(aab.name)}`",
            f"- Total archive size: {human_bytes(archive_size)} ({archive_size} bytes)",
            f"- Bundle SHA-256: `{archive_sha256}`",
            *(
                [
                    "- Required base module manifest: `base/manifest/AndroidManifest.xml`",
                    "- Known optional model pack, model paths and .task entries: absent from archive inventory",
                    f"- Required image embedder verified against pinned manifest: `{embedder_sha256}`",
                ]
                if embedder_sha256 is not None
                else [
                    f"- Required modules: `{BASE_MODULE}`, `{MODEL_PACK_MODULE}`",
                    f"- Required model manifest: `{MODEL_MANIFEST}`",
                    "- Delivery mode: `model_pack` is structurally configured as `dist:on-demand`",
                ]
            ),
            "",
            "| Module | Files | Compressed | Uncompressed |",
            "|---|---:|---:|---:|",
            *rows,
            "",
        ]
    )


def validate_bundle(aab: Path, manifest_path: Path | None, report_path: Path) -> None:
    # An explicit report destination is replaceable, never an input file.
    inputs = [aab, DEFAULT_MANIFEST]
    if manifest_path is not None:
        inputs.append(manifest_path)
    if report_path.is_symlink() or any(report_path.resolve() == path.resolve() for path in inputs):
        raise ValidationError("report destination must be distinct from validation inputs and not a symlink")
    report_path.unlink(missing_ok=True)

    if not aab.is_file():
        raise ValidationError(f"App Bundle does not exist: {aab}")
    if manifest_path is not None and not manifest_path.is_file():
        raise ValidationError(f"decoded model_pack manifest does not exist: {manifest_path}")
    embedder_sha256 = None
    with aab.open("rb") as stream:
        initial = file_identity(os.fstat(stream.fileno()))
        with zipfile.ZipFile(stream) as archive:
            entries = {entry.filename for entry in archive.infolist() if not entry.is_dir()}
            _, sizes = inventory(archive)
            if manifest_path is None:
                validate_core_inventory(entries)
                embedder_sha256 = verify_packaged_embedder(archive)
            else:
                validate_inventory(entries, manifest_path.read_text(encoding="utf-8"))
        archive_size, archive_sha256 = archive_identity(stream)
        if (
            file_identity(os.fstat(stream.fileno())) != initial
            or file_identity(aab.stat()) != initial
            or archive_size != initial[2]
        ):
            raise ValidationError("App Bundle changed during validation")

    report = render_report(aab, sizes, archive_size, archive_sha256, embedder_sha256=embedder_sha256)
    report_path.parent.mkdir(parents=True, exist_ok=True)
    # Publish a complete report only after all checks pass.
    temporary_path = None
    try:
        with tempfile.NamedTemporaryFile(
            mode="w", encoding="utf-8", dir=report_path.parent, delete=False
        ) as temporary:
            temporary_path = Path(temporary.name)
            temporary.write(report)
        temporary_path.replace(report_path)
    finally:
        if temporary_path is not None:
            temporary_path.unlink(missing_ok=True)
    print(report, end="")


def main() -> int:
    parser = argparse.ArgumentParser()
    parser.add_argument("--aab", required=True, type=Path)
    topology = parser.add_mutually_exclusive_group(required=True)
    topology.add_argument("--model-pack-manifest", type=Path)
    topology.add_argument("--core-only", action="store_true")
    parser.add_argument("--report", required=True, type=Path)
    args = parser.parse_args()

    try:
        validate_bundle(args.aab, args.model_pack_manifest, args.report)
    except (ValidationError, ModelArtifactError, zipfile.BadZipFile, OSError) as error:
        print(f"Android bundle validation failed: {error}", file=sys.stderr)
        return 1
    return 0


if __name__ == "__main__":
    raise SystemExit(main())
