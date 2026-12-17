#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
CampusHub 部署自检脚本（部署 Skill 的可执行资产）

检查内容：
  1. 关键端口是否监听（MySQL 3306 / Redis 6379 / RabbitMQ 5672 / 后端 8080 / 前端 5173）
  2. 后端健康检查 GET /api/system/health 是否返回 code=200 且 data.status=UP
  3. Swagger 文档页是否可访问（HTTP 200）

用法：
  python docs/skills/campus-deploy/scripts/deploy_check.py
  python docs/skills/campus-deploy/scripts/deploy_check.py --host 192.168.1.10 --web-port 80 --skip-web
退出码：全部通过 0，否则 1。
"""
import argparse
import json
import socket
import sys
import urllib.request

CHECKS = [
    ('MySQL', 3306, True),
    ('Redis', 6379, True),
    ('RabbitMQ', 5672, True),
    ('后端 API', 8080, True),
    ('前端 Web', 5173, False),
]


def port_open(host, port, timeout=1.5):
    s = socket.socket(socket.AF_INET, socket.SOCK_STREAM)
    s.settimeout(timeout)
    try:
        return s.connect_ex((host, port)) == 0
    finally:
        s.close()


def http_json(url, timeout=5):
    with urllib.request.urlopen(url, timeout=timeout) as resp:
        return resp.status, json.loads(resp.read().decode('utf-8'))


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--host', default='127.0.0.1')
    ap.add_argument('--web-port', type=int, default=5173)
    ap.add_argument('--skip-web', action='store_true', help='跳过前端端口检查（如容器部署在 80）')
    args = ap.parse_args()

    results = []
    for name, port, required in CHECKS:
        if name == '前端 Web':
            port = args.web_port
            if args.skip_web:
                continue
        ok = port_open(args.host, port)
        results.append(('%s 端口 %d' % (name, port), ok, 'required' if required else 'optional'))

    base = 'http://%s:8080/api' % args.host
    try:
        status, body = http_json(base + '/system/health')
        ok = status == 200 and body.get('code') == 200 and (body.get('data') or {}).get('status') == 'UP'
        results.append(('健康检查 /api/system/health', ok, 'required'))
    except Exception as e:  # noqa: BLE001
        results.append(('健康检查 /api/system/health (%s)' % e, False, 'required'))

    try:
        with urllib.request.urlopen(base + '/swagger-ui/index.html', timeout=5) as resp:
            results.append(('Swagger UI 可访问', resp.status == 200, 'optional'))
    except Exception as e:  # noqa: BLE001
        results.append(('Swagger UI 可访问 (%s)' % e, False, 'optional'))

    print('========== CampusHub 部署自检 ==========')
    failed_required = 0
    for name, ok, level in results:
        print('[%s] %-48s (%s)' % ('PASS' if ok else 'FAIL', name, level))
        if not ok and level == 'required':
            failed_required += 1
    print('结论: %s' % ('PASS 关键检查全部通过' if failed_required == 0 else 'FAIL %d 项关键检查未通过' % failed_required))
    return 0 if failed_required == 0 else 1


if __name__ == '__main__':
    sys.exit(main())