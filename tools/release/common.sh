#!/usr/bin/env bash
# Settings and helpers shared by the release scripts

BASE_BRANCH=master
CENTRAL_API=https://central.sonatype.com/api/v1/publisher
MAVEN_CENTRAL=https://repo1.maven.org/maven2
KEYSERVERS=(
  'https://keyserver.ubuntu.com/pks/lookup?op=get&options=mr&search=0x'
  'https://keys.openpgp.org/vks/v1/by-fingerprint/'
  'https://pgp.mit.edu/pks/lookup?op=get&options=mr&search=0x'
)
VERSION_PATTERN='^(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)$'

# Prints a message to stderr and exits
die() {
  echo "$*" >&2
  exit 1
}

# Prints a message that GitHub Actions also shows on the run page
notice() {
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
    echo "::notice::$*" >&2
  else
    echo "$*" >&2
  fi
}

# Prints the version from gradle.properties
current_version() {
  local version
  version=$(sed -n 's/^version=//p' gradle.properties)
  [[ "$version" =~ $VERSION_PATTERN ]] || die "Could not read the version from gradle.properties: '$version'"
  echo "$version"
}

# Prints the body of the changelog entry of the given version
changelog_entry() {
  # Skip the header of the entry, its underline and leading blank lines
  awk -v header="$1 / " '
    found && /^[0-9]+\.[0-9]+\.[0-9]+ \/ / { exit }
    found && !started && (/^=+$/ || /^[[:space:]]*$/) { next }
    found { started = 1; print }
    !found && index($0, header) == 1 { found = 1 }
  ' CHANGELOG.md
}

# Prints the Maven group as a repository path, for example com/cloudinary
group_path() {
  sed -n 's/^group=//p' gradle.properties | tr . /
}

# Prints the Maven group, for example com.cloudinary
group_id() {
  sed -n 's/^group=//p' gradle.properties
}

# Prints the module names from settings.gradle, one per line
modules() {
  sed -n "s/^include ':\(.*\)'$/\1/p" settings.gradle
}

# Sets CENTRAL_TOKEN from the Sonatype credentials and masks it in the Actions log
central_login() {
  : "${SONATYPE_USERNAME:?SONATYPE_USERNAME is not set}"
  : "${SONATYPE_PASSWORD:?SONATYPE_PASSWORD is not set}"
  CENTRAL_TOKEN=$(printf '%s:%s' "$SONATYPE_USERNAME" "$SONATYPE_PASSWORD" | base64 | tr -d '\n')
  if [[ -n "${GITHUB_ACTIONS:-}" ]]; then
    echo "::add-mask::$CENTRAL_TOKEN"
  fi
}

# Imports the signing key from the environment and sets SIGNING_KEY to its fingerprint
import_signing_key() {
  : "${JAVA_GPG_SECRET_KEY:?JAVA_GPG_SECRET_KEY is not set}"
  gpg --batch --quiet --import <<< "$JAVA_GPG_SECRET_KEY" || die "Could not import the signing key"
  SIGNING_KEY=$(gpg --batch --quiet --show-keys --with-colons <<< "$JAVA_GPG_SECRET_KEY" | awk -F: '$1 == "fpr" { print $10; exit }')
  [[ -n "$SIGNING_KEY" ]] || die "Could not read the fingerprint of the signing key"
}

# Writes a detached signature next to the given file, made with the imported key
sign_file() {
  : "${GPG_PASSWORD:?GPG_PASSWORD is not set}"
  gpg --batch --yes --quiet --pinentry-mode loopback --passphrase-fd 0 --local-user "$SIGNING_KEY" --armor --detach-sign "$1" <<< "$GPG_PASSWORD" \
    || die "Could not sign $1: check the signing key and its passphrase"
}
