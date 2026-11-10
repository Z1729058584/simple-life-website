# 2026-11-10 最新交付索引

## 有效线上记录

2.19.24网站基线7f641f7d30250d4812c914abcea4118848f6bcd9，11月6日run42179887001已实际成功；完整证据在原主工作区deploy/DEPLOY-RESULT-20261106-PET-2.19.24.md。22/23及早期24候选不是正式当前包。自动部署已生效，不通过空提交重测。

## 本轮待审工具

分支codex/tools-20261110。A=ddcbd85863edfd9294ac46aee0620527ae59e26b；B=becd6b1a463e0efeefe2906ab8cd218182914d8a。A移植用户源HTML SHA256=79e690465a7875d5a32ff50e35183fb075334d8f3346585d3a216fd2b0c93397的揉音效/触点修复，原C盘只读。B默认关闭、本机中文呼吸提示，无网络TTS。后续文档提交只增索引，不改变这两个代码候选。

本地工作树E:/work-zht/simple-life-website/.local-downloads/tools-20261110；预览http://127.0.0.1:55748/tools/，只绑定127.0.0.1。启动：在该工作树运行python -m http.server 55748 --bind 127.0.0.1 --directory portal。

node --test deploy/testing/stress-toy.test.mjs deploy/testing/life-tools.test.mjs deploy/testing/breath-voice.test.mjs：12/12通过；git diff --check通过。预览HTTP200。浏览器连接初始化失败（failed to write kernel assets / os error 3），没有实际页面截图、听音或移动真机结论。

最小人工验收：进入夜灯渐隐点击开始，语音初始关；打开后跟圆环吸4秒/呼6秒，关闭/结束/切后台应立即静音，不重叠；无本机中文voice应文字降级。缓一缓同验，后台结束本轮，重新开始才继续。解压罐检查揉按下/拖动音效与150ms节流，静音无声，横竖屏/地址栏变化触点不偏移，切后台停音/动画。未录音、未开麦、未自动安装。

## 计费独立候选

分支codex/token-billing-v2，基线同7f641f7。先交SQLite停止服务副本迁移及合成用例；尚无线上v2路由/扣费/订单切换。接口建议见该分支deploy/AI-TOKEN-API-V2-CANDIDATE.md，由协调与桌宠对齐后冻结，本文不声称协议已共同签收。工具不等待计费上线。

上述新工具与计费均尚未推送、未部署。原主工作区密码/SMTP等改动不在本轮分支。
