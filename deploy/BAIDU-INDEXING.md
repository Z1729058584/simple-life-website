# 百度收录检查与提交

2026-10-23 公网检查：`/`、`/manual.html`、`/claim.html` 都返回 200；`/robots.txt` 与 `/sitemap.xml` 返回 404；公开页缺少描述和 canonical。该站点刚上线，未被发现或尚在收录周期都可能导致搜不到，不能把缺少 sitemap 当作唯一原因。

本次源码添加 `portal/robots.txt`、`portal/sitemap.xml`，只列首页、手册和领取页；三页增加描述和 canonical。账号登录及注册页标记 `noindex`。这些文件随获批的网站部署发布，当前仅存在于源码时不代表公网已生效。

部署后检查：

1. `https://simplelifesimplelove.net.cn/robots.txt` 和 `/sitemap.xml` 返回 200，且 sitemap 中三条地址都能公开访问。
2. 在[百度搜索资源平台](https://ziyuan.baidu.com/site/index)验证 `simplelifesimplelove.net.cn` 站点归属。
3. 在“资源提交 → 普通收录”提交 sitemap 地址，或手动提交三条公开 URL。记录提交日期、抓取诊断和索引量；不要把站长平台令牌写入仓库。

百度官方说明：链接提交可帮助爬虫发现页面，但[不保证收录](https://ziyuan.baidu.com/college/courseinfo?id=267&page=2)。
