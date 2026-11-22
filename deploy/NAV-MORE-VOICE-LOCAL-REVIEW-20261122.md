# 更多导航与呼吸语音默认开启：本地审阅

2026-11-22。独立工作树E:/work-zht/simple-life-website/.local-downloads/nav-more-voice-default，分支codex/nav-more-voice-default，基线6386eb9857af7ef4082e9162e4a7ae4595b3f13a。只本地实现/提交，不沿用28发布授权，不推送或部署。

## 实际改动

基线无现成“更多”。六个现有公共header导航（首页、小家、领取、手册、注册、共同回忆说明）新增原生details/summary轻量菜单，生活小工具入口在菜单里；首页页脚重复链接删除。工具内部返回链接保留。公共CSS单独common-nav.css，不混账号/后台/独立工具页；common-nav.js仅增强外部点击/链接关闭、Escape关闭并回焦summary。原生summary支持键盘Enter/Space、触屏，不以错误ARIA menu角色冒充复杂应用菜单；无JS仍可展开。保留可见焦点、44px触点、窄屏宽度限制和导航换行。

夜灯渐隐/缓一缓共用breath-voice.js改enabled=true，按钮初值同步。active仍false，载入不发声，只有用户主动开始后才在实际呼吸阶段播放；固定本机中文吸气/呼气，不接远程TTS/录音/用户文本上传。关闭、结束、后台、pagehide立即cancel，不积压队列。既有代码没有持久化语音偏好（不读local/sessionStorage），因此无旧OFF存储待迁移；本轮也不新增存储。用户本页手动关闭后stop/start仍保持关闭，刷新/新页按默认开启；无本机中文语音仍以文字提示降级。解压罐HTML/声音及脚本未改。

## 实际验证

node --test deploy/testing/common-nav.test.mjs deploy/testing/breath-voice.test.mjs deploy/testing/life-tools.test.mjs deploy/testing/stress-toy.test.mjs deploy/testing/filing.test.mjs：28项通过，0失败；common-nav.js与breath-voice.js语法检查及git diff --check通过。

新增/调整测试验证六页唯一工具入口归属菜单、Escape焦点/外部点击/链接关闭、默认开但开始前不说话、同阶段不积队列、手动关闭跨本页多次练习保留、背景结束不自动恢复、远程或非中文voice不使用、固定phrase限制。回归存储攻击边界、后台资源释放、解压罐与备案。测试是Node VM/静态DOM结构，未声称真实浏览器触屏/布局/听音已验收；未运行AI/支付/客户端。无需为纯静态改动重复全后端或触发空部署。

## 范围与审批

### 窄屏复审修正（8c5a669后）

协调真实浏览器在首页320/390px发现右对齐菜单从手机三列导航首列向左溢出，1280px正常；Escape、链接跳转和语音默认开启已实测。本次仅修改common-nav.css：<=760px让公共header可换行、导航独占有界一行，菜单改以整条nav定位，details不再作为定位祖先；面板left/right均0、border-box且取消150px最小宽度。六页共享该规则，桌面原锚定不变。不改语音、JS或其他功能。

本会话实际尝试浏览器连接，返回No browser is available，发现列表为空，无法复测真实坐标，未换不相关工具绕过。新CSS仅完成静态检查与既有28项回归；不宣称已修复验收。请协调在现有http://127.0.0.1:55829/分别复测六页320/390/1280宽度，展开后面板及链接left>=0、right<=innerWidth，无横向新增滚动；关闭后导航布局与页面返回正常。新提交待此真实复测后才可接受。

### 展开菜单裁切修正（0a1dac6后）

协调真实18组复测：0a1dac6首页和桌面通过，其余五页手机端面板虽位于视口内，但被nav的overflow-x:auto裁切，elementFromPoint命中main。协调在320px六页临时覆盖展开nav的overflow:visible后，中心命中全部通过。本次将同一条件选择器body header nav:has(.nav-more[open])落入已有<=760px规则：实际redesign.css的overflow-x:auto及common-nav窄屏断点均为760px（临时验证用800px），按源断点对齐。只在展开时覆盖两轴overflow，关闭后自动恢复旧滚动；无important，不改JS/语音或桌面布局。网站侧28项回归及diff检查通过，真实18组和跳转仍待协调对新提交复测，不能把临时注入结果当已提交CSS全部验收。

只涉及六公共HTML、新公共菜单CSS/JS、呼吸语音JS/两按钮、对应测试与本说明。版本28/双包下载meta与发布guard不改；后端、支付、AI、积分、密码SMTP、desktop源码/包及媒体不改。具体本地提交由交付结论给出，工作树应干净。协调审后如需GitHub推送或阿里云部署，按新具体候选分别确认；本轮不执行远端操作。
