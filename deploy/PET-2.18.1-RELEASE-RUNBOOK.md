# XiaoQiangPet v2.18.1 release candidate: website/server switch

> Historical plan. v2.18.1 is superseded and must not be published using the values below. Use [PET-RELEASE-RUNBOOK.md](PET-RELEASE-RUNBOOK.md) and the latest [release tracker](PET-RELEASE-TRACKER.md). Real payment, v2.18.2 pairing and purchased-skin display have since passed; installation acceptance remains pending.

Status: **not approved for public release**. This is a handoff plan, not an instruction to deploy now. Do not replace the current v2.12.15 download until the Windows installer and a real paired account have passed the joint checks in `PET-RELEASE-TRACKER.md`.

## Exact candidate and current state (2026-10-20, Asia/Shanghai)

- Candidate: `D:\outputs\小强桌宠-v2.18.1-联合验收候选\XiaoQiangPet-Setup-2.18.1.exe`
- Size: **179028300 bytes**; SHA-256: **`d0e2cf4bb0d731c01a1f80ce6f255235ca83473d00cc7338b9e4f83ebce2ac62`**.
- Windows Authenticode status: **NotSigned**. Continue to label it an unsigned preview build; do not represent the SHA-256 check as code signing.
- Public `https://simplelifesimplelove.net.cn/claim.html` still advertises v2.12.15 ZIP. `/api/health` is 200; anonymous `/api/desktop/release` and `/api/desktop/entitlements` are 403. These anonymous results do **not** prove paired-device or paid-entitlement success.
- Current v2.12.15 ZIP and server environment must remain available for rollback. Payment/AI platform keys must remain disabled until their separate launch gates pass.

## Gates before any switch

1. When the user permits foreground testing, test the v2.18.1 installer in an isolated Windows user or VM: first manual install defaults the optional old-data cleanup task on, clearly explains the affected local folder, requires a second confirmation, and leaves a recoverable backup. Existing install, silent install, custom `XIAOQIANG_DATA_DIR`, and in-app update must preserve local settings, unsynced game saves, and credentials. Record screenshots and test results. For now, only background checks are authorized.
2. With a real test account, explicitly grant `entitlements` and `updates` device scopes. Confirm unowned orange-longhair is locked, revocation and failed checks lock it, and an owned test account can use it. Do not enable real payments or fabricate a production purchase to create this test entitlement; use a controlled staging environment if no legitimately owned account exists.
3. With a paired device, verify the current `/api/desktop/release` response and `/api/desktop/release-ticket` flow against v2.12.15. The v2.18.1 client must not try to execute that ZIP or offer a downgrade. Then verify the update flow in a staging environment with a new EXE, including cancellation, incomplete download, wrong hash, exit-before-install, and data preservation.
4. Approve the exact candidate hash above, website copy change, GitHub push, and Alibaba release switch separately. Recalculate the candidate hash immediately before transfer. If the build changes, treat it as a new artifact with a new hash and repeat acceptance.

## Prepare one consistent release

1. Prepare a website commit that changes `portal/index.html`, `portal/claim.html`, and any relevant manual copy from v2.12.15 ZIP to v2.18.1 EXE. Remove obsolete "desktop account sync not connected" wording only after real-account checks pass. State the exact size and SHA-256 on the claim page and clearly label unsigned preview status. Do not advertise purchase until commerce is separately approved.
2. In the **same website commit**, include the prepared `deploy/check-public-readiness.sh` change so it checks the configured protected artifact instead of hard-coding the old ZIP; update `deploy/simple-life-api.service` so `PET_DOWNLOAD_FILE` comes from the root-only `/etc/simple-life/api.env` instead of the old hard-coded unit line. Keep the old ZIP on disk. Before pushing, run backend tests, `node --check` for portal scripts, `git diff --check`, and a release-copy audit for `2.12.15`, `ZIP`, file size, and checksum.
3. Transfer the candidate to a private staging name on the ECS, verify `sha256sum` and `stat -c %s` equal the exact values above, then install it as `/opt/simple-life/downloads/XiaoQiangPet-Setup-2.18.1.exe`, readable by `simplelife` and not world-writable. Do not put the EXE in Git, the atomic website release tree, or a public `/downloads/` route. Keep the old ZIP intact.
4. Back up `/etc/simple-life/api.env` to a root-only, time-stamped file. Stage these non-secret values in the environment file without printing the file or its secrets in logs:

   ```text
   PET_DOWNLOAD_FILE=/opt/simple-life/downloads/XiaoQiangPet-Setup-2.18.1.exe
   PET_RELEASE_VERSION=2.18.1
   PET_RELEASE_SHA256=d0e2cf4bb0d731c01a1f80ce6f255235ca83473d00cc7338b9e4f83ebce2ac62
   PET_RELEASE_NOTES=账号权益与更新；首次手动安装可选择清理旧数据，软件内更新保留数据。
   ```

5. Only after the binary and environment values are verified, push the approved website commit to `main`. The self-hosted GitHub workflow will build and deploy the matching portal/backend/service unit, restart the API, and preserve the download directory. Confirm the workflow finished successfully; if it fails or rolls back, restore the previous environment file and restart the old API service so the old site and old ZIP match again.

The proposed ticket hardening binds each 15-minute download ticket to the release SHA-256. Tickets created by the earlier server build, or just before a package switch, must be requested again after deployment; the UI should surface the retry path without treating this as data loss.

## Required post-switch checks

- `https://simplelifesimplelove.net.cn/`, `/claim.html`, and `/api/health` return 200 with valid HTTPS. The claim page and package metadata say v2.18.1 EXE, **179028300 bytes**, and the exact SHA-256 above. The old direct `/downloads/` path remains 404.
- A paired `updates`-scoped device receives `GET /api/desktop/release` status 200 with `version=2.18.1`, `fileName=XiaoQiangPet-Setup-2.18.1.exe`, exact `bytes` and `sha256`. `POST /api/desktop/release-ticket` returns a short-lived URL; the downloaded EXE matches the size and SHA-256. No token, no `updates` scope, expired ticket, and revoked device are denied.
- Website login, claim, ticket download, desktop pairing, unowned skin lock, game-save sync, and update-preserves-data paths pass end to end. An anonymous 403 is only a negative authorization check, not a release acceptance result.
- Keep `APP_COMMERCE_ENABLED=false` and the platform AI key empty unless their separate production checklists are complete. Payment success and owned-skin positive tests remain blocked without a legitimate purchased or staging entitlement.

## Rollback

If any post-switch check fails, stop announcing/downloading v2.18.1. Restore the previous root-only `/etc/simple-life/api.env` backup, revert/deploy the prior website revision through the normal workflow or use its validated server backup, reinstall the previous service unit if changed, and restart `simple-life-api` and `simple-life-web`. Verify the claim page and download ticket once again serve the unchanged v2.12.15 ZIP, `/api/health` is 200, and public direct archive access remains 404. Do not delete the candidate EXE or old ZIP during incident response; preserve them for diagnosis. A successful GitHub run alone is not proof that the package/environment switch was accepted.
