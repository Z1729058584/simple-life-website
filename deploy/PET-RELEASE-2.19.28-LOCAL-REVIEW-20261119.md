# 2.19.28网站最小发布候选：NOT_ACCEPTED

截至2026-11-19仅发布就绪准备，允许的GitHub只读核查已完成，未推GitHub、未改main、未联系阿里云、未运行客户端/宿主/安装器、未签名/重打包/安装。不要以本页/本地网页代替实际公开版本；线上最近记录仍24。用户“继续跟进，上线”是本轮推进意向，不替代具体候选验收和最终分别推送/部署确认。

## 精确审阅位置与基线

本地工作树E:/work-zht/simple-life-website/.local-downloads/pet-release-2-19-28；分支codex/pet-release-2-19-28-local。基于最近实际线上验收的c5bb6799b3c09e471f48e04d5d5b16dec411ed23。11月19日经授权git ls-remote只读回读远端main精确为该SHA，未漂移；远端28审阅分支尚不存在，GitHub API再次确认私密仓库Z1729058584/simple-life-website private=true。没有fetch/改本地main，没有查询服务器，远端代码状态不等于本次复验线上REVISION。执行前仍须重新核对并发漂移；如漂移，以新main独立继承，不覆盖新增变更。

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

用户可见候选文案保留“本地待验收、未发布”，不展示NOT_ACCEPTED、runtime/实现术语；说明皮肤选择保存修复、精简部分操作入口、安装目录可选、清理旧数据默认不勾选、覆盖更新保留、本地小电视无在线片单和未签名。NOT_ACCEPTED单独保留在两页pet-release-status meta和JSON顶层。技术复审身份为内置.NET10.0.15，五入口/MCP/新狗素材/积分的冻结范围以桌宠交付索引为准。没有把27的83/UI/Wizard通过写为28通过，也没有宣称.NET迁移已运行验证。

candidate-draft.json是带status的JSON审阅数据，不是guard使用的key=value approved；WEBSITE_REVISION为null、productionUsable=false，不能用于部署。releaseNotesAreDraftOnly=true：PET_RELEASE_NOTES仅为未来审核的用户文案草稿，无runtime或内部审批词；它没有被写成生产配置或发布API返回。没有生成生产approved或写任何服务器路径。验收确认后才可把status转为accepted并移除用户可见“本地待验收”字样、固定新的最终网页提交，把两通道哈希与最终SHA重新绑定，经协调审阅及用户分别推送/部署确认后才生成生产manifest；本次NOT_ACCEPTED提交不能直接切main。

## 风险和验收门槛（保持未通过）

28匹配host预期101项，协调已审且正请求用户运行确认；网站没有执行或收到通过收据。真实覆盖安装仍待完成。必须收齐28自己的host结果、必要交互/向导和最终一次保留数据覆盖安装回执，特别是.NET迁移后启动/退出、皮肤持久化、目录/注册信息、旧资料及游戏存档不倒退。27通过不转移；源码相同也不替代新runtime验收。

未签名意味着Windows可能提示SmartScreen，不能将runtime受支持写成签名可信或保证所有机器兼容。清理默认不勾选和更新保留数据不能因发布文案改变。在线小电视、MCP、积分、新素材不随本版上线。24只是已留存历史退路，其旧runtime风险未获长期公开例外；回退必须具体评审。工具真听音与真实付费账号/重启等未测边界如未新增证据应准确保留，不宣传为全场景已验收。

## 最终分别确认的具体动作（目前均未执行）

|动作|固定对象和作用|批准前必须满足|
|---|---|---|
|仅推审阅分支|私密仓库codex/pet-release-2-19-28-local，本轮精确本地HEAD由交付结论给出；只保存四文件草稿，不触发main流水线|用户明确允许该具体SHA的审阅push；不自动延伸为部署|
|最终GitHub发布提交|验收确认后新形成的accepted四文件最终SHA，从当时main快进；这个SHA将绑定双包，需与当前NOT_ACCEPTED草稿区别|先形成具体可审提交及差异、协调复审、用户批准该SHA推main|
|阿里云自动部署/双包切换|最终accepted SHA+本表EXE182497102/ef804d…35e40和ZIP182025990/72c2a4…5de0eb完整值；先上传私有暂存完整复算，经现成guard/事务切官网ZIP和客户端EXE，保留24|最终安装等验收通过；用户另行批准该部署，才可上传、生成root600 approved和触发main；不提前动作|
|失败/主动回退|部署失败复用既有事务恢复旧程序/配置；主动回退发放24须另有新网站回退SHA+24实值manifest|不恢复旧用户库或自动降级客户端，不把一般部署批准视为任何后续主动回退已批准；失败自动事务恢复属于部署具体方案|

main push会自动触发部署，所以两项最终确认都必须在实际push main之前齐备；不能先推main再询问部署。现阶段不向用户重复索其他工具上线的批准，也不重复部署c5bb679。未验收不先索取最终发布批准。

## 回退24及后续步骤

回退输入取最近线上实证：24 EXE186961790字节/49fbca3d895613c08879482b73f26b4cbf93211aea7cf79133d46df2bfb438c9；24 ZIP186963676字节/342f15255bd2e9d0a2f75440edb18aa563d5269fe86e89de5f08d709a6f09dfa，位于/opt/simple-life/downloads/对应24文件名。记录current manifest SHA826517ae24759b245288c063036e3a5005c6891d770f60639f5639820c7770da；本轮不访问服务器，不保证实时状态或包仍在，执行前重新校验。

若上线后需恢复发放24，应在届时最新网站基线上形成新回退提交并保留工具/备案/媒体，绑定新回退SHA的24双包manifest走既有guard及事务；不能直接force回历史提交或消费旧current。服务器事务回退恢复程序/api.env/current，用户库不倒退；不自动降级已安装28。24是已知旧runtime历史资源，不等于协调允许长期公开旧runtime例外，回退动作仍需具体评审。

现阶段剩余：28匹配host、必要UI/向导与最终一次覆盖安装验收，依赖/runtime实值及清理/目录/数据保留回执，协调复审，用户分别授权GitHub推送/阿里云部署。网站批准后复用pet-release-guard.sh及deploy-from-runner.sh，不改root通用脚本；上线验实际run/Backup/REVISION/健康/双通道hash，回归工具备案百度和独立媒体。

本轮验证限静态元数据、完整包hash、ZIP内部EXE、签名和受影响脚本语法/diff；没有运行guard stage或事务selftest来伪装运行验收。工具听音未验边界不变。
