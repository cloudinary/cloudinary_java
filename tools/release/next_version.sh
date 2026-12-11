#!/usr/bin/env bash
# Prints the next version for patch, minor, major or an explicit version
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

input="${1:-}"
current=$(current_version)
IFS=. read -r major minor patch <<< "$current"
case "$input" in
  patch) new="$major.$minor.$((patch + 1))" ;;
  minor) new="$major.$((minor + 1)).0" ;;
  major) new="$((major + 1)).0.0" ;;
  *)     new="$input" ;;
esac
[[ "$new" =~ $VERSION_PATTERN ]] || die "Invalid version: '$new'"
highest=$(printf '%s\n' "$current" "$new" | sort -V | tail -1)
if [[ "$new" == "$current" || "$highest" != "$new" ]]; then
  die "Version $new is not higher than the current version $current"
fi
if git rev-parse -q --verify "refs/tags/$new" > /dev/null; then
  die "Tag $new already exists"
fi
echo "$new"
