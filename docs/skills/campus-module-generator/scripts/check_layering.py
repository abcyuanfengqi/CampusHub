# -*- coding: utf-8 -*-
"""
分层依赖校验脚本。
规则：
1. Controller 不得直接依赖 Mapper（必须经过 Service 层）。
2. 领域层 entity 不得依赖 Spring / Web 框架注解。
发现违规时退出码为 1，可接入 CI 或提交前检查。

用法：
  python check_layering.py [--root 项目根目录]
"""
import argparse
import sys
from pathlib import Path

JAVA_BASE = Path('backend/src/main/java/com/campushub/modules')


def main():
    parser = argparse.ArgumentParser(description='校验分层依赖约束')
    parser.add_argument('--root', default=None)
    args = parser.parse_args()
    root = Path(args.root) if args.root else Path(__file__).resolve().parents[3]

    violations = []
    for java_file in (root / JAVA_BASE).rglob('*.java'):
        rel = java_file.relative_to(root)
        text = java_file.read_text(encoding='utf-8')
        parts = java_file.parts

        if 'controller' in parts:
            if 'mapper.' in text or 'Mapper ' in text or 'Mapper;' in text:
                violations.append('%s -> Controller 直接依赖 Mapper，违反分层约束' % rel)

        if 'entity' in parts:
            banned = ('org.springframework', 'jakarta.servlet', 'org.springframework.web')
            if any(b in text for b in banned):
                violations.append('%s -> 领域层依赖 Spring/Web 框架注解' % rel)

    if violations:
        print('发现 %d 个分层违规：' % len(violations))
        for v in violations:
            print('  ' + v)
        sys.exit(1)

    print('分层校验通过，未发现违规。')


if __name__ == '__main__':
    main()
