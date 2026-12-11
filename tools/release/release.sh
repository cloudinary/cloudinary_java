#!/usr/bin/env bash
# Runs the release of the current version locally, stage by stage
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

usage() {
  cat >&2 << 'EOF'
Usage: tools/release/release.sh [options] [stage...]

Stages, run in this order when none is given:
  test      run the CI tests against a fresh test cloud
  build     build the jars and poms
  sign      sign the artifacts and create the bundle
  verify    check the Sonatype token and the published signing key
  publish   upload the bundle to Sonatype
  release   create the tag and GitHub release

Options:
  --dry-run   stop after verify; nothing is uploaded or tagged
  --force     upload even when the version is already on Maven Central
EOF
  exit 1
}

dry_run=false
stages=()
for arg in "$@"; do
  case "$arg" in
    --dry-run) dry_run=true ;;
    --force) export FORCE=true ;;
    test|build|sign|verify|publish|release) stages+=("$arg") ;;
    *) usage ;;
  esac
done
if [[ ${#stages[@]} -eq 0 ]]; then
  stages=(test build sign verify publish release)
fi

version=$(current_version)
work="${WORK_DIR:-${TMPDIR:-/tmp}/cloudinary-java-release-$version}"
repo="$work/m2"
bundle="$work/cloudinary-java-$version-bundle.zip"
mkdir -p "$work"

for stage in "${stages[@]}"; do
  if [[ "$dry_run" == "true" && ( "$stage" == publish || "$stage" == release ) ]]; then
    echo "== $stage: skipped, dry run"
    continue
  fi
  echo "== $stage"
  case "$stage" in
    test) tools/release/run_tests.sh ;;
    build) rm -rf "$repo"; tools/release/build.sh "$repo" ;;
    sign) tools/release/sign_bundle.sh "$repo" "$bundle" ;;
    verify) tools/release/verify_credentials.sh ;;
    publish) tools/release/publish.sh "$bundle" ;;
    release) tools/release/create_github_release.sh ;;
  esac
done
echo "Done. Bundle: $bundle"
