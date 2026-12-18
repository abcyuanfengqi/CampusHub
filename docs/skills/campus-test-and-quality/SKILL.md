---
name: campus-test-and-quality
description: 在 CampusHub 项目中执行"测试与质量门禁"：当用户要求"跑一下测试/回归/质量检查/覆盖率/接口契约校验/能不能合并"，
  或修改了后端 Service、Controller 路由、OpenAPI 文档后需要验证时使用。自动运行后端单元测试（含 JaCoCo 覆盖率）、
  前端生产构建与 API 契约测试（Controller ↔ OpenAPI 覆盖率），任一卡点不通过即判定失败。
---

# campus-test-and-quality（测试与质量保障 Skill · 加分 Skill 4）

## 适用场景

- 修改后端业务代码后，提交前跑一遍回归；
- 新增/修改 Controller 接口后，确认 `docs/api/openapi.yaml` 是否同步登记；
- 答辩或提交前，需要给出可复现的测试结论与覆盖率数字。

## 前置条件

- 本机已安装 JDK 17（`JAVA_HOME`）、Maven 3.9+、Node.js 18+、Python 3.10+；
- 后端依赖 `backend/pom.xml` 已配置 `jacoco-maven-plugin`（test 阶段自动生成报告）；
- Python 侧已安装 `pyyaml`（`python -m pip install pyyaml`）。

## 执行步骤

1. 在仓库根目录运行一键质量门禁：
   ```bash
   python docs/skills/campus-test-and-quality/scripts/run_quality_gate.py
   ```
2. 脚本依次执行三道门禁，任一失败立即以非零退出码结束：
   - **门禁 1 · 后端单测**：`mvn -q test`，解析 `target/surefire-reports/*.txt` 汇总用例数；
   - **门禁 2 · API 契约**：`python scripts/api_contract_test.py --min 80`，扫描 `*Controller.java`
     路由注解与 `docs/api/openapi.yaml` 比对，覆盖率低于 80% 或存在未登记端点即失败；
   - **门禁 3 · 前端构建**：`npm run build`（在 `frontend/` 下执行）。
3. 打开 `backend/target/site/jacoco/index.html` 查看覆盖率明细（或读取 `jacoco.csv`）。
4. 将结论（用例数、覆盖率、契约覆盖率、构建结果）写入提交说明或文档。

## 本项目强制约束（违反即视为错误）

- 新增/修改任何 Controller 路由后，必须重新导出 OpenAPI（后端启动后执行）
  `python docs/api/export_openapi.py`；
- 单元测试命名：英文方法名 + `@DisplayName("中文说明")`；
- 不得为了让门禁通过而删除或跳过测试（禁用 `@Disabled` 需在提交说明中写明理由）；
- 契约覆盖率底线 **80%**，当前基线为 **100%**（90 操作 / 75 路径），只允许上升不允许下降；
- 禁止把 `target/`、`node_modules/`、`dist/` 提交进 Git。

## 输出物清单

- 终端质量门禁报告（三道门禁 PASS/FAIL 与数字）；
- `backend/target/site/jacoco/index.html` 覆盖率报告（CI 中作为 artifact 上传）；
- 失败时的问题清单（测试失败用例 / 未登记端点 / 构建报错）。

## 自检清单

- [ ] `mvn test` 全部用例通过（当前 74 个）
- [ ] `api_contract_test.py` 输出 PASS，覆盖率 ≥ 80%
- [ ] `npm run build` 成功
- [ ] 新增接口已登记到 `docs/api/openapi.yaml`
- [ ] 无 `@Disabled` 被偷偷加入

## 常见错误与反例

- **反例 1**：新增了 `/favorite` 接口但没有重新导出 OpenAPI → 契约门禁报"未登记端点"，CI 失败。
  正确做法：启动后端后执行 `docs/api/export_openapi.py` 再提交。
- **反例 2**：测试里 `Thread.sleep` 等待异步结果导致偶发失败。应使用 mock 或同步化断言。
- **反例 3**：为了跑得快只跑 `mvn -Dtest=OneTest test` 就宣称"测试全过"。
  门禁脚本必须跑全量 `mvn test`。
- **反例 4**：在 `@Transactional` 测试中直接修改数据库导致其他用例数据被污染；单元测试一律使用 Mockito，不连真实库。