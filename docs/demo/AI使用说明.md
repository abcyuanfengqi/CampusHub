# AI 使用说明

本项目在开发过程中使用 AI 工具（豆包 / Doubao 办公模式 AI Agent，配合 IDEA、VS Code 本地环境）辅助完成需求分析、架构设计、编码实现、测试与文档撰写。以下说明 AI 的使用方式、生成内容占比、人工修正案例与最终声明，符合任务书第十二章学术诚信与 AI 使用规范。

## 一、使用的工具清单与主要用途

| 工具 | 用途 |
|---|---|
| 豆包（Doubao 办公模式 AI Agent，Windows 桌面端） | 需求梳理、五视图与 ADR 初稿、代码骨架生成、单元测试生成、调试排错（Maven/前端构建报错、SQL 报错）、文档排版与 PDF 导出脚本、Skill 包与脚本编写、代码审查与缺陷修复 |
| IntelliJ IDEA（本地） | 后端代码阅读、运行 Spring Boot、断点调试、Git 提交；AI 生成的代码均在此实际运行验证 |
| VS Code（本地） | 前端代码阅读与 Vue 页面运行、`npm run build` 构建验证 |
| MySQL / Redis / RabbitMQ 本地服务、PowerShell/curl | 真实接口回归、EXPLAIN 慢 SQL 验证、数据核对 |
| Git / GitHub | 版本管理（41 次提交，覆盖 12 周以上）、GitHub Actions CI |

## 二、AI 生成内容占源码的大致比例

- **代码**：约 **65%** 的源码（后端 entity/mapper/controller/service 骨架、前端页面模板、单元测试用例、构建脚本）由 AI 生成初稿，再由本人阅读、修改、调试并验证后合入；约 35% 为本人编写或大幅改写（如业务规则、并发控制细节、前端状态管理、配置与部署脚本）。
- **文档**：架构设计说明书、五视图明细、ADR、Skill 包与提交清单约 **70%** 由 AI 生成初稿，本人逐条核对数字、事实与代码一致性后定稿。
- **架构决策**：技术选型、模块划分、并发与异步方案等核心架构决策均由本人确认并对备选方案做出取舍，AI 仅提供候选与论证素材。

## 三、AI 生成但经本人修正的具体案例（初版 → 终版对比）

### 案例 1：MQ 消费者数字类型转换 —— "异步通知链路从未跑通"

- **AI 初版**：`NotificationConsumer` 中直接强转 `(Long) payload.get("userId")`。
- **问题发现**：本地用真实 RabbitMQ 走完「报名 → publish → 消费」后，日志出现 `ClassCastException: Integer cannot be cast to Long`。原因是载荷经 Jackson 序列化再反序列化后，小整数被还原为 `Integer`；异常发生在监听线程被吞掉，接口仍返回 200，消息实际进了死信队列。
- **本人终版**：在 `DomainEvent` 中新增 `getLong(String key)` 走 `Number.longValue()` 兼容 `Integer/Long/字符串数字`，消费者改为 `event.getLong("userId")`，并补充 `NotificationConsumerTest`（Integer 载荷用例）与真机回归。
- **反思**：AI 只按类型声明写代码，没有考虑跨进程序列化的类型退化；必须用真实中间件验证而不能只信编译通过。

### 案例 2：活动报名 Redis 名额的"幽灵占位"

- **AI 初版**：`register()` 在 `@Transactional` 内直接 `redisTemplate.opsForValue().increment(countKey)`，名额满或后续 DB 异常时只抛异常，未归还 Redis 计数。
- **问题发现**：在真机复现"库里没有报名记录、名额却被吃掉"；另外 Redis 重启后 key 缺失，`increment` 会从 1 开始覆盖 DB 真实人数。
- **本人终版**：注册 `TransactionSynchronization#afterCompletion`，事务未提交则 `decrement` 归还；key 缺失时先按 DB 当前人数 `setIfAbsent` 初始化再 INCR；取消报名同时回退 MySQL 与 Redis 并做负数归零；唯一键冲突捕获 `DuplicateKeyException` 转友好提示。新增 6 个相关单测（回滚归还、提交不归还、key 初始化等）。
- **反思**：AI 会写出"看起来对"的代码，但跨系统一致性需要人工设计补偿机制并测试失败路径。

### 案例 3：统计模块违反"禁止跨模块调用 Mapper"规范

- **AI 初版**：`StatServiceImpl` 直接注入 user/club/activity/secondhand 四个模块的 Mapper 做聚合查询，违反了逻辑视图 L8 与开发规范。
- **本人终版**：新建 `StatMapper`，把全部聚合 SQL 收口到统计模块自己的 Mapper；趋势查询改为"最近 N 天"（原为最早 N 天）；新增 Redis 60s 缓存与失败回退查库；同时把缺失的二级索引补进 `init.sql`（16 表 20 个二级索引 + 6 个唯一键）。
- **反思**：AI 倾向"最快能跑"的实现，架构约束必须由 Skill/检查脚本固化（本项目 `check_layering.py`）才能阻止违规代码。

### 案例 4（补充）：改密后旧 Token 仍有效 —— 时间戳方案的边界漏判

- **AI 初版**：用"Token 签发时间早于改密时间"判定 Token 失效（秒级）。
- **问题发现**：真机自动化回归时，登录与改密发生在同一秒内，`iat == changedAt` 导致旧 Token 仍被放行。
- **本人终版**：在 JWT 载荷增加 `tv`（Token 版本号）claim，改密时 `bumpTokenVersion` 自增，拦截器精确比对版本号；同时补齐禁用标记、角色覆盖两类 Redis 状态。新增 4 个单测并通过真机 401 回归。
- **反思**：时间窗口类方案存在边界竞态，应使用版本号/序号等确定性方案。

### 案例 5（补充）：AI 生成的架构图为旧版 9 模块，与 12 模块不一致

- **AI 初版**：绘图脚本中 L1 外部系统写为"对象存储/短信/统一认证"，L2 为"9 大模块 × 4 子功能"，L3 为"Redis 5.0 缓存/验证码"。
- **本人终版**：逐张核对后修正为 MySQL/Redis/RabbitMQ、12 个一级模块（M1–M12）、`计数/签到码/限流` 等最新表述，并重新生成 PNG；同时提供 11 个 `.puml` 可编辑源文件，主说明书 v2.1 嵌入带编号图题的图与文字解读。
- **反思**：图与代码一样会过期，需要"代码→文档反向同步"（`arch-doc-sync` Skill 与 `scan_controllers.py`）定期核对。

## 四、AI 生成内容的核验方式

- 后端：`mvn test`（74 用例 0 失败，JaCoCo 覆盖率报告）+ 真实 HTTP 接口回归（登录/报名/签到/审批/收藏/评论/看板/越权 8 类）+ `scripts/api_contract_test.py`（90/90 操作，覆盖率 100%）。
- 前端：`npm run build` 构建闭合 + 浏览器实际访问走查。
- 数据库：`init.sql` + `seed.sql` 导入后查库核对中文、行数、索引；`EXPLAIN` 验证索引效果。
- 文档：五视图逐项对照任务书清单（L1–L9 / D1–D8 / V1–V10 / R1–R10 / P1–P9），20 条追溯矩阵与代码位置逐条核对；图与代码中的模块数、版本号、测试数统一为最新事实（12 模块 / 17 页面 / 74 用例 / 90 操作 / 41 次提交）。
- 版本管理：每次 AI 修改均经本人审阅后通过 Git 提交，提交信息按 Conventional Commits 规范书写。

## 五、声明

1. 本项目的核心架构决策（技术选型、模块划分、状态机、并发控制与异步方案）由本人独立做出，AI 仅提供备选方案、论证素材与初稿代码；
2. 本人已阅读、理解并能解释全部提交代码（答辩现场可接受任意模块的代码走查与提问）；
3. 所有引用的外部资料均在 `docs/参考文献.md` 中标注，未整段复制他人或 AI 生成内容而不加改写与验证；
4. 未虚构部署地址、演示数据或压测结果：本机部署验证记录、压测数据（20/50 并发 QPS 与延迟）与 JaCoCo 覆盖率均为 2026-12-18 同步核对值。

**作者：杜锦超（学号 S26051421）　日期：2026-12-18**