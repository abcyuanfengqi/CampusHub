---
name: campus-deploy
description: 在 CampusHub 项目中执行"构建与部署"：当用户要求"启动整个项目/一键部署/检查环境/端口通了没/健康检查/Docker 起不来/生产怎么上云"
  时使用。提供本地进程部署与 Docker Compose 全栈编排两种路径，并用校验脚本核对端口、健康接口与服务状态；
  附 Helm Chart（deploy/helm/campushub）用于 Kubernetes 部署。
---

# campus-deploy（构建与部署 Skill · 加分 Skill 5）

## 适用场景

- 首次拉起项目：中间件（MySQL/Redis/RabbitMQ）→ 后端 8080 → 前端 5173；
- 用 `docker compose up -d --build` 一键部署全栈（MySQL + Redis + RabbitMQ + backend + frontend Nginx）；
- 部署后自检：端口是否监听、`/api/system/health` 是否返回 UP、Swagger 是否可访问；
- 需要上云 / K8s 时，使用 `deploy/helm/campushub` Helm Chart。

## 前置条件

- 本地：JDK 17 + Maven 3.9+、Node.js 18+、MySQL 8 / Redis / RabbitMQ 已启动；
- 或：Docker Engine 24+ 与 Docker Compose v2；
- Python 3.10+（校验脚本仅用标准库）；
- 生产环境必须通过环境变量注入 `SPRING_PROFILES_ACTIVE=prod` 与数据库/Redis/RabbitMQ/JWT 密钥（见 `docs/环境变量配置.md`）。

## 执行步骤

1. **选择部署方式**
   - A. 本地进程：`mysql < docs/sql/init.sql`（再导入 `seed.sql`）→ `docker compose up -d mysql redis rabbitmq`
     （或本机服务）→ `cd backend && mvn spring-boot:run` → `cd frontend && npm install && npm run dev`；
   - B. 全栈容器：仓库根目录执行 `docker compose up -d --build`，前端访问 `http://localhost:5173`，
     后端上下文 `http://localhost:8080/api`（容器内由 Nginx 反代 `/api` 到 `backend:8080`）。
2. **运行部署自检脚本**：
   ```bash
   python docs/skills/campus-deploy/scripts/deploy_check.py
   # 自定义: --host 127.0.0.1 --api-port 8080 --web-port 5173
   ```
   逐个检查端口 3306 / 6379 / 5672 / 8080 / 5173 与健康检查、Swagger，输出 PASS/FAIL 汇总。
3. **数据库初始化**：`docs/sql/init.sql` 建库建表（19 张），`docs/sql/seed.sql` 灌入演示数据
   （演示账号 admin / leader1~3 / student1~6 / student，密码均为 123456）。
4. **K8s 部署（可选）**：`helm upgrade --install campushub deploy/helm/campushub -n campushub --create-namespace`，
   部署前在 `values.yaml` 或 `--set` 中提供 `secrets.dbPassword / redisPassword / rabbitmqPassword / jwtSecret`。
5. 记录部署结果（端口、健康接口、账号）到提交清单或 README。

## 本项目强制约束（违反即视为错误）

- **禁止** 把真实密钥写入仓库：`application-prod.yml` 中敏感项无默认值，必须由环境变量注入；
- 前端容器必须由 Nginx 托管并配置 SPA fallback（`try_files $uri $uri/ /index.html`）与 `/api/` 反向代理；
- 后端容器以 `SPRING_PROFILES_ACTIVE=prod` 运行，上传目录挂载卷（`/var/lib/campushub/uploads`）；
- 端口约定：MySQL 3306、Redis 6379、RabbitMQ 5672/15672、后端 8080（context-path `/api`）、前端 5173（本地开发）或 80（容器）；
- 部署验证必须包含 `/api/system/health` 返回 `code=200` 与实际登录成功，缺一不可。

## 输出物清单

- 可运行的 `docker-compose.yml`、`backend/Dockerfile`、`frontend/Dockerfile`、`frontend/nginx.conf`；
- Helm Chart：`deploy/helm/campushub/`（Chart.yaml、values.yaml、templates/*）；
- `deploy_check.py` 的 PASS/FAIL 自检报告；
- 部署验证记录（健康接口响应、端口监听、演示账号登录结果）。

## 自检清单

- [ ] `docker compose config` 语法通过
- [ ] 3306 / 6379 / 5672 / 8080 端口监听正常
- [ ] `GET /api/system/health` 返回 `{"code":200,...,"status":"UP"}`
- [ ] Swagger `/api/swagger-ui/index.html` 可打开
- [ ] prod profile 不含默认密码，敏感项全部为环境变量占位
- [ ] 上传目录为卷挂载，容器重建数据不丢

## 常见错误与反例

- **反例 1**：把 `DB_PASSWORD: 123456`、`JWT_SECRET: xxx` 硬编码写进 `docker-compose.yml` 或 Helm values 并提交仓库。
  正确做法：Compose 用 `${DB_PASSWORD:?}` 环境变量引用，Helm 用 `--set` 或 Secret 注入。
- **反例 2**：前端容器只放 `index.html` 未配 SPA fallback，刷新 `/activity/1` 直接 404。
  必须配置 `try_files $uri $uri/ /index.html;`。
- **反例 3**：`docker compose up` 后立刻访问后端报连接拒绝——未等 MySQL 健康检查通过。
  compose 中 backend 依赖 `condition: service_healthy` 即可。
- **反例 4**：`docker compose` 端口冲突未检查就反复重启；先跑 `deploy_check.py` 定位是哪个端口被占用。