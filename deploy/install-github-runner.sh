#!/usr/bin/env bash
set -Eeuo pipefail

umask 077

runner_version=2.338.0
runner_sha256=af4b794c1bc41d73d40535e3fe092a39f9679cd8d965954c2aca25a05ca41d32
runner_url="https://github.com/actions/runner/releases/download/v${runner_version}/actions-runner-linux-x64-${runner_version}.tar.gz"
runner_root=/opt/actions-runner
runner_user=github-runner
token_file=/root/simple-life-runner-token.txt
archive="/tmp/actions-runner-linux-x64-${runner_version}.tar.gz"

test "$(id -u)" -eq 0
test -s "$token_file"
test -f /root/deploy-simple-life.sh
test -f /root/simple-life-github-runner.sudoers
test ! -e "$runner_root/.runner"

cleanup() {
  rm -f "$token_file" "$archive" /root/deploy-simple-life.sh \
    /root/simple-life-github-runner.sudoers
}
trap cleanup EXIT

install -o root -g root -m 750 \
  /root/deploy-simple-life.sh /usr/local/sbin/deploy-simple-life
install -o root -g root -m 440 \
  /root/simple-life-github-runner.sudoers \
  /etc/sudoers.d/simple-life-github-runner
visudo -cf /etc/sudoers.d/simple-life-github-runner

if ! id "$runner_user" >/dev/null 2>&1; then
  useradd --system --home-dir "$runner_root" --shell /bin/bash "$runner_user"
fi
install -d -o "$runner_user" -g "$runner_user" -m 750 "$runner_root"

curl --fail --location --retry 3 --output "$archive" "$runner_url"
printf '%s  %s\n' "$runner_sha256" "$archive" | sha256sum --check --strict
tar -xzf "$archive" -C "$runner_root"
chown -R "$runner_user:$runner_user" "$runner_root"

(cd "$runner_root" && ./bin/installdependencies.sh)
token=$(<"$token_file")
runuser -u "$runner_user" -- "$runner_root/config.sh" \
  --url https://github.com/Z1729058584/simple-life-website \
  --token "$token" \
  --name simple-life-aliyun \
  --labels simple-life-preview \
  --work _work \
  --unattended \
  --replace
unset token

(cd "$runner_root" && ./svc.sh install "$runner_user")
(cd "$runner_root" && ./svc.sh start)
(cd "$runner_root" && ./svc.sh status)
