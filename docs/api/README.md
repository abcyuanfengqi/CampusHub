# API 接口文档说明

> 版本：v3.0（全部内容由代码与运行结果重新生成） · 生成日期：2026-12-18 · 代码基线：`8160afe`（第 42 次提交）

## 1. 概览

- 服务地址：`http://localhost:8080/api`
- 在线文档：`http://localhost:8080/api/swagger-ui/index.html`
- OpenAPI JSON：`openapi.json`
- OpenAPI YAML：`openapi.yaml`
- 统计：**75 条路径 / 90 个操作 / 60 个 Schema**

## 2. 认证方式

1. `POST /api/auth/login` 提交 `{"username":"admin","password":"123456"}`。
2. 从响应 `data.token` 获取 JWT。
3. 后续请求携带请求头 `Authorization: Bearer <token>`。
4. 令牌有效期默认 2 小时，可通过 `POST /api/auth/refresh` 续期。

## 3. 统一响应格式

```json
{"code": 200, "message": "操作成功", "data": {}}
```

常见业务码：200 成功、1002 登录失败/账号密码错误、401 未认证、403 无权限、500 系统异常（具体以 `ResultCode` 为准）。

## 4. 分模块接口

### 用户与认证（10）

| 方法 | 路径 | 说明 |
|---|---|---|
| POST | `/api/auth/login` | login |
| POST | `/api/auth/refresh` | refresh |
| POST | `/api/auth/register` | register |
| GET | `/api/user` | page |
| GET | `/api/user/me` | me |
| PUT | `/api/user/me` | updateProfile |
| PUT | `/api/user/me/password` | changePassword |
| GET | `/api/user/{id}` | detail |
| PUT | `/api/user/{id}/role` | changeRole |
| PUT | `/api/user/{id}/status` | changeStatus |

### 社团管理（16）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/club` | page_6 |
| POST | `/api/club` | create_1 |
| PUT | `/api/club` | update_2 |
| GET | `/api/club/joins/mine` | myJoins |
| GET | `/api/club/mine` | mine_4 |
| GET | `/api/club/{id}` | detail_4 |
| PUT | `/api/club/{id}/approve` | approve |
| PUT | `/api/club/{id}/disband` | disband |
| POST | `/api/club/{id}/join` | join_1 |
| DELETE | `/api/club/{id}/leave` | leave_1 |
| GET | `/api/club/{id}/members` | members_1 |
| DELETE | `/api/club/{id}/members/{memberId}` | removeMember |
| PUT | `/api/club/{id}/members/{memberId}` | approveMember_1 |
| PUT | `/api/club/{id}/members/{memberId}/role` | changeRole_1 |
| POST | `/api/club/{id}/post` | publishPost |
| GET | `/api/club/{id}/posts` | posts |

### 竞赛组队（13）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/competition` | page_5 |
| POST | `/api/competition` | create |
| GET | `/api/competition/mine` | mine_3 |
| DELETE | `/api/competition/team/{teamId}` | disband_1 |
| POST | `/api/competition/team/{teamId}/join` | join |
| DELETE | `/api/competition/team/{teamId}/leave` | leave |
| DELETE | `/api/competition/team/{teamId}/member/{memberId}` | kick |
| PUT | `/api/competition/team/{teamId}/member/{memberId}/approve` | approveMember |
| GET | `/api/competition/team/{teamId}/members` | members |
| GET | `/api/competition/{id}` | detail_3 |
| PUT | `/api/competition/{id}/progress` | updateProgress |
| POST | `/api/competition/{id}/team` | createTeam |
| GET | `/api/competition/{id}/teams` | teams |

### 活动管理（16）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/activity` | page_7 |
| POST | `/api/activity` | create_2 |
| PUT | `/api/activity` | update_3 |
| GET | `/api/activity/mine` | mine_5 |
| GET | `/api/activity/registrations/mine` | myRegistrations |
| GET | `/api/activity/{id}` | detail_5 |
| PUT | `/api/activity/{id}/cancel` | cancel |
| POST | `/api/activity/{id}/checkin` | checkin |
| POST | `/api/activity/{id}/checkin-code` | checkinCode |
| PUT | `/api/activity/{id}/finish` | finish |
| PUT | `/api/activity/{id}/open` | open |
| PUT | `/api/activity/{id}/publish` | publish |
| DELETE | `/api/activity/{id}/register` | cancelRegister |
| POST | `/api/activity/{id}/register` | register_1 |
| GET | `/api/activity/{id}/registrations` | registrations |
| PUT | `/api/activity/{id}/registrations/{userId}/checkin` | manualCheckin |

### 二手闲置（9）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/secondhand` | page_1 |
| POST | `/api/secondhand` | publish_1 |
| PUT | `/api/secondhand` | update |
| GET | `/api/secondhand/mine` | mine |
| DELETE | `/api/secondhand/{id}` | offShelf |
| GET | `/api/secondhand/{id}` | detail_1 |
| POST | `/api/secondhand/{id}/cancel-reserve` | cancelReserve |
| POST | `/api/secondhand/{id}/reserve` | reserve |
| POST | `/api/secondhand/{id}/sell` | sell |

### 失物招领（8）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/lostfound` | page_3 |
| POST | `/api/lostfound` | publish_3 |
| PUT | `/api/lostfound` | update_1 |
| GET | `/api/lostfound/mine` | mine_1 |
| GET | `/api/lostfound/{id}` | detail_2 |
| POST | `/api/lostfound/{id}/claim` | claim |
| POST | `/api/lostfound/{id}/reject-claim` | rejectClaim |
| POST | `/api/lostfound/{id}/resolve` | resolve |

### 消息通知（6）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/notify` | page_2 |
| GET | `/api/notify/announcement` | announcements |
| POST | `/api/notify/announcement` | publish_2 |
| PUT | `/api/notify/read-all` | markAllRead |
| GET | `/api/notify/unread` | unread |
| PUT | `/api/notify/{id}/read` | markRead |

### 数据统计（1）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/stat/dashboard` | dashboard |

### 文件管理（3）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/file` | page_4 |
| POST | `/api/file/upload` | upload |
| DELETE | `/api/file/{id}` | delete |

### 收藏中心（3）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/favorite/check` | check |
| GET | `/api/favorite/mine` | mine_2 |
| POST | `/api/favorite/{targetType}/{targetId}` | toggle |

### 评论互动（3）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/comment` | list |
| POST | `/api/comment` | add |
| DELETE | `/api/comment/{id}` | delete_1 |

### 管理后台（2）

| 方法 | 路径 | 说明 |
|---|---|---|
| GET | `/api/admin/operation-logs` | operationLogs |
| GET | `/api/system/health` | 健康检查 |
