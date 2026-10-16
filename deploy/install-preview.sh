#!/usr/bin/env bash
set -euo pipefail
cd /opt/simple-life
test -f app.jar
test -f java21.tar.gz
if ! test -x java/bin/java; then
  install -d -m 755 java
  tar -xzf java21.tar.gz -C java --strip-components=1
fi
id simplelife >/dev/null 2>&1 || useradd --system --home-dir /var/lib/simple-life --shell /sbin/nologin simplelife
install -d -m 755 /opt/simple-life/downloads
install -d -m 700 -o simplelife -g simplelife /var/lib/simple-life
install -d -m 700 /etc/simple-life
if ! test -f /etc/simple-life/api.env; then
  umask 077
  printf 'APP_JWT_SECRET=%s\nSERVER_ADDRESS=127.0.0.1\nAPP_ALLOWED_ORIGINS=http://localhost:8090,http://127.0.0.1:8090\nDEEPSEEK_API_KEY=\n' "$(openssl rand -hex 48)" > /etc/simple-life/api.env
fi
install -m 644 deploy/simple-life-api.service deploy/simple-life-web.service /etc/systemd/system/
systemctl daemon-reload
systemctl enable simple-life-api simple-life-web
systemctl restart simple-life-api simple-life-web
for attempt in $(seq 1 60); do
  if curl --fail --silent http://127.0.0.1:8090/api/health; then
    printf '\nPrivate preview is healthy on 127.0.0.1:8090\n'
    exit 0
  fi
  sleep 2
done
systemctl --no-pager status simple-life-api simple-life-web
exit 1
