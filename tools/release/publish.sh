#!/usr/bin/env bash
# Uploads the bundle to Sonatype and waits until it is accepted for publishing
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

POLL_ATTEMPTS=30
POLL_INTERVAL=30

bundle="${1:-}"
[[ -s "$bundle" ]] || die "Usage: $0 <bundle path>"
version=$(current_version)
module=$(modules | head -1)

# Skip the upload when a previous run already published this version, unless forced
if [[ "${FORCE:-false}" != "true" ]]; then
  code=$(curl -sS -o /dev/null -w '%{http_code}' "$MAVEN_CENTRAL/$(group_path)/$module/$version/$module-$version.pom")
  case "$code" in
    200) echo "Version $version is already on Maven Central, skipping the upload"; exit 0 ;;
    404) echo "Version $version is not on Maven Central yet" ;;
    *) die "Could not check Maven Central (HTTP $code)" ;;
  esac
fi

central_login
deployment_id=$(curl -fsS -X POST \
  -H "Authorization: Bearer $CENTRAL_TOKEN" \
  -F "bundle=@$bundle;type=application/octet-stream" \
  "$CENTRAL_API/upload?name=cloudinary-java-$version&publishingType=AUTOMATIC")
echo "Deployment id: $deployment_id"

# Wait until Sonatype has validated the bundle and started publishing it
for _ in $(seq 1 "$POLL_ATTEMPTS"); do
  sleep "$POLL_INTERVAL"
  if ! status=$(curl -fsS -X POST -H "Authorization: Bearer $CENTRAL_TOKEN" "$CENTRAL_API/status?id=$deployment_id"); then
    echo "Status request failed, retrying"
    continue
  fi
  state=$(jq -r '.deploymentState' <<< "$status")
  echo "Deployment state: $state"
  case "$state" in
    PUBLISHING|PUBLISHED) exit 0 ;;
    FAILED) echo "$status" >&2; exit 1 ;;
  esac
done
die "Timed out waiting for Sonatype to validate the deployment"
