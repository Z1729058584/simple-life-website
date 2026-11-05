# 生活小工具整合：待协调初审

从实际远端 origin/main 拉取成功后创建 codex/life-tools-20261105，基线 f4b808f9c0d55876d55f716fb752fdf92250803e。独立 worktree 为主目录下 .local-downloads/life-tools-review；主工作区的密码、凭据门禁、公安备案、皮肤等未批准修改不在此分支。

## 页面与数据

首页仅页脚次级“生活小工具”入口，无大 banner/弹窗/强制登录。/tools/ 为列表，两项在 /tools/dark_ease/、/tools/urge_firstaid/，仅静态 HTML/JS，不新增进程、账号接口或分析脚本。使用现有 Nginx try_files 索引及 HTTPS 代理，不需 DNS/证书更改。当前部署配置未设限制内联脚本的 CSP；工具自身增加 connect-src none、无表单提交/外部资源的 meta CSP，保留单文件内联 JS/CSS 所需 unsafe-inline。

同源不是安全隔离：命名键仅防碰撞，不阻止同源其他脚本访问工具记录。页面明确记录在当前浏览器，换网站账号不自动隔离、共用设备可导出/清空。不读取网站 JWT，不做隐形上传，不迁移原键或用户旧记录。未来若需强隐私隔离，应独立 origin 并另审 DNS/证书，本轮没有声称已隔离。

原 screens 未复制，避免上传未核实隐私截图。原始文件哈希、出处与许可现状见 portal/tools/PROVENANCE.md；原 C 盘源码未修改。新增工具未运行 GitHub 上传，当前先交协调具体候选。

## 修复和验证

urge 的 recentList 原有 r.text→innerHTML 已修复，动态 sub/score/trigger 统一文本转义；存储读取/写回做白名单 schema、有限数值/范围/长度/枚举、数组数量上限、清单 ID 白名单与无原型字典。坏 JSON 捕获降级，不执行字符串。dark 的记录也是读取时严格校验，历史明细原本用 textContent；设置数值拒绝 NaN/Infinity、声音只认 boolean。独立命名空间防碰撞，不代表同源安全沙箱。

dark 退出去掉 .6 秒变亮过渡，立刻移除遮罩；结束/后台/pagehide 停止音源并关闭 AudioContext、释放 Wake Lock；异步授权晚返回时校验对应 session 并立即释放，防止退出后继续常亮。后台直接结束，不隐藏着继续练习。urge 的倒计时使用 Date.now 的结束时间恢复，原 pagehide 停止行为保留。移除 dark 自动增加强度和“有效练习”的疗效暗示，改为用户自定节奏。

`node --test deploy/testing/life-tools.test.mjs` 覆盖：实际 renderStats 边界的 img/onerror/script 攻击文本被编码展示、拒绝恶意字段/原型键/非法数据、页面无联网/JWT/分析代码、内联脚本语法、暗化退出资源保护，以及后台延迟计时到期恢复。此为隔离 VM/结构验证，不冒充浏览器 E2E、移动布局或真机音频/WakeLock 测试。

本地预览 http://127.0.0.1:55745/tools/（仅 loopback 静态服务）。浏览器支持运行时本轮初始化后 list=[]；按排障约束不绕过，不造假截图。手机实际设备、375/320/390 小屏布局、始终可触达退出、噪音停止/WakeLock、保存导出清空仍需实际浏览器验证，协调不可据此批准线上完成。

## 固定最小范围与上线/回退

```text
portal/index.html
portal/tools/index.html
portal/tools/dark_ease/index.html
portal/tools/urge_firstaid/index.html
portal/tools/storage-safety.js
portal/tools/PROVENANCE.md
deploy/testing/life-tools.test.mjs
deploy/LIFE-TOOLS-REVIEW-20261105.md
```

不含密码、公安备案或主工作区其他文件。用户本轮已授权这两工具上传/部署；协调仍需先审具体提交，当前不 push main、不改线上。后续固定 SHA 在协调通过后推送，沿现有 Actions 构建/服务器流程部署。基线本身保持原部署脚本，不夹带未批准凭据门禁。

部署前核对线上 REVISION 与 main，备份 portal、记录当前版本；上线后从公网分别检查首页低调入口、列表、两工具、共享脚本 200 及 no analytics/no external requests，浏览器确认退出和记录安全。回退恢复本次备份 portal/原版本即可；本次无数据库迁移，不清除用户 localStorage。回退页面不等于删除用户记录，不执行批量账号或浏览器数据清理。
