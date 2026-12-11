#!/usr/bin/env bash
# Prepends a changelog entry listing the commits since the last tag
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

new="${1:-}"
[[ "$new" =~ $VERSION_PATTERN ]] || die "Usage: $0 <new version>"
last_tag=$(git describe --tags --abbrev=0)
changes=$(git log --no-merges --reverse --pretty='* %s' "$last_tag..HEAD")
printf '%s / %s\n==================\n\n%s\n\n' "$new" "$(date +%Y-%m-%d)" "$changes" \
  | cat - CHANGELOG.md > CHANGELOG.md.tmp
mv CHANGELOG.md.tmp CHANGELOG.md
