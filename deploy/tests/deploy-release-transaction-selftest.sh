#!/usr/bin/env bash
set -Eeuo pipefail

source_root=$(realpath "$(dirname "${BASH_SOURCE[0]}")/../..")
fixture_root=$(mktemp -d /tmp/simple-life-deploy-transaction.XXXXXX)
case "$(realpath -e "$fixture_root")" in
  /tmp/simple-life-deploy-transaction.*) ;;
  *) printf 'Unexpected fixture path.\n' >&2; exit 1 ;;
esac
trap 'rm -rf -- "$fixture_root"' EXIT

fail() {
  printf 'Transaction fixture failed: %s\n' "$1" >&2
  if test -n "${test_root:-}" && test -f "$test_root/deploy.log"; then
    tail -n 35 "$test_root/deploy.log" >&2
  fi
  exit 1
}

scenario() {
  local name=$1 kind=$2 test_root="$fixture_root/$1"
  local workspace="$test_root/workspace" app_root="$test_root/app" data_root="$test_root/data"
  local environment_file="$test_root/etc/api.env" approved_manifest="$test_root/etc/pet-release.approved"
  local current_manifest="$test_root/etc/pet-release.current" release_guard="$test_root/bin/release-guard"
  local verification_root="$test_root/etc/site-verification"
  local package="$app_root/downloads/XiaoQiangPet-Setup-9.9.9.exe" bytes sha revision
  local website_package="$app_root/downloads/XiaoQiangPet-Setup-9.9.9.zip" website_bytes website_sha
  mkdir -p "$workspace/frontend/dist" "$workspace/backend/target" "$workspace/portal" "$workspace/deploy" \
    "$app_root/portal" "$app_root/frontend" "$app_root/deploy" "$app_root/downloads" \
    "$data_root" "$test_root/etc" "$verification_root" "$test_root/bin" "$test_root/systemd"
  printf 'synthetic ownership proof\n' >"$verification_root/baidu_verify_codeva-Fixture123.html"
  cp "$verification_root/baidu_verify_codeva-Fixture123.html" "$app_root/portal/"
  printf '/memory/assets/example.js\n' >"$workspace/frontend/dist/index.html"
  printf 'new jar\n' >"$workspace/backend/target/memory-assistant-backend-0.0.1-SNAPSHOT.jar"
  printf 'MZfixture-9.9.9' >"$package"
  bytes=$(/usr/bin/stat -c %s "$package")
  sha=$(sha256sum "$package"); sha=${sha%% *}
  printf '<meta name="pet-release-version" content="9.9.9">\nDesktop 9.9.9\n' >"$workspace/portal/index.html"
  printf '<meta name="pet-release-version" content="9.9.9">\n<meta name="pet-release-filename" content="XiaoQiangPet-Setup-9.9.9.exe">\n<meta name="pet-release-bytes" content="%s">\n<meta name="pet-release-sha256" content="%s">\n' \
    "$bytes" "$sha" >"$workspace/portal/claim.html"
  if test "$kind" = approved-dual || test "$kind" = fail-dual-env; then
    printf 'PKdual-fixture-9.9.9' >"$website_package"
    website_bytes=$(/usr/bin/stat -c %s "$website_package")
    website_sha=$(sha256sum "$website_package"); website_sha=${website_sha%% *}
    printf '<meta name="pet-release-version" content="9.9.9">\n<meta name="pet-release-filename" content="XiaoQiangPet-Setup-9.9.9.zip">\n<meta name="pet-release-bytes" content="%s">\n<meta name="pet-release-sha256" content="%s">\n' \
      "$website_bytes" "$website_sha" >"$workspace/portal/claim.html"
  fi
  printf 'new home\n' >"$workspace/portal/home.html"
  printf 'new nginx\n' >"$workspace/deploy/nginx.conf"
  printf 'new api unit\n' >"$workspace/deploy/simple-life-api.service"
  printf 'new web unit\n' >"$workspace/deploy/simple-life-web.service"
  cp "$source_root/deploy/pet-release-guard.sh" "$workspace/deploy/pet-release-guard.sh"
  cp "$source_root/deploy/pet-release-guard.sh" "$release_guard"
  chmod +x "$release_guard"
  printf 'old jar\n' >"$app_root/app.jar"
  printf 'Desktop 2.12.15\n' >"$app_root/portal/index.html"
  printf 'Desktop 2.12.15 SHA-256 cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878\n' \
    >"$app_root/portal/claim.html"
  printf 'old home\n' >"$app_root/portal/home.html"
  printf 'old frontend\n' >"$app_root/frontend/index.html"
  printf 'old nginx\n' >"$app_root/deploy/nginx.conf"
  printf 'old api unit\n' >"$app_root/deploy/simple-life-api.service"
  printf 'old web unit\n' >"$app_root/deploy/simple-life-web.service"
  printf 'previous\n' >"$app_root/REVISION"
  printf 'database\n' >"$data_root/memory.db"
  printf 'APP_COMMERCE_ENABLED=false\nALIPAY_TEST_SECRET=synthetic-only\nPET_DOWNLOAD_FILE=/old.zip\nPET_RELEASE_VERSION=2.12.15\nPET_RELEASE_SHA256=cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878\n' \
    >"$environment_file"
  cp "$environment_file" "$test_root/expected-old-env"

  git -C "$workspace" init -q
  git -C "$workspace" -c core.autocrlf=false add .
  git -C "$workspace" -c user.name=Fixture -c user.email=fixture@example.test commit -qm 'fixture revision'
  revision=$(git -C "$workspace" rev-parse HEAD)
  if test "$kind" != ordinary; then
    printf 'WEBSITE_REVISION=%s\nPET_RELEASE_VERSION=9.9.9\nPET_RELEASE_FILE_NAME=XiaoQiangPet-Setup-9.9.9.exe\nPET_RELEASE_BYTES=%s\nPET_RELEASE_SHA256=%s\nPET_DOWNLOAD_FILE=%s\nPET_RELEASE_NOTES=Test release\n' \
      "$revision" "$bytes" "$sha" "$package" >"$approved_manifest"
    if test "$kind" = approved-dual || test "$kind" = fail-dual-env; then
      printf 'PET_WEBSITE_RELEASE_FILE_NAME=XiaoQiangPet-Setup-9.9.9.zip\nPET_WEBSITE_RELEASE_BYTES=%s\nPET_WEBSITE_RELEASE_SHA256=%s\nPET_WEBSITE_DOWNLOAD_FILE=%s\n' \
        "$website_bytes" "$website_sha" "$website_package" >>"$approved_manifest"
    fi
  else
    cp "$app_root/portal/index.html" "$workspace/portal/index.html"
    cp "$app_root/portal/claim.html" "$workspace/portal/claim.html"
  fi

  # Rewrite only fixed production paths in a private copy; refuse to run if any remain.
  sed \
    -e "s|^workspace=.*$|workspace=$workspace|" \
    -e "s|^app_root=.*$|app_root=$app_root|" \
    -e "s|^data_root=.*$|data_root=$data_root|" \
    -e "s|^environment_file=.*$|environment_file=$environment_file|" \
    -e "s|^approved_manifest=.*$|approved_manifest=$approved_manifest|" \
    -e "s|^current_manifest=.*$|current_manifest=$current_manifest|" \
    -e "s|^release_guard=.*$|release_guard=$release_guard|" \
    -e "s|^verification_root=.*$|verification_root=$verification_root|" \
    -e "s|^exec 9>/run/lock/simple-life-deploy.lock$|exec 9>\"$test_root/lock\"|" \
    -e "s|/etc/systemd/system/|$test_root/systemd/|g" \
    -e "s|/usr/sbin/nginx|$test_root/bin/nginx|g" \
    "$source_root/deploy/deploy-from-runner.sh" >"$test_root/deploy-under-test.sh"
  if grep -Eq '/opt/simple-life|/etc/simple-life|/run/lock/simple-life|/usr/sbin/nginx|/opt/actions-runner|/var/lib/simple-life|/etc/systemd/system' \
    "$test_root/deploy-under-test.sh"; then
    fail 'production path remained in transaction fixture'
  fi

  # Mock only system commands. All file moves, copies, hashes and rollback logic are real.
  cat >"$test_root/bin/install" <<'MOCK_INSTALL'
#!/usr/bin/env bash
set -e
directory=false
args=()
while test "$#" -gt 0; do
  case "$1" in
    -d) directory=true; shift ;;
    -o|-g|-m) shift 2 ;;
    *) args+=("$1"); shift ;;
  esac
done
if test "$directory" = true; then mkdir -p "${args[@]}"; exit; fi
destination=${args[${#args[@]}-1]}
for ((i=0; i<${#args[@]}-1; i++)); do
  if test -e "$FIXTURE_ROOT/fail-env-restore" && \
     [[ "${args[$i]}" == */api.env.previous ]]; then
    touch "$FIXTURE_ROOT/reached-env-restore"
    exit 1
  fi
  cp -a "${args[$i]}" "$destination"
done
MOCK_INSTALL
  cat >"$test_root/bin/stat" <<'MOCK_STAT'
#!/usr/bin/env bash
if test "$1" = -c && test "$2" = %u; then printf '0\n'; exit; fi
if test "$1" = -c && test "$2" = %a; then
  if test "${@: -1}" = "$FIXTURE_ROOT/bin/release-guard"; then printf '755\n';
  elif test "${@: -1}" = "$FIXTURE_ROOT/etc/site-verification"; then printf '700\n';
  else printf '600\n'; fi
  exit
fi
exec /usr/bin/stat "$@"
MOCK_STAT
  cat >"$test_root/bin/mv" <<'MOCK_MV'
#!/usr/bin/env bash
if test -e "$FIXTURE_ROOT/fail-manifest-move" && \
   test "$1" = "$FIXTURE_ROOT/etc/pet-release.approved"; then
  grep -Fxq 'PET_RELEASE_VERSION=9.9.9' "$FIXTURE_ROOT/etc/api.env" || exit 31
  grep -Fxq 'PET_RELEASE_VERSION=9.9.9' "$FIXTURE_ROOT/etc/pet-release.current" || exit 32
  touch "$FIXTURE_ROOT/reached-manifest-switch"
  exit 1
fi
exec /usr/bin/mv "$@"
MOCK_MV
  cat >"$test_root/bin/nginx" <<'MOCK_NGINX'
#!/usr/bin/env bash
if test -e "$FIXTURE_ROOT/fail-nginx"; then
  grep -Fxq 'PET_RELEASE_VERSION=9.9.9' "$FIXTURE_ROOT/etc/api.env" || exit 33
  test ! -e "$FIXTURE_ROOT/etc/pet-release.current" || exit 34
  touch "$FIXTURE_ROOT/reached-after-env-switch"
  exit 1
fi
exit 0
MOCK_NGINX
  cat >"$test_root/bin/systemctl" <<'MOCK_SYSTEMCTL'
#!/usr/bin/env bash
printf '%s\n' "$*" >>"$FIXTURE_ROOT/systemctl.log"
exit 0
MOCK_SYSTEMCTL
  for command in curl flock runuser; do
    printf '#!/usr/bin/env bash\nexit 0\n' >"$test_root/bin/$command"
  done
  chmod +x "$test_root/bin/"*

  case "$kind" in
    fail-after-env|fail-dual-env) touch "$test_root/fail-nginx" ;;
    fail-manifest) touch "$test_root/fail-manifest-move" ;;
    fail-restore) touch "$test_root/fail-nginx" "$test_root/fail-env-restore" ;;
  esac
  if (export FIXTURE_ROOT="$test_root" PATH="$test_root/bin:$PATH"; \
      bash "$test_root/deploy-under-test.sh" >"$test_root/deploy.log" 2>&1); then
    test "$kind" = ordinary || test "$kind" = approved || test "$kind" = approved-dual || \
      fail "$name should have rolled back"
  else
    if test "$kind" = approved || test "$kind" = approved-dual; then tail -n 35 "$test_root/deploy.log" >&2; fi
    test "$kind" != ordinary && test "$kind" != approved && test "$kind" != approved-dual || \
      fail "$name should have succeeded"
  fi

  if test "$kind" = ordinary; then
    cmp -s "$verification_root/baidu_verify_codeva-Fixture123.html" \
      "$app_root/portal/baidu_verify_codeva-Fixture123.html" || fail 'ordinary deploy lost site verification'
    cmp -s "$environment_file" "$test_root/expected-old-env" || fail 'ordinary deploy changed environment'
    test ! -e "$current_manifest" || fail 'ordinary deploy created a manifest'
  elif test "$kind" = approved || test "$kind" = approved-dual; then
    cmp -s "$verification_root/baidu_verify_codeva-Fixture123.html" \
      "$app_root/portal/baidu_verify_codeva-Fixture123.html" || fail 'approved release lost site verification'
    grep -Fxq 'PET_RELEASE_VERSION=9.9.9' "$environment_file" || fail 'approved release did not switch environment'
    if test "$kind" = approved-dual; then
      grep -Fxq "PET_WEBSITE_DOWNLOAD_FILE=$website_package" "$environment_file" || \
        fail 'approved dual release did not select website ZIP'
    fi
    grep -Fxq 'ALIPAY_TEST_SECRET=synthetic-only' "$environment_file" || fail 'approved release changed other settings'
    test -f "$current_manifest" && test ! -e "$approved_manifest" || fail 'approved manifest was not consumed'
    grep -Fq '9.9.9' "$app_root/portal/index.html" || fail 'approved release did not switch portal'
    test "$(find "$app_root/backups" -name api.env.previous -type f | wc -l)" = 1 || \
      fail 'approved release did not retain the old root-only environment backup'
  else
    if test "$kind" = fail-restore; then
      test -f "$test_root/reached-after-env-switch" && test -f "$test_root/reached-env-restore" || \
        fail 'environment restore failure point was not reached'
      grep -Fxq 'PET_RELEASE_VERSION=9.9.9' "$environment_file" || \
        fail 'fixture did not leave the new environment after failed restore'
      if grep -Eq '^start ' "$test_root/systemctl.log"; then
        fail 'services restarted after an incomplete rollback'
      fi
      printf '%s: incomplete rollback left services stopped.\n' "$name"
      return
    fi
    if test "$kind" = fail-after-env || test "$kind" = fail-dual-env; then
      test -f "$test_root/reached-after-env-switch" || fail 'environment failure point was not reached'
    elif test "$kind" = fail-manifest; then
      test -f "$test_root/reached-manifest-switch" || fail 'manifest failure point was not reached'
    fi
    cmp -s "$environment_file" "$test_root/expected-old-env" || fail "$name did not restore environment"
    cmp -s "$verification_root/baidu_verify_codeva-Fixture123.html" \
      "$app_root/portal/baidu_verify_codeva-Fixture123.html" || fail "$name lost site verification on rollback"
    grep -Fxq 'old jar' "$app_root/app.jar" || fail "$name did not restore app"
    grep -Fq '2.12.15' "$app_root/portal/index.html" || fail "$name did not restore portal"
    test ! -e "$current_manifest" || fail "$name left the candidate manifest active"
    test -f "$approved_manifest" || fail "$name lost the approved manifest"
  fi
  printf '%s: transaction assertions passed.\n' "$name"
}

scenario ordinary ordinary
scenario approved-release approved
scenario approved-dual-release approved-dual
scenario after-environment-switch fail-after-env
scenario after-dual-environment-switch fail-dual-env
scenario after-manifest-switch fail-manifest
scenario failed-environment-restore fail-restore
