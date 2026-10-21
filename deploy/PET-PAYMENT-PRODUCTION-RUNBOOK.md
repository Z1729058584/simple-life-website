# 橘绒长毛猫 ¥10 真实支付联调

更新：2026-10-21。真实 ¥10 联调已完成：测试账号付款后订单为 `PAID`，仅授予 1 条橘绒长毛猫权益，网站显示“已拥有”。源码已部署到生产；联调结束后购买开关已恢复 `false`，商户参数仍保存在 root:600 环境文件。桌宠客户端的已购皮肤解锁尚待 v2.18.1 配对及安装验收。

服务器初次只读核对：已用本机 Workbench CLI 连接到北京区域的线上 ECS，API、网页和 Caddy 服务正常；`/etc/simple-life/api.env` 为 root 所有、权限 600。最初支付开关、账号白名单和所有支付宝商户参数均缺失。

后续预置：已备份环境文件至 `/etc/simple-life/api.env.pre-alipay-20261021153555`，写入关闭的支付开关、单账号白名单、生产网关和两个 HTTPS 回调地址。原始只读核对结果保留在上一段供审计。

商户参数随后预置：在两次额外的 root-only 备份后写入应用 ID、商户 PID、经应用公钥配对核验的 RSA 2048 PKCS#8 应用私钥，以及独立的支付宝公钥。私钥通过 Workbench 上传后的服务器临时副本已清理。环境文件保持 root:600；在真实联调开始前，支付开关保持 `false`。

实际付款时，商户自己的支付宝账号扫码出现 `AE150003030`。用户改用另一买家账号完成付款；生产收银台金额和收款方正确，网站订单与权益到账。支付开关关闭后的配置备份为 `/etc/simple-life/api.env.post-payment-20261021164659`。以上预置段落记录的是当时的步骤，当前状态以文首与 [PET-RELEASE-TRACKER.md](PET-RELEASE-TRACKER.md) 为准。

## 发布前必须完成

1. 将 `AlipayGateway` 的付款请求签名修复、商户密钥格式校验和对应回归测试部署到线上。旧代码生成的请求签名漏掉 `sign_type`，不能作为真实付款候选；新代码在私钥或支付宝公钥无效时保持购买关闭。
2. 确认支付宝应用已审核上线，并使用 **RSA2 公钥模式**。当前服务端只支持公钥模式和 PKCS#8 应用私钥；证书模式需要另行实现。核对上传到支付宝的应用公钥与服务器应用私钥配对；从支付宝开放平台获取的是“支付宝公钥”，不能误填应用公钥。
3. 在 root-only 的 `/etc/simple-life/api.env` 中安全配置 `ALIPAY_APP_ID`、`ALIPAY_MERCHANT_PRIVATE_KEY`、`ALIPAY_PUBLIC_KEY`、`ALIPAY_SELLER_ID`，以及以下非秘密值：

   ```text
   ALIPAY_NOTIFY_URL=https://simplelifesimplelove.net.cn/api/commerce/alipay/notify
   ALIPAY_RETURN_URL=https://simplelifesimplelove.net.cn/home.html
   ALIPAY_GATEWAY_URL=https://openapi.alipay.com/gateway.do
   ```

   私钥和公钥应为单行 Base64，不含 PEM 头尾也可；不要在聊天、Git、构建产物、浏览器代码或命令行输出中传递私钥。先备份环境文件并保持 `APP_COMMERCE_ENABLED=false`。恢复原文件即为配置回退。
4. 购买范围由 `APP_COMMERCE_ALLOWED_EMAIL` 控制，默认空值时即使 `APP_COMMERCE_ENABLED=true` 也不开通任何账号；填入本次测试账号的邮箱，只让该账号看到购买入口。`*` 才表示全站开放，不得用于这次单账号联调。该限制已在本地实现和测试，尚未部署。AI 加购还受平台 AI 服务状态限制。
5. 在收款前确认桌宠客户端能以该账号的服务端权益解锁皮肤，并完成安装及升级验收。当前公网仍提供 v2.12.15，v2.18.1 仅为未签名联合验收候选；不能把用户支付成功当作客户端交付成功。
6. 准备付款后核账、退款、重复付款和异步通知未到达时的处理方式，并确认数据库备份。浏览器同步返回不能作为发货依据；以签名通过的异步通知或支付宝查询结果为准。

`deploy/check-public-readiness.sh` 是首次免费公开版检查脚本，刻意拒绝 `APP_COMMERCE_ENABLED=true`。真实支付联调应按本手册单独验收；不能为了让旧检查脚本通过而在测试中反复打开或关闭支付开关。

## 真实 ¥10 联调顺序

1. 发布签名修复和限定测试账号的购买入口，检查线上 HTTPS、健康接口、登录与免费领取状态。确认未签名通知返回 `failure`，没有订单或权益变化。
2. 只在服务器商户参数、收款账号、应用权限、回调 URL 和账号白名单均通过核对后，开启购买；登录测试账号确认 `paymentAvailable=true`，其他账号仍不可购买。
3. 用户亲自点击“支付宝 ¥10 购买”，在支付宝核对商品、商户和金额并付款。协调会话不输入支付密码、不点击最终付款。
4. 付款后查询该账号订单：`PAID`、金额 1000 分、皮肤 `skinOwned=true`；配对且授予 `entitlements` 的桌宠应返回 `orangeLonghairOwned=true`。刷新、重复回调不能二次授予。
5. 若支付宝已扣款但订单仍 `PENDING` 或权益未到账，立即关闭新订单入口，保留订单号和支付宝交易号，通过商户后台核账并执行既定补单或退款流程；不要直接改生产购买记录。

## 已完成的隔离验证

- 33 项后端测试通过，包含付款请求签名、无效商户密钥拒绝、单账号购买限制、金额与商户匹配、回调验签和重复通知。
- 本地 HTTP 回调模拟通过：错误金额不授权，正确金额置 `PAID` 并授予皮肤，重复通知幂等。该模拟未连接真实支付宝网关。

支付宝官方说明：电脑网站支付需要应用配置和审核；成功交易以异步通知或查询为准，且必须核对 `app_id`、订单号、金额并验签。[电脑网站支付接入说明](https://developer.alibaba.com/docs/doc.htm?articleId=105899&docType=1&treeId=193)
