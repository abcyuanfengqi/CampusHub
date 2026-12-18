# API 接口规范

本目录存放 CampusHub 后端的 OpenAPI 规范文件，由运行中的后端自动导出，不手工编写。

- `openapi.yaml`：OpenAPI 3.0 规范（YAML 格式，主交付文件）
- `openapi.json`：同内容的 JSON 版本
- `export_openapi.py`：导出脚本

## 重新生成

1. 启动 MySQL、Redis、RabbitMQ 与后端（端口 8080，context-path 为 `/api`）。
2. 执行：

```
python export_openapi.py
```

脚本从 `http://localhost:8080/api/v3/api-docs` 拉取规范并覆盖本目录两个文件。

## 在线查看

后端启动后访问 Swagger UI：

```
http://localhost:8080/api/swagger-ui/index.html
```

当前规范包含 75 条接口路径 / 90 个操作，覆盖用户、社团、竞赛、活动、通知、二手闲置、失物招领、文件、看板、收藏、评论、管理后台 12 个模块。
