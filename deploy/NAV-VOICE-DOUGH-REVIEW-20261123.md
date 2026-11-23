# 导航、首次语音与抓揉：本地候选

基线e30cc4be4208098d01531c9a5aea0f64cba2ca0f，独立工作树E:/work-zht/simple-life-website/.local-downloads/nav-voice-dough，分支codex/nav-voice-dough。只本地改动，不使用前一版上线批准，不推送或部署。预览http://127.0.0.1:55830/，服务仅绑定127.0.0.1。

## 实际变更

导航：首页收拢为首页/桌宠/小家/更多四个主入口，功能介绍/故事/手册仍保留在更多中，工具仍在更多；不删对应内容。公共更多改圆角浅绿按钮、描边箭头和下拉卡片；手机四列，保持44px触点及open时overflow解除裁切。六页共享CSS、原生details键盘触屏、Escape和链接关闭行为保留。

语音：旧实现依赖本机中文voice列表，voice未就绪时跳过且当前阶段被记成已播；缓一缓只在阶段变化时通知，开启按钮不立即再播。这些是源码发现的失败机制，不等于已在用户设备重现音频故障。本版用固定同源PCM WAV，不再依赖浏览器语音包；在用户点击开始的同步调用中直接play吸气，开启开关时读取当前练习时钟立即播吸气或呼气，无须退出重进。新阶段先暂停并归零两段音频，不积压队列；关闭/结束/后台/pagehide均停止，旧异步play拒绝不覆盖新状态；播放失败显示未播放提示，不伪装已出声。默认开、没有载入自动播放或麦克风/外部TTS/上传用户文本。

portal/tools/audio/inhale.wav及exhale.wav由本机既有System.Speech、Microsoft Huihui Desktop合成固定“吸气/呼气”，Rate=-1、22050Hz/16bit/mono，不下载语音服务/工具。后续波形审查发现原始峰值6182/7807、电平偏弱，已按deploy/tools/normalize-breath-audio.py归一化到80%峰值、无削波，不改设备音量。最终68654/68050字节，源到输出hash及RMS/时长/MIME见testing/results/nav-voice-dough-audio-20261123.json。两页CSP仅添加media-src 'self'，connect-src仍none，不放开外部媒体。31项测试及既有FFmpeg PCM解码验证文件有效，但不是用户已听到或已人工听辨语义的证据；iOS/WebView等仍需实际首播/开关验收。

面团：原每角半径回归圆形改为72独立轮廓节点、局部加权抓点/阻尼弹性/缓慢塑性及面积压力；支持双点拉扯，松手形状保留，复位恢复初形。画布抓握手形/阴影与grab/grabbing光标反馈，抓取仅命中面团或附近边缘；保持泡泡/撕纸、音效/静音和后台释放。全部在视口边界内约束，不保存数据，不用图片/联网。是2D软体近似，不宣称真实物理材料或自交处理已完备。

## 实际验证与待验

node --test deploy/testing/common-nav.test.mjs deploy/testing/breath-voice.test.mjs deploy/testing/life-tools.test.mjs deploy/testing/stress-toy.test.mjs deploy/testing/filing.test.mjs：31/31通过；语音JS语法、内嵌脚本解析、diff检查通过。新增测试涵盖同步首播/当前呼气阶段立即重开/旧拒绝失效/取消、WAV/CSP、面团局部形变/松手保形/有限坐标/复位/双点/后台清grab。不是实际浏览器/听音或性能矩阵。

本会话已按browser技能成功连接in-app浏览器，但首次打开本地预览被工具报“The Browser plugin did not send the required network policy”阻止；已读troubleshooting，未换其他通道绕过。实际页面视觉/320/390/1280六页命中、首进语音/开关与手感需用户/协调在此预览复测，不沿用上版18组结果接受新CSS。没有重复安装、账户登录或生产请求。

桌宠28包/manifest、后端、支付/积分/密码、备案内容均不变。发布必须协调先审候选，再按具体新提交取得GitHub与阿里云分别确认。
