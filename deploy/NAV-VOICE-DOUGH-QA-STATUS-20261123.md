# 网站本地候选收尾与真实复测交接

当前基线候选b6defa448721df86240199933eba4a3bc99c0da7，分支codex/nav-voice-dough。此后仅补音频电平归一化、音频事实JSON和本交接；最终精确提交由交付结论给出，未推送/部署。工作树E:/work-zht/simple-life-website/.local-downloads/nav-voice-dough，预览http://127.0.0.1:55830/，本轮只读HTTP核九个页面均200。

## 浏览器阻碍（实际尝试）

重新初始化后in-app浏览器可发现并列出标签页；新建本地标签并goto55830仍报“The Browser plugin did not send the required network policy”。这是工具打开页面前的限制，不是网站HTTP故障。没有用另一个浏览器/底层通道绕过。未访问现有真实登录页或读取其存储。故本轮没有真实浏览器菜单矩阵、音频实际输出、视口隐藏或鼠标/双指手感通过结论。旧e30的18组不能转为新导航b6已通过。

## 协调可直接运行的独立预览范围

|范围|具体步骤与预期|本轮状态|
|---|---|---|
|导航18组|/、/home.html、/claim.html、/manual.html、/register.html、/reviews.html，每页320/390/1280；打开更多，面板/每链接在视口内且中心elementFromPoint命中；Escape回焦、关闭恢复、跳工具；首页四主项和新增更多内锚点跳转|真实浏览器待验；结构/关闭VM检查已过|
|夜灯渐隐|/tools/dark_ease/；首次进入不发声、点击开始立即吸气，4s呼气/6s吸气；关即停，当前阶段开启立即播放，不需结束重进；结束停止|实际出声/用户操作待验；同步play和阶段重开VM已过|
|缓一缓|/tools/urge_firstaid/；点击开始急救，同测首次、开关、阶段、结束；返回或切后台立即停，不自动重启|真实浏览器待验；生命周期VM已过|
|面团|/tools/stress_toy/；按轮廓或内部抓起，边缘拉成长条/扁形，松手保留；连续抓不同部位改变轮廓；双指两处拖开，释放一指不影响另一指；重置圆形；切后台抓点/capture清空；泡泡与撕纸无回归|数值/双指模拟/释放/复位VM已过；实际鼠标触摸和视觉待验|

不得将媒体play Promise成功/文件200推断成扬声器已播放；听感、词语清楚与音量舒适需人工确认。若浏览器仍受限，协调可在现有可控浏览器直接使用以上预览，不须访问生产或登录。

## 音频来源和真实可核内容

原始生成由本会话PowerShell System.Speech使用Microsoft Huihui Desktop直接Speak固定文本“吸气”“呼气”到PCM WAV；没有录音、用户文本、麦克风、云TTS或付费服务。生成输入语义有命令记录，实际听辨语义尚未核实。WAV机器测量两片时长1.556/1.542s，22050Hz/16bit/mono，非静音；归一化后峰值26214/32768（80%），RMS2863.59/2799.70，均小于削波上限。原片源SHA、归一化输出SHA与本地HTTP200/audio/wav及逐字节匹配记录于testing/results/nav-voice-dough-audio-20261123.json；原片在b6提交历史中保留。处理脚本只改两固定片段，不触碰设备音量。重跑检测已归一化即跳过，不累积放大。

最终自动检查仍31项通过，JS解析/diff检查通过；没有因浏览器受限而将VM结果改成真机结果。

## 更早项目真实状态（只读核对，不混包）

- 积分：独立E:/work-zht/simple-life-website/.local-downloads/token-billing-v2最新6c1ffd851755e26513dbc75824e11d6e80d8271c，仍未推送/部署。历史Java21全量130+最后专项21通过，属于本地组件/合成DB；无已接线生产HTTP或真实供应商计费E2E。阻碍包括完整请求/proof的可信来源与体验可用性（整context预留会超过免费额）、真实月桶/恢复/旧按次门禁、SKU回调/鉴权/客户端接线。详细绝对路径E:/work-zht/simple-life-website/.local-downloads/token-billing-v2/deploy/AI-TOKEN-V2-E2E-BOUND-20261112.md。本轮不修改其代码。
- 密码找回：原主工作树f4b808f上仍是未提交的独立候选（PasswordRecoveryConfig/Service等未追踪），并未在已发布e30 Git树中出现PasswordRecoveryController/PasswordChangeController。本轮只读核config默认PasswordResetDelivery.available=false、sendResetLink抛Mail unavailable；passwordChangeEnabled默认false。没有SMTP投递适配器、真实发信/收信/超时归因演练；SMTP说明仍是计划，不称邮件找回已上线、202不等于收信。既有接口/凭据撤销/迁移候选须独立复审和发布批准，不使用本工具分支带入。未读取邮箱、token、密钥或生产配置。

本次主任务只候选技术收尾，无GitHub/阿里云动作，不重复旧桌宠安装，不承诺或执行找回邮件。
