# 《秘密生活》账号与存档同步契约

Owner: website backend stores a private, versioned game save under the website account. The separate `xiaoqiang-pet` desktop repository owns the game UI, local `secret-life-v1.json`, local backups, and conflict-resolution UX. This contract does not mean the desktop client has already integrated it. Public HTTPS is required before real users can pair from outside the server; the current Alibaba preview listens only on loopback.

## Account and device flow

1. The account is registered at `/register.html` (or `/api/auth/register`) and logs in at `/home.html` (or `/api/auth/login`). The user must first claim the classic pet with `POST /api/pets/claim`.
2. On an authenticated website page, ask separately whether to enable game-progress sync. `POST /api/pets/device-pairing` with website Bearer JWT and body `{ "scopes": ["game-save"] }` (or both `"pet-home"` and `"game-save"` when each was explicitly selected). It returns `{ "code": "...", "expiresAt": "..." }`; the code expires in 10 minutes and can be redeemed once.
3. In the desktop app, the user enters the code and a device name. `POST /api/desktop/pair` with `{ "code": "...", "deviceName": "..." }` returns `{ "token": "...", "deviceId": "..." }`. Store this token in the Windows credential store or DPAPI. Do not store the website password or browser JWT in the app. The website can list and revoke devices at `GET /api/pets/devices` and `DELETE /api/pets/devices/{id}`.
4. Require account pairing before a *new* game starts. On an already paired machine, permit offline play using the local save and queue sync until HTTPS returns. For pre-existing local saves, preserve the file and its backups; never erase or overwrite progress merely because login is required. Sign-out/revocation must stop cloud sync, not delete the local save without separate confirmation.

## Save API

- `GET /api/desktop/game-save` with `X-Pet-Device-Token: <token>` returns `{ "version": null, "updatedAt": null, "save": null }` when no cloud save exists, otherwise the current version, UTC timestamp and JSON save.
- `PUT /api/desktop/game-save` with the same header and JSON `{ "version": <last GET version or null>, "save": <full StorySave JSON object> }` stores the save under the paired website account. `save.Version` must be 1–20, `save.Chapters` must contain three nonnegative integers, `save.Memories` must be an array of at most 1,000 items, and the serialized document must be at most 512 KiB. Unknown fields are preserved for future client versions. The response returns the new version and saved document.
- An out-of-date version returns HTTP 409. Re-fetch and show both local and cloud progress; never silently choose a winner or blindly retry a PUT. On successful upload, record the returned version locally alongside the account/device binding. **Never overwrite `secret-life-v1.json` from a cloud GET without a local backup and user confirmation.**
- `GET /api/game-save` with website Bearer JWT returns a private progress summary (`title`, `completedChapters`, `bond`, `care`, `memories`, version and timestamp). `GET /api/game-save/export` returns the complete private save for account export. No anonymous game-save endpoint exists. Clearing account data deletes the cloud game save and device grants.

## Data and launch boundaries

`StorySave` includes chapters, choices, memories, room, habits and other local state. Upload it only after explicit game-sync consent; do not upload chat transcripts, AI keys, arbitrary local files, photos or `story-agent-log.jsonl`. The server stores the opaque save for the owner; it does not validate gameplay achievements for purchases or competitive rewards. Do not turn on a client-side mandatory-online gate until the domain has reachable HTTPS and the desktop login/pairing flow has been end-to-end tested. At present `simplelifesimplelove.net.cn` has no public production endpoint.
