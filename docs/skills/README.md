# CampusHub 开发 Skill 包

本目录存放本项目的 5 个 AI-Skill（3 个必备 + 2 个加分），均符合任务书第五章与附录 2《开发用 AI-Skill 编写指南》要求：YAML frontmatter（name、description 写清触发场景）、正文七要素（适用场景 / 前置条件 / 执行步骤 / 强制约束 / 输出物 / 自检清单 / 常见错误与反例），并附带可执行脚本或代码模板。

| # | Skill | 类型 | 作用 | 适用场景 | 可执行资产 |
|---|---|---|---|---|---|
| 1 | `campus-project-scaffold` | 必备① | 一键生成后端模块 + 前端页面的完整骨架（entity/mapper/service/controller/API/列表页） | 新增一个业务模块时 | `scripts/scaffold.py` + 7 个 `.tpl` 模板 |
| 2 | `campus-module-generator` | 必备② | 参考已有模块复刻 CRUD 代码，含状态机/唯一键细节，生成后自动做分层校验 | 快速复刻类似模块时 | `scripts/gen_module.py`、`scripts/check_layering.py`、`templates/transition.java.tpl` |
| 3 | `campus-arch-doc-sync` | 必备③ | 扫描后端 Controller 路由，与架构文档/OpenAPI 中的接口清单比对并同步 | 代码-文档一致性维护时 | `scripts/scan_controllers.py` |
| 4 | `campus-test-and-quality` | 加分④ | 质量门禁：后端单测（含 JaCoCo）+ API 契约测试 + 前端构建 | 提交前回归、修改 Controller/OpenAPI 后 | `scripts/run_quality_gate.py`、`templates/ServiceImplTest.java.tpl` |
| 5 | `campus-deploy` | 加分⑤ | 部署自检与编排：端口/健康检查/Swagger 检查，提供 Compose 模板与 Helm 部署说明 | 启动项目、部署后验证、上云时 | `scripts/deploy_check.py`、`templates/docker-compose.service.yml.tpl` |

---

## 使用方式

1. 将对应 Skill 的 `SKILL.md` 提供给 AI（豆包 / Codex / Cursor 等），或让 AI 直接阅读 `docs/skills/<skill>/SKILL.md`。
2. 按 `SKILL.md` 的「前置条件 → 执行步骤」操作，脚本均可直接运行（Python 3.10+，标准库 + PyYAML）。
3. 每次实际使用后在 `usage-log.md` 追加一条记录（日期、场景、AI 生成了什么、我修改了什么、为什么、反思）。

快速命令：

```bash
python docs/skills/campus-test-and-quality/scripts/run_quality_gate.py   # 一键质量门禁
python docs/skills/campus-deploy/scripts/deploy_check.py                 # 部署自检
python scripts/api_contract_test.py --min 80                             # API 契约测试
python docs/skills/campus-module-generator/scripts/check_layering.py     # 分层依赖检查
```

## 与架构约束的一致性

Skill 中写死的规范与开发架构视图 V2/V7 完全一致：统一返回 `Result<T>`、异常由 `GlobalExceptionHandler` 处理、事务只在 Service 层、Controller 不直连 Mapper、模块间零编译期依赖（事件解耦）、日志使用 Slf4j、测试英文方法名 + `@DisplayName` 中文说明。`check_layering.py` 与 `api_contract_test.py` 可真正阻止 AI 生成违规代码。

## 使用日志

见 [usage-log.md](./usage-log.md)（8 条记录，含反思）。