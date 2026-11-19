# 2.19.28网站最小发布候选：NOT_ACCEPTED

截至2026-11-19仅本地准备，未推GitHub、未改main、未联系阿里云、未运行客户端/宿主/安装器、未签名/重打包/安装。不要以本页/本地网页代替实际公开版本；线上最近记录仍24。

## 精确审阅位置与基线

本地工作树E:/work-zht/simple-life-website/.local-downloads/pet-release-2-19-28；分支codex/pet-release-2-19-28-local。基于最近实际线上验收的c5bb6799b3c09e471f48e04d5d5b16dec411ed23；本机origin/main缓存也为该值。本轮按本地准备范围未访问远端或服务器，不能称已于今天确认实时main/线上无漂移。发布前须另按授权重新核对；如漂移，以新main独立继承，不覆盖新增变更。

仅四文件：portal/index.html、portal/claim.html、本说明及pet-release-2.19.28.candidate-draft.json。保留三工具/语音脚本、ICP备案/公安、账号下载逻辑、支付AI配置及后端；积分6c1ffd8、密码SMTP均未带入。没有修改部署脚本或Caddy媒体路由。

## 固定桌宠输入与本次实证

权威包目录E:/work-zht/createShortVideo/xiaoqiang-walk-validation/outputs/2.19.28；固定交付索引E:/work-zht/createShortVideo/xiaoqiang-walk-validation/delivery/2.19.28/INDEX.md，源码R2目录由桌宠维护，网站只读。

|用途|文件|字节|本次重算SHA256|
|---|---|---:|---|
|客户端更新|XiaoQiangPet-Setup-2.19.28.exe|182497102|ef804d0f48f0f82a4c548824ded5e714261f26f8224e3cdd46a9027277b35e40|
|官网领取|XiaoQiangPet-Setup-2.19.28.zip|182025990|72c2a40d348378807bcbe0e08c2f8a087e6086600e0f1353575c5048665de0eb|
|仅私密源码|XiaoQiangPet-Source-2.19.28.zip|135042525|31e9d43b978f8218743a2b2a3397cfd8f6840decba4ae599bcd57122c5283b3b|

实际Authenticode=NotSigned。ZIP仅两项XiaoQiangPet-Setup-2.19.28.exe、INSTALL-NOTES-2.19.28.txt；流式读取完整内层EXE hash与外部EXE相同。官网173.6MiB为ZIP尺寸，绝不填EXE大小/hash。没有将包/源码/用户资料收入网站Git。

## 本地文案及不消费的草稿

候选文案明确NOT_ACCEPTED、未验收未发布：内置.NET10.0.15；皮肤选择保存修复、五入口隐藏、安装目录可选；清理旧数据默认不勾选，覆盖更新保留；原本地小电视无在线片单；未签名。没有把27的83/UI/Wizard通过写为28通过，也没有宣称.NET迁移已运行验证。五入口/MCP/新狗素材/积分的冻结范围以桌宠交付索引为准。

candidate-draft.json是带status的JSON审阅数据，不是guard使用的key=value approved；WEBSITE_REVISION为null，不能用于部署。没有生成生产approved或写任何服务器路径。验收通过后需清理NOT_ACCEPTED措辞、固定最终网页提交、把两通道哈希与最终SHA重新绑定，经协调审阅及用户分别推送/部署确认后才生成生产manifest；现在的候选提交不能跳过此步骤直接切main。

## 回退24及后续步骤

回退输入取最近线上实证：24 EXE186961790字节/49fbca3d895613c08879482b73f26b4cbf93211aea7cf79133d46df2bfb438c9；24 ZIP186963676字节/342f15255bd2e9d0a2f75440edb18aa563d5269fe86e89de5f08d709a6f09dfa，位于/opt/simple-life/downloads/对应24文件名。记录current manifest SHA826517ae24759b245288c063036e3a5005c6891d770f60639f5639820c7770da；本轮不访问服务器，不保证实时状态或包仍在，执行前重新校验。

若上线后需恢复发放24，应在届时最新网站基线上形成新回退提交并保留工具/备案/媒体，绑定新回退SHA的24双包manifest走既有guard及事务；不能直接force回历史提交或消费旧current。服务器事务回退恢复程序/api.env/current，用户库不倒退；不自动降级已安装28。24是已知旧runtime历史资源，不等于协调允许长期公开旧runtime例外，回退动作仍需具体评审。

现阶段剩余：28匹配host、必要UI/向导与最终一次覆盖安装验收，依赖/runtime实值及清理/目录/数据保留回执，协调复审，用户分别授权GitHub推送/阿里云部署。网站批准后复用pet-release-guard.sh及deploy-from-runner.sh，不改root通用脚本；上线验实际run/Backup/REVISION/健康/双通道hash，回归工具备案百度和独立媒体。

本轮验证限静态元数据、完整包hash、ZIP内部EXE、签名和受影响脚本语法/diff；没有运行guard stage或事务selftest来伪装运行验收。工具听音未验边界不变。
