#!/usr/bin/env bash
set -Eeuo pipefail

domain=simplelifesimplelove.net.cn
expected_ip=47.94.161.209
site_root=/opt/simple-life

fail() { printf 'NOT READY: %s\n' "$1" >&2; exit 1; }

resolved_ip=$(getent ahostsv4 "$domain" | awk 'NR == 1 { print $1 }')
test "$resolved_ip" = "$expected_ip" || fail "DNS must resolve $domain to $expected_ip (got ${resolved_ip:-none})."

systemctl is-active --quiet simple-life-api || fail 'API service is not active.'
systemctl is-active --quiet simple-life-web || fail 'private web service is not active.'
curl --fail --silent --show-error --max-time 5 \
  http://127.0.0.1:8090/api/health >/dev/null || fail 'private API health check failed.'
environment_file=/etc/simple-life/api.env
release_file=$(sed -n 's/^PET_DOWNLOAD_FILE=//p' "$environment_file" | tail -n 1)
release_version=$(sed -n 's/^PET_RELEASE_VERSION=//p' "$environment_file" | tail -n 1)
release_sha=$(sed -n 's/^PET_RELEASE_SHA256=//p' "$environment_file" | tail -n 1)
website_release_file=$(sed -n 's/^PET_WEBSITE_DOWNLOAD_FILE=//p' "$environment_file" | tail -n 1)
website_release_sha=$(sed -n 's/^PET_WEBSITE_RELEASE_SHA256=//p' "$environment_file" | tail -n 1)
if test -z "$release_file" && test -z "$release_version" && test -z "$release_sha"; then
  release_file="$site_root/downloads/XiaoQiangPet-v2.12.15-windows-x64.zip"
  release_version=2.12.15
  release_sha=cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878
else
  test -n "$release_file" && test -n "$release_version" && test -n "$release_sha" || \
    fail 'PET_DOWNLOAD_FILE, PET_RELEASE_VERSION and PET_RELEASE_SHA256 must be set together.'
fi
release_file=${release_file#\"}
release_file=${release_file%\"}
release_version=${release_version#\"}
release_version=${release_version%\"}
release_sha=${release_sha#\"}
release_sha=${release_sha%\"}
[[ "$release_version" =~ ^[0-9]+\.[0-9]+\.[0-9]+$ ]] || fail 'the desktop release version is invalid.'
resolved_release=$(realpath -e -- "$release_file") || fail 'the configured desktop package is missing.'
case "$resolved_release" in
  "$site_root/downloads/"*) ;;
  *) fail 'the configured desktop package must stay under the protected downloads directory.' ;;
esac
test -f "$resolved_release" && test -s "$resolved_release" || \
  fail 'the configured gated desktop package is missing or empty.'
runuser -u simplelife -- test -r "$resolved_release" || \
  fail 'the API service user cannot read the desktop package.'
[[ "$release_sha" =~ ^[0-9a-fA-F]{64}$ ]] || fail 'the desktop package SHA-256 is not configured correctly.'
actual_sha=$(sha256sum -- "$resolved_release")
actual_sha=${actual_sha%% *}
test "${actual_sha,,}" = "${release_sha,,}" || fail 'the gated desktop package SHA-256 does not match configuration.'
if test -n "$website_release_file" || test -n "$website_release_sha"; then
  test -n "$website_release_file" && test -n "$website_release_sha" || \
    fail 'website download file and SHA-256 must be set together.'
  website_release_file=${website_release_file#\"}
  website_release_file=${website_release_file%\"}
  website_release_sha=${website_release_sha#\"}
  website_release_sha=${website_release_sha%\"}
  [[ "$website_release_sha" =~ ^[0-9a-fA-F]{64}$ ]] || fail 'website package SHA-256 is invalid.'
  resolved_website_release=$(realpath -e -- "$website_release_file") || fail 'website package is missing.'
  case "$resolved_website_release" in
    "$site_root/downloads/"*) ;;
    *) fail 'website package must stay under the protected downloads directory.' ;;
  esac
  test -f "$resolved_website_release" && test -s "$resolved_website_release" || fail 'website package is empty.'
  runuser -u simplelife -- test -r "$resolved_website_release" || fail 'API cannot read website package.'
  website_actual_sha=$(sha256sum -- "$resolved_website_release")
  website_actual_sha=${website_actual_sha%% *}
  test "${website_actual_sha,,}" = "${website_release_sha,,}" || fail 'website package checksum differs.'
else
  website_release_sha=$release_sha
fi
current_manifest=/etc/simple-life/pet-release.current
if test -e "$current_manifest" || test -L "$current_manifest"; then
  test -f "$current_manifest" && test ! -L "$current_manifest" && \
    test "$(stat -c %u -- "$current_manifest")" = 0 || fail 'current release manifest is not root-owned.'
  case "$(stat -c %a -- "$current_manifest")" in
    400|600) ;;
    *) fail 'current release manifest permissions are unsafe.' ;;
  esac
  release_guard=/usr/local/sbin/simple-life-pet-release-guard
  test -x "$release_guard" || fail 'release guard is missing.'
  "$release_guard" verify "$current_manifest" - "$environment_file" \
    "$site_root/portal" "$site_root/downloads" simplelife || fail 'approved release metadata differs from active files.'
fi
grep -Fq "$release_version" "$site_root/portal/claim.html" || \
  fail 'the claim page does not show the configured desktop version.'
grep -Fiq "$website_release_sha" "$site_root/portal/claim.html" || \
  fail 'the claim page does not show the configured website SHA-256.'

for page in index.html home.html register.html claim.html manual.html; do
  page_path="$site_root/portal/$page"
  test -f "$page_path" || fail "$page is missing."
  grep -Fq 'href="https://beian.miit.gov.cn/"' "$page_path" || \
    fail "$page has no MIIT filing link."
  grep -Fq '浙ICP备2026087238号-1' "$page_path" || \
    fail "$page has no ICP filing number."
done

if grep -Eqi '^[[:space:]]*APP_COMMERCE_ENABLED[[:space:]]*=[[:space:]]*true' /etc/simple-life/api.env; then
  fail 'payment must remain disabled for the first public launch.'
fi
if grep -Eq '^[[:space:]]*DEEPSEEK_API_KEY[[:space:]]*=[[:space:]]*[^[:space:]#]' /etc/simple-life/api.env; then
  fail 'disable the platform AI key until account-abuse controls and AI billing are production-ready.'
fi

printf '%s\n' 'Local checks passed. Also verify ECS security group 80/443, Caddy certificate issuance, external HTTPS and end-to-end account/download flows.'
