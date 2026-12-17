# -*- coding: utf-8 -*-
"""
OpenAPI 规范导出脚本。
从运行中的后端 /v3/api-docs 拉取接口规范，同时输出 openapi.json 与 openapi.yaml。

用法：
  python export_openapi.py
  python export_openapi.py --url http://localhost:8080/api/v3/api-docs
"""
import argparse
import json
import urllib.request
from pathlib import Path

import yaml


def main():
    parser = argparse.ArgumentParser(description='导出 OpenAPI 规范文件')
    parser.add_argument('--url', default='http://localhost:8080/api/v3/api-docs')
    args = parser.parse_args()

    out_dir = Path(__file__).resolve().parent
    with urllib.request.urlopen(args.url, timeout=15) as resp:
        spec = json.loads(resp.read().decode('utf-8'))

    json_path = out_dir / 'openapi.json'
    yaml_path = out_dir / 'openapi.yaml'
    json_path.write_text(
        json.dumps(spec, ensure_ascii=False, indent=2), encoding='utf-8')
    # sort_keys=False 保留原字段顺序；allow_unicode=True 让中文说明正常显示
    yaml_path.write_text(
        yaml.safe_dump(spec, allow_unicode=True, sort_keys=False, width=120),
        encoding='utf-8')

    print('OpenAPI 版本: %s' % spec.get('openapi'))
    print('接口路径数: %d' % len(spec.get('paths', {})))
    print('已输出: %s' % json_path)
    print('已输出: %s' % yaml_path)


if __name__ == '__main__':
    main()
