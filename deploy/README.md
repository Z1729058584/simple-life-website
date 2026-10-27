# Alibaba Cloud deployment and public-launch preparation

Domain: `simplelifesimplelove.net.cn`. The user confirmed ICP approval on 2026-10-20 and supplied `浙ICP备2026087238号-1`; the number is displayed in the site footer with a link to the MIIT filing system. On 2026-10-21, the public HTTPS site accepted a new registration and free pet claim. The public desktop download remains v2.12.15. Real payment is currently enabled only for the approved test account `z1729058584@gmail.com`; other accounts remain blocked by the server allowlist. Recheck the edge, server environment and release state before expanding payment access or publishing a desktop installer.

Pet home entry: `/home.html`. Desktop integration contract: `PET-HOME-CONTRACT.md`. Commerce code is staged but disabled by default; do not set `APP_COMMERCE_ENABLED=true` until the payment, HTTPS and desktop-entitlement launch checklist is complete.

The private origin uses Nginx and Java 21 managed by systemd. The planned public edge is a separate Caddy service; it does not replace the origin or its automatic deployment. Docker Hub was unreachable during setup.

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

Desktop updates use an optional paired-device `updates` scope: `GET /api/desktop/release` gives version, exact package size and SHA-256, and `POST /api/desktop/release-ticket` gives a 15-minute authenticated download URL. Keep `PET_DOWNLOAD_FILE` and `PET_RELEASE_SHA256` pointed at the directly installable EXE. The website may separately serve a ZIP through `PET_WEBSITE_DOWNLOAD_FILE` and `PET_WEBSITE_RELEASE_SHA256`; when these are absent it uses the desktop package. Tickets bind to the selected channel and checksum. Uploading either binary is a separate, manual release step; the website workflow intentionally does not include binaries from `D:\outputs`.

For local Vite preview, keep the current archive in `.local-downloads/` at the repository root and start the backend from that root. Vite proxies `/api` to the backend; it returns 404 for legacy `/downloads/` links. The current archive is `XiaoQiangPet-v2.12.15-windows-x64.zip`, 177310790 bytes, SHA-256 `cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878`.

Inspect status with `systemctl status simple-life-api simple-life-web`; inspect backend logs with `journalctl -u simple-life-api -n 100 --no-pager`. Stop preview with `systemctl stop simple-life-api simple-life-web`.

## Automatic private-preview deployment

`.github/workflows/deploy-preview.yml` builds and tests every update to `main`, then deploys through the repository-scoped GitHub Actions runner labeled `simple-life-preview`. Pull requests never run deployment jobs on the server.

Because the Alibaba runner sometimes times out connecting to `github.com:443`, checkout has up to three independent attempts and then verifies that the checked-out SHA exactly matches the triggering commit. A failed checkout never falls through to a stale workspace deployment. This mitigates intermittent connectivity, not a persistent network outage; inspect runner logs and outbound routing if all three attempts fail.

The runner account can execute only `/usr/local/sbin/deploy-simple-life` through `sudo`. The root-owned command uses the fixed checkout at `/opt/actions-runner/_work/simple-life-website/simple-life-website`, backs up the current release and stopped SQLite data, and restores the previous release when deployment or health checks fail. Ordinary website deployments leave `/etc/simple-life/api.env` unchanged.

An approved desktop release can use the optional, root-owned `/etc/simple-life/pet-release.approved` manifest. Use `pet-release-manifest.example` as the field template. It must name the exact website commit, version, desktop EXE filename, original byte count, lowercase SHA-256, protected package path and release notes. For a separate website ZIP, include all four `PET_WEBSITE_` package fields. The final homepage needs an exact `<meta name="pet-release-version" content="...">` marker; the claim page needs matching `pet-release-version`, `pet-release-filename`, `pet-release-bytes` and `pet-release-sha256` markers for the website package. Before pushing that commit, separately approve and install reviewed, root-owned copies of both `deploy-from-runner.sh` as `/usr/local/sbin/deploy-simple-life` and `pet-release-guard.sh` as `/usr/local/sbin/simple-life-pet-release-guard`; a GitHub push cannot update either privileged command. The release guard must exactly match the script in the approved website commit. Stage both final packages under `/opt/simple-life/downloads/` and the manifest as root:root mode 600. The deploy command validates them under its lock, changes only the `PET_` release environment values while services are stopped, and restores the previous environment and website on failure. A successful release retains the prior environment in its root-only backup and moves the manifest to `/etc/simple-life/pet-release.current`. Without a pending manifest, the existing download configuration stays active.

Automatic backups are stored below `/opt/simple-life/backups/deploy-*`. Review retention periodically; the deployment command does not delete backups automatically.

The one-time runner bootstrap is documented by `install-github-runner.sh`. It verifies the official runner archive checksum, registers a repository-scoped service account, installs the narrowly scoped sudo rule, and removes the short-lived registration token when finished.

## Public HTTPS verification

`Caddyfile` describes the intended public TLS edge: accept the domain on 80/443 and proxy to the `127.0.0.1:8090` origin. The origin and API ports must stay bound to loopback; do not expose 8090 or 8080 in the ECS security group. Public HTTPS is reachable, but this round did not inspect the server's active edge configuration. The GitHub deployment workflow does not manage the edge.

Before touching the server, confirm `浙ICP备2026087238号-1` is the correct number for this domain in the Alibaba filing console and verify its linked footer is in the deployed release. Verify the latest release, gated installer archive and root-only API environment file. Run `bash /opt/simple-life/deploy/check-public-readiness.sh` on the ECS instance; it intentionally fails while the ICP footer is absent, payment is enabled, or a platform AI key is configured. Account-abuse protection is not strong enough to expose free platform AI yet. Back up the current server and check whether another program already owns 80/443 (`ss -ltnp`). In the ECS security group and host firewall, permit public inbound TCP 80/443 only; do not broaden SSH or application-port rules. The private Nginx origin has per-client login/registration and archive-download limits; verify they report 429 under excess requests without breaking ordinary use.

If the edge configuration must change, preserve the active `/etc/caddy/Caddyfile`, validate a reviewed replacement with `caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile`, and reload Caddy separately from the GitHub website workflow. Check for port conflicts and maintain the loopback-only origin. Working HTTPS alone does not enable real commerce.

Verify from an external network that `http://simplelifesimplelove.net.cn/` redirects to HTTPS, the certificate covers the exact domain, `/`, `/home.html`, `/register.html`, `/claim.html`, `/api/health` and the installer claim/download flow work, direct `/downloads/` remains 404, and 8080/8090 remain inaccessible externally. Check `systemctl status caddy simple-life-web simple-life-api` and Caddy/Java logs. Test a normal account before announcing launch. If the public edge fails, stop Caddy while leaving the private origin and runner deployment intact; correct DNS, firewall or ACME connectivity before retrying. Do not use an HTTP-only fallback for login or payments.

## Commerce staging (production purchase still disabled)

The account catalog exposes `orange-longhair` at ¥10 once and `ai-100` at ¥10 for 100 additional successful chats. The server refreshes two free chat calls each Beijing-time calendar month; purchased calls carry over. `GET /api/commerce` reads the owner's entitlement, balances and recent orders. `POST /api/commerce/orders` creates an Alipay checkout only when commerce is explicitly enabled and merchant credentials plus HTTPS URLs are configured. `POST /api/commerce/alipay/notify` is the sole grant path; it verifies RSA2, `app_id`, `seller_id`, order number, payment amount and successful trade status. A browser return is never proof of payment. Repeated notifications for the same paid order do not grant twice.

Keep `APP_COMMERCE_ENABLED=false` until all of these are complete: public HTTPS on the domain, the Alipay merchant application and website-payment permission (the user confirmed the permission was open on 2026-10-21, but merchant parameters were not yet on the server), any applicable paid-service qualifications, sandbox and production acceptance tests, refunds/disputes and duplicate-payment handling, account deletion and payment-record retention policy, email verification/rate limits for free AI abuse, operational alerting and backups, and the desktop client's server-entitlement enforcement. Do not ask users to pay for a skin that the installed client cannot unlock. No credentials or private keys belong in Git, build artifacts or browser code.

Server-only environment variables when ready: `ALIPAY_APP_ID`, `ALIPAY_MERCHANT_PRIVATE_KEY` (RSA PKCS#8), `ALIPAY_PUBLIC_KEY`, `ALIPAY_SELLER_ID`, `ALIPAY_NOTIFY_URL=https://simplelifesimplelove.net.cn/api/commerce/alipay/notify`, `ALIPAY_RETURN_URL=https://simplelifesimplelove.net.cn/home.html`, and `DEEPSEEK_API_KEY`. The optional `ALIPAY_GATEWAY_URL` defaults to the official production gateway and can be set to the official sandbox gateway during testing. `APP_COMMERCE_ALLOWED_EMAIL` defaults to empty, keeping purchases closed even if `APP_COMMERCE_ENABLED=true`; use one email or a comma-separated list for restricted acceptance, or `*` only for a separately approved public launch. Only after all checks should `APP_COMMERCE_ENABLED=true` be set in the root-only server environment file and the API restarted. Never turn this flag on merely to preview the catalog. See [PET-PAYMENT-PRODUCTION-RUNBOOK.md](PET-PAYMENT-PRODUCTION-RUNBOOK.md).
