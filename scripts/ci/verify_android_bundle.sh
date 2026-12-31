#!/usr/bin/env bash
set -euo pipefail

report_dir="build/reports/android-bundle"
report_path="$report_dir/topology.md"

if (( $# == 0 )); then
  # Legacy debug build mode; not used for read-only unsigned AAB qualification.
  rm -f -- "$report_path"
  python3 scripts/stage_image_embedder_model.py stage --target android

  ./gradlew \
    :app:bundleDebug \
    --no-daemon \
    --parallel \
    --build-cache \
    --configuration-cache

  shopt -s nullglob
  bundles=(eyespie/build/outputs/bundle/debug/*.aab)
  if (( ${#bundles[@]} != 1 )); then
    printf 'expected exactly one debug AAB, found %d\n' "${#bundles[@]}" >&2
    exit 1
  fi
  aab_path="${bundles[0]}"
elif (( $# == 2 )) && [[ "$1" == "--aab" ]]; then
  # Validate an existing artifact without staging, building or signing.
  aab_path="$2"
else
  printf 'usage: %s [--aab PATH]\n' "$0" >&2
  exit 2
fi

python3 -B scripts/validate_android_bundle.py \
  --aab "$aab_path" \
  --core-only \
  --report "$report_path"

printf 'AAB_PATH=%s\n' "$aab_path"
printf 'TOPOLOGY_REPORT=%s\n' "$report_path"
