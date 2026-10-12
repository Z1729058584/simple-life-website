# 简单生活简单爱

网站独立源码仓库。首页、桌宠介绍、操作手册和个人宠物小家位于 `portal/`；小家账号与数据接口位于 `backend/`；`deploy/` 保存阿里云私有预览配置。`frontend/` 是当前 `/memory/` 路由仍使用的旧前端，暂时保留以便复现现有部署。

域名 `simplelifesimplelove.net.cn` 的 ICP 备案仍在审核中。阿里云预览站只监听 `127.0.0.1:8090`，不应在备案完成前开放公网访问。

本仓库不包含运行密钥、数据库或桌宠安装包。桌宠源码单独保存在 `xiaoqiang-pet` 私密仓库。AI 聊天需要用户自行配置密钥；付费皮肤、平台 AI 额度、计划和任务执行尚未开放，页面中的相应内容仅作状态说明。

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
