# 2.19.21 candidate06网站发布候选（未上线）

从实际main/线上7e5c2f5b34e392b728ff5d97946e245cad37918f建立codex/pet-release-2-19-21-20261106。仅portal/index.html、portal/claim.html和本文3文件，不含客户端源码改写/重建、2.19.22、密码/SMTP、部署脚本或其他工作区改动。三项生活工具、ICP及公安备案保留。当前不推main、不上传包、不写服务器approved、不切换下载；三阶段窄验收协调已通过，待本网站固定候选及manifest具体复审。

## 已固定原包（此前实际重算，不重复打包）

目录 E:\work-zht\createShortVideo\xiaoqiang-walk-validation\outputs\review-2.19.21-20261105\candidate-06。

| 通道 | 文件 | 字节数 | SHA256 |
| --- | --- | ---: | --- |
| 桌宠更新 | XiaoQiangPet-Setup-2.19.21.exe | 186961029 | 739c012031d123c4c76d7227c06e0809544bf7b8ef1bf206b11e3fadb412441c |
| 网站领取 | XiaoQiangPet-Setup-2.19.21.zip | 186963577 | 0ada49ee9a54e52a2c959701c6d650d78291852e317fb34259c6aee7e45a74b5 |
| 仅私密来源归档，不公网 | XiaoQiangPet-Source-2.19.21.zip | 135030012 | b903da70120db9231d8853ed0703ab2afc1c6b21a428d02dd3cab49c35bbf0ba |

网站ZIP178.3MiB，ZIP内EXE与外部EXE字节/hash相同；外部EXE实际Authenticode=NotSigned。无源码ZIP公开链接，不将压缩包加入Git。此前特定敏感文件名扫描零命中不等于安全认证。

## 页面与测试边界

两个页面版本marker及可见版本统一2.19.21；领取页ZIP文件名、字节、SHA和展示值一致；首页MiB同步178.3。API仍使用既有服务器PET_配置，由受保护release manifest切换，不能只推HTML。

页面明确未签名、输入监听默认关闭、已接受的首次聊天登录可能需点击两次、并未覆盖所有设备与显示环境。协调已核验三阶段窄验收；最后RestartDisabled-exit为PID27744、exit0、PresenceAfter=false，StartupUnchanged/PayloadUnchanged/NativeEvidenceGate/DefaultOff均true。本会话据协调提供的实际回执结论更新状态，不声称亲自运行客户端。源包自带早期编译manifest只代表构建时状态，新的运行结论另据回执，完整多屏/DPI/全皮肤/性能矩阵未验收。安装包未重打、未替换。

功能测试/真实客户端安装不在本会话执行；正式安装与用户资料不动。此候选供先行审查，不代表发布条件已全部满足。

## 实际服务器旧值（只读核对成功）

当前REVISION=7e5c2f5；/etc/simple-life/pet-release.current为root:600，绑定的历史桌宠发布WEBSITE_REVISION=8b9037e2890bdb272581c2d4bd9d42e3c0fd82c7（之后普通网站更新不重写桌宠manifest）。无pet-release.approved。

- /usr/local/sbin/simple-life-pet-release-guard 与部署树副本SHA256均 ac33bb474898b755ffee633aa186a97d88d363a9a5c73ae9001c0913905351d0，cmp一致，也与本候选仓库guard一致。
- /usr/local/sbin/deploy-simple-life SHA256 f14677787d321fed9674edc821a73775bf24bc51d0285b12f720a4366376e783，不需要升级root命令。
- 实际执行现有guard的只读verify，版本/路径/字节/hash/现行PET_配置/页面/服务用户只读权限全部通过。

| 旧通道 | 服务器受保护路径 | 字节 | 实际guard验证SHA256 |
| --- | --- | ---: | --- |
| EXE | /opt/simple-life/downloads/XiaoQiangPet-Setup-2.19.12.exe | 179058839 | f7d9027ed317b3a2ac9afa7bd7bdabf47d8cfc50a65e9df069dc21ec47c3a6ca |
| ZIP | /opt/simple-life/downloads/XiaoQiangPet-Setup-2.19.12.zip | 179060658 | 62eec83ccc1f9098052dd1e9ae0eed69c888707bbb817ccdb3160069448f0752 |

原PET_RELEASE_NOTES为 `2.19.12 ZIP website download and desktop EXE update`，保留为回退输入。不输出/修改商户密钥、AI配置、用户资料或全量api.env。

## 执行与回退的最小动作

固定网站SHA后，在主工作区受忽略目录生成绑定精确SHA的manifest供审查（不是本候选目录中的占位文件）。最终测试/协调通过后才暂存两新包到downloads新文件名，现场再核对字节/hash、root所有且simplelife可读不可写；旧2.19.12两包保留。检查main/线上仍发布基线、current仍旧版且无并发approved，再以root600写已审manifest，通过现有Actions处理，仅切PET_配置和页面。

部署事务失败：既有脚本恢复旧站点/api.env.previous/pet-release.current.previous，保留包，恢复步骤失败就停止服务待人工修复，不能声称自动恢复总成功。

部署完成后若需回退：不能直接恢复整个旧portal覆盖后来网站内容。以当时main为基线准备新的回退网站提交，仅把两页面版本/ZIP元数据恢复2.19.12，保留三工具/备案；为这个新的回退SHA生成root-approved manifest，填上表两个旧包的实值和原notes，经过协调审查走同一stage/verify发布。历史8b9037e的旧manifest不能直接冒充新回退SHA。不得恢复旧数据库、降级用户正式客户端资料或删除新/旧包。实际发布时应另外记录真实Backup路径，此刻没有新的run/Backup。
