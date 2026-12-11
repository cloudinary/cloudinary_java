#!/usr/bin/env bash
# Replaces the current version with the given one in the versioned files
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

new="${1:-}"
[[ "$new" =~ $VERSION_PATTERN ]] || die "Usage: $0 <new version>"
java_file=cloudinary-core/src/main/java/com/cloudinary/Cloudinary.java
current=$(current_version)
current_re=${current//./\\.}
new_re=${new//./\\.}
sed -i.bak "s/^version=.*/version=$new/" gradle.properties
sed -i.bak "s/VERSION = \"$current_re\"/VERSION = \"$new\"/" "$java_file"
sed -i.bak "s/$current_re/$new/g" README.md
rm gradle.properties.bak "$java_file.bak" README.md.bak

# Every file must now carry the new version
grep -q "^version=$new_re$" gradle.properties || die "gradle.properties was not updated to $new"
grep -q "VERSION = \"$new_re\"" "$java_file" || die "$java_file was not updated to $new"
grep -q "$new_re" README.md || die "README.md was not updated to $new"
