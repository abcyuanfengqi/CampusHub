# -*- coding: utf-8 -*-
"""
campus-project-scaffold 渲染脚本。
按模块名渲染 templates/ 下的代码模板，生成后端 5 个文件与前端 2 个文件。

用法：
  python scaffold.py --module notice --entity Notice --table notice [--root 项目根目录] [--force]
"""
import argparse
from pathlib import Path

# 模板文件 -> 输出相对路径（相对项目根目录）
OUTPUT_MAP = {
    'Entity.java.tpl': 'backend/src/main/java/com/campushub/modules/{module}/entity/{Entity}.java',
    'Mapper.java.tpl': 'backend/src/main/java/com/campushub/modules/{module}/mapper/{Entity}Mapper.java',
    'Service.java.tpl': 'backend/src/main/java/com/campushub/modules/{module}/service/{Entity}Service.java',
    'ServiceImpl.java.tpl': 'backend/src/main/java/com/campushub/modules/{module}/service/impl/{Entity}ServiceImpl.java',
    'Controller.java.tpl': 'backend/src/main/java/com/campushub/modules/{module}/controller/{Entity}Controller.java',
    'api.js.tpl': 'frontend/src/api/{module}.js',
    'List.vue.tpl': 'frontend/src/views/{Module}List.vue',
}


def pascal_case(name: str) -> str:
    return name[:1].upper() + name[1:]


def render(text: str, tokens: dict) -> str:
    for key, value in tokens.items():
        text = text.replace('{{' + key + '}}', value)
    return text


def main():
    parser = argparse.ArgumentParser(description='生成 CampusHub 业务模块骨架')
    parser.add_argument('--module', required=True, help='模块名（小写，如 activity）')
    parser.add_argument('--entity', required=True, help='实体类名（PascalCase，如 Activity）')
    parser.add_argument('--table', required=True, help='数据库表名，如 activity')
    parser.add_argument('--root', default=None, help='项目根目录，默认取脚本上两级再上两级')
    parser.add_argument('--force', action='store_true', help='允许覆盖已存在文件')
    args = parser.parse_args()

    # 脚本位于 <root>/docs/skills/campus-project-scaffold/scripts/
    root = Path(args.root) if args.root else Path(__file__).resolve().parents[3]
    tpl_dir = Path(__file__).resolve().parents[1] / 'templates'

    tokens = {
        'module': args.module,
        'Entity': args.entity,
        'entity': args.entity[:1].lower() + args.entity[1:],
        'Module': pascal_case(args.module),
        'table': args.table,
    }

    created = []
    for tpl_name, out_pattern in OUTPUT_MAP.items():
        rel_out = out_pattern.format(**tokens)
        out_path = root / rel_out
        if out_path.exists() and not args.force:
            print('跳过（已存在，加 --force 可覆盖）: %s' % rel_out)
            continue
        out_path.parent.mkdir(parents=True, exist_ok=True)
        tpl_text = (tpl_dir / tpl_name).read_text(encoding='utf-8')
        out_path.write_text(render(tpl_text, tokens), encoding='utf-8')
        created.append(rel_out)

    print('已生成 %d 个文件：' % len(created))
    for f in created:
        print('  ' + f)


if __name__ == '__main__':
    main()
