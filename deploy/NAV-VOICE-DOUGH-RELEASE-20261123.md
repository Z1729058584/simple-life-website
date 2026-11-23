# 导航/提示音/面团固定发布候选（仅本地待分别批准）

分支codex/nav-voice-dough，独立工作树E:/work-zht/simple-life-website/.local-downloads/nav-voice-dough。基于现有官网发布e30cc4be4208098d01531c9a5aea0f64cba2ca0f（本机origin/main同值，本轮仅本地、不查实时远端/服务器）。固定运行代码34eaabf455f3fc0a729324370afd19d6b658f691；其后3002751及本轮仅证据/文档变化，功能无变。最终完整发布SHA在本轮交付结论中固定；diff e30cc4b..该SHA为全部范围。

## 审阅证据和范围

- 导航六页×320/390/1280共18组真实浏览器键盘、菜单边界及命中通过。
- 两个呼吸工具真实点击触发同源WAV播放状态和时间进度、初始不发声、关闭停止、重开恢复通过；没有人耳听音结论。
- 桌面面团抓拉后松手保形，宽304→约405，reset立即及后续帧304，通过。
- 协调在3002751、390×844浏览器触屏模拟，用CDP调度两触点并核两个trusted touch pointerdown和各自pointerup；轮廓257.4→松手347.25→重置257.4，通过。非实体手机手感，不泛化为全部设备性能。
- 网站31项自动检查及脚本语法/diff通过，来源与归一化音频完整hash在testing/results/nav-voice-dough-audio-20261123.json；协调实证在testing/results/nav-voice-dough-coordinator-20261123.json。未修改或隐藏旧失败记录。

发布内容仅主导航四入口/更多卡片、固定同源提示音与即时开关、软面团抓拉保形及同步重置。功能代码自34eaabf后未变，最终无需为文档归档重复已有运行矩阵。物理听音与实体手机体验作为已知未核边界，不新增无必要的人工发布门槛。

## 两项具体批准及执行次序

现在不推送/部署，不使用上版e30的批准。协调审此固定候选后，需用户分别确认：

1. GitHub：将精确最终SHA推到私密Z1729058584/simple-life-website的codex/nav-voice-dough审阅分支，回读确认。此分支本身不部署。
2. 阿里云：同一精确SHA在确认当时main仍e30cc4b、无并发发布后受保护快进main，触发现有普通网站流水线。因为main push会自动部署，两项批准都须在main push前齐备。若基线漂移先复审继承差异，不强覆盖。

不发布桌宠、不上传或改28 EXE/ZIP，不生成新客户端approved/current；不改后端API、支付AI、积分、密码/SMTP、数据库结构、Caddy/DNS或独立媒体。仅新两段WAV作为网站静态资源随portal上线，无外部TTS/用户文本上送。网站默认启用但用户开始后才播，手动关闭保持本页有效。

## 普通网站部署和核验

复用既有Actions、deploy-from-runner.sh与现有guard，无新root脚本。获批后先核当前REVISION、无占用发布锁/待消费pet-release.approved、health、桌宠28双通道/current未漂移，再审阅push及main。现成事务将生成旧e30应用备份与数据快照，备份精确路径/实际Run需执行后记录，不能预填已发生。

发布后等待实际Run终态，核服务器REVISION为最终SHA、服务active/health；公网六页/nav CSS及两工具脚本逐字节匹配固定Git，工具入口只一处，WAV两文件完整hash/长度/MIME及可加载（保持media-src self/connect-src none）；回归面团/备案/百度/独立媒体。桌宠仍2.19.28：EXE182497102字节/ef804d0f48f0f82a4c548824ded5e714261f26f8224e3cdd46a9027277b35e40，ZIP182025990字节/72c2a40d348378807bcbe0e08c2f8a087e6086600e0f1353575c5048665de0eb；current SHA仍04d3c2eca01af21417ce11e84dfe6c5b3081890b500d2b52558f7f43b6d642f0，原绑定6386eb9，普通verify用revision=-，不误判需改新manifest。

## 回退范围

部署失败由现有事务恢复旧应用/配置，不恢复旧用户数据库、不降级桌宠。若部署成功后需主动恢复e30功能，应从届时最新main形成新的回退网站提交，仅恢复本次portal变更（含音频引用与CSP配套），保留其他后续改动，另行具体审阅/批准；不force main回历史，不直接套用早期桌宠24回退方案。新WAV不涉及私密资料，回退时由portal版本一致管理，不改服务端媒体持久目录。

本轮只文档/证据归档和本地固定提交；没有远端或服务器动作。
