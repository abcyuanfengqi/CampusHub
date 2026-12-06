# CampusHub 校园服务中心

大学生综合服务平台 —— 社团管理、竞赛组队、活动组织、二手闲置、失物招领、消息通知、数据看板一站式服务。

**软件体系架构课程大作业**：采用五视图方法（逻辑/开发/运行/物理/场景）设计，含 8 条 ADR 架构决策记录。

## 技术栈

| 层 | 技术 |
|---|---|
| 后端 | Java 17、Spring Boot 3.2、MyBatis-Plus 3.5、Spring Security + JWT |
| 存储 | MySQL 8.0（19 张表）、Redis 7（活动名额原子扣减） |
| 消息 | RabbitMQ 3.12（社团审批/活动报名/二手成交异步通知 + 死信队列） |
| 前端 | Vue 3、Element Plus、Vite、Pinia、Vue Router |
| 文档 | SpringDoc OpenAPI（Swagger UI） |
| 部署 | Docker Compose（MySQL/Redis/RabbitMQ），本地进程部署应用 |

## 项目结构

```
CampusHub/
├── backend/                     # 后端工程（Spring Boot 3）
│   └── src/main/java/com/campushub/
│       ├── common/              # 公共层：Result统一响应、BusinessException、
│       │                        #   UserContext(ThreadLocal)、JwtAuthInterceptor、
│       │                        #   RequireRole注解+AOP切面、DomainEvent+EventPublisher
│       ├── config/              # WebConfig(拦截器注册)、RabbitConfig(交换机/队列/DLX)、
│       │                        #   MybatisPlusConfig(分页)、ScheduledTasks(定时)
│       └── modules/             # 9 个业务模块
│           ├── user/            # M1 用户与权限（登录注册/JWT/个人资料/管理员用户管理）
│           ├── club/            # M2 社团（创建/审批/成员/动态，CLUB_APPROVED_EVENT）
│           ├── competition/     # M3 竞赛组队（竞赛/队伍/成员，uk防重复）
│           ├── activity/        # M4 活动（状态机+Redis防超卖报名+签到+定时推进）
│           ├── notify/          # M5 消息通知（站内信/公告/RabbitMQ消费者）
│           ├── secondhand/      # M6 二手闲置（ON_SALE→RESERVED→SOLD，TRADE_EVENT）
│           ├── lostfound/       # M7 失物招领（PENDING→CLAIMED/RESOLVED）
│           ├── file/            # M8 文件管理（上传到本地目录+元数据落库）
│           └── stat/            # M9 数据看板（每日统计+管理员聚合看板）
├── frontend/                    # 前端工程（Vue 3 + Element Plus）
│   └── src/
│       ├── api/                 # 接口封装（user/club/activity/competition/modules）
│       ├── views/               # 页面（登录/注册/首页/社团/竞赛/活动/二手/失物/消息/看板/个人）
│       ├── layouts/             # 主布局（侧边栏菜单+顶栏）
│       ├── router/              # 路由（含登录守卫）
│       └── utils/request.js     # axios 封装（JWT Bearer + 401跳转）
├── docs/                        # 课程文档
│   ├── architecture/            # 五视图架构文档（12份md + 11张PNG + 8条ADR）
│   ├── skills/                  # 开发用AI-Skill包（3个 + usage-log 6次）
│   ├── sql/init.sql             # 建库建表SQL（19张表）
│   └── 需求规格说明书.md
├── docker-compose.yml           # 中间件编排（MySQL/Redis/RabbitMQ）
└── README.md
```

## 环境要求

- JDK 17+（本项目使用 D:\software\jdk17）
- Maven 3.8+
- Node.js 18+（npm）
- MySQL 8.0（端口 3306，库 campus_hub）
- Redis（端口 6379）
- RabbitMQ（端口 5672，默认 guest/guest）

## 配置与环境变量

`backend/src/main/resources/application.yml` 中的连接信息、JWT 密钥等敏感配置均支持**环境变量覆盖**，
并保留本地开发默认值（不设置环境变量时行为与原来完全一致，可直接启动）。

| 环境变量 | 默认值 | 说明 |
|---|---|---|
| `DB_URL` | `jdbc:mysql://localhost:3306/campus_hub?...` | 数据库连接串 |
| `DB_USERNAME` / `DB_PASSWORD` | `root` / `123456` | 数据库账号密码 |
| `REDIS_HOST` / `REDIS_PORT` | `localhost` / `6379` | Redis 地址 |
| `REDIS_PASSWORD` | 空 | Redis 密码 |
| `RABBITMQ_HOST` / `RABBITMQ_PORT` | `localhost` / `5672` | RabbitMQ 地址 |
| `RABBITMQ_USERNAME` / `RABBITMQ_PASSWORD` | `guest` / `guest` | RabbitMQ 账号 |
| `JWT_SECRET` | 内置开发密钥 | JWT 签名密钥（**生产必须覆盖**） |
| `JWT_EXPIRE` | `7200000`（2 小时） | Token 有效期（毫秒） |
| `FILE_UPLOAD_DIR` | `./uploads` | 文件上传目录 |

Windows PowerShell 覆盖示例（仅对当前终端生效）：

```powershell
$env:DB_PASSWORD = "你的数据库密码"
$env:JWT_SECRET  = "生产环境使用的随机长密钥"
cd backend; mvn spring-boot:run
```

完整说明见 [docs/环境变量配置.md](docs/环境变量配置.md)。

## 工程健壮性优化

课程演示之外，按生产可用标准补的四项"防线"，均已通过单元测试验证：

| 优化点 | 实现位置 | 解决的问题 |
|---|---|---|
| 服务端参数校验 | `LoginDTO` / `RegisterDTO` + `AuthController` 的 `@Valid` | 前端校验可被 curl/Postman 绕过，空用户名、3 位密码、非法手机号现在在入 Service 前就被拦下，返回 400 + 中文提示 |
| 全局异常分类处理 | `GlobalExceptionHandler` | 补齐 JSON 解析失败、缺参、类型不匹配、405、404、文件超限等分支；业务异常降为 `warn`，兜底异常只回统一提示，不外泄堆栈 |
| 分页上限保护 | `MybatisPlusConfig#setMaxLimit(100)` | 防止 `size=100000` 一次捞全表拖垮数据库，超过 100 条自动截断 |
| Token 失效区分 | `JwtAuthInterceptor` | 过期返回"登录已过期，请重新登录"，篡改/损坏返回"Token 无效"，前端提示更准确 |

> 说明：密码仍为 MD5（与 `docs/sql/init.sql` 种子账号一致），生产环境应改为 BCrypt 并加盐；这是已知的课程项目取舍，未在本次改动。

## 一致性与安全优化（第二轮）

第一轮解决的是"输入不干净会崩"，这一轮解决的是"并发与异步场景下数据会不会不一致"。
六项改动全部由真机复现的问题驱动，不是纸面优化：

| 优化点 | 实现位置 | 解决的问题 |
|---|---|---|
| 登录失败限流 | `common/security/LoginAttemptService` | Redis 计数（`auth:login:fail:{username}`，5 次 / 15 分钟），每次只发登录请求就能无限试密码的口子被堵上。锁定期内**不查库**直接拒绝，避免暴力请求压穿数据库；成功登录即清零；"用户不存在"与"密码错误"走同一失败路径、同一提示，消除账号枚举 |
| 错误码语义修正 | `ResultCode` + `UserServiceImpl#login` | 登录失败原本返回 `code:500`，会让监控把用户输错密码当成服务端故障。新增 `LOGIN_LOCKED(1005)`，密码错误改 `1002`、账号禁用改 `1004` |
| Redis 名额与事务对齐 | `ActivityServiceImpl#register` | **真 bug**：`increment` 在数据库事务内，事务回滚时 Redis 不会跟着回滚 → "库里没人报名、名额却被吃掉"的幽灵占位。改为 `TransactionSynchronization#afterCompletion` 判断，未提交就归还名额；取消报名时对 `decrement` 结果为负做归零兜底（key 过期后被重建会算出 -1） |
| 领域事件改为提交后发送 | `EventPublisher#publish` | 原来在事务内直接投递，事务回滚会造成"收到报名成功通知，但实际没报上"的假通知。改为挂在 `afterCommit` 才真正发 MQ |
| 定时状态推进去全表扫描 | `ActivityServiceImpl#updateStatusByTime`、`CompetitionServiceImpl#updateStatus` | 原来每分钟 `selectList(null)` 捞全表再逐条 `updateById`，绝大多数是白跑。改为带条件的 `UpdateWrapper` 批量更新，一条 SQL 完成，并打印流转条数 |
| MQ 消费者类型转换崩溃 | `DomainEvent#getLong` + `NotificationConsumer` | **本轮最有价值的发现**：`payload` 是 `Map<String,Object>`，经 Jackson 序列化 → RabbitMQ → 反序列化后小整数被还原成 `Integer`，消费者里 `(Long) p.get("userId")` 必然抛 `ClassCastException`。异常发生在监听线程，接口照样返回 200，消息被拒收进死信队列 —— 意味着**异步通知链路此前从未真正跑通过**。新增 `getLong()` 走 `Number.longValue()`，兼容 Integer/Long/字符串数字 |

验证方式（本地真机，非仅单测）：

- 连续 5 次错误密码 → 依次返回 `1002` 且剩余次数 4→1，第 5 次转 `1005` 提示锁定 15 分钟；第 6 次**密码正确仍返回 1005**（证明锁定判断先于密码校验）；等待或清除 key 后登录成功，计数 key 已删除。
- 走完 `创建活动 → publish → open → register`，日志顺序为「事件挂起到事务提交后发送」→「事件已发布」→「消费者处理活动报名事件」，学生端 `GET /api/notify` 能查到报名成功站内信，消费者不再抛 `ClassCastException`。

## 快速启动

### 1. 初始化数据库

用 MySQL 客户端执行 `docs/sql/init.sql`（创建 campus_hub 库与 19 张表）。
默认连接信息：`localhost:3306 / root / 123456`（可用环境变量 `DB_*` 覆盖，见上一节）。

### 2. 启动中间件（可选，已装本地服务则跳过）

```bash
docker compose up -d
```

### 3. 启动后端

```bash
cd backend
mvn spring-boot:run
```

- API 前缀：`http://localhost:8080/api`
- Swagger 文档：`http://localhost:8080/api/swagger-ui/index.html`（context-path 为 `/api`）
- 测试账号：`admin/123456`（管理员）、`student/123456`（学生），密码 MD5 存储

### 4. 启动前端

```bash
cd frontend
npm install
npm run dev
```

- 访问 `http://localhost:5173`，Vite 已配置代理转发 `/api` 到 `http://localhost:8080`

### 5. 运行单元测试

```bash
cd backend
mvn test
```

46 个测试用例（JWT / 参数校验 / 登录限流与错误码 / 社团 / 活动状态机与名额回滚 / 失物 / MQ 消费者 payload 兼容），共 8 个测试类。

## 架构设计

详见 [docs/architecture/README.md](docs/architecture/README.md)：

- **五视图**：逻辑视图（L1-L7）、开发视图（V1-V8）、运行视图（R1-R7）、物理视图（P1/P4）、场景视图（需求用例）
- **8 条 ADR**：技术栈、前后端分离、MySQL 存储、Redis 缓存、JWT 认证授权、RabbitMQ 异步、部署形态、模块划分
- **11 张架构图**：分层图、ER 图、时序图、部署图等（PIL 绘制）

## 作者

研一学生 · 软件体系架构课程大作业 · 长春理工大学
