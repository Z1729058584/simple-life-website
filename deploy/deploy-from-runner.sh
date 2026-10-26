#!/usr/bin/env bash
set -Eeuo pipefail

umask 077

workspace=/opt/actions-runner/_work/simple-life-website/simple-life-website
app_root=/opt/simple-life
data_root=/var/lib/simple-life
environment_file=/etc/simple-life/api.env
approved_manifest=/etc/simple-life/pet-release.approved
current_manifest=/etc/simple-life/pet-release.current
release_guard=/usr/local/sbin/simple-life-pet-release-guard
verification_root=/etc/simple-life/site-verification

test "$(realpath "$workspace")" = "$workspace"
test -f "$workspace/frontend/dist/index.html"
test -f "$workspace/backend/target/memory-assistant-backend-0.0.1-SNAPSHOT.jar"
test -f "$workspace/portal/index.html"
test -f "$workspace/deploy/nginx.conf"
test -f "$workspace/deploy/simple-life-api.service"
test -f "$workspace/deploy/simple-life-web.service"
grep -q '/memory/assets/' "$workspace/frontend/dist/index.html"

revision=$(git -c safe.directory="$workspace" -C "$workspace" rev-parse HEAD)
[[ "$revision" =~ ^[0-9a-f]{40}$ ]]

exec 9>/run/lock/simple-life-deploy.lock
flock -n 9 || {
  printf 'Another Simple Life deployment is running.\n' >&2
  exit 1
}

stamp=$(date -u +%Y%m%dT%H%M%SZ)-${revision:0:12}
release_root="$app_root/releases/$stamp"
backup_root="$app_root/backups/deploy-$stamp"
failed_root="$app_root/releases/failed-$stamp"

test ! -e "$release_root"
test ! -e "$backup_root"
install -d -o root -g root -m 755 "$app_root/downloads"
install -d -m 700 "$release_root" "$backup_root"
install -d -m 755 "$release_root/portal" "$release_root/frontend" "$release_root/deploy"

cp -a "$workspace/portal/." "$release_root/portal/"
# Keep root-owned site ownership proofs outside Git and carry them across
# portal replacements. The public copy is required for Baidu's rechecks.
if test -e "$verification_root" || test -L "$verification_root"; then
  test -d "$verification_root" && test ! -L "$verification_root"
  test "$(stat -c %u -- "$verification_root")" = 0
  test "$(stat -c %a -- "$verification_root")" = 700
  for verifier in "$verification_root"/baidu_verify_codeva-*.html; do
    if test ! -e "$verifier" && test ! -L "$verifier"; then continue; fi
    test -f "$verifier" && test ! -L "$verifier"
    test -s "$verifier"
    test "$(stat -c %u -- "$verifier")" = 0
    case "$(stat -c %a -- "$verifier")" in 600|644) ;; *) exit 1 ;; esac
    test "$(stat -c %s -- "$verifier")" -le 1024
    test ! -e "$release_root/portal/$(basename -- "$verifier")"
    test ! -L "$release_root/portal/$(basename -- "$verifier")"
    install -o root -g root -m 644 "$verifier" "$release_root/portal/$(basename -- "$verifier")"
    cmp -s "$verifier" "$release_root/portal/$(basename -- "$verifier")"
  done
fi
cp -a "$workspace/frontend/dist/." "$release_root/frontend/"
cp -a "$workspace/deploy/." "$release_root/deploy/"
install -m 644 \
  "$workspace/backend/target/memory-assistant-backend-0.0.1-SNAPSHOT.jar" \
  "$release_root/app.jar"
printf '%s\n' "$revision" >"$release_root/REVISION"

test -s "$release_root/app.jar"
test -f "$release_root/portal/home.html"
test -f "$release_root/frontend/index.html"
test -f "$release_root/deploy/nginx.conf"

environment_hash=$(sha256sum "$environment_file")
environment_hash=${environment_hash%% *}
release_mode=false
environment_switched=false
manifest_switched=false
environment_stage_file="$environment_file.switch-$stamp"
manifest_stage_file="$current_manifest.switch-$stamp"

secure_manifest() {
  test -f "$1" && test ! -L "$1" && test "$(stat -c %u -- "$1")" = 0 || return 1
  case "$(stat -c %a -- "$1")" in 400|600) ;; *) return 1 ;; esac
}

if test -e "$approved_manifest" || test -L "$approved_manifest" || \
   test -e "$current_manifest" || test -L "$current_manifest"; then
  test -x "$release_guard" && test ! -L "$release_guard"
  test "$(stat -c %u -- "$release_guard")" = 0
  case "$(stat -c %a -- "$release_guard")" in 700|750|755) ;; *) exit 1 ;; esac
  cmp -s "$workspace/deploy/pet-release-guard.sh" "$release_guard"
fi
if test -e "$approved_manifest" || test -L "$approved_manifest"; then
  secure_manifest "$approved_manifest"
  if test -e "$current_manifest" || test -L "$current_manifest"; then
    secure_manifest "$current_manifest"
    "$release_guard" verify "$current_manifest" - "$environment_file" \
      "$app_root/portal" "$app_root/downloads" simplelife
  fi
  "$release_guard" stage "$approved_manifest" "$revision" "$environment_file" \
    "$release_root/portal" "$app_root/downloads" simplelife "$backup_root/api.env.next"
  install -o root -g root -m 600 "$environment_file" "$backup_root/api.env.previous"
  if test -e "$current_manifest"; then
    install -o root -g root -m 600 "$current_manifest" "$backup_root/pet-release.current.previous"
  fi
  release_mode=true
elif test -e "$current_manifest" || test -L "$current_manifest"; then
  secure_manifest "$current_manifest"
  "$release_guard" verify "$current_manifest" - "$environment_file" \
    "$release_root/portal" "$app_root/downloads" simplelife
else
  # An ordinary website push must keep advertising the currently configured package.
  active_version=$(sed -n 's/^PET_RELEASE_VERSION=//p' "$environment_file" | tail -n 1)
  active_sha=$(sed -n 's/^PET_RELEASE_SHA256=//p' "$environment_file" | tail -n 1)
  if test -z "$active_version" && test -z "$active_sha"; then
    active_version=2.12.15
    active_sha=cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878
  fi
  test -n "$active_version" && test -n "$active_sha"
  active_version=${active_version#\"}; active_version=${active_version%\"}
  active_sha=${active_sha#\"}; active_sha=${active_sha%\"}
  grep -Fq "$active_version" "$release_root/portal/index.html"
  grep -Fq "$active_version" "$release_root/portal/claim.html"
  grep -Fiq "$active_sha" "$release_root/portal/claim.html"
fi
phase=prepare

rollback() {
  rc=$?
  trap - ERR
  set +e
  rollback_failed=false
  if ! systemctl stop simple-life-api simple-life-web; then rollback_failed=true; fi
  if test "$rollback_failed" = true; then
    printf 'Deployment failed; could not stop services for rollback. Manual recovery required.\n' >&2
    exit "$rc"
  fi
  if test "$environment_switched" = true; then
    if ! install -o root -g root -m 600 "$backup_root/api.env.previous" "$environment_stage_file" ||
       ! mv -f "$environment_stage_file" "$environment_file"; then rollback_failed=true; fi
  fi
  if test "$manifest_switched" = true; then
    if test -f "$backup_root/pet-release.current.previous"; then
      if ! install -o root -g root -m 600 "$backup_root/pet-release.current.previous" "$manifest_stage_file" ||
         ! mv -f "$manifest_stage_file" "$current_manifest"; then rollback_failed=true; fi
    else
      if ! rm -f -- "$current_manifest"; then rollback_failed=true; fi
    fi
  fi
  rm -f -- "$environment_stage_file" "$manifest_stage_file"
  if ! install -d -m 700 "$failed_root"; then rollback_failed=true; fi
  for item in app.jar portal frontend deploy REVISION; do
    if test "$phase" = switch && test -e "$app_root/$item"; then
      if ! mv "$app_root/$item" "$failed_root/$item"; then rollback_failed=true; fi
    fi
    if test -e "$backup_root/$item"; then
      if ! mv "$backup_root/$item" "$app_root/$item"; then rollback_failed=true; fi
    fi
  done
  if test "$rollback_failed" = true; then
    printf 'Deployment failed; rollback could not restore all files. Services remain stopped; manual recovery required.\n' >&2
    exit "$rc"
  fi
  if ! install -m 644 \
    "$app_root/deploy/simple-life-api.service" \
    "$app_root/deploy/simple-life-web.service" \
    /etc/systemd/system/ || ! systemctl daemon-reload ||
     ! systemctl start simple-life-api simple-life-web; then
    printf 'Deployment failed; restored files but could not restart services. Manual recovery required.\n' >&2
    exit "$rc"
  fi
  printf 'Deployment failed; previous release restored (exit %s).\n' "$rc" >&2
  exit "$rc"
}

trap rollback ERR

systemctl stop simple-life-api simple-life-web
tar -czf "$backup_root/data.tar.gz" -C "$data_root" .

phase=backup
for item in app.jar portal frontend deploy REVISION; do
  if test -e "$app_root/$item"; then
    mv "$app_root/$item" "$backup_root/$item"
  fi
done

phase=switch
for item in app.jar portal frontend deploy REVISION; do
  mv "$release_root/$item" "$app_root/$item"
done

if test "$release_mode" = true; then
  current_environment_hash=$(sha256sum "$environment_file")
  current_environment_hash=${current_environment_hash%% *}
  test "$environment_hash" = "$current_environment_hash"
  environment_switched=true
  install -o root -g root -m 600 "$backup_root/api.env.next" "$environment_stage_file"
  mv -f "$environment_stage_file" "$environment_file"
fi

install -m 644 \
  "$app_root/deploy/simple-life-api.service" \
  "$app_root/deploy/simple-life-web.service" \
  /etc/systemd/system/
systemctl daemon-reload
systemctl enable simple-life-api simple-life-web
/usr/sbin/nginx -t -c "$app_root/deploy/nginx.conf"
systemctl restart simple-life-api simple-life-web

healthy=false
for attempt in $(seq 1 90); do
  if curl --fail --silent --max-time 5 http://127.0.0.1:8090/api/health >/dev/null; then
    healthy=true
    break
  fi
  sleep 2
done
test "$healthy" = true

if test "$release_mode" = true; then
  "$release_guard" verify "$approved_manifest" "$revision" "$environment_file" \
    "$app_root/portal" "$app_root/downloads" simplelife
  expected_environment_hash=$(sha256sum "$backup_root/api.env.next")
else
  expected_environment_hash=$environment_hash
  if test -e "$current_manifest"; then
    "$release_guard" verify "$current_manifest" - "$environment_file" \
      "$app_root/portal" "$app_root/downloads" simplelife
  fi
fi
expected_environment_hash=${expected_environment_hash%% *}
current_environment_hash=$(sha256sum "$environment_file")
current_environment_hash=${current_environment_hash%% *}
test "$expected_environment_hash" = "$current_environment_hash"
test -s "$data_root/memory.db"
systemctl is-active --quiet simple-life-api
systemctl is-active --quiet simple-life-web

if test "$release_mode" = true; then
  manifest_switched=true
  install -o root -g root -m 600 "$approved_manifest" "$manifest_stage_file"
  mv -f "$manifest_stage_file" "$current_manifest"
  mv "$approved_manifest" "$backup_root/pet-release.approved.used"
fi

trap - ERR
printf 'Deployed %s successfully. Backup: %s\n' "$revision" "$backup_root"
