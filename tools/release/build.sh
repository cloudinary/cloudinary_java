#!/usr/bin/env bash
# Builds the jars and poms of all modules into a local Maven repository
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

repo="${1:-}"
[[ "$repo" == /* ]] || die "Usage: $0 <absolute maven repository dir>"
# centralPassword only switches on the publishing block of publish.gradle
./gradlew clean publishToMavenLocal -PcentralPassword=unused -Dmaven.repo.local="$repo"
