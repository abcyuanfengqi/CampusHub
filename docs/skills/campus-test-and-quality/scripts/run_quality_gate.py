#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
CampusHub 质量门禁脚本（测试与质量保障 Skill 的可执行资产）

依次执行三道门禁：
  1) 后端单元测试：mvn test，统计 surefire 报告用例数；
  2) API 契约测试：scripts/api_contract_test.py（Controller 路由 ↔ openapi.yaml，覆盖率 ≥ 80%）；
  3) 前端生产构建：npm run build。

任一失败 → 退出码非 0。用法：
  python docs/skills/campus-test-and-quality/scripts/run_quality_gate.py
  python docs/skills/campus-test-and-quality/scripts/run_quality_gate.py --skip-frontend
"""
import argparse
import os
import re
import subprocess
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[4]
BACKEND = ROOT / 'backend'
FRONTEND = ROOT / 'frontend'
CONTRACT = ROOT / 'scripts' / 'api_contract_test.py'
MVN = os.environ.get('MVN_CMD', 'mvn')
NPM = os.environ.get('NPM_CMD', 'npm')


def run(cmd, cwd):
    print('\n>>> [%s] %s' % (cwd.name, ' '.join(cmd)))
    proc = subprocess.run(cmd, cwd=str(cwd), capture_output=True, text=True,
                          encoding='utf-8', errors='replace')
    tail = (proc.stdout or '')[-1500:] + (proc.stderr or '')[-800:]
    print(tail.strip())
    return proc.returncode


def summarize_surefire():
    d = BACKEND / 'target' / 'surefire-reports'
    total = fails = 0
    if d.exists():
        for f in d.glob('*.txt'):
            m = re.search(r'Tests run: (\d+), Failures: (\d+), Errors: (\d+)',
                          f.read_text(encoding='utf-8', errors='ignore'))
            if m:
                total += int(m.group(1))
                fails += int(m.group(2)) + int(m.group(3))
    return total, fails


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--skip-frontend', action='store_true')
    args = ap.parse_args()

    failures = []

    # ---- 门禁 1：后端单元测试 ----
    if run([MVN, '-q', 'test'], BACKEND) != 0:
        failures.append('后端 mvn test 失败')
    total, fl = summarize_surefire()
    print('后端用例统计: Tests run=%d, Failures+Errors=%d' % (total, fl))
    if fl:
        failures.append('存在失败用例 %d 个' % fl)

    # ---- 门禁 2：API 契约测试 ----
    if run([sys.executable, str(CONTRACT), '--min', '80'], ROOT) != 0:
        failures.append('API 契约测试未通过（覆盖率 < 80% 或存在未登记端点）')

    # ---- 门禁 3：前端构建 ----
    if not args.skip_frontend:
        if run([NPM, 'run', 'build'], FRONTEND) != 0:
            failures.append('前端 npm run build 失败')

    print('\n========== 质量门禁汇总 ==========')
    if failures:
        for f in failures:
            print('FAIL:', f)
        return 1
    print('PASS: 后端 %d 个用例全部通过，API 契约覆盖率达标，前端构建成功' % total)
    return 0


if __name__ == '__main__':
    sys.exit(main())