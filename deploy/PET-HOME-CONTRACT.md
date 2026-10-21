# Pet home v1: website / desktop boundary

Website owns cloud accounts, pet home persistence, explicit public sharing, export, and server-side entitlements/billing records. Desktop owns local game state and chooses what to sync with user consent. No remote computer control.

Implemented APIs (Bearer JWT from existing /api/auth/login or /register):
- GET /api/pet-home: owner-only snapshot; no client-supplied owner ID.
- PUT /api/pet-home: `{version, home: {name, personality, likes, published, entries}}`. Entries: `{id,title,text,photo,shared}`. Photo is empty or built-in `window`, `rain`, `rooftop`. Maximum 100 entries. Send version returned by GET; stale updates are rejected.
- GET /api/pet-home/export: free owner export, including private entries.
- GET /api/public/pet-homes/{publicId}: anonymous; requires published=true and filters out every entry without shared=true. Name, personality and likes are public once enabled.
- Browser share route: /home.html?p={publicId}.
- GET /api/pets/claim: owner-only claim status; POST /api/pets/claim: idempotent free claim of the classic XiaoQiang pet.
- POST /api/pets/download-ticket: owner-only, available after claim; returns a 15-minute URL. GET /api/pets/download?ticket=... streams the current Windows archive after verifying that ticket and the saved claim. The direct archive path is unavailable over HTTP.

Default: private, classic skin, lastSyncedAt=null. The gallery is selected built-in art, not a user-file upload system. Desktop must not upload credentials, local files, or chat transcripts automatically. The current aggregate PUT API is for the website; do not have desktop blindly overwrite it.

Claiming is a website account record and download gate. The current desktop build does not authenticate with the website, so a claim does not yet sync a desktop pet into the cloud home or enforce ownership inside the offline app.

## Desktop pairing and consented home sync (server contract, client pending)

The website backend now provides a narrowly scoped device protocol. These routes are **not a completed desktop integration** until the separate `xiaoqiang-pet` client implements them and the site has reachable HTTPS. Never embed the website account JWT or a shared secret in a release.

1. After logging in and claiming the free pet, the account owner explicitly requests `POST /api/pets/device-pairing` with their website Bearer JWT. Optional body: `{ "scopes": ["pet-home", "game-save", "entitlements", "ai-chat"] }`; with no body, only `pet-home` is granted. Present separate, opt-in choices for each scope. The response contains a one-time 43-character `code` and UTC `expiresAt` (10 minutes). Show the code only to the owner over HTTPS, and let them copy it into the desktop app. Only a SHA-256 hash of the code is stored on the server.
2. With user consent, the desktop sends `POST /api/desktop/pair` with `{ "code": "...", "deviceName": "..." }`. The one-time response contains `{ "token": "...", "deviceId": "..." }`. The 43-character random token is shown exactly once; only its hash is stored server-side. Store it using Windows DPAPI or the OS credential store, never in an installer, repository, log, URL, or browser local storage.
3. The desktop calls `GET /api/desktop/pet-home` and `PUT /api/desktop/pet-home` with `X-Pet-Device-Token: <token>`. PUT body is `{ "version": <GET version or null>, "home": <PetHomeDocument> }`. GET first, merge only fields the user explicitly selected for sync, preserve `published` and each entry's `shared` flag, then PUT. A stale version is rejected; fetch and let the user resolve the conflict rather than overwriting cloud data. A successful desktop PUT updates `lastSyncedAt`; browser edits do not.
4. The owner lists `GET /api/pets/devices` (including granted scopes) and revokes `DELETE /api/pets/devices/{id}` using website Bearer JWT. Clearing account data removes devices; deleting an account also removes the claim. An unpaired, expired, revoked, unknown, or insufficiently scoped device token cannot use desktop routes.

The device token grants only the dedicated desktop routes for its scopes, never account management, payments, or website ownership APIs. The optional `ai-chat` scope allows only metered chat and must be explicitly selected. The desktop must offer separate opt-in controls for each data class. Pet-home sync supports structured profile and built-in-art entries only; arbitrary photos, chat transcripts, and skins are not uploaded or granted. A website claim does not activate or police existing offline desktop builds.

For the separate 《秘密生活》 save protocol, see [GAME-SAVE-CONTRACT.md](GAME-SAVE-CONTRACT.md).

Commerce code is staged locally but disabled by default (`APP_COMMERCE_ENABLED=false`) and is not a production payment launch. Orange longhair is a one-time ¥10 skin; AI includes 2 free successful chats per Beijing-time calendar month and a ¥10 / 100-call top-up. Purchase grants are made only after a verified Alipay asynchronous notification with matching merchant, order, and amount. Browser return redirects never grant rights. A repeated successful notification for the same order is idempotent. Before enabling sales, complete merchant credential setup, public HTTPS, sandbox/production payment acceptance testing, refund and account-deletion policies, backups, and desktop entitlement enforcement. Existing offline builds cannot be locked by a website claim or purchase record.

`APP_COMMERCE_ALLOWED_EMAIL` is an additional purchase gate: empty denies every account, a single email allows only that account, and `*` allows all accounts. Keep it restricted to the designated acceptance account during a real-payment test. This server setting does not replace `APP_COMMERCE_ENABLED` or merchant credential checks.

The website account can pair a device with optional `entitlements` and `ai-chat` scopes, separate from `pet-home` and `game-save`. `GET /api/desktop/entitlements` returns `orangeLonghairOwned` for a device with the former scope. `POST /api/desktop/ai/chat` requires the latter scope, a device token, a JSON `{ "message": "..." }` body, and a UUID `Idempotency-Key`. Successful AI replies consume one monthly free or purchased call; fallback/errors refund it. The desktop client must opt in to sending chat text to this server, must handle exhausted quota, and must enforce the returned skin entitlement. The site cannot ship those client behaviors from this repository.

## Paid skin and desktop update handoff

The current **joint-acceptance candidate is v2.18.1** (`XiaoQiangPet-Setup-2.18.1.exe`); v2.18.0 is superseded and must not be used for release. Its exact hash and release gates are recorded in [PET-2.18.1-RELEASE-RUNBOOK.md](PET-2.18.1-RELEASE-RUNBOOK.md). The public website still serves v2.12.15 until joint acceptance and separate release approval.

The orange-longhair skin is not a free skin. The desktop must request the `entitlements` scope during explicit account pairing, call `GET /api/desktop/entitlements` with `X-Pet-Device-Token`, and permit selection only when `orangeLonghairOwned` is true. If the device is unpaired, permission is absent, the check fails, or ownership is false, disable that skin and fall back to a free skin if an old setting selected it. Do not treat a local preference, bundled asset, or website claim as proof of purchase. The server purchase switch is still off; the website cannot retroactively enforce this in already released offline binaries.

The current desktop `GameSaveSyncService.LoginAsync` creates a `game-save`-only device token. When the client is updated, explicitly request the additional scopes the user accepted (`entitlements`, `updates`) in its login/pairing UI or create separate scoped pairings; a `game-save`-only token cannot call the new routes.

The optional `updates` device scope is independent from paid entitlements. With that scope, `GET /api/desktop/release` returns `{version,fileName,bytes,sha256,notes}` for the *currently served and checksum-verified* Windows package. `POST /api/desktop/release-ticket` returns `{url}`; GET the resulting `/api/pets/download?ticket=...` URL promptly (15-minute ticket), stream to a temporary file, and verify exact size and SHA-256 before offering installation. Never run an unchecked or partially downloaded installer. Compare semantic versions; do not prompt for an older or identical release. Show a release note and let the user choose when to install. The app must exit before replacement, and an update must preserve `%LOCALAPPDATA%\XiaoQiangPet`, `XIAOQIANG_DATA_DIR`, game progress, settings, and credential-store entries. Version checks must be non-blocking and must not send local data files.

Release tickets are bound to the current artifact SHA-256. If the package changes before the download, the server rejects the old ticket; request a fresh release manifest and ticket. Existing tickets issued before this contract change also need to be refreshed.

For a *first manual installation from the claim page*, preselect the optional "clear old local data" task. The installer must prominently identify the exact local directory and classes of data removed, let the user uncheck it, and require an additional explicit confirmation before deletion. Never clear data on an upgrade over an installed version, an automatic/in-app update, silent install, or failed installation. A custom `XIAOQIANG_DATA_DIR` must not be wiped by guessing its path. Back up or let the user export unsynced progress before any wipe. Cloud records and account data must not be deleted by this local option. Do not release a new package with this behavior until it is implemented and tested in the separate `xiaoqiang-pet` repository.

Release metadata is configured by `PET_DOWNLOAD_FILE`, `PET_RELEASE_VERSION`, `PET_RELEASE_SHA256`, and `PET_RELEASE_NOTES` on the server. The package is outside Git and outside atomic website releases. Change those values and the package together, restart the API, and verify the release endpoint before announcing a new version. The source push alone cannot update the downloaded binary.

AI platform keys stay on the server and are never returned to the desktop. The existing `/api/chat` is also routed through the metered service whenever a server DeepSeek key is configured. Keep deployment private until payment and security review is complete.
