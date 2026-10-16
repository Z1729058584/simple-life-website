#!/usr/bin/env bash
set -Eeuo pipefail

umask 077

workspace=/opt/actions-runner/_work/simple-life-website/simple-life-website
app_root=/opt/simple-life
data_root=/var/lib/simple-life
environment_file=/etc/simple-life/api.env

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
phase=prepare

rollback() {
  rc=$?
  trap - ERR
  set +e
  systemctl stop simple-life-api simple-life-web
  install -d -m 700 "$failed_root"
  for item in app.jar portal frontend deploy REVISION; do
    if test "$phase" = switch && test -e "$app_root/$item"; then
      mv "$app_root/$item" "$failed_root/$item"
    fi
    if test -e "$backup_root/$item"; then
      mv "$backup_root/$item" "$app_root/$item"
    fi
  done
  install -m 644 \
    "$app_root/deploy/simple-life-api.service" \
    "$app_root/deploy/simple-life-web.service" \
    /etc/systemd/system/
  systemctl daemon-reload
  systemctl start simple-life-api simple-life-web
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

current_environment_hash=$(sha256sum "$environment_file")
current_environment_hash=${current_environment_hash%% *}
test "$environment_hash" = "$current_environment_hash"
test -s "$data_root/memory.db"
systemctl is-active --quiet simple-life-api
systemctl is-active --quiet simple-life-web

trap - ERR
printf 'Deployed %s successfully. Backup: %s\n' "$revision" "$backup_root"
