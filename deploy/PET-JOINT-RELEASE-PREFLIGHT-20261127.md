# 联合新版发布前置检查（版本和成品待确认）

后续：正式版本已确认2.19.31，双包本地静态接收见PET-RELEASE-2.19.31-LOCAL-REVIEW-20261127.md。下文保留接收前检查记录，不代表上线授权。

2026-11-27，仅本地准备，不是生产 approved 或发布许可。预计 2.19.31，需桌宠会话确认最终版本和成品后再制作网站版本提交。此前暂停的 2.19.30 本地播放专版及其双包哈希完全不复用。

## 本轮只读核验

- 私密仓库 Z1729058584/simple-life-website，private=true。远端 main 与服务器 /opt/simple-life/REVISION 均为 2b3d63d9e816700df987226929f840b3c2adc50e。
- main 最近15条 Actions 均 completed，最新 run 45131129056 success（2b3d63d）；未见这些记录中的进行中发布。服务器无 /etc/simple-life/pet-release.approved。此为检查时快照，执行前必须重新检查竞态。
- simple-life-api、simple-life-web、caddy 均 active；私有 health status=ok。可用磁盘约16G。
- current root:600，SHA256=04d3c2eca01af21417ce11e84dfe6c5b3081890b500d2b52558f7f43b6d642f0；其历史 WEBSITE_REVISION=6386eb9857af7ef4082e9162e4a7ae4595b3f13a 正常，后续普通网站发布没有改变桌宠版本。
- 已部署 guard SHA256=ac33bb474898b755ffee633aa186a97d88d363a9a5c73ae9001c0913905351d0，与当前网站源码一致；部署入口 SHA256=f14677787d321fed9674edc821a73775bf24bc51d0285b12f720a4366376e783。

现有双通道完整 guard verify 成功，包含两包完整哈希、大小、api.env 和网页元数据：

|渠道|当前 /opt/simple-life/downloads/ 文件|字节|SHA256|
|---|---|---:|---|
|客户端更新 EXE|XiaoQiangPet-Setup-2.19.28.exe|182497102|ef804d0f48f0f82a4c548824ded5e714261f26f8224e3cdd46a9027277b35e40|
|网站领取 ZIP|XiaoQiangPet-Setup-2.19.28.zip|182025990|72c2a40d348378807bcbe0e08c2f8a087e6086600e0f1353575c5048665de0eb|

官网 claim.html 公开版本/ZIP名/字节/哈希均相符。无凭据的 desktop/release 与 desktop/release-ticket 为403，pets/download-ticket 为401，裸 EXE 下载路径为404。本轮没有使用真实账号/设备令牌，不把上述访问边界验证等同实际认证下载。

## 最小候选范围

独立工作树 E:/work-zht/simple-life-website/.local-downloads/pet-joint-release-20261127，分支 codex/pet-joint-release-20261127，从生产2b3d63d干净建立。网站主工作树的密码/SMTP、积分，以及独立工具后续改动均不混入。当前仅加入本文，不修改页面版本、不提交版本候选。

协调给出的联合功能范围：小电视新样式及三条已许可视频；成年雪纳瑞握手、摇尾、趴下；成年杜宾与蓝白码字、搬砖。公告须与最终包实际范围/验收一致，不从预计功能推定通过，不沿用旧“仅本地播放”的公告。

收到最终成品后：

1. 确认版本、源码提交/交付来源、EXE/ZIP绝对路径、完整大小/哈希和签名实况，独立复算；检查ZIP完整性及内层唯一EXE与独立EXE同哈希。所有安装包和源码包不进网站Git，源码不公开。
2. 接收协调确认的联合验收和旧28/已实装29等升级证据，不由网站重做桌宠实现或擅自运行安装器。版本变化或包重构后重新固定哈希。
3. 页面仅修改 portal/index.html、portal/claim.html 必需版本/ZIP元数据和准确说明，另附审阅记录及不可消费JSON。WEBSITE_REVISION先为null，完整网站SHA在提交后外置绑定，不在提交内自引用。
4. 跑页面元数据断言、claim.js语法、git diff --check，以及现有guard单/双渠道与部署事务自测；不将11月25日测试冒作新成品验收。

## 获得具体双项授权后的同步切换

当前没有本次具体GitHub推送及阿里云分别批准，不上传、不推送、不部署。将来固定候选后，先重新核对main/服务器基线、无并发清单及Actions、完整旧包与保护脚本。审阅分支回读后，main快进会自动部署，不能先推main再补部署确认。

双渠道共用 PET_RELEASE_VERSION：网站 POST /api/pets/download-ticket 发website ZIP；设备 GET /api/desktop/release 与 POST /api/desktop/release-ticket 发desktop EXE，二者实际下载均走 /api/pets/download?ticket=… 。legacy entitlements scope仍兼容查更新，不能新增不必要重新配对条件。

授权后只上传固定EXE/ZIP到私有暂存，服务器重新完整复算并确保root持有、服务用户可读不可写。保留28两包。root600 approved 必须绑定最终网站完整SHA，包含同一新版本、准确notes、EXE与ZIP全部文件名/字节/hash/绝对下载路径，不使用缺省website回退到EXE。先验证旧current，既有guard stage形成api.env.next并备份旧env/current，部署事务重启API、最终verify后消费approved。只上传或只改页不会让后端最新版同步切换。

完成后记录Actions终态/run/job、备份路径、REVISION/current哈希、服务健康、完整双包校验、公开页元数据；通过适当测试设备/账号核验新版release和两渠道真实票据，不输出token、不借用真实用户内容。旧票据绑定旧hash会失效，须重新申请。已许可媒体不重复上传，核验现有媒体路由与视频播放范围，网站其它功能保持本次基线。

## 回退

发布事务失败由既有脚本恢复旧应用/api.env/current并重启；据实际日志及健康确定恢复结果。不能恢复用户数据库旧快照覆盖新数据，不能把恢复下载称作客户端已自动降级。

主动恢复发放28需从届时main做新的最小回退提交和绑定新SHA的28双通道清单，重新审查并取得所需授权；旧28双包已在本轮完整验证，执行前再核验。保留新旧包和备份，不退回更旧24、不强推历史网站SHA覆盖已上线独立功能。

本轮只读生产检查和本地准备完成；等待确切产物、版本、精确候选及授权。
