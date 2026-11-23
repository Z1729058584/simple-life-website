# 网站本地候选收尾与真实复测交接

## 最新协调真实浏览器反馈及reset专项

协调已独立用本地55831确认六页×三宽度18组（键盘/命中）通过；两个工具真实点击触发WAV播放与时间进度、载入不发声、关闭停止、重开恢复通过，未人工听音。桌面面团真实指针抓拉/松手保形通过。reset点击事件确已到达，但协调对72点路径的RAF采样出现“可能未回圆”，尚在排除仪器因素，不能记reset通过。以下早先“浏览器待验”是网站会话自身阻碍，协调已取得的上述结果单独优先保留，不泛化到其他项目。

网站定位：原reset只更新节点，绘制等待下一RAF；在暂停/受限RAF或读旧帧时可能看见旧轮廓，尚不能断言这就是协调观察的根因。本轮做窄范围稳健修正：清抓点后重建节点，清粒子/时间基准并同步clear+drawDough，不额外创建RAF。VM在不推进任何RAF时验证实际绘制的72控制点都回到圆周，后续120帧圆度仍一致；模拟两pointer相反拉扯、释放一指后另指继续、后台清理通过。它们不是实际浏览器双指输入。

此后只改面团reset及测试，不改已测导航/音频。请协调对新提交在55831或55830刷新后复测：拖歪->释放->点击reset（立即截图/路径与后续帧均圆），再真实浏览器多点触摸：两指拉开、抬一指另指继续、全松保形、reset清全部capture、后台不残留。实际双指及重置视觉在新提交上仍待确认；不未经核实写全通过。机器未听音，仍需人工确认两段词语/音量。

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
