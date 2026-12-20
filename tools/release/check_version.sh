#!/usr/bin/env bash
# Prints the version and which stages of the release workflow should run
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

dry_run="${DRY_RUN:-false}"
force="${FORCE:-false}"
tests="${RUN_TESTS:-true}"
publish="${RUN_PUBLISH:-true}"
release="${RUN_RELEASE:-true}"
ref="${REF:?REF is not set}"

if [[ "$ref" != "refs/heads/$BASE_BRANCH" ]]; then
  die "The release workflow can only run from $BASE_BRANCH, not from $ref"
fi
version=$(current_version)
proceed=true
if [[ "$dry_run" == "true" ]]; then
  publish=false
  release=false
elif [[ "$force" != "true" ]]; then
  # A release runs only for a version that has no tag yet
  status=0
  git ls-remote --exit-code --tags origin "refs/tags/$version" > /dev/null || status=$?
  case "$status" in
    0) notice "Version $version is already released (the tag exists), so nothing was done. Use force to run anyway"; proceed=false ;;
    2) echo "Tag $version does not exist yet" >&2 ;;
    *) die "Could not check the tags on origin" ;;
  esac
fi
# The bundle is needed for a dry run and for publishing
build=$publish
[[ "$dry_run" == "true" ]] && build=true

echo "version=$version"
echo "dry_run=$dry_run"
echo "force=$force"
echo "proceed=$proceed"
echo "tests=$tests"
echo "build=$build"
echo "publish=$publish"
echo "release=$release"
# Print the changelog entry as a multiline output
delimiter="changes_$RANDOM$RANDOM"
echo "changes<<$delimiter"
changelog_entry "$version"
echo "$delimiter"
