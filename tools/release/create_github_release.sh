#!/usr/bin/env bash
# Creates the tag and GitHub release with the changelog entry of the version as notes
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

sha="${GITHUB_SHA:-$(git rev-parse HEAD)}"
version=$(current_version)
notes=$(mktemp)
# Print the body of the entry: skip its header, underline and leading blank lines
awk -v header="$version / " '
  found && /^[0-9]+\.[0-9]+\.[0-9]+ \/ / { exit }
  found && !started && (/^=+$/ || /^[[:space:]]*$/) { next }
  found { started = 1; print }
  !found && index($0, header) == 1 { found = 1 }
' CHANGELOG.md > "$notes"

[[ -s "$notes" ]] || notice "CHANGELOG.md has no entry for $version, so the release notes are empty"

# Update the release when it already exists
if gh release view "$version" > /dev/null 2>&1; then
  gh release edit "$version" --title "Version $version" --notes-file "$notes"
else
  gh release create "$version" --target "$sha" --title "Version $version" --notes-file "$notes"
fi
