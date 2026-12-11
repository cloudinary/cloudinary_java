#!/usr/bin/env bash
# Runs the CI tests of each module against a fresh test cloud
set -euo pipefail
cd "$(dirname "$0")/../.."

# The account provisioning tests are not part of the release tests
unset CLOUDINARY_ACCOUNT_URL
for module in core http5 taglib; do
  ./gradlew createTestSubAccount -PmoduleName="$module"
  unset CLOUDINARY_URL
  source tools/cloudinary_url.txt
  ./gradlew -DCLOUDINARY_URL="${CLOUDINARY_URL:-}" ciTest -p "cloudinary-$module"
done
