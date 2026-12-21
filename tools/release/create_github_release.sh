#!/usr/bin/env bash
# Creates the tag and GitHub release with the changelog entry of the version as notes
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

sha="${GITHUB_SHA:-$(git rev-parse HEAD)}"
version=$(current_version)
notes=$(mktemp)
changelog_entry "$version" > "$notes"

[[ -s "$notes" ]] || notice "CHANGELOG.md has no entry for $version, so the release notes are empty"

# Update the release when it already exists
if gh release view "$version" > /dev/null 2>&1; then
  gh release edit "$version" --title "Version $version" --notes-file "$notes"
else
  gh release create "$version" --target "$sha" --title "Version $version" --notes-file "$notes"
fi
