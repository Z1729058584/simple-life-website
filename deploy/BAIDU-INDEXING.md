# 百度收录检查与提交

2026-10-23 公网检查：`/`、`/manual.html`、`/claim.html` 都返回 200；`/robots.txt` 与 `/sitemap.xml` 返回 404；公开页缺少描述和 canonical。该站点刚上线，未被发现或尚在收录周期都可能导致搜不到，不能把缺少 sitemap 当作唯一原因。

本次源码添加 `portal/robots.txt`、`portal/sitemap.xml`，只列首页、手册和领取页；三页增加描述和 canonical。账号登录及注册页标记 `noindex`。这些文件随获批的网站部署发布，当前仅存在于源码时不代表公网已生效。

2026-10-26：用户提供百度文件验证原件。原件为 32 字节，SHA-256 为 `5e14adc56235e619a7cb56f78a25ec48f7645ac7ed6bcadffbe17d892391059b`。经用户批准，通过 Workbench 将原件安装到线上 `portal/` 根目录，同时保留 root 所有、权限 600 的副本于 `/etc/simple-life/site-verification/`。公网 HTTPS 返回 200，字节数和 SHA-256 与原件一致；百度搜索资源平台随后显示该 HTTPS 站点“验证成功”。手动提交 3 条公开页面链接由用户报告完成，未独立取得提交回执。平台 sitemap 栏在验证当天显示配额 0，暂不能提交站点地图。

2026-10-26 的 2.19.10 网站部署已安装更新后的 `deploy-from-runner.sh`：它从 root 所有、权限 700 的私有目录携带百度验证文件到每次新发布的 `portal/`。部署后，公开验证 URL 仍返回 200、32 字节及上述哈希。以后部署仍应复核该 URL；验证文件内容和站长平台推送密钥不进入 Git。

部署后检查：

1. `https://simplelifesimplelove.net.cn/robots.txt` 和 `/sitemap.xml` 返回 200，且 sitemap 中三条地址都能公开访问。
2. 在[百度搜索资源平台](https://ziyuan.baidu.com/site/index)核对 `https://simplelifesimplelove.net.cn` 的已验证状态，并持续保留验证文件。
3. 在“资源提交 → 普通收录”核对用户本次手动提交的反馈；待 sitemap 配额开放后提交 sitemap 地址。记录提交日期、抓取诊断和索引量；不要把站长平台令牌写入仓库。

百度官方说明：链接提交可帮助爬虫发现页面，但[不保证收录](https://ziyuan.baidu.com/college/courseinfo?id=267&page=2)。

## Google 收录

当前没有 Google Search Console 的站点验证或索引报告可供核对，不能根据百度验证成功推断 Google 已收录。Google 可从公开的 `robots.txt`、`sitemap.xml` 和页面链接发现网站，但抓取与收录仍需分别检查。站点所有者可在 [Google Search Console](https://search.google.com/search-console/about) 添加并验证 `https://simplelifesimplelove.net.cn/`，提交 `https://simplelifesimplelove.net.cn/sitemap.xml`，再用“网址检查”查看首页、手册和领取页的索引状态；认证或 DNS 验证应由站点所有者完成。Google [说明](https://developers.google.com/search/docs/crawling-indexing/ask-google-to-recrawl)：提交站点地图或请求抓取不保证即时或最终收录。
