# 2.19.28正式发布提交准备：本地验收完成

2026-11-19。本轮由13b157db4f86b6aab7537af4bc06748ed0c05c7d草稿形成正式用户文案与固定双通道数据，仍未推送/上传/切main/部署。productionUsable=false，本机覆盖与启动验收已复核，不生成生产approved。用户上线意向不代替具体提交的GitHub与阿里云分别确认。

## 精确审阅位置

独立工作树E:/work-zht/simple-life-website/.local-downloads/pet-release-2-19-28；目标私密审阅分支codex/pet-release-2-19-28-local。基线c5bb6799b3c09e471f48e04d5d5b16dec411ed23，11月19日上轮已只读回读远端main相同、仓库private=true；本轮不再次连远端或服务器，执行前重新核并发漂移。原主cwd密码/SMTP及积分分支不在本次范围。

仅四文件：portal/index.html、portal/claim.html、本文、pet-release-2.19.28.candidate-draft.json。旧NOT_ACCEPTED文案与证据在77d3c48/13b157d历史提交保留，本轮页面改为用户可读正式文案，删除候选提示及内部状态meta。页面形成可发布内容不等于已公开或整体已获批准。

## 新验收证据与边界

协调已核28原目录真实安装及正式启动，并转述用户针对名字/皮肤/旧记录回复“正常”。网站只读抽取机器布尔值，未读取或输出真实账号、名字、皮肤配置、聊天内容/进度。

权威目录E:/work-zht/createShortVideo/xiaoqiang-walk-validation/delivery/2.19.28/formal-upgrade：install-receipt.json原machineVerified=false保留；install-normalized-audit-receipt.json的normalizedReadOnlyAuditPassed=true；formal-start-normalized-receipt.json的machineNormalExit=true、originalInstallReceiptRemainsFailed=true、privateDiffReviewPending=true。机器humanAcceptancePending仍true属于记录时态，用户“正常”由协调在后续单独确认，不能悄改旧收据。最终复核见桌宠同目录 FORMAL-STARTUP-RESULT.md。退出码为 0，启动只产生设置、成长记录和日志的常规变化，无文件删除，聊天和计划数据未变。

28离线host曾stdout101/host0，但严格边界因额外conhost而launcher1/forced，不能写整轮101全通过；27的83/UI/Wizard不转移。实际覆盖/启动的通过范围与剩余风险由协调按新证据判断。Windows重启、多屏/DPI、真实支付扩测等没有因此自动通过。

## 双通道固定包（本轮再复算）

包权威目录E:/work-zht/createShortVideo/xiaoqiang-walk-validation/outputs/2.19.28；交付索引delivery/2.19.28/INDEX.md，源码为独立R2快照，网站不构建/重打包。

|用途|文件|字节|SHA256|
|---|---|---:|---|
|桌宠更新|XiaoQiangPet-Setup-2.19.28.exe|182497102|ef804d0f48f0f82a4c548824ded5e714261f26f8224e3cdd46a9027277b35e40|
|官网登录领取|XiaoQiangPet-Setup-2.19.28.zip|182025990|72c2a40d348378807bcbe0e08c2f8a087e6086600e0f1353575c5048665de0eb|
|仅私密源码|XiaoQiangPet-Source-2.19.28.zip|135042525|31e9d43b978f8218743a2b2a3397cfd8f6840decba4ae599bcd57122c5283b3b|

ZIP含EXE与INSTALL-NOTES-2.19.28.txt，完整内层EXE hash与外层相同。先前实际Authenticode=NotSigned，包hash本轮不变；不宣称签名。官网显示ZIP173.6MiB；客户端仍发EXE，不改为ZIP。三包均不进网站Git，Source ZIP不公开。

## 最终用户说明

2.19.28：修复退出后皮肤选择无法保留的问题，精简部分操作入口，支持选择安装目录。清理旧数据默认不勾选，覆盖更新保留数据。保留本地小电视。安装包未签名。

冻结范围：27皮肤持久化/五入口隐藏/目录选择及.NET10.0.15运行时最小迁移，在线小电视/MCP/积分/未验新狗动作不进入；不把runtime术语塞给普通用户。检测/自启首次确认与旧OFF说明保留。三工具/语音脚本、ICP备案/公安、支付AI和账户后端均无改动；独立媒体路由无改动。

## 提交与最终分别批准的作用

本轮完整网站提交SHA由交付结论及外置最终计划JSON固定；candidate-draft.json保留WEBSITE_REVISION=null，防止同提交自绑定哈希循环，不是guard消费文件。外置计划E:/work-zht/simple-life-website/.local-downloads/pet-release-2.19.28-final-plan.json将绑定本轮完整SHA且status=LOCAL_ACCEPTANCE_COMPLETE_AWAITING_PUBLICATION；仍为JSON计划，不是key=value approved。

1. 审阅push：精确本轮网站SHA -> 私密仓库Z1729058584/simple-life-website的codex/pet-release-2-19-28-local，不改main不部署；此刻不执行。
2. 最终main push：待桌宠最终结论与协调复审，用户批准精确网站SHA及另行批准同SHA阿里云部署后，检查当时main仍为预期基线再受保护快进。main会自动部署，不能先推后问。
3. 阿里云范围：仅上传以上28 EXE/ZIP到私有暂存，服务器完整hash/大小/权限核对；保留24两包，备份当前应用、PET配置及current；生成绑定最终SHA的root600 approved，经既有guard/事务切官网ZIP与客户端EXE。没有Caddy、DNS、支付AI、积分、用户库迁移或源码公开。
4. 发布后验实际run终态、Backup、REVISION、健康、两通道实值/权限、公开页、工具/备案/百度及独立媒体。下载验证不冒用真实用户或支付，不重复安装。

现在不因“准备提交”执行任何上述动作。若私密最终审查改变包或文案，重新复算/固定新提交及计划，不能复用旧批准。

## 24回退范围

既有实证24 EXE186961790字节/SHA49fbca3d895613c08879482b73f26b4cbf93211aea7cf79133d46df2bfb438c9；ZIP186963676字节/SHA342f15255bd2e9d0a2f75440edb18aa563d5269fe86e89de5f08d709a6f09dfa，路径为/opt/simple-life/downloads/对应24文件名。旧current SHA826517ae24759b245288c063036e3a5005c6891d770f60639f5639820c7770da，历史绑定7f641f7。今天未连服务器，不保证实时仍存在，执行前核验。

部署失败走既有事务恢复旧程序/api.env/current；不倒退用户数据库或自动降级已装28。主动恢复发放24需从届时最新main制作新回退网站SHA+24双通道manifest，保留工具/备案/媒体，另经具体审核确认；24旧runtime是应急历史资源，非长期公开旧runtime例外。不能强推历史SHA或不改SHA直接套旧manifest。

## 本轮验证

完整三包/ZIP内EXE hash复算相同、网页元数据匹配、claim.js语法和git diff --check；没有重跑桌宠、安装器或任何真实用户动作，没有生产approved/推送/上传。旧审阅稿的NOT_ACCEPTED状态已被“准备正式用户文案、本地验收完成”取代，旧失败历史未擦除。
