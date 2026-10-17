# Alibaba Cloud private preview

Domain: `simplelifesimplelove.net.cn`. ICP filing submitted and under review (user confirmed 2026-10-10). Public DNS/HTTPS activation is pending; keep the loopback-only listener until launch is ready.

Pet home entry: `/home.html`. Desktop integration contract: `PET-HOME-CONTRACT.md`. Paid skins and AI plans are disabled until pricing, entitlements, metering and payment integration are implemented.

The server uses Nginx and Java 21 managed by systemd. Docker Hub was unreachable during setup.

- Website: `/opt/simple-life/portal`
- Memory frontend: `/opt/simple-life/frontend`, built using `npm run build -- --base=/memory/`
- Backend: `/opt/simple-life/app.jar`
- Environment: `/etc/simple-life/api.env` (root-only; never commit)
- Persistent preview SQLite database: `/var/lib/simple-life/memory.db`
- Listener: `127.0.0.1:8090`; backend: `127.0.0.1:8080`
- Services: `simple-life-web`, `simple-life-api`

Build the backend using `mvn package`. Transfer the jar, frontend build, portal and deploy directory to `/opt/simple-life`, then run `bash /opt/simple-life/deploy/install-preview.sh`. The script preserves existing secrets and data. Java 21 must already be downloaded to `/opt/simple-life/java21.tar.gz` from the official Corretto distribution.

Set `DEEPSEEK_API_KEY` in the server environment file and restart `simple-life-api` to enable AI calls. No personal local data or credentials are included in the deployment.

Use an authenticated tunnel for private preview. Do not expose the preview listener publicly. Before public launch, configure a domain, required filing, HTTPS, production PostgreSQL and database backups.

Desktop release archives live in `/opt/simple-life/downloads`, outside the atomic website release directories. The archive is read by the API service from `PET_DOWNLOAD_FILE`; direct `/downloads/` requests return 404. Visitors sign in, claim the free pet, then receive a short-lived download ticket. The API streams the ZIP only for a valid ticket belonging to an account with a claim. The current Windows archive is unsigned and must be labeled as a preview build until code signing is available.

For local Vite preview, keep the current archive in `.local-downloads/` at the repository root and start the backend from that root. Vite proxies `/api` to the backend; it returns 404 for legacy `/downloads/` links. The current archive is `XiaoQiangPet-v2.12.15-windows-x64.zip`, 177310790 bytes, SHA-256 `cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878`.

Inspect status with `systemctl status simple-life-api simple-life-web`; inspect backend logs with `journalctl -u simple-life-api -n 100 --no-pager`. Stop preview with `systemctl stop simple-life-api simple-life-web`.

## Automatic private-preview deployment

`.github/workflows/deploy-preview.yml` builds and tests every update to `main`, then deploys through the repository-scoped GitHub Actions runner labeled `simple-life-preview`. Pull requests never run deployment jobs on the server.

Because the Alibaba runner sometimes times out connecting to `github.com:443`, checkout has up to three independent attempts and then verifies that the checked-out SHA exactly matches the triggering commit. A failed checkout never falls through to a stale workspace deployment. This mitigates intermittent connectivity, not a persistent network outage; inspect runner logs and outbound routing if all three attempts fail.

The runner account can execute only `/usr/local/sbin/deploy-simple-life` through `sudo`. The root-owned command uses the fixed checkout at `/opt/actions-runner/_work/simple-life-website/simple-life-website`, backs up the current release and stopped SQLite data, preserves `/etc/simple-life/api.env`, and restores the previous release when deployment or health checks fail.

Automatic backups are stored below `/opt/simple-life/backups/deploy-*`. Review retention periodically; the deployment command does not delete backups automatically.

The one-time runner bootstrap is documented by `install-github-runner.sh`. It verifies the official runner archive checksum, registers a repository-scoped service account, installs the narrowly scoped sudo rule, and removes the short-lived registration token when finished.
