#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
API 契约测试（自动化）：
扫描后端所有 *Controller.java 中的路由注解，与 docs/api/openapi.yaml 中登记的
(HTTP 方法, 路径) 逐一比对，计算接口文档覆盖率；覆盖率低于阈值时以非零退出码失败。

用法：
  python scripts/api_contract_test.py            # 默认阈值 80%
  python scripts/api_contract_test.py --min 90   # 自定义阈值

依赖：PyYAML（pip install pyyaml）
"""
import argparse
import re
import sys
from pathlib import Path

import yaml

ROOT = Path(__file__).resolve().parent.parent
JAVA_ROOT = ROOT / 'backend' / 'src' / 'main' / 'java' / 'com' / 'campushub'
SPEC = ROOT / 'docs' / 'api' / 'openapi.yaml'

BASE_RE = re.compile(r'@RequestMapping\(\s*(?:value\s*=\s*)?"([^"]+)"')
METHOD_RE = re.compile(
    r'@(Get|Post|Put|Delete|Patch)Mapping(?:\(\s*(?:value\s*=\s*)?"([^"]*)"[^)]*\))?')


def scan_controller_endpoints():
    """返回 {(METHOD, path)} 集合，如 ('POST', '/activity/{id}/register')"""
    endpoints = set()
    for f in sorted(JAVA_ROOT.rglob('*Controller.java')):
        src = f.read_text(encoding='utf-8')
        m = BASE_RE.search(src)
        base = m.group(1) if m else ''
        for mm in METHOD_RE.finditer(src):
            method = mm.group(1).upper()
            sub = mm.group(2) or ''
            path = (base + sub) or '/'
            endpoints.add((method, path))
    return endpoints


def load_openapi_operations():
    spec = yaml.safe_load(SPEC.read_text(encoding='utf-8'))
    ops = set()
    paths = spec.get('paths') or {}
    for path, item in paths.items():
        for method in item.keys():
            if method.lower() in ('get', 'post', 'put', 'delete', 'patch'):
                ops.add((method.upper(), path))
    return ops, len(paths)


def main():
    parser = argparse.ArgumentParser(description='Controller 路由与 OpenAPI 契约比对')
    parser.add_argument('--min', type=float, default=80.0, help='最低覆盖率阈值（百分比）')
    args = parser.parse_args()

    endpoints = scan_controller_endpoints()
    ops, path_count = load_openapi_operations()

    missing = sorted(e for e in endpoints if e not in ops)
    extra = sorted(o for o in ops if o not in endpoints)
    covered = len(endpoints) - len(missing)
    rate = covered * 100.0 / len(endpoints) if endpoints else 0.0

    print('Controller 端点数: %d' % len(endpoints))
    print('OpenAPI 路径数: %d（操作数 %d）' % (path_count, len(ops)))
    print('已登记: %d  覆盖率: %.1f%%' % (covered, rate))
    if missing:
        print('未登记到 OpenAPI 的端点:')
        for m, p in missing:
            print('  - %-6s %s' % (m, p))
    if extra:
        print('OpenAPI 中存在但 Controller 未找到的端点（可能为过期条目）:')
        for m, p in extra:
            print('  - %-6s %s' % (m, p))

    if rate + 1e-9 < args.min:
        print('FAIL: 接口文档覆盖率 %.1f%% 低于阈值 %.0f%%' % (rate, args.min))
        return 1
    print('PASS: 接口文档覆盖率 %.1f%% >= %.0f%%' % (rate, args.min))
    return 0


if __name__ == '__main__':
    sys.exit(main())