#!/usr/bin/env bash
# Signs the artifacts in a local Maven repository and zips them into a bundle
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

repo="${1:-}"
bundle="${2:-}"
[[ -d "$repo" && "$bundle" == /* ]] || die "Usage: $0 <maven repository dir> <absolute bundle path>"
: "${GPG_PASSWORD:?GPG_PASSWORD is not set}"
version=$(current_version)
path=$(group_path)
module_names=$(modules)

cd "$repo"
# Every module must have its pom, jar, sources and javadoc
for module in $module_names; do
  for suffix in .pom .jar -sources.jar -javadoc.jar; do
    file="$path/$module/$version/$module-$version$suffix"
    [[ -s "$file" ]] || die "Missing artifact: $file"
  done
done
import_signing_key
# Add a verified signature and checksums next to every jar and pom
find "$path" -type f \( -name '*.jar' -o -name '*.pom' \) | sort | while read -r file; do
  sign_file "$file"
  gpg --batch --quiet --verify "$file.asc" "$file" 2> /dev/null || die "The signature of $file does not verify"
  md5sum "$file" | cut -d' ' -f1 > "$file.md5"
  sha1sum "$file" | cut -d' ' -f1 > "$file.sha1"
done
rm -f "$bundle"
zip -q -r "$bundle" "$path" -x '*maven-metadata*'
unzip -l "$bundle"
echo "Signed bundle: $bundle"
