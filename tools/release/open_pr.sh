#!/usr/bin/env bash
# Commits the version change to a release branch and opens the release PR
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

new="${1:-}"
[[ "$new" =~ $VERSION_PATTERN ]] || die "Usage: $0 <new version>"
force="${FORCE:-false}"
branch="release/$new"

if git ls-remote --exit-code --heads origin "refs/heads/$branch" > /dev/null; then
  [[ "$force" == "true" ]] || die "Branch $branch already exists, run again with force to overwrite it"
fi
git config user.name "github-actions[bot]"
git config user.email "41898282+github-actions[bot]@users.noreply.github.com"
git checkout -B "$branch"
git commit -am "Version $new"
if [[ "$force" == "true" ]]; then
  git push --force origin "$branch"
else
  git push origin "$branch"
fi
# Reuse the open PR of the branch when there is one
if [[ -n "$(gh pr list --head "$branch" --state open --json number --jq '.[].number')" ]]; then
  echo "Updated the open pull request of $branch"
  exit 0
fi
gh pr create \
  --base "$BASE_BRANCH" \
  --head "$branch" \
  --title "Version $new" \
  --body "Edit the \`CHANGELOG.md\` entry in this PR if needed. Merging this PR publishes $new to Maven Central and creates the GitHub release."
