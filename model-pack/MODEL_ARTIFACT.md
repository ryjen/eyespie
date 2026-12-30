# Android model packaging

Ordinary Android core bundles do not attach the optional semantic model pack.
Production optional-model delivery remains gated by #24, #90, #132 and #134.

## Historical experimental artifact (unavailable)

The old gated `litert-community/gemma-3-270m-it` MediaPipe task bundle is not
downloaded automatically. The historical staging script and
`:model-pack:verifyModelArtifact` task remain for reference, but the
`androidSmokeModelDescriptor` source was removed during the backendless reboot.
Both commands fail closed when that descriptor is absent; staging checks the
descriptor before modifying the ignored artifact or committed manifest. Do not
stage this model or restore the obsolete runtime for ordinary core qualification.
Future experimental work must first reconcile the descriptor and obtain the
applicable model rights, notices and #24 approvals.

## Validate an existing ordinary core bundle

For a separately authorized unsigned successor AAB, run the read-only archive
validator (the AAB is not modified; the validator writes the report and verifies
a temporary copy of the core embedder, then removes it):

```bash
bash scripts/ci/verify_android_bundle.sh --aab /path/to/core.aab
```

Or invoke the same validator directly:

```bash
python3 -B scripts/validate_android_bundle.py --aab /path/to/core.aab \
  --core-only --report /path/to/bundle-report.md
```

Success requires canonical archive entry names, the base manifest, absence of the known optional `model_pack`
module, model-asset paths/manifests and `.task` entries, and exactly one required
base image embedder with the size and SHA-256 pinned in
`models/image-embedder.json`. The report identifies the exact AAB digest.
This is path-based inventory and byte verification, not a general model-format
scanner, signing check, complete provenance audit or runtime test. A digest-bound
successful command and independent qualification evidence are required.
The wrapper's legacy no-argument mode stages the core embedder and builds a
debug bundle; use only the existing-AAB mode for read-only qualification.
The existing on-demand mode remains for future #24 work, not ordinary bundles.
