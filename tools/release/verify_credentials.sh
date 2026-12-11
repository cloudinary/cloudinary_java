#!/usr/bin/env bash
# Checks the Sonatype token, the signing key and passphrase, and that the key is on a keyserver
set -euo pipefail
cd "$(dirname "$0")/../.."
. tools/release/common.sh

version=$(current_version)
group=$(group_id)
module=$(modules | head -1)
work=$(mktemp -d)

# Sonatype must accept the token for the group
central_login
code=$(curl -sS -o "$work/response" -w '%{http_code}' \
  -H "Authorization: Bearer $CENTRAL_TOKEN" \
  "$CENTRAL_API/published?namespace=$group&name=$module&version=$version")
if [[ "$code" != "200" ]]; then
  cat "$work/response" >&2
  die "Sonatype did not accept the token for $group (HTTP $code)"
fi
echo "OK: Sonatype accepted the token"

# The key and passphrase must be able to sign, in a fresh keyring so that no cached passphrase is used
GNUPGHOME="$work/signing"
export GNUPGHOME
mkdir -m 700 "$GNUPGHOME"
trap 'GNUPGHOME="$work/signing" gpgconf --kill gpg-agent 2> /dev/null; rm -rf "$work"' EXIT
import_signing_key
file="$work/probe"
echo probe > "$file"
sign_file "$file"
keys=$(gpg --batch --status-fd 1 --verify "$file.asc" "$file" 2> /dev/null | awk '$2 == "VALIDSIG" { print $3, $NF }' || true)
[[ -n "$keys" ]] || die "Could not verify a signature made with the signing key"
primary=${keys#* }
echo "OK: the signing key and passphrase work (key $primary)"

# The public key must be on a keyserver and verify the signature
GNUPGHOME="$work/keyserver-check"
export GNUPGHOME
mkdir -m 700 "$GNUPGHOME"
for keyserver in "${KEYSERVERS[@]}"; do
  url="$keyserver$primary"
  if curl -fsS -m 30 "$url" 2> /dev/null | gpg --batch --quiet --import 2> /dev/null \
    && gpg --batch --quiet --verify "$file.asc" "$file" 2> /dev/null; then
    echo "OK: the public key is on a keyserver and verifies the signature"
    exit 0
  fi
done
die "The public key $primary was not found on a keyserver, so Maven Central cannot verify the signatures"
