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
test -s "$site_root/downloads/XiaoQiangPet-v2.12.15-windows-x64.zip" || \
  fail 'the gated desktop archive is missing.'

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
