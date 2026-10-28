# Google HTML验证：只读核对与最小操作方案

状态：用户已批准“上传并配置验证地址”，2026-10-28已完成下述最小上线。未推送GitHub、未上线管理员监控、未替用户点击Search Console验证或提交其他页面。下文原方案保留供审计，实际路径以本节为准。

## 已执行与验收

- Caddy于北京时间2026-10-28 14:38:21完成校验和reload；14:43公网无登录GET验收完成，14:48确认Caddy、网页、API三个服务均active，清理了本次三个临时上传文件及空临时目录。
- 原计划父目录`/opt/simple-life`实际为root:777，为避免非特权用户替换验证目录，公开原件改放在`/srv/simple-life-site-verification/googled07a0f99183c215e.html`。`/srv`与新目录均root:755，文件root:644，已确认Caddy用户可读。不修改业务父目录777权限；该既有权限风险应另行审查。
- 恢复副本：`/etc/simple-life/site-verification/googled07a0f99183c215e.html`，root:600；原有私有目录仍root:700。
- 活动Caddy只为精确www验证路径增加静态文件例外，其他www请求仍永久跳转。主站反向代理和三个安全响应头保留；没有修改Java/Nginx配置、数据库、支付/AI参数、DNS或下载包。
- Caddy备份：`/etc/simple-life/site-verification-backups/google-20261028T063820Z/Caddyfile`，父目录root:700、文件root:600。旧配置SHA-256为`f18f7562c434ce560cd93274bef8e1950f1517dae79bb37fae276b0cbe55dc55`，新活动配置为`663c924273007a74ef0fb3bf653850fcb1d9df561b5aa41f3e080289d974692e`。候选和活动配置均通过`caddy validate`后才reload；未触发回退。
- 精确Google URL直接GET **200，无跳转，53字节**，下载响应正文SHA-256为`b2275571f62a63b31cd61f80e7280d32ccc3cf9405dbc6e50c7b767b25ff563c`，与原件、私有和持久公开副本一致。
- 百度`/baidu_verify_codeva-E9XqaysW5D.html`公网GET仍200、32字节、SHA-256 `5e14adc56235e619a7cb56f78a25ec48f7645ac7ed6bcadffbe17d892391059b`，原私有副本一致。
- `https://www.simplelifesimplelove.net.cn/manual.html?check=google`仍301至不带www的相同路径与查询串；根域名首页200，健康接口返回`{"status":"ok"}`。
- `/srv`持久文件不在网站发布切换列表内；私有Google副本也保持存在。现有百度携带机制未改，无需修改部署脚本或依赖GitHub上传验证文件。
- 如需回退，恢复上述Caddy备份到`/etc/caddy/Caddyfile`，先validate再reload；原www全站跳转将恢复。两份Google文件可留作恢复资料，若要撤下只处理本次精确文件，不删除其他验证文件或目录。此次没有使用旧数据库回退。
- 下一步由用户本人在Search Console点击验证。本次直接200与哈希验收不代表Google已显示“验证成功”或已收录。

## 原件身份

- 唯一源文件：`C:\Users\15239\Downloads\googled07a0f99183c215e.html`。
- 字节数：`53`，UTF-8，无BOM，无结尾换行。
- SHA-256：`b2275571f62a63b31cd61f80e7280d32ccc3cf9405dbc6e50c7b767b25ff563c`。
- 内容严格为`google-site-verification: googled07a0f99183c215e.html`，符合预期；按数据核对，不执行其中任何内容。
- 精确验证URL：`https://www.simplelifesimplelove.net.cn/googled07a0f99183c215e.html`。
- 验证文件最终需公开可访问，不是登录凭据或秘密密钥；本轮不上传Downloads内其他文件，不把账号/token写Git。

## 公网与文档证据

只读HTTPS检查：指定www验证URL返回301至`https://simplelifesimplelove.net.cn/googled07a0f99183c215e.html`，最终404；www首页仍301到不带www主域名。

Google[官方验证说明](https://support.google.com/webmasters/answer/9008080?hl=en)要求原文件匿名可访问、名称和内容准确且持续保留。HTML文件用于URL-prefix属性，Domain属性须DNS验证。该官方页面的步骤部分写不跟随重定向，而故障排查部分又列出同域及www/协议跳转可支持；因此不依赖重定向成功的假设，推荐**精确www验证URL直接200返回原件**，规避文档表述差异和验证器行为风险。

用户当前选的是www URL-prefix。验证它不等于已验证不带www的URL-prefix，也不等于Google已收录。主站canonical继续保持不带www，不为验证擅自改主域名。若要监测主域名搜索表现，可由用户后续另加不带www属性，或另行授权DNS Domain属性；本次不扩展范围。

## 原有保留机制

当前源码`deploy/deploy-from-runner.sh`从root:700的`/etc/simple-life/site-verification/`复制**仅匹配`baidu_verify_codeva-*.html`**的root所有验证文件到新portal。它不会携带Google文件。仅上传当前portal会在后续整目录替换时丢失；仅把Google文件放进该私有目录也不会自动发布。

此前百度文件原件为32字节、SHA-256 `5e14adc56235e619a7cb56f78a25ec48f7645ac7ed6bcadffbe17d892391059b`。本次不能覆盖、删除、替换其私有副本或公网副本。

## 推荐：独立持久文件+精确Caddy路由，无网站代码改动

1. 获批后只读核对活动`/etc/caddy/Caddyfile`、Caddy运行用户、目标目录父级权限和当前百度验证文件名/字节/哈希。备份Caddy配置；若目标文件已存在，先核对并备份，不覆盖未知内容。
2. 原件可留一份root:600副本于`/etc/simple-life/site-verification/googled07a0f99183c215e.html`供恢复（不改变原有百度目录权限/内容）。
3. 公网持久副本：`/opt/simple-life/site-verification-public/googled07a0f99183c215e.html`，目录root:755，文件root:644，确保Caddy可读但不能改写。该目录在portal发布目录之外，当前自动部署的整目录切换不替换它；不依赖修改部署脚本。
4. **仅替换活动Caddy的www站点块**为下列等效规则。保留根域名、其他站点、安全设置和已有证书配置；先查看实际配置再合并，不直接用仓库中尚未包含www的旧Caddyfile覆盖服务器。

```caddyfile
www.simplelifesimplelove.net.cn {
    handle /googled07a0f99183c215e.html {
        root * /opt/simple-life/site-verification-public
        file_server
    }
    handle {
        redir https://simplelifesimplelove.net.cn{uri} permanent
    }
}
```

`handle`使精确文件路由与兜底跳转互斥；不能保留同层的无条件`redir`而期待它自动跳过验证文件。没有目录浏览入口，不公开整个私有验证目录。

5. 运行`caddy validate --config /etc/caddy/Caddyfile --adapter caddyfile`，通过后reload Caddy。无需重启Java/Nginx，无需修改支付、AI、管理员配置、下载包、站点名称或DNS，无需GitHub推送。当前Caddy由独立运维管理，GitHub网站工作流不管理它。
6. 无登录外部GET精确www验证URL：必须直接200（不靠`-L`掩盖跳转），正文53字节，SHA-256与原件一致。复核根域名首页200、www其他路径仍301且保留URI、百度验证原URL仍200且原哈希不变、健康接口正常。不要调用AI或付款。
7. 返回精确可点击验证URL，由用户本人在Search Console点击“验证”。验证成功后保留文件与精确路由，不能用临时响应代替持久原件。

## 回退

校验失败不reload；重载后若异常，恢复备份的活动Caddy配置，验证后reload，恢复原www跳转。只恢复/撤下本次Google精确路由及其新建副本；若目标原先已有文件则恢复旧文件，不删除其他验证文件或目录。百度副本、网站发布、数据库和业务环境均不改。

## 可请求的一次最小批准

“批准仅将上述53字节Google验证原件上传到阿里云的指定持久目录，备份并调整Caddy，让精确www验证URL直接200；其余www继续跳转，百度验证与业务配置保持不变；完成后核对字节/哈希及公网响应。失败按备份回退。不包含GitHub推送、管理员监控上线、DNS变更或Search Console代点击。”

若不批准Caddy精确例外，只能选用户改用不带www的属性后再按新精确地址部署，或另行批准部署脚本兼容Google；不能保证目前301链验证成功。本轮不更改脚本，避免与管理员监控开发混合发布。
