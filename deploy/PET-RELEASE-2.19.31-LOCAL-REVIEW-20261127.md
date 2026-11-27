# 2.19.31 联合新版：本地候选审阅

2026-11-27。基线2b3d63d9e816700df987226929f840b3c2adc50e，独立分支codex/pet-joint-release-20261127。仅首页和领取页必要版本/ZIP元数据/公告，加本轮预检、本文与不可消费JSON；不改后端、guard、部署入口、网站其它功能，不混密码/SMTP或积分。没有外部变更。

## 公告范围与验收边界

小电视新样式及三条已获许可的视频；成年雪纳瑞握手、摇尾、趴下；成年杜宾与蓝白码字、搬砖。除此不扩展功能承诺。协调已确认R3用户功能实测通过，但正式2.19.31成品仅静态审核、未签名、未覆盖安装。R3实测不等于正式包安装/升级通过。本网站任务未运行安装器、未读取真实账号或设备令牌。此前已废弃30哈希不复用。

## 固定双包

权威路径 E:/work-zht/createShortVideo/xiaoqiang-walk-validation/delivery/production-2.19.31-20261127-r1/source/outputs。网站独立完整复算：

|用途|文件|字节|SHA256|
|---|---|---:|---|
|客户端更新|XiaoQiangPet-Setup-2.19.31.exe|185498006|4dcf8f837632cbdc62126d5d0ec4a7ad924bdd8573ed434c58733cc89da92e1f|
|官网登录领取|XiaoQiangPet-Setup-2.19.31.zip|185027545|6cd0623fe2705e90bd9d0ebccf8d5285aed40959736c27fc2951464bdecd0d11|

ZIP完整性testzip通过，唯一条目是同名EXE，内层完整哈希与独立EXE一致。Authenticode实测NotSigned。官网ZIP四舍五入176.5MiB，文件名/字节/哈希同步，客户端通道保留EXE。安装包、源码包和视频不进网站Git，不重打包或重传视频。

## 清单与未来执行

pet-release-2.19.31.review.json 是本地JSON审阅件，productionUsable=false，WEBSITE_REVISION=null；guard仅消费key=value格式，不能把此文件当作approved。网站精确提交在交付中固定，外置最终计划绑定，避免提交自引用SHA。GitHub与阿里云需要分别确认本次具体候选，main push会自动部署；不得沿用2b或废弃30批准。

获双项确认后再只读检查main/服务器版本、活动Actions/approved、双包旧资源/空间/guard；如基线漂移先重审。固定新EXE/ZIP私有暂存并服务端完整复算、root持有且服务用户可读不可写。以精确网站SHA、同一31版本、双包所有字段和准确notes生成root600 approved，走已部署guard/事务，同步切网页、api.env并重启API。无approved时不应硬改页面导致当前guard不一致。只上传文件不会改变API最新版。

发布后等待Actions终态，记录run/job/备份/REVISION/current SHA、健康、双通道完整哈希和网站meta。适当测试设备核对release=31和EXE、网站账号领取ZIP；旧票据因hash变更可能需重新申请。认证下载、正式安装及更新结果不能从无凭据403/401推定通过。

## 回退审查

11/27只读完整guard verify已核旧28两包，见本轮预检。旧EXE182497102字节、SHA ef804d0f48f0f82a4c548824ded5e714261f26f8224e3cdd46a9027277b35e40；ZIP182025990字节、SHA72c2a40d348378807bcbe0e08c2f8a087e6086600e0f1353575c5048665de0eb。均位于/opt/simple-life/downloads/对应28文件名。current SHA04d3c2eca01af21417ce11e84dfe6c5b3081890b500d2b52558f7f43b6d642f0，root600。

保留旧28双包与事务备份。部署失败既有脚本恢复旧应用/env/current；主动恢复发放28需最新网站基线上的新提交与新SHA清单及对应授权，不强推旧网站版本，不恢复旧用户DB覆盖新数据，不自动降级已装31客户端。恢复不完整须报告服务停止，不能写成功回退。本轮无生产回退演练。

## 最小验证

实际包完整SHA/大小、ZIP完整性/内层一致和签名状态已核；HTMLParser页面元数据与JSON、限定公告、大小换算及非消费状态逐项断言通过。claim.js未改动，node --check通过；git diff --check通过。

本轮现有pet-release-guard-selftest.sh单/双包测试通过；deploy-release-transaction-selftest.sh退出0，ordinary、approved-release、approved-dual-release、环境切换/双包环境切换/清单切换后失败回退断言通过，failed-environment-restore确认恢复不完整时服务保持停止。以上均本地合成fixture，不是生产发布或正式成品覆盖安装。
