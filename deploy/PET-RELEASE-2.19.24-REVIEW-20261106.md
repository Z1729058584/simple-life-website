# 2.19.24 candidate09网站发布候选（待协调复审）

实际基线main/线上7cb869f43b6562eb70ac595625765dcfd432f31e，分支codex/pet-release-2-19-24-local。仅首页、领取页、本文3文件。三生活工具与备案保留；不夹带密码SMTP、支付AI配置或通用部署脚本。没有2.19.22/23公开切换，不重打包/安装本机，不改正式资料。当前只本地定版，不推main、不写server approved。

## 原包实际校验

来源：E:\work-zht\createShortVideo\xiaoqiang-walk-validation\outputs\review-2.19.24-20261106\candidate-09。

| 用途 | 文件 | 字节 | 实际SHA256 |
| --- | --- | ---: | --- |
| 更新通道 | XiaoQiangPet-Setup-2.19.24.exe | 186961790 | 49fbca3d895613c08879482b73f26b4cbf93211aea7cf79133d46df2bfb438c9 |
| 网站领取 | XiaoQiangPet-Setup-2.19.24.zip | 186963676 | 342f15255bd2e9d0a2f75440edb18aa563d5269fe86e89de5f08d709a6f09dfa |
| 仅私密，不公开 | XiaoQiangPet-Source-2.19.24.zip | 135033296 | 3e57f343d2af577abfec39c76514a248a09e62a4de72cb0c551d15bb5e1cd5f6 |

EXE实际Authenticode=NotSigned；ZIP内安装器实际读取后字节/hash与外部EXE相同。ZIP178.3MiB。没有把评审目录/fixtures/receipt/源码ZIP放公网或Git。

## 准确行为与证据边界

新默认成年，幼年开关可逆、保留成长进度/相册；新/缺省配置的自由走动、自启、情景陪伴、检测默认ON，但首次告知/确认前不启动相应检测或注册自启；旧显式OFF保持。首次NO会关闭movement/startup/detection且保存模式不能反向打开，presence按当前选择保留；Native还要求独立存储的告知确认。页面使用“默认选中”，不能写成未经同意便监听键盘或写自启。

协调已复审源和候选，并核验FreshNo/LegacyOff两次NO-only隔离验收。原皮/杜宾可逆模式和独立进度稳定，LegacyOff receipt PID11844 exit0/noWorker/startup/payload均true，两个预置growth前后字节相同、旧四项OFF保留；用户反馈正常/已退出。本站引用协调核验结论，不声称亲自运行桌宠。candidate内较早HANDOFF/构建manifest的pending文字是当时构建状态，不能替代后续receipt，也不据此否定已取得的新回执。

继承22登录焦点修复，页面移除21的“需点两次”已知问题，写明修复。未声称真实keyboardYES、正式自启注册、全安装或完整多屏/DPI/性能矩阵已实测。安装包未签名说明保留。网页不堆内部PID/测试术语。

## 旧21的实际回退输入

本轮只读服务器再次verify成功：REVISION仍7cb869f；guard按实际current/API环境、页面、simplelife只读权限和文件全量hash核验2.19.21双通道成功。current SHA0ba52f8324b49544544a953b3dce24a5a75b82f7c1aac13805ee235fd16488aa，绑定7cb869f；旧EXE186961029/hash739c012031d123c4c76d7227c06e0809544bf7b8ef1bf206b11e3fadb412441c，旧ZIP186963577/hash0ada49ee9a54e52a2c959701c6d650d78291852e317fb34259c6aee7e45a74b5，路径均/opt/simple-life/downloads/对应文件名。旧notes为“2.19.21未签名预览版；输入监听默认关闭；已知首次聊天登录可能需点两次。”

已安装guard SHA ac33bb474898b755ffee633aa186a97d88d363a9a5c73ae9001c0913905351d0、deploy命令SHA f14677787d321fed9674edc821a73775bf24bc51d0285b12f720a4366376e783沿用已核对版本，候选不修改脚本。发布前重新核对无并发main/current/approved；仅上传两新包并server重算，保留旧21/旧12，备份旧manifest/PET配置，root600批准绑定最终SHA的manifest，经既有Actions切两通道。

事务失败恢复旧程序、api.env.previous、pet-release.current.previous；若恢复失败按脚本停服务，不强行宣称成功。发布后如需回退发放21，先准备新回退网站SHA恢复两页21元数据/说明且保留其他网站改动，再用旧21两包实值、旧notes生成绑定这个回退SHA的新manifest，经同一受控发布；历史current不能不改SHA就套用。不会自动降级已装24的客户端或覆盖正式资料，不还原旧数据库。实际run和Backup需执行后记录，此刻不虚构。
