# 简单生活简单爱

最新有效交付和待审状态见[2026-11-10索引](deploy/DELIVERY-INDEX-20261110.md)，维护规则见[交付约定](deploy/DELIVERY-CONVENTIONS.md)。下文历史公网未启用及旧商品接入状态仅为早期说明，不能作为当前线上结论。

网站独立源码仓库。首页、桌宠介绍、操作手册和个人宠物小家位于 `portal/`；小家账号与数据接口位于 `backend/`；`deploy/` 保存阿里云私有预览配置。`frontend/` 是当前 `/memory/` 路由仍使用的旧前端，暂时保留以便复现现有部署。

用户于 2026-10-20 确认域名 `simplelifesimplelove.net.cn` 已完成 ICP 备案，备案号为 `浙ICP备2026087238号-1`，已加入网站页脚。当前阿里云服务仍只监听 `127.0.0.1:8090`，公网 HTTPS 尚未启用。公网入口方案与上线检查见 `deploy/README.md`。

本仓库不包含运行密钥、数据库或桌宠安装包。桌宠源码单独保存在 `xiaoqiang-pet` 私密仓库。访问者需登录并免费领取小强后才可下载安装包；领取记录保存在网站账号下。桌面端已支持聊天、计划和任务处理；用户自带密钥的 AI 聊天不依赖平台付费。橘绒长毛猫 ¥10 一次性购买、平台 AI 每月免费 2 次与 ¥10/100 次的服务端代码正在接入，真实支付默认关闭，桌面端付费权益执行尚未接入，详见 `deploy/PET-HOME-CONTRACT.md`。

部署目录和检查命令见 `deploy/README.md`。

本地发布前验证：

```powershell
cd frontend
npm ci
npm run build

cd ..\backend
mvn test
mvn package -DskipTests

cd ..
node --check portal\home.js
```
