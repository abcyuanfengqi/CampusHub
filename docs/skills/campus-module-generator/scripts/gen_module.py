# -*- coding: utf-8 -*-
"""
campus-module-generator 复刻脚本。
读取参考模块（如 club）的完整后端代码与前端 api 文件，按标识符替换生成目标模块，
保持分层与命名风格一致。

用法：
  python gen_module.py --ref club --target competition --ref-entity Club --target-entity Competition
  python gen_module.py --ref club --target competition --ref-entity Club --target-entity Competition --out-root 临时目录
"""
import argparse
import re
import shutil
from pathlib import Path

JAVA_BASE = Path('backend/src/main/java/com/campushub/modules')
API_BASE = Path('frontend/src/api')


def replace_tokens(text: str, ref: str, target: str,
                   ref_entity: str, target_entity: str) -> str:
    # 类名等标识符整体替换（PascalCase）
    text = text.replace(ref_entity, target_entity)
    # 模块名按单词边界替换，避免误伤包含该串的其他标识符
    text = re.sub(r'\b' + re.escape(ref) + r'\b', target, text)
    # 驼峰前缀变量：clubService -> competitionService、clubMapper -> competitionMapper
    text = re.sub(re.escape(ref) + r'(?=[A-Z])', target, text)
    return text


def main():
    parser = argparse.ArgumentParser(description='复刻参考模块生成新模块')
    parser.add_argument('--ref', required=True, help='参考模块名，如 club')
    parser.add_argument('--target', required=True, help='目标模块名，如 competition')
    parser.add_argument('--ref-entity', required=True, help='参考实体类名，如 Club')
    parser.add_argument('--target-entity', required=True, help='目标实体类名，如 Competition')
    parser.add_argument('--root', default=None, help='项目根目录（读取与写入默认同一目录）')
    parser.add_argument('--out-root', default=None, help='单独指定输出根目录（测试用）')
    parser.add_argument('--force', action='store_true')
    args = parser.parse_args()

    root = Path(args.root) if args.root else Path(__file__).resolve().parents[3]
    out_root = Path(args.out_root) if args.out_root else root

    ref_dir = root / JAVA_BASE / args.ref
    if not ref_dir.exists():
        raise SystemExit('参考模块不存在: %s' % ref_dir)
    target_dir = out_root / JAVA_BASE / args.target
    if target_dir.exists() and not args.force:
        raise SystemExit('目标模块已存在，加 --force 覆盖: %s' % target_dir)

    created = []
    for src in ref_dir.rglob('*'):
        if src.is_dir():
            continue
        rel = src.relative_to(ref_dir)
        # 路径中的模块名与实体类名替换
        rel_str = str(rel).replace(args.ref_entity, args.target_entity)
        rel_str = re.sub(r'\b' + re.escape(args.ref) + r'\b', args.target, rel_str)
        rel_str = re.sub(re.escape(args.ref) + r'(?=[A-Z])', args.target, rel_str)
        dst = target_dir / rel_str
        dst.parent.mkdir(parents=True, exist_ok=True)
        content = src.read_text(encoding='utf-8')
        dst.write_text(
            replace_tokens(content, args.ref, args.target,
                           args.ref_entity, args.target_entity),
            encoding='utf-8')
        created.append(str(dst.relative_to(out_root)))

    # 前端 api 文件
    ref_api = root / API_BASE / (args.ref + '.js')
    if ref_api.exists():
        dst_api = out_root / API_BASE / (args.target + '.js')
        dst_api.parent.mkdir(parents=True, exist_ok=True)
        dst_api.write_text(
            replace_tokens(ref_api.read_text(encoding='utf-8'),
                           args.ref, args.target,
                           args.ref_entity, args.target_entity),
            encoding='utf-8')
        created.append(str(dst_api.relative_to(out_root)))

    print('已复刻 %d 个文件：' % len(created))
    for f in created:
        print('  ' + f)

    # 表名、事件常量等字符串字面量无法自动推断，输出人工确认清单
    manual = []
    for out_file in target_dir.rglob('*.java'):
        for i, line in enumerate(out_file.read_text(encoding='utf-8').splitlines(), 1):
            if re.search(r'\b' + re.escape(args.ref) + r'\b', line, re.IGNORECASE):
                manual.append('%s:%d: %s' %
                              (out_file.relative_to(out_root), i, line.strip()))
    if manual:
        print('\n以下 %d 处含参考模块名（表名/事件常量/注释），请按差异清单人工确认：'
              % len(manual))
        for m in manual:
            print('  ' + m)


if __name__ == '__main__':
    main()
