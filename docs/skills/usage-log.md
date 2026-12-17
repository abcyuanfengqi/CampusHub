# Skill 使用日志（usage-log）

> 记录项目开发过程中对 5 个 Skill 的真实使用情况（任务书要求 ≥5 次，当前 8 条）。每条包含：日期 / 场景 / AI 生成了什么 / 我修改了什么 / 为什么 / 反思。

| # | 日期 | Skill | 场景 | AI 生成了什么 | 我修改了什么 / 为什么 | 反思（迭代） |
|---|---|---|---|---|---|---|
| 1 | 2026-10-28 | campus-project-scaffold | 按模板生成 `activity` 模块骨架 | entity/mapper/service/impl/controller + `api/activity.js` + `ActivityList.vue` + 路由菜单 | ① 在 service 中补了状态机校验（DRAFT→PUBLISHED→REGISTERING→IN_PROGRESS→FINISHED）并加 `@Transactional`；② 报名方法改为 Redis 计数 + 唯一键兜底（模板默认只做 DB 查重，会超卖）；③ 模块名 `activity` 与模板占位符 `{{module}}` 大小写不一致，手工修正 | 在 SKILL.md 中补充"状态机模块必须生成合法流转校验与事务边界"约束，并给 `Entity.java.tpl` 增加 `status` 注释模板 |
| 2 | 2026-10-28 | campus-module-generator | 参考 `club` 复刻 `competition` 模块 | Competition/CompetitionTeam/TeamMember 实体与全链路代码 + 前端页面 | ① 生成代码只做了简单重复检查，我改为条件更新 `WHERE member_count < max_members` 防并发超员；② 新增 `countUserTeamsInCompetition` 保证一人一赛一队；③ `check_layering.py` 报 2 处 Controller 直接调用 Mapper，已改为经 Service 调用 | 把"并发写必须条件更新"写入 `transition.java.tpl` 注释与自检清单 |
| 3 | 2026-10-28 | campus-module-generator | 参考 `activity` 生成 `secondhand` 模块 | 二手模块全链路 + 前端页面 | ① 预约/成交改为条件更新 `WHERE status='ON_SALE'/'RESERVED'` 防止抢拍并发；② 成交事件改为事务 afterCommit 后发送，避免回滚仍发通知；③ 补充成色枚举与价格非负校验 | 在 Skill 自检清单增加"状态机流转是否用条件 UPDATE 实现" |
| 4 | 2026-10-28 | campus-module-generator | 参考 `secondhand` 生成 `lostfound` 模块 | 失物模块全链路 + 前端页面 | ① 增加 `contact` 字段与认领自己拦截；② `resolve` 增加仅发布人/管理员权限；③ 增加 30 天超期自动归档定时任务（`archiveExpired`） | 把"归属校验必须显式存在"列为生成后必查项 |
| 5 | 2026-10-28 | campus-arch-doc-sync | 扫描全部 Controller 路由，与架构文档接口清单比对 | 接口差异报告 + 文档接口清单更新 | 发现 `PUT /club/{id}/disband` 无角色注解，与 L8/R10 声明不符 → 回改代码补权限校验而不是改文档；后续新增的收藏/评论/审计/签到码等接口在 2026-12-17 重新导出 `openapi.yaml`（57→69 路径，84 操作） | 在 Skill 中增加 `api_contract_test.py` 作为 CI 卡点，防文档再次过期 |
| 6 | 2026-10-28 | campus-project-scaffold | 生成 `notify`（通知/公告 + MQ 消费者）与 `stat`（看板）模块 | 消息中心与数据看板全链路代码 | ① 消费者幂等从 `ConcurrentHashMap` 改为 Redis SETNX（24h TTL），并支持失败释放键；② `StatServiceImpl` 原注入 4 个模块 Mapper 违反规范，改为独立 `StatMapper` 聚合 SQL；③ 看板加入 Redis 60s 缓存与失败回退查库 | 总结成规则：统计/通知类模块只能访问自己的 Mapper |
| 7 | 2026-12-17 | campus-test-and-quality | 提交前跑质量门禁（单测 + 覆盖率 + 契约 + 构建） | 生成 `run_quality_gate.py` 与测试模板；运行结果为 74 用例通过、契约 100%、构建成功 | ① 初版脚本只解析 surefire 用例数，我加了 `--skip-frontend` 与覆盖率 CSV 汇总；② 把契约阈值定为 80%，低于阈值非零退出；③ CI 中补 JaCoCo artifact 上传 | 门禁必须本地与 CI 使用同一脚本，避免两套标准 |
| 8 | 2026-12-17 | campus-deploy | 本地启动自检与部署材料补齐 | 生成 `deploy_check.py`（端口/健康/Swagger 检查）与 `docker-compose.service.yml.tpl`；生成 Helm Chart（deploy/helm/campushub） | ① 初版检查脚本把前端端口写死 5173，改为 `--web-port` 可配置；② compose 模板把明文密码改为 `${DB_PASSWORD:?}` 环境变量必填；③ Helm `values.yaml` 的 secrets 默认空串并由 `fail` 校验，防默认密钥上线 | 部署类 Skill 必须内置"密钥不落默认值"检查 |

## 迭代闭环说明

- 由 #1 发现"模板缺状态机/并发处理" → 更新 `campus-project-scaffold` 约束与模板注释；
- 由 #2、#3 发现"并发写未用条件更新" → 更新 `campus-module-generator` 自检清单；
- 由 #5 发现"文档接口会过期" → 新增 `api_contract_test.py` 并接入 CI（`campus-test-and-quality`）；
- 由 #7、#8 新增两个加分 Skill，把质量门禁与部署自检固化为可执行脚本。