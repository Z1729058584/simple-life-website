# 2.19.12 ZIP website release plan

Status: locally accepted, awaiting separate GitHub and Alibaba Cloud approvals. Do not publish this document's candidate paths as direct public URLs.

## Exact artifacts

| Channel | File | Bytes | SHA-256 |
| --- | --- | ---: | --- |
| Website account download | `XiaoQiangPet-Setup-2.19.12.zip` | 179060658 | `62eec83ccc1f9098052dd1e9ae0eed69c888707bbb817ccdb3160069448f0752` |
| Desktop automatic update | `XiaoQiangPet-Setup-2.19.12.exe` | 179058839 | `f7d9027ed317b3a2ac9afa7bd7bdabf47d8cfc50a65e9df069dc21ec47c3a6ca` |

Local files and acceptance evidence are listed in [pet-release-2.19.12.json](pet-release-2.19.12.json). The EXE bytes match the locally installed and accepted 2.19.12 candidate. The ZIP contains this EXE, instructions and a hash list. Both packages are unsigned; ZIP packaging does not guarantee that SmartScreen will stop warning.

## Deployment sequence

1. Push the reviewed website commit to private `codex/payment-acceptance` only after separate approval. This does not deploy.
2. Back up `/usr/local/sbin/simple-life-pet-release-guard`, `/etc/simple-life/api.env`, and the current release manifest. Privately upload both artifacts into `/opt/simple-life/downloads/` with root ownership, service read access and no service write access. Compare each byte count and SHA-256 with the table.
3. Install the reviewed guard script as root. Stage a root-owned, mode 600 `/etc/simple-life/pet-release.approved` naming the exact website commit. Its desktop fields select the EXE; its four `PET_WEBSITE_` fields select the ZIP. Validate the candidate against the committed homepage and claim page with the guard before switching anything.
4. With separate Alibaba Cloud deployment approval, push the same reviewed commit to `main`. The deployment transaction stages both release settings, checks both files and page markers, restarts the API, and keeps the previous environment and website for rollback. If it fails, stop the public switch and use the transaction's saved state. Keep the old 2.19.10 EXE available.
5. Verify active Git revision, health, homepage and claim markers. With a signed-in claimed account, verify the website ticket streams the ZIP with its exact size and hash. With a paired updates-scope device, verify `/api/desktop/release` and its ticket still identify and stream the EXE. Check anonymous download denial and confirm checkout and platform AI remain restricted to the existing test account.

Opening purchases and platform AI to all signed-in accounts is a later, separately verified configuration change. It is not part of this ZIP release.
