# 公安备案页脚：本地待初审候选

用户提供备案号：`浙公网安备33010602015070号`。只修改页脚，不改变支付、AI、安装包、公开分享或后端逻辑。

## 基线与来源

- 本地 HEAD `f4b808f9c0d55876d55f716fb752fdf92250803e`。本轮只读取得的线上首页与该提交 `portal/index.html` 完全相同，SHA-256 `373cd36a360df068f481d22c42a0bf6db0b66ecf2475b895c2c519e7ac08d2f1`；未发现首页基线漂移。这不等同于远程登录核对全部生产文件。
- 图标直接从用户提供的官方地址 `https://beian.mps.gov.cn/web/assets/logo01.6189a29f.png` 下载，4060 字节，SHA-256 `d76f91abf96e543c4dd4fa49960dbfc433c721ee0c23a732a7383991f9900426`，已查看为公安备案徽标；站内文件为 `portal/assets/public-security-beian.png`。
- 查询链接采用 `https://beian.mps.gov.cn/#/query/webSearch?code=33010602015070`。格式与[阿里云官方悬挂示例](https://help.aliyun.com/zh/icp-filing/basic-icp-service/quick-start-for-public-security-network-filing-for-personal-websites)一致。官方 SPA 的直接抓取返回 405，因此未声称已查到该号码的官方结果；号码准确性依据用户提供，初审时需人工打开查询页确认号码/域名。

## 已落地

portal 七页（首页、小家登录/内容、注册、领取、手册、管理、旧审核停用说明）均含同一公安链接和原有 ICP 链接。原有 ICP 文本与 URL 保持。原无页脚的管理/说明页新增备案页脚。

记忆助手 React 的登录和主界面两处使用共享 `FilingLinks`；组件从仓库同一图标源导入并由 Vite 打包（可内联到本地构建产物），不从第三方加载图片。仅修改本网站 frontend，不操作 `memory-assistant-java-react` 仓库。

统一 CSS 使用 flex 对齐、20px 图标、换行和窄屏规则；不是固定或悬浮覆盖层。图标 alt 为空并 aria-hidden=true，读屏仅读号码。外链 target=_blank、rel=noopener noreferrer。

## 最小提交允许清单（13 文件）

```text
portal/index.html
portal/home.html
portal/register.html
portal/claim.html
portal/manual.html
portal/admin.html
portal/reviews.html
portal/filing.css
portal/assets/public-security-beian.png
frontend/src/App.jsx
frontend/src/FilingLinks.jsx
deploy/testing/filing.test.mjs
deploy/PUBLIC-SECURITY-FILING-REVIEW-20261103.md
```

不得使用 git add .。排除用户 AGENTS.md、此前 CommerceServiceTest 改动、其他部署/额度/合照记录及杜宾/成长素材。生产构建产物留在被忽略的 frontend/dist，不提交。

## 验证与剩余问题

- `npm run build -- --base=/memory/` 成功，Vite 34 模块构建完成，无新增依赖。
- `node --test deploy/testing/filing.test.mjs deploy/testing/brand.test.mjs deploy/testing/memory-review-dom.test.mjs` 共 21 项通过，包括本轮 9 项页脚结构、号码、链接安全属性、图标字节及响应式规则检查；这些不是视觉/真实浏览器测试。
- `git diff --check` 通过。仅页脚与图标，本次不需要后端构建、数据库迁移或启动后端。
- 本地静态预览曾在 loopback 启动；浏览器运行时返回 `No browser is available`，按排障文档核对列表也为 `[]`。没有改用其他浏览器自动化绕过，没有截图产物。
- **初审尚未通过：缺桌面/手机截图和实际点击验收。** 浏览器可用后需检查 1280px 桌面及 320/375px 手机：首页、注册、领取、手册和 /memory/ 登录页页脚；确认图标加载、号码完整、外链正确、键盘焦点可见、无横向溢出或按钮遮挡。React 登录后的共享页脚结构已覆盖，后续仅在合成账号环境检验，不读取生产账号状态。
- 2026-11-03 后续再次尝试：浏览器已能列出标签页，但本地导航、AX、DOM 与截图均报 `Cannot read properties of undefined (reading 'constraints')`；按官方排障保留原连接，没有绕过浏览器通道，仍无实际截图。页脚与账号功能依旧分开审查、分开提交范围。
- 本轮没有推送、部署、改变运行配置或提交任何其他功能。待协调初审完成后，再按原约定分别请求 GitHub 推送与阿里云部署授权。
- 2026-11-04 最新手工预览已启动在 127.0.0.1:55741，包含 portal 与 /memory/index.html；页面及 React 静态资产均 200。支持浏览器恢复到可列标签，但本地导航仍报 constraints 内部错误。具体地址、桌面/小屏截图验收清单见 LOCAL-REVIEW-HANDOFF-20261104.md，仍未取得实际截图，13 文件备案提交范围不变。

## 2026-11-05 独立定版

从已核对的实际 origin/main=f4b808f 创建 codex/public-security-filing-20261105，本地工作区 .local-downloads/filing-review，仅复制上述13文件。页面不含工具入口、密码模块或未批准后端改动；其余工作区不变。结构检查在该独立工作区执行，结果记录于交接。此前 React 构建与图标来源证据仍有效，未仅为计数重复构建。独立候选供协调审查，不推送此分支、不部署，实际截图和官方号码查询结果仍缺，不宣称已视觉验收。
