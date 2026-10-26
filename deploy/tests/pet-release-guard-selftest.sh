#!/usr/bin/env bash
set -Eeuo pipefail

guard=$(realpath "$(dirname "${BASH_SOURCE[0]}")/../pet-release-guard.sh")
fixture=$(mktemp -d /tmp/simple-life-release-guard.XXXXXX)
case "$(realpath -e "$fixture")" in
  /tmp/simple-life-release-guard.*) ;;
  *) printf 'Unexpected fixture path.\n' >&2; exit 1 ;;
esac
trap 'rm -rf -- "$fixture"' EXIT
mkdir -p "$fixture/portal" "$fixture/downloads"

revision=aaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaaa
package="$fixture/downloads/XiaoQiangPet-Setup-9.9.9.exe"
printf 'MZfixture-9.9.9' >"$package"
bytes=$(stat -c %s "$package")
sha=$(sha256sum "$package")
sha=${sha%% *}
printf '<meta name="pet-release-version" content="9.9.9">\nDesktop 9.9.9\n' >"$fixture/portal/index.html"
printf '<meta name="pet-release-version" content="9.9.9">\n<meta name="pet-release-filename" content="XiaoQiangPet-Setup-9.9.9.exe">\n<meta name="pet-release-bytes" content="%s">\n<meta name="pet-release-sha256" content="%s">\n' \
  "$bytes" "$sha" >"$fixture/portal/claim.html"
printf 'APP_COMMERCE_ENABLED=false\nALIPAY_TEST_SECRET=synthetic-only\nPET_DOWNLOAD_FILE=/old.zip\nPET_RELEASE_VERSION=2.12.15\nPET_RELEASE_SHA256=old\n' \
  >"$fixture/api.env"
printf 'WEBSITE_REVISION=%s\nPET_RELEASE_VERSION=9.9.9\nPET_RELEASE_FILE_NAME=XiaoQiangPet-Setup-9.9.9.exe\nPET_RELEASE_BYTES=%s\nPET_RELEASE_SHA256=%s\nPET_DOWNLOAD_FILE=%s\nPET_RELEASE_NOTES=Test release\n' \
  "$revision" "$bytes" "$sha" "$package" >"$fixture/approved"

bash "$guard" stage "$fixture/approved" "$revision" "$fixture/api.env" \
  "$fixture/portal" "$fixture/downloads" - "$fixture/api.env.next"
bash "$guard" verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -
# An existing single-package deployment predates PET_WEBSITE_* env keys.
printf 'PET_DOWNLOAD_FILE=%s\nPET_RELEASE_VERSION=9.9.9\nPET_RELEASE_SHA256=%s\nPET_RELEASE_NOTES=Test release\n' \
  "$package" "$sha" >"$fixture/api.env.legacy"
bash "$guard" verify "$fixture/approved" "$revision" "$fixture/api.env.legacy" \
  "$fixture/portal" "$fixture/downloads" -
grep -Fxq 'ALIPAY_TEST_SECRET=synthetic-only' "$fixture/api.env.next"
grep -Fxq 'APP_COMMERCE_ENABLED=false' "$fixture/api.env.next"
test "$(grep -c '^PET_DOWNLOAD_FILE=' "$fixture/api.env.next")" = 1

expect_failure() {
  if bash "$guard" "$@" >/dev/null 2>&1; then
    printf 'Expected release guard rejection.\n' >&2
    exit 1
  fi
}

printf 'PET_WEBSITE_DOWNLOAD_FILE=%s\n' "$package" >>"$fixture/api.env.legacy"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.legacy" \
  "$fixture/portal" "$fixture/downloads" -

expect_failure stage "$fixture/approved" bbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbbb \
  "$fixture/api.env" "$fixture/portal" "$fixture/downloads" - "$fixture/not-created"
test ! -e "$fixture/not-created"

cp "$fixture/approved" "$fixture/wrong-bytes"
sed -i "s/PET_RELEASE_BYTES=$bytes/PET_RELEASE_BYTES=999/" "$fixture/wrong-bytes"
expect_failure verify "$fixture/wrong-bytes" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -

cp "$fixture/approved" "$fixture/wrong-sha"
sed -i "s/PET_RELEASE_SHA256=$sha/PET_RELEASE_SHA256=$(printf '0%.0s' {1..64})/" "$fixture/wrong-sha"
expect_failure verify "$fixture/wrong-sha" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -

cp "$fixture/approved" "$fixture/wrong-name"
sed -i 's/PET_RELEASE_FILE_NAME=XiaoQiangPet-Setup-9.9.9.exe/PET_RELEASE_FILE_NAME=other.exe/' \
  "$fixture/wrong-name"
expect_failure verify "$fixture/wrong-name" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -

printf '<meta name="pet-release-version" content="9.9.90">\nDesktop 9.9.90\n' >"$fixture/portal/index.html"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -
printf '<meta name="pet-release-version" content="9.9.9">\nDesktop 9.9.9\n' >"$fixture/portal/index.html"

sed -i 's/pet-release-filename" content="XiaoQiangPet-Setup-9.9.9.exe/pet-release-filename" content="other.exe/' \
  "$fixture/portal/claim.html"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -
sed -i 's/pet-release-filename" content="other.exe/pet-release-filename" content="XiaoQiangPet-Setup-9.9.9.exe/' \
  "$fixture/portal/claim.html"

sed -i "s/pet-release-bytes\" content=\"$bytes/pet-release-bytes\" content=\"999/" \
  "$fixture/portal/claim.html"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -
sed -i "s/pet-release-bytes\" content=\"999/pet-release-bytes\" content=\"$bytes/" \
  "$fixture/portal/claim.html"

sed -i "s/pet-release-sha256\" content=\"$sha/pet-release-sha256\" content=\"$(printf '0%.0s' {1..64})/" \
  "$fixture/portal/claim.html"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -
sed -i "s/pet-release-sha256\" content=\"$(printf '0%.0s' {1..64})/pet-release-sha256\" content=\"$sha/" \
  "$fixture/portal/claim.html"

website_package="$fixture/downloads/XiaoQiangPet-Setup-9.9.9.zip"
printf 'PKwebsite-fixture-9.9.9' >"$website_package"
website_bytes=$(stat -c %s "$website_package")
website_sha=$(sha256sum "$website_package")
website_sha=${website_sha%% *}
cp "$fixture/approved" "$fixture/approved-dual"
printf 'PET_WEBSITE_RELEASE_FILE_NAME=XiaoQiangPet-Setup-9.9.9.zip\nPET_WEBSITE_RELEASE_BYTES=%s\nPET_WEBSITE_RELEASE_SHA256=%s\nPET_WEBSITE_DOWNLOAD_FILE=%s\n' \
  "$website_bytes" "$website_sha" "$website_package" >>"$fixture/approved-dual"
sed -i "s/pet-release-filename\" content=\"XiaoQiangPet-Setup-9.9.9.exe/pet-release-filename\" content=\"XiaoQiangPet-Setup-9.9.9.zip/" \
  "$fixture/portal/claim.html"
sed -i "s/pet-release-bytes\" content=\"$bytes/pet-release-bytes\" content=\"$website_bytes/" \
  "$fixture/portal/claim.html"
sed -i "s/pet-release-sha256\" content=\"$sha/pet-release-sha256\" content=\"$website_sha/" \
  "$fixture/portal/claim.html"
bash "$guard" stage "$fixture/approved-dual" "$revision" "$fixture/api.env" \
  "$fixture/portal" "$fixture/downloads" - "$fixture/api.env.dual"
bash "$guard" verify "$fixture/approved-dual" "$revision" "$fixture/api.env.dual" \
  "$fixture/portal" "$fixture/downloads" -
grep -Fxq "PET_DOWNLOAD_FILE=$package" "$fixture/api.env.dual"
grep -Fxq "PET_WEBSITE_DOWNLOAD_FILE=$website_package" "$fixture/api.env.dual"
printf 'changed' >>"$website_package"
expect_failure verify "$fixture/approved-dual" "$revision" "$fixture/api.env.dual" \
  "$fixture/portal" "$fixture/downloads" -
printf 'PKwebsite-fixture-9.9.9' >"$website_package"
sed '/^PET_WEBSITE_RELEASE_SHA256=/d' "$fixture/approved-dual" >"$fixture/incomplete-dual"
expect_failure verify "$fixture/incomplete-dual" "$revision" "$fixture/api.env.dual" \
  "$fixture/portal" "$fixture/downloads" -

sed -i 's/PET_RELEASE_VERSION=9.9.9/PET_RELEASE_VERSION=9.9.8/' "$fixture/api.env.next"
expect_failure verify "$fixture/approved" "$revision" "$fixture/api.env.next" \
  "$fixture/portal" "$fixture/downloads" -

printf 'Release guard self-test passed (single and dual package paths).\n'
