#!/usr/bin/env bash
set -Eeuo pipefail

# Read a root-approved release manifest as data. Never source it as shell code.
# stage/verify MANIFEST WEBSITE_REVISION API_ENV PORTAL_ROOT DOWNLOAD_ROOT SERVICE_USER [STAGED_ENV]
fail() { printf 'Pet release check failed: %s\n' "$1" >&2; exit 1; }

test "$#" -ge 7 || fail 'expected stage/verify and release paths.'
mode=$1; manifest=$2; revision=$3; environment_file=$4
portal_root=$5; download_root=$6; service_user=$7
test "$mode" = stage || test "$mode" = verify || fail 'unknown mode.'
test -f "$manifest" && test ! -L "$manifest" || fail 'approved manifest is missing or a symlink.'
test -f "$environment_file" || fail 'API environment file is missing.'

value() {
  local file=$1 key=$2 count
  count=$(grep -Ec "^${key}=" "$file" || true)
  test "$count" = 1 || fail "$key must occur exactly once."
  sed -n "s/^${key}=//p" "$file"
}

manifest_revision=$(value "$manifest" WEBSITE_REVISION)
version=$(value "$manifest" PET_RELEASE_VERSION)
file_name=$(value "$manifest" PET_RELEASE_FILE_NAME)
expected_bytes=$(value "$manifest" PET_RELEASE_BYTES)
expected_sha=$(value "$manifest" PET_RELEASE_SHA256)
package=$(value "$manifest" PET_DOWNLOAD_FILE)
notes=$(value "$manifest" PET_RELEASE_NOTES)

[[ "$manifest_revision" =~ ^[0-9a-f]{40}$ ]] || fail 'manifest revision is invalid.'
if test "$revision" != -; then
  test "$manifest_revision" = "$revision" || fail 'manifest does not approve this website revision.'
fi
[[ "$version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail 'version is invalid.'
[[ "$file_name" =~ ^[A-Za-z0-9._-]+\.(exe|zip)$ ]] || fail 'package filename is invalid.'
[[ "$expected_bytes" =~ ^[1-9][0-9]*$ ]] || fail 'package byte count is invalid.'
[[ "$expected_sha" =~ ^[0-9a-f]{64}$ ]] || fail 'package SHA-256 must be lowercase hexadecimal.'
test -n "$notes" || fail 'release notes are missing.'
case "$notes" in *\\*|*\"*|*\'*|*$'\r'*) fail 'release notes contain unsupported quoting.' ;; esac
test "${package##*/}" = "$file_name" || fail 'filename and package path differ.'

resolved_download_root=$(realpath -e -- "$download_root") || fail 'download directory is missing.'
resolved_package=$(realpath -e -- "$package") || fail 'package is missing.'
test ! -L "$package" && test "${resolved_package##*/}" = "$file_name" || \
  fail 'package must be a regular release file, not an alias.'
case "$resolved_package" in
  "$resolved_download_root/"*) ;;
  *) fail 'package is outside the protected download directory.' ;;
esac
test -f "$resolved_package" && test -s "$resolved_package" || fail 'package is empty or not a file.'
if test "$service_user" = -; then
  test -r "$resolved_package" || fail 'package is unreadable.'
else
  test "$(stat -c %u -- "$resolved_package")" = 0 || fail 'package must be owned by root.'
  runuser -u "$service_user" -- test -r "$resolved_package" || fail 'service user cannot read package.'
  runuser -u "$service_user" -- test ! -w "$resolved_package" || fail 'service user can modify package.'
fi
actual_bytes=$(stat -c %s -- "$resolved_package")
test "$actual_bytes" = "$expected_bytes" || fail 'package byte count differs from manifest.'
actual_sha=$(sha256sum -- "$resolved_package")
actual_sha=${actual_sha%% *}
test "${actual_sha,,}" = "${expected_sha,,}" || fail 'package SHA-256 differs from manifest.'

test -f "$portal_root/index.html" && test -f "$portal_root/claim.html" || fail 'portal copy is missing.'
grep -Fq "<meta name=\"pet-release-version\" content=\"$version\">" "$portal_root/index.html" || \
  fail 'homepage release version marker differs from manifest.'
grep -Fq "<meta name=\"pet-release-version\" content=\"$version\">" "$portal_root/claim.html" || \
  fail 'claim page release version marker differs from manifest.'
grep -Fq "<meta name=\"pet-release-filename\" content=\"$file_name\">" "$portal_root/claim.html" || \
  fail 'claim page release filename marker differs from manifest.'
grep -Fq "<meta name=\"pet-release-bytes\" content=\"$expected_bytes\">" "$portal_root/claim.html" || \
  fail 'claim page release byte marker differs from manifest.'
grep -Fq "<meta name=\"pet-release-sha256\" content=\"$expected_sha\">" "$portal_root/claim.html" || \
  fail 'claim page release SHA-256 marker differs from manifest.'

if test "$mode" = stage; then
  test "$#" = 8 || fail 'stage requires an output environment path.'
  output=$8
  test ! -e "$output" || fail 'staged environment already exists.'
  umask 077
  awk '!/^(PET_DOWNLOAD_FILE|PET_RELEASE_VERSION|PET_RELEASE_SHA256|PET_RELEASE_NOTES)=/' \
    "$environment_file" >"$output"
  printf 'PET_DOWNLOAD_FILE=%s\nPET_RELEASE_VERSION=%s\nPET_RELEASE_SHA256=%s\nPET_RELEASE_NOTES=%s\n' \
    "$resolved_package" "$version" "$expected_sha" "$notes" >>"$output"
  chmod 600 "$output"
else
  test "$#" = 7 || fail 'verify takes no output path.'
  test "$(value "$environment_file" PET_DOWNLOAD_FILE)" = "$resolved_package" || \
    fail 'active download path differs from manifest.'
  test "$(value "$environment_file" PET_RELEASE_VERSION)" = "$version" || \
    fail 'active version differs from manifest.'
  test "$(value "$environment_file" PET_RELEASE_SHA256)" = "$expected_sha" || \
    fail 'active SHA-256 differs from manifest.'
  test "$(value "$environment_file" PET_RELEASE_NOTES)" = "$notes" || \
    fail 'active notes differ from manifest.'
fi

printf 'Pet release %s verified: %s, %s bytes, SHA-256 %s.\n' \
  "$mode" "$version" "$expected_bytes" "$expected_sha"
