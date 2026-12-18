# CampusHub 校园服务中心

大学生综合服务平台 —— 社团管理、竞赛组队、活动组织、二手闲置、失物招领、消息通知、数据看板一站式服务。

**软件体系架构课程大作业**：采用五视图方法（逻辑/数据/开发/运行/物理视图）设计，含 8 条 ADR 架构决策记录。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17（17.0.12）、Spring Boot 3.2.5、MyBatis-Plus 3.5.5、jjwt 0.12.6、Spring Security + BCrypt |
| 存储 | MySQL 8.0（19 张表）、Redis（开发 5.0.14 / 容器 7；活动名额原子扣减 / 签到码 / 登录限流 / 看板缓存 / MQ 幂等） |
| 消息 | RabbitMQ 3.12（活动报名、社团审批与入社、组队、二手成交与预约、失物认领异步通知 + 死信队列） |
| 前端 | Vue 3.5.43、Vite 8.3.0、Element Plus 2.14.6、Pinia 4.0.3、Vue Router 5.3.1、Axios 1.20.0、ECharts 6.1.0 |
| 文档 | SpringDoc OpenAPI（Swagger UI） |
| 部署 | Docker Compose 一键编排（MySQL/Redis/RabbitMQ/后端/前端 Nginx） |

## 项目结构

```
CampusHub/
├── backend/                     # 后端工程（Spring Boot 3）
│   ├── Dockerfile               # 后端多阶段构建镜像
│   └── src/main/java/com/campushub/
│       ├── common/              # 公共层：Result/BusinessException、UserContext、
│       │                        #   JwtAuthInterceptor、@RequireRole+AOP、@AuditLog+AuditLogAspect、
│       │                        #   DomainEvent+EventPublisher、audit/操作日志 Mapper
│       ├── config/              # WebConfig(拦截器+静态资源映射)、RabbitConfig、MybatisPlusConfig、
│       │                        #   SecurityConfig(BCrypt)、ScheduledTasks、JacksonConfig
│       └── modules/             # 12 个业务/支撑模块
│           ├── user/            # M1 用户与权限（登录注册/JWT/个人资料/改密/管理员用户管理）
│           ├── club/            # M2 社团（创建审批/入社申请-社长审批/成员/动态）
│           ├── competition/     # M3 竞赛组队（建队/满员控制/解散/踢人）
│           ├── activity/        # M4 活动（状态机/Redis防超卖/动态签到码/名单）
│           ├── notify/          # M5 消息通知（站内信/公告/RabbitMQ 消费者）
│           ├── secondhand/      # M6 二手闲置（ON_SALE→RESERVED→SOLD，多图/成色/留言）
│           ├── lostfound/       # M7 失物招领（PENDING→CLAIMED→RESOLVED，30 天自动归档）
│           ├── file/            # M8 文件管理（白名单上传 + /uploads 静态映射）
│           ├── stat/            # M9 数据看板（StatMapper 单模块 SQL + Redis 缓存 60s）
│           ├── favorite/        # 收藏（活动/二手/失物）
│           ├── comment/         # 评论（活动/二手/社团动态）
│           └── admin/           # 管理后台（操作审计日志查询）
├── frontend/                    # 前端工程（Vue 3 + Element Plus + ECharts）
│   ├── Dockerfile / nginx.conf  # 前端镜像与 Nginx 反向代理
│   └── src/
│       ├── api/                 # 接口封装
│       ├── views/               # 17 个页面（16 个功能页 + 404；登录/注册/首页/搜索/社团/竞赛/活动/二手/失物/消息/看板/管理后台/个人中心/详情页等）
│       ├── components/          # ImageUpload / CoverBox 通用组件
│       ├── stores/              # Pinia（useUserStore / useNotifyStore）
│       ├── layouts/             # 主布局（可折叠侧边栏 + 面包屑 + 全局搜索 + 未读铃铛）
│       ├── router/              # 路由（登录守卫 + 角色守卫 + 404）
│       └── utils/request.js     # axios 封装（JWT Bearer + 401 清理并跳转登录）
├── docs/                        # 课程文档
│   ├── architecture/            # 五视图架构文档（19 份编号 md + 14 张 PNG + 11 个 puml + 8 条 ADR）
│   ├── api/                     # OpenAPI 规范（openapi.json / openapi.yaml / README.md）
│   ├── demo/                    # 功能演示手册、测试报告、项目开发AI提示词记录、18 张最新运行截图、模块说明、项目全景图
│   ├── skills/                  # 开发用 AI-Skill 包（5 个，含可执行脚本与模板）
│   ├── sql/init.sql             # 建库建表 SQL（19 张表）
│   ├── sql/seed.sql             # 演示种子数据（11 账号 / 9 社团 / 8 活动 / 5 竞赛 / 12 二手 / 8 失物 / 14 天统计）
│   └── 需求规格说明书.md
├── scripts/                     # api_contract_test.py（Controller↔OpenAPI 契约，100%）、load_test.py（压测）
├── deploy/helm/campushub/       # Helm Chart（Secret/Deployment/Service/PVC/HPA/Ingress）
├── .github/workflows/ci.yml     # GitHub Actions：后端测试+JaCoCo、前端构建、API 契约
├── docker-compose.yml           # 全栈一键编排
└── README.md
```

## 环境要求

- JDK 17+、Maven 3.8+
- Node.js 20.19+（推荐 22 LTS；Vite 8 要求，npm）
- MySQL 8.0（端口 3306，库 campus_hub）
- Redis（端口 6379）
- RabbitMQ（端口 5672，默认 guest/guest）

## 配置与环境变量

配置拆分为 **profile**：`application.yml`（公共配置）+ `application-dev.yml`（本地开发默认值）+ `application-prod.yml`（生产，敏感项全部来自环境变量、无默认值，缺失即启动失败）。
默认激活 `dev`，生产通过 `SPRING_PROFILES_ACTIVE=prod` 切换。

| 环境变量 | 默认值（dev） | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/campus_hub?...` | 数据库连接串 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号密码 |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis 地址 |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` | RabbitMQ 地址 |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` | RabbitMQ 账号 |
| `JWT_SECRET` | 内置开发密钥 | JWT 签名密钥（**生产必须覆盖**） |
| `JWT_EXPIRE` | `7200000`（2 小时） | Token 有效期（毫秒） |
| `FILE_UPLOAD_DIR` | `./uploads` | 文件上传目录 |

完整说明见 [docs/环境变量配置.md](docs/环境变量配置.md)。

## 安全与工程质量

| 类别 | 实现 |
|---|---|
| 密码存储 | BCrypt 加盐哈希（`BCryptPasswordEncoder`）；历史 MD5 账号登录成功后自动原地升级为 BCrypt |
| 接口鉴权 | JWT 拦截器校验 Token + `@RequireRole` 切面校验角色；资源归属校验（活动组织者 / 二手卖家 / 失物发布人 / 文件上传者 / 社长） |
| 登录态即时失效 | Redis 记录禁用标记 / 角色覆盖 / Token 版本号：禁用账号与改密后的旧 Token 立即 401，管理员改角色无需重新登录即生效 |
| 隐私保护 | 查看他人资料隐藏邮箱/手机号/学号；活动草稿仅组织者与管理员可见，不进入公开列表 |
| 登录限流 | Redis 计数 `auth:login:fail:{username}`，失败 5 次锁定 15 分钟；锁定期间不查库；用户不存在与密码错误同一提示，防账号枚举 |
| 并发控制 | 活动报名 Redis 原子计数 + 事务回滚补偿 + DB 唯一键兜底；报名 key 缺失时按 DB 人数初始化；二手预约条件更新 `WHERE status='ON_SALE'`；竞赛入队条件更新 `member_count < max_members` |
| 签到核销 | 组织者生成 6 位动态签到码存 Redis（10 分钟 TTL），学生签到时必须校验 |
| 上传安全 | 后缀 + Content-Type 双白名单（jpg/jpeg/png/webp/gif/pdf）；`/uploads/**` 静态映射；删除校验归属 |
| 异步可靠 | RabbitMQ 事件在事务 `afterCommit` 后发送；消费者用 Redis SETNX + TTL 做幂等；失败进入死信队列 |
| 审计 | `@AuditLog` + AOP 切面自动写入 `operation_log`，管理后台可查 |
| 可观测与限流 | 全局限流/防重（登录）、分页上限 100、全局异常分类处理、Token 过期/无效区分 |
| 单元测试 | 8 个测试类 74 个用例，JUnit 5 英文方法名 + `@DisplayName` 中文说明 |

## 快速启动

### 1. 初始化数据库

```bash
mysql -uroot -p123456 < docs/sql/init.sql   # 建库建表 + 基础账号
mysql -uroot -p123456 < docs/sql/seed.sql   # 演示种子数据（可选，强烈建议）
```

### 2. 启动后端的三种方式

- 方式 A（IDEA）：打开 `backend` 目录，运行 `CampusHubApplication`
- 方式 B（命令行）：`cd backend && mvn spring-boot:run`
- 方式 C（Docker）：`docker compose up -d --build`（一键拉起 MySQL/Redis/RabbitMQ/后端/前端）

- API 前缀：`http://localhost:8080/api`
- Swagger 文档：`http://localhost:8080/api/swagger-ui/index.html`

### 3. 启动前端

```bash
cd frontend
npm install
npm run dev      # http://localhost:5173
```

### 4. 演示账号（密码均为 `123456`）

| 用户名 | 角色 | 说明 |
|---|---|---|
| `admin` | 管理员 | 审批社团、数据看板、管理后台、发布公告 |
| `leader1` / `leader2` / `leader3` | 社长 | 管理社团、审批入社申请 |
| `student1` ~ `student6` | 学生 | 报名活动、发布二手/失物、组队等 |
| `student` | 学生 | 基础演示账号 |

### 5. 运行单元测试

```bash
cd backend
mvn test
```

74 个测试用例，共 8 个测试类（JWT、参数校验、登录限流与 BCrypt/改密失效/隐私脱敏、社团招新审批流与越权、活动状态机/签到码/名额回滚/草稿可见性、失物状态机与越权、MQ 消费者与失败重试释放幂等键）。`mvn test` 同时生成 JaCoCo 覆盖率报告 `backend/target/site/jacoco/index.html`。

一键质量门禁（单测 + API 契约 + 前端构建）：`python docs/skills/campus-test-and-quality/scripts/run_quality_gate.py`；部署自检：`python docs/skills/campus-deploy/scripts/deploy_check.py`。

## 架构设计

详见 [docs/architecture/README-五视图总索引.md](docs/architecture/README-五视图总索引.md) 与 [docs/架构设计说明书.md](docs/架构设计说明书.md)：

- **五视图**：逻辑视图（L1–L9）、数据视图（D1–D8）、开发视图（V1–V10）、运行视图（R1–R10）、物理视图（P1–P9）
- **8 条 ADR**：技术栈、前后端分离、数据存储、缓存策略、认证授权、异步消息、部署形态、模块划分
- **14 张图**：系统上下文、功能结构、容器、分层、领域模型、时序、ER、部署拓扑、运行状态、模块依赖、JaCoCo 覆盖率、云端网络/系统架构图（同时提供 11 个 PlantUML 源文件）
- **交付文档**：架构设计说明书 DOCX/PDF、前后端开发架构设计说明书 DOCX/PDF、需求规格说明书、云端部署方案与预算、功能演示手册、测试案例与测试结果汇总、项目开发 AI 提示词记录（需求/架构/数据库/前后端/测试/部署/文档 9 章）、答辩 PPTX/PDF（均位于 `docs/` 下，2026-12-18 由当前代码与实机运行截图重新生成）

## 作者

研一学生 · 软件体系架构课程大作业 · 长春理工大学