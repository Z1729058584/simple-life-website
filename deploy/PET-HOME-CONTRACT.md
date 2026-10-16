# Pet home v1: website / desktop boundary

Website owns cloud accounts, pet home persistence, explicit public sharing, export, and future entitlements/billing. Desktop owns local game state and chooses what to sync with user consent. No remote computer control.

Implemented APIs (Bearer JWT from existing /api/auth/login or /register):
- GET /api/pet-home: owner-only snapshot; no client-supplied owner ID.
- PUT /api/pet-home: `{version, home: {name, personality, likes, published, entries}}`. Entries: `{id,title,text,photo,shared}`. Photo is empty or built-in `window`, `rain`, `rooftop`. Maximum 100 entries. Send version returned by GET; stale updates are rejected.
- GET /api/pet-home/export: free owner export, including private entries.
- GET /api/public/pet-homes/{publicId}: anonymous; requires published=true and filters out every entry without shared=true. Name, personality and likes are public once enabled.
- Browser share route: /home.html?p={publicId}.
- GET /api/pets/claim: owner-only claim status; POST /api/pets/claim: idempotent free claim of the classic XiaoQiang pet.
- POST /api/pets/download-ticket: owner-only, available after claim; returns a 15-minute URL. GET /api/pets/download?ticket=... streams the current Windows archive after verifying that ticket and the saved claim. The direct archive path is unavailable over HTTP.

Default: private, classic skin, lastSyncedAt=null. These endpoints do not claim desktop sync is implemented. The gallery is selected built-in art, not a user-file upload system. Desktop must not upload credentials, local files, or chat transcripts automatically. The current aggregate PUT API is for the website; do not have desktop blindly overwrite it.

Claiming is a website account record and download gate. The current desktop build does not authenticate with the website, so a claim does not yet sync a desktop pet into the cloud home or enforce ownership inside the offline app.

Next desktop integration requires a versioned device registration and consented sync protocol, server timestamps, conflict handling and revocation. Do not ship desktop using cloud JWTs embedded in a release.

Commerce is not active. Orange longhair skin is planned paid content; no entitlement is granted by selecting gallery art. Prices, free AI quota, renewal rules, metering and payment provider remain undecided. No orders, payment callbacks or AI credit grants are implemented. The desktop must later enforce server-issued entitlements; the website alone cannot lock existing offline builds.

AI platform keys must remain on the server. A metered gateway with idempotent debit/refund is required before selling credits. Existing memory-assistant chat APIs are NOT a metered commercial gateway. Keep this deployment private until those controls exist.
