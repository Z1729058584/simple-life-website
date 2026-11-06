# 解压罐独立候选：待协调审查

用户明确授权 stress_toy 上传/部署；本轮先准备具体候选，不推main、不发布。桌宠2.19.21公开切换暂停，等待其剩余两阶段测试，未混入本分支。2026-11-06实际官网claim.html仍2.19.12、ZIP SHA256 62eec83ccc1f9098052dd1e9ae0eed69c888707bbb817ccdb3160069448f0752；GitHub API回读main=c77cc8c4b49109ff084d021c7baab84e65ddcdb5。Git传输间歇性失败，不据此假定远端变更或发版成功。

## 来源与范围

来源为用户指定C盘 stress_toy/index.html，只读复制到受管工作区 .local-downloads/stress-toy-review。原始SHA256：c6cdc3a083e44608324ec3460ad3ade5f29e1660128ee4877a4fb137a2158e14。原README已阅读，源码注释与原玩法保留；源文件和screens未改写，screens未核实不上传，未复制任何用户记录。所给目录未提供独立作者/许可证文件，不代为补写开源许可或原创声明。

从实际main固定c77cc8c建立codex/stress-toy-20261106，保留已上线两工具、ICP、公安备案和2.19.12下载页。仅4文件：

```text
portal/tools/stress_toy/index.html
portal/tools/index.html
deploy/testing/stress-toy.test.mjs
deploy/STRESS-TOY-REVIEW-20261106.md
```

没有后端/数据库、桌宠包/版本、密码/SMTP、Caddy、DNS或额外服务器进程改动。源码完整审查未见联网、存储、账号令牌读取、innerHTML或外部脚本；Canvas只画内置图形。无新依赖/SDK。

## 最小修复

- 列表添加低调第三张卡片；页面顶栏可见返回列表链接，44px触控目标；Escape释放资源后返回。保留安全区，移除maximum-scale=1以允许缩放，补320px下顶栏/材质按钮布局与可见焦点。Canvas触摸手势仍仅限制在玩具区域。
- meta CSP限制connect-src none、禁止表单/base/外部资源，允许现有内联脚本/CSS和内嵌图标；referrer=no-referrer。不插入analytics、JWT读取或记录上传。
- 原版rAF持续循环改为单一受控循环；visibility hidden/pagehide停止循环、释放所有指针、清除撕纸/揉压状态、取消方向变更定时器、关闭AudioContext、停止震动。返回前台/pageshow只恢复一个绘制循环，不自动恢复声音上下文；下一次明确交互才创建。
- 静音立即关闭音频上下文；静音触摸不创建AudioContext；resume拒绝被捕获，初始化失败清理上下文。失去指针捕获、取消、松手都释放指针；切材质、重置、resize同样清除旧捕获，不留下“按住”状态。
- 不新增分数、数据保存、任务或医疗效果宣称，原三种玩法不扩大。

## 验证与预览

`node --test deploy/testing/stress-toy.test.mjs`：4项通过，执行实际内联脚本，使用Canvas/WebAudio/指针/rAF替身检查三种输出路径、后台资源释放、单循环恢复、静音、捕获丢失和Escape返回。静态检查无存储/联网/JWT/analytics/innerHTML，CSP与缩放/返回入口存在。替身不能证明真实声音、GPU绘制/触感、移动浏览器布局或实际声卡资源释放。

本地仅loopback预览：http://127.0.0.1:55747/tools/ 与 http://127.0.0.1:55747/tools/stress_toy/ 。人工复核：三种材质按拖/重置，多指捏气泡；静音立即无声，开声触摸有声；切后台/离开时无残音，返回不会加速动画或自动发声；320/375px与横屏、放大后返回按钮可触达，Tab焦点可见，Escape返回。尚无真实截图/真机结论，不将4项VM检查写成视觉通过。

## 发布与回退准备

协调复审具体固定SHA后，按用户已有上传/部署授权推既定私密仓库审阅分支、回读，再核对main和线上REVISION仍为基线后快进main。若main变化，先重新审差异，不强覆盖。沿现有Actions静态部署/备份流程，不直接改线上HTML。发布前确认百度验证文件和原2.19.12包保护，不能携带另一个桌宠准备分支内容。

上线验收列表/第三工具HTTP200、源码字节匹配固定提交、旧两工具及公安备案仍在、下载版本仍2.19.12、健康/REVISION/实际Backup。客户端触屏/音频人工结果独立记录。失败按原部署事务恢复；发布后需撤销时仅revert此次4文件提交再走流水线，保留两个旧工具、备案、用户数据和安装包，不还原数据库、不清理浏览器存储。当前未实际推送/部署，无本次run/Backup，不能编造。
