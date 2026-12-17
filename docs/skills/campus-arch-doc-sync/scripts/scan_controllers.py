# -*- coding: utf-8 -*-
"""
接口扫描脚本。
扫描全部 *Controller.java，提取类级/方法级映射路径与 @RequireRole 权限，
输出接口清单 JSON；提供 --baseline 时输出与基线的差异。

用法：
  python scan_controllers.py --out endpoints.json
  python scan_controllers.py --baseline old_endpoints.json
  python scan_controllers.py --format md
"""
import argparse
import json
import re
from pathlib import Path

JAVA_BASE = Path('backend/src/main/java/com/campushub/modules')
HTTP_VERBS = ('Get', 'Post', 'Put', 'Delete')

CLASS_MAPPING_RE = re.compile(r'@RequestMapping\s*\(\s*(?:value\s*=\s*)?"([^"]*)"')
METHOD_RE = re.compile(
    r'@(Get|Post|Put|Delete)Mapping\s*(?:\(\s*(?:value\s*=\s*)?"([^"]*)")?')
ROLE_RE = re.compile(r'@RequireRole\s*\(\s*"([^"]+)"')


def join_path(base: str, sub: str) -> str:
    if not base:
        return sub or '/'
    if not sub:
        return base
    return base.rstrip('/') + '/' + sub.lstrip('/')


def scan(root: Path):
    endpoints = []
    for controller in (root / JAVA_BASE).rglob('*Controller.java'):
        text = controller.read_text(encoding='utf-8')
        class_match = CLASS_MAPPING_RE.search(text)
        base = class_match.group(1) if class_match else ''
        module = controller.relative_to(root / JAVA_BASE).parts[0]
        matches = list(METHOD_RE.finditer(text))
        for idx, match in enumerate(matches):
            verb, sub_path = match.group(1), match.group(2) or ''
            # 从映射注解到本方法体左大括号之间查找角色注解，不会越到下一个方法
            body_open = text.index('{', match.end())
            role_match = ROLE_RE.search(text[match.start():body_open])
            # 兼容注解写在映射注解上方的情况：在上一个方法体结束之后查找
            if not role_match and idx > 0:
                prev_close = text.rfind('}', 0, match.start())
                role_match = ROLE_RE.search(text[prev_close + 1:match.start()])
            endpoints.append({
                'module': module,
                'method': verb.upper(),
                'path': join_path(base, sub_path),
                'role': role_match.group(1) if role_match else None,
                'source': str(controller.relative_to(root)).replace('\\', '/'),
            })
    return endpoints


def diff(baseline, current):
    base_keys = {(e['method'], e['path']) for e in baseline}
    cur_keys = {(e['method'], e['path']) for e in current}
    return {
        'added': sorted(cur_keys - base_keys),
        'removed': sorted(base_keys - cur_keys),
        'unchanged': sorted(base_keys & cur_keys),
    }


def main():
    parser = argparse.ArgumentParser(description='扫描 Controller 生成接口清单')
    parser.add_argument('--root', default=None)
    parser.add_argument('--out', help='JSON 输出文件；不指定则打印到标准输出')
    parser.add_argument('--baseline', help='历史接口清单 JSON，用于输出差异')
    parser.add_argument('--format', choices=('json', 'md'), default='json')
    args = parser.parse_args()

    root = Path(args.root) if args.root else Path(__file__).resolve().parents[3]
    endpoints = scan(root)

    if args.baseline:
        old = json.loads(Path(args.baseline).read_text(encoding='utf-8'))
        result = diff(old, endpoints)
        print(json.dumps(result, ensure_ascii=False, indent=2))
        return

    if args.format == 'md':
        print('| 模块 | 方法 | 路径 | 权限 |')
        print('|---|---|---|---|')
        for e in endpoints:
            print('| %s | %s | %s | %s |' %
                  (e['module'], e['method'], e['path'], e['role'] or '-'))
        return

    payload = json.dumps(endpoints, ensure_ascii=False, indent=2)
    if args.out:
        Path(args.out).write_text(payload, encoding='utf-8')
        print('已写入 %d 个接口到 %s' % (len(endpoints), args.out))
    else:
        print(payload)


if __name__ == '__main__':
    main()
