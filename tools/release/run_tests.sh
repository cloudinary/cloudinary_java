#!/usr/bin/env bash
# Runs the CI tests of each module against a fresh test cloud
set -euo pipefail
cd "$(dirname "$0")/../.."

for module in core http5 taglib; do
  ./gradlew createTestSubAccount -PmoduleName="$module"
  unset CLOUDINARY_URL
  source tools/cloudinary_url.txt
  ./gradlew -DCLOUDINARY_URL="${CLOUDINARY_URL:-}" ciTest -p "cloudinary-$module"
done
