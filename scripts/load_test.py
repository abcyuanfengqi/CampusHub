#!/usr/bin/env python
# -*- coding: utf-8 -*-
"""
CampusHub 轻量压测脚本（标准库，无第三方依赖）

场景：模拟多用户登录后并发浏览（活动列表 / 社团列表 / 未读消息），统计 QPS 与 P50/P95/P99 延迟。
用法：
  python scripts/load_test.py --threads 20 --duration 15 --host http://localhost:8080/api
"""
import argparse
import json
import statistics
import threading
import time
import urllib.request

PATHS = [
    ('GET', '/activity?page=1&size=10'),
    ('GET', '/club?page=1&size=10'),
    ('GET', '/notify/unread'),
]

latencies = []
errors = [0]
lock = threading.Lock()


def call(method, url, token=None, body=None):
    req = urllib.request.Request(url, method=method)
    req.add_header('Content-Type', 'application/json')
    if token:
        req.add_header('Authorization', 'Bearer ' + token)
    data = json.dumps(body).encode('utf-8') if body is not None else None
    t0 = time.perf_counter()
    try:
        with urllib.request.urlopen(req, data=data, timeout=10) as resp:
            resp.read()
        return time.perf_counter() - t0
    except Exception:  # noqa: BLE001
        with lock:
            errors[0] += 1
        return None


def worker(base, token, deadline):
    i = 0
    while time.time() < deadline:
        _, p = PATHS[i % len(PATHS)]
        i += 1
        dt = call('GET', base + p, token)
        if dt is not None:
            with lock:
                latencies.append(dt)


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument('--threads', type=int, default=20)
    ap.add_argument('--duration', type=int, default=15)
    ap.add_argument('--host', default='http://localhost:8080/api')
    args = ap.parse_args()

    # 预热：登录获取 token
    req = urllib.request.Request(args.host + '/auth/login', method='POST',
                                 data=json.dumps({'username': 'student1', 'password': '123456'}).encode(),
                                 headers={'Content-Type': 'application/json'})
    with urllib.request.urlopen(req, timeout=10) as resp:
        token = json.loads(resp.read().decode())['data']['token']

    deadline = time.time() + args.duration
    threads = [threading.Thread(target=worker, args=(args.host, token, deadline)) for _ in range(args.threads)]
    t0 = time.time()
    for t in threads:
        t.start()
    for t in threads:
        t.join()
    elapsed = time.time() - t0

    lat = sorted(latencies)
    n = len(lat)
    def pct(p):
        return lat[min(n - 1, int(n * p / 100.0))] * 1000 if n else 0
    print('并发线程: %d  持续: %.1fs  请求总数: %d  错误: %d' % (args.threads, elapsed, n + errors[0], errors[0]))
    print('QPS: %.1f' % ((n + errors[0]) / elapsed))
    print('延迟(ms): avg=%.1f  P50=%.1f  P95=%.1f  P99=%.1f  max=%.1f' % (
        statistics.mean(lat) * 1000 if n else 0, pct(50), pct(95), pct(99), (lat[-1] * 1000) if n else 0))


if __name__ == '__main__':
    main()