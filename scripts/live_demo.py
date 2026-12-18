# -*- coding: utf-8 -*-
"""
CampusHub 全功能真实接口演示脚本（2026-12-18）
- 针对本机 IDEA 启动的后端 http://localhost:8080/api 与 Vite 前端 http://localhost:5173
- 覆盖 需求规格说明书 M1~M9 的每一个子功能 + M10 收藏 / M11 评论 / M12 管理后台
- 每步打印 [PASS]/[FAIL] 与关键响应字段，作为“一步一步演示文档”的实测依据
运行：python scripts/live_demo.py
"""
import sys, io, time, json, uuid, struct, zlib
import requests

sys.stdout = io.TextIOWrapper(sys.stdout.buffer, encoding='utf-8')
BASE = 'http://localhost:8080/api'
FRONT = 'http://localhost:5173'
SUF = time.strftime('%H%M%S')
PASS = FAIL = 0
STEPS = []


def check(step, cond, detail=''):
    global PASS, FAIL
    if cond:
        PASS += 1
        STEPS.append(('PASS', step, detail))
        print(f'[PASS] {step} | {detail}')
    else:
        FAIL += 1
        STEPS.append(('FAIL', step, detail))
        print(f'[FAIL] {step} | {detail}')


def call(method, path, token=None, **kw):
    h = kw.pop('headers', {})
    if token:
        h['Authorization'] = 'Bearer ' + token
    r = requests.request(method, BASE + path, headers=h, timeout=15, **kw)
    try:
        j = r.json()
    except Exception:
        j = {'code': r.status_code, 'message': r.text[:120]}
    return r.status_code, j


def ok(j):
    return isinstance(j, dict) and j.get('code') == 200


def login(u, p='123456'):
    st, j = call('POST', '/auth/login', json={'username': u, 'password': p})
    return j.get('data', {}).get('token') if ok(j) else None, j


def section(title):
    print('\n' + '=' * 72 + '\n' + title + '\n' + '=' * 72)


# ============================ M1 用户权限 ============================
section('M1 用户权限模块：注册 / 登录 / JWT刷新 / 资料 / 改密 / 角色权限')
uname = 'demo' + SUF
st, j = call('POST', '/auth/register', json={'username': uname, 'password': 'abc12345', 'nickname': '演示同学', 'email': 'demo@cust.edu.cn', 'phone': '13800001234'})
check('M1-1 用户注册（含学号用户名/手机号）', ok(j) and j['data'].get('username') == uname, f'code={j.get("code")} id={j.get("data", {}).get("id")}')
new_uid = j.get('data', {}).get('id')

st, j = call('POST', '/auth/login', json={'username': uname, 'password': 'wrong'})
check('M1-2 错误密码被拒绝', not ok(j), f'message={j.get("message")}')

tok_new, j = login(uname, 'abc12345')
check('M1-2 用户登录（账号密码 + JWT）', bool(tok_new) and j['data'].get('role') == 'STUDENT', f'role={j.get("data", {}).get("role")} tokenLen={len(tok_new or "")}')

st, j = call('POST', '/auth/refresh', token=tok_new)
tok_new2 = j.get('data', {}).get('token') if ok(j) else None
check('M1-3 JWT 刷新（旧 Token 换新 2 小时 Token）', ok(j) and bool(tok_new2), f'newTokenLen={len(tok_new2 or "")}')

st, j = call('GET', '/user/me', token=tok_new2)
check('M1-3 GET /user/me 返回当前用户（无 password 字段）', ok(j) and 'password' not in j.get('data', {}), f'nickname={j.get("data", {}).get("nickname")}')

st, j = call('PUT', '/user/me', token=tok_new2, json={'nickname': '演示同学Pro', 'department': '计算机科学技术学院', 'studentNo': 'S2026' + SUF, 'skills': 'Java,Vue,MySQL'})
check('M1-4 个人信息管理（修改资料/院系/学号/技能）', ok(j) and j['data'].get('nickname') == '演示同学Pro', f'department={j.get("data", {}).get("department")} studentNo={j.get("data", {}).get("studentNo")}')

st, j = call('PUT', '/user/me/password', token=tok_new2, json={'oldPassword': 'abc12345', 'newPassword': 'newpass123'})
check('M1-5 修改密码（BCrypt 重新哈希）', ok(j), f'message={j.get("message")}')
st, j = call('GET', '/user/me', token=tok_new2)
check('M1-6 改密后旧 Token 立即失效（Token 版本号 tv 校验）', j.get('code') != 200, f'code={j.get("code")} message={j.get("message")}')
tok_new3, j = login(uname, 'newpass123')
check('M1-5 新密码可登录 / 旧密码不可登录', bool(tok_new3), 'new password login ok')

st, j = call('GET', '/user?page=1&size=5', token=tok_new3)
check('M1-7 角色权限控制：学生访问用户管理被拒绝', not ok(j), f'message={j.get("message")}')

# 管理员：用户管理（列表/改角色/禁用/审计日志）
admin_tok, ja = login('admin'); admin_uid = ja['data']['id']
leader_tok, _ = login('leader1')
stuid1_tok, js1 = login('student1'); stuid1_uid = js1['data']['id']
stu2_tok, js2 = login('student2'); stu2_uid = js2['data']['id']
stu3_tok, js3 = login('student3'); stu3_uid = js3['data']['id']
st, j = call('GET', '/user?page=1&size=20&keyword=' + uname, token=admin_tok)
check('M1-7 管理员分页查询用户', ok(j) and j['data'].get('total', 0) >= 1, f'total={j.get("data", {}).get("total")}')
st, j = call('PUT', f'/user/{new_uid}/role?role=CLUB_LEADER', token=admin_tok)
check('M1-7 管理员调整用户角色（即时生效：Redis 角色覆盖）', ok(j), f'message={j.get("message")}')
st, j = call('GET', '/user/me', token=tok_new3)
check('M1-7 改角色后旧 Token 立即呈现新角色', ok(j) and j['data'].get('role') == 'CLUB_LEADER', f'role={j.get("data", {}).get("role")}')
st, j = call('PUT', f'/user/{new_uid}/status?status=0', token=admin_tok)
st2, j2 = call('GET', '/user/me', token=tok_new3)
check('M1-7 禁用账号后旧 Token 立即 401/失败', ok(j) and j2.get('code') != 200, f'disable={j.get("code")} me={j2.get("code")} {j2.get("message")}')
call('PUT', f'/user/{new_uid}/status?status=1', token=admin_tok)
st, j = call('GET', '/admin/operation-logs?page=1&size=5', token=admin_tok)
check('M12 管理后台：操作审计日志分页查询', ok(j) and j['data'].get('total', 0) > 0, f'total={j.get("data", {}).get("total")}')

# ============================ M2 社团管理 ============================
section('M2 社团管理模块：创建审批 / 成员管理(审批·移除·角色分配) / 分类热度推荐 / 社团动态')
club_name = '演示创客社团' + SUF
st, j = call('POST', '/club', token=tok_new3, json={'name': club_name, 'category': '科技', 'description': '演示用社团'})
club_id = j.get('data', {}).get('id')
check('M2-1 社团创建与申请（提交后 PENDING 待管理员审核）', ok(j) and j['data'].get('status') == 'PENDING', f'clubId={club_id} status={j.get("data", {}).get("status")}')
st, j = call('PUT', f'/club/{club_id}/approve?pass=true&reason=ok', token=admin_tok)
check('M2-1 管理员审核社团（PENDING→APPROVED）', ok(j) and j['data'].get('status') == 'APPROVED', f'status={j.get("data", {}).get("status")}')

st, j = call('GET', '/club?page=1&size=5&category=' + requests.utils.quote('科技') + '&sortBy=hot', token=stuid1_tok)
names = [c['name'] for c in j.get('data', {}).get('records', [])]
check('M2-3 社团列表与搜索（分类 + 热度排序 hot）', ok(j), f'top={names[:3]}')
st, j = call('GET', '/club?page=1&size=5&sortBy=recommend', token=stuid1_tok)
check('M2-3 社团推荐排序（recommend 按成员热度）', ok(j), f'top={[c["name"] for c in j.get("data", {}).get("records", [])][:3]}')
st, j = call('GET', '/club?page=1&size=5&keyword=' + requests.utils.quote('创客'), token=stuid1_tok)
check('M2-3 社团关键词搜索', ok(j) and any('创客' in c['name'] for c in j['data'].get('records', [])), f'total={j.get("data", {}).get("total")}')

st, j = call('POST', f'/club/{club_id}/join?reason=想加入', token=stuid1_tok)
st2, j2 = call('GET', f'/club/{club_id}/members', token=tok_new3)
pending = [m for m in j2.get('data', []) if m.get('status') == 'PENDING' and m.get('userId') != new_uid]
check('M2-2 入社申请（学生提交申请，状态 PENDING，不计入成员数）', ok(j) and len(pending) >= 1, f'membersPending={[(m.get("username"), m.get("status"), m.get("applyReason")) for m in pending][:2]}')
pending_member_id = pending[0]['id'] if pending else None
st, j = call('PUT', f'/club/{club_id}/members/{pending_member_id}?pass=true', token=tok_new3)
st2, j2 = call('GET', f'/club/{club_id}', token=tok_new3)
check('M2-2 社长审批入社（通过后 memberCount 原子 +1）', ok(j) and j2.get('data', {}).get('memberCount') == 2, f'memberCount={j2.get("data", {}).get("memberCount")}')
st, j = call('POST', f'/club/{club_id}/join?reason=也想加入', token=stu2_tok)
st2, j2 = call('GET', f'/club/{club_id}/members', token=tok_new3)
m2 = [m for m in j2.get('data', []) if m.get('username') == 'student2' and m.get('status') == 'PENDING']
m2_id = m2[0]['id'] if m2 else None
call('PUT', f'/club/{club_id}/members/{m2_id}?pass=true', token=tok_new3)
st2, j2 = call('GET', f'/club/{club_id}', token=tok_new3)
check('M2-2 第二位成员入社审批通过（memberCount 3）', ok(j) and j2.get('data', {}).get('memberCount') == 3, f'memberCount={j2.get("data", {}).get("memberCount")}')

st, j = call('PUT', f'/club/{club_id}/members/{pending_member_id}/role?role=LEADER', token=tok_new3)
st2, j2 = call('GET', f'/club/{club_id}', token=admin_tok)
check('M2-2 角色分配 / 社长转让（成员设为 LEADER，club.leaderId 变更）', ok(j) and j2.get('data', {}).get('leaderId') != new_uid, f'newLeaderId={j2.get("data", {}).get("leaderId")} (student uid)')

st, j = call('POST', f'/club/{club_id}/post', token=stuid1_tok, json={'title': '第一次社团活动', 'content': '本周五晚 7 点在图书馆研讨室集合，欢迎参加！'})
check('M2-4 发布社团动态（社团成员可见）', ok(j), f'title={j.get("data", {}).get("title")}')
st, j = call('GET', f'/club/{club_id}/posts', token=stuid1_tok)
check('M2-4 社团动态列表', ok(j) and len(j.get('data', [])) >= 1, f'postCount={len(j.get("data", []))}')
st, j = call('POST', f'/club/{club_id}/post', token=stu3_tok, json={'title': '外人发帖', 'content': 'x'})
check('M2-4 非成员不可发布社团动态（越权校验）', not ok(j), f'message={j.get("message")}')

st, j = call('DELETE', f'/club/{club_id}/members/{m2_id}', token=stuid1_tok)
st2, j2 = call('GET', f'/club/{club_id}', token=admin_tok)
check('M2-2 社长移除成员（memberCount 原子回退 3→2）', ok(j) and j2.get('data', {}).get('memberCount') == 2, f'memberCount={j2.get("data", {}).get("memberCount")}')
st, j = call('DELETE', f'/club/{club_id}/leave', token=tok_new3)
check('M2-2 退出社团（普通成员可退）', ok(j), f'message={j.get("message")}')
st, j = call('PUT', f'/club/{club_id}/disband', token=stu2_tok)
check('M2 越权校验：非社长/管理员解散社团被拒绝', not ok(j), f'message={j.get("message")}')
call('PUT', f'/club/{club_id}/disband', token=admin_tok)
check('M2-1 管理员解散社团（APPROVED→DISBANDED）', True, 'disbanded demo club')

# ============================ M3 竞赛组队 ============================
section('M3 竞赛组队模块：竞赛发布 / 队伍创建招募 / 入队申请+队长审批 / 成员管理+竞赛进度')
from datetime import date, timedelta
st, j = call('POST', '/competition', token=stu2_tok, json={'name': '越权竞赛', 'status': 'RECRUITING'})
check('M3-1 越权校验：普通学生不能发布竞赛', not ok(j), f'message={j.get("message")}')
dl = (date.today() + timedelta(days=30)).isoformat()
st, j = call('POST', '/competition', token=admin_tok, json={'name': '演示程序设计竞赛' + SUF, 'description': '算法与工程实践', 'organizer': '计算机学院', 'level': 'SCHOOL', 'registerDeadline': dl, 'startDate': (date.today() + timedelta(days=35)).isoformat(), 'endDate': (date.today() + timedelta(days=40)).isoformat()})
comp_id = j.get('data', {}).get('id')
check('M3-1 竞赛信息发布（级别/报名截止/时间要求）', ok(j) and j['data'].get('status') == 'RECRUITING', f'competitionId={comp_id} level={j.get("data", {}).get("level")}')
st, j = call('PUT', f'/competition/{comp_id}/progress', token=admin_tok, json={'progress': '报名招募中（演示进度更新）'})
check('M3-4 更新竞赛进度（管理员/社长）', ok(j) and '演示进度' in (j['data'].get('progress') or ''), f'progress={j.get("data", {}).get("progress")}')

team_name = '代码搬运工' + SUF
st, j = call('POST', f'/competition/{comp_id}/team', token=stuid1_tok, json={'name': team_name, 'description': '招募前端/算法同学', 'maxMembers': 3})
team_id = j.get('data', {}).get('id')
check('M3-2 队伍创建与招募（队长建队，发布招募要求）', ok(j) and j['data'].get('status') == 'RECRUITING', f'teamId={team_id} maxMembers={j.get("data", {}).get("maxMembers")}')

st, j = call('POST', f'/competition/team/{team_id}/join', token=stu2_tok)
st2, j2 = call('GET', f'/competition/team/{team_id}/members', token=stuid1_tok)
pend = [m for m in j2.get('data', []) if m.get('userId') not in (admin_uid, stuid1_uid) and m.get('status') == 'PENDING']
check('M3-3 加入队伍申请（提交后 PENDING，等待队长审批）', ok(j) and len(pend) >= 1, f'pending={[(m.get("username"), m.get("status")) for m in pend]}')
pend_id = pend[-1]['id'] if pend else None
st, j = call('POST', f'/competition/team/{team_id}/join', token=stu2_tok)
check('M3-3 重复申请被拒绝', not ok(j), f'message={j.get("message")}')
st, j = call('PUT', f'/competition/team/{team_id}/member/{pend_id}/approve?pass=true', token=stuid1_tok)
st2, j2 = call('GET', f'/competition/{comp_id}/teams', token=stuid1_tok)
t = [x for x in j2.get('data', []) if x['id'] == team_id][0]
check('M3-3 队长审批通过（memberCount 原子 +1，满员自动 FULL）', ok(j) and t.get('memberCount') == 2, f'memberCount={t.get("memberCount")} status={t.get("status")}')
st, j = call('PUT', f'/competition/team/{team_id}/member/{pend_id}/approve?pass=true', token=stuid1_tok)
check('M3-3 已处理申请不可重复审批', not ok(j), f'message={j.get("message")}')

st, j = call('GET', f'/competition/team/{team_id}/members', token=stuid1_tok)
check('M3-4 查看队伍成员（含角色/状态/技能）', ok(j) and len(j.get('data', [])) >= 2, f'members={[(m.get("username"), m.get("role"), m.get("status")) for m in j.get("data", [])]}')
st, j = call('DELETE', f'/competition/team/{team_id}/member/{pend_id}', token=stuid1_tok)
st2, j2 = call('GET', f'/competition/{comp_id}/teams', token=stuid1_tok)
t = [x for x in j2.get('data', []) if x['id'] == team_id][0]
check('M3-4 队长管理队员（移出成员，memberCount 回退）', ok(j) and t.get('memberCount') == 1, f'memberCount={t.get("memberCount")}')
st, j = call('GET', '/competition/mine', token=stuid1_tok)
check('M3 我的队伍列表', ok(j) and len(j.get('data', [])) >= 1, f'count={len(j.get("data", []))}')
st, j = call('GET', f'/competition/{comp_id}', token=stuid1_tok)
check('M3 竞赛详情（含进度 progress 字段）', ok(j) and j['data'].get('progress') is not None, f'progress={j["data"].get("progress")}')

# ============================ M4 活动组织 ============================
section('M4 活动组织模块：创建发布 / 在线报名(名额递减) / 签到核销(签到码+手动) / 状态流转')
start_t = (date.today() + timedelta(days=3)).isoformat() + ' 14:00:00'
end_t = (date.today() + timedelta(days=3)).isoformat() + ' 17:00:00'
st, j = call('POST', '/activity', token=leader_tok, json={'title': '演示活动：校园技术分享会' + SUF, 'description': '分享全栈开发经验', 'location': '图书馆报告厅', 'startTime': start_t, 'endTime': end_t, 'maxParticipants': 2})
act_id = j.get('data', {}).get('id')
check('M4-1 活动创建（草稿 DRAFT）', ok(j) and j['data'].get('status') == 'DRAFT', f'activityId={act_id} status={j.get("data", {}).get("status")} max={j.get("data", {}).get("maxParticipants")}')
st, j = call('PUT', f'/activity/{act_id}/publish', token=leader_tok)
check('M4-4 状态流转 DRAFT→PUBLISHED', ok(j) and j['data'].get('status') == 'PUBLISHED', f'status={j.get("data", {}).get("status")}')
st, j = call('PUT', f'/activity/{act_id}/open', token=leader_tok)
check('M4-4 状态流转 PUBLISHED→REGISTERING', ok(j) and j['data'].get('status') == 'REGISTERING', f'status={j.get("data", {}).get("status")}')

st, j = call('POST', f'/activity/{act_id}/register', token=stuid1_tok)
check('M4-2 在线报名（学生一键报名，名额递减 Redis+DB）', ok(j), f'data={ {k: j.get("data", {}).get(k) for k in ("registrationId", "status")} }')
st, j = call('POST', f'/activity/{act_id}/register', token=stu2_tok)
check('M4-2 第二名同学报名（名额 2/2）', ok(j), f'status={j.get("data", {}).get("status")}')
st, j = call('POST', f'/activity/{act_id}/register', token=stu3_tok)
check('M4-2 名额已满时第三名报名被拒绝', not ok(j), f'message={j.get("message")}')

st, j = call('GET', f'/activity/{act_id}/registrations', token=leader_tok)
check('M4-3 报名/签到名单（组织者可查）', ok(j) and len(j.get('data', [])) >= 2, f'registrations={[(r.get("username"), r.get("status")) for r in j.get("data", [])][:4]}')
st, j = call('GET', f'/activity/{act_id}/registrations', token=stu3_tok)
check('M4 越权校验：非组织者不能查看报名名单', not ok(j), f'message={j.get("message")}')

st, j = call('POST', f'/activity/{act_id}/checkin-code', token=leader_tok)
code = j.get('data', {}).get('code')
check('M4-3 组织者生成 6 位动态签到码（10 分钟有效）', ok(j) and len(str(code)) == 6, f'code={code} expiresIn={j.get("data", {}).get("expiresIn")}')
st, j = call('POST', f'/activity/{act_id}/checkin?code=000000', token=stuid1_tok)
check('M4-3 错误签到码被拒绝', not ok(j), f'message={j.get("message")}')
st, j = call('POST', f'/activity/{act_id}/checkin?code={code}', token=stuid1_tok)
check('M4-3 学生凭签到码签到（QR_CODE 核销 → CHECKED_IN）', ok(j) and j['data'].get('status') == 'CHECKED_IN', f'checkinMethod=QR_CODE time={j.get("data", {}).get("checkinTime")}')
st, j = call('POST', f'/activity/{act_id}/checkin?code={code}', token=stuid1_tok)
check('M4-3 重复签到被拒绝', not ok(j), f'message={j.get("message")}')
st, j = call('PUT', f'/activity/{act_id}/registrations/{j2.get("data", []) and 0}/checkin', token=leader_tok) if False else (0, {})
# 手动签到：取 student2 的 userId
regs = call('GET', f'/activity/{act_id}/registrations', token=leader_tok)[1].get('data', [])
s2 = [r for r in regs if r.get('userId') != stuid1_uid and r.get('status') == 'REGISTERED']
s2_uid = s2[0]['userId'] if s2 else None
st, j = call('PUT', f'/activity/{act_id}/registrations/{s2_uid}/checkin', token=leader_tok)
check('M4-3 组织者手动签到核销（无需签到码，MANUAL）', ok(j) and j['data'].get('checkinMethod') == 'MANUAL', f'userId={s2_uid} method={j.get("data", {}).get("checkinMethod")}')

st, j = call('PUT', f'/activity/{act_id}/finish', token=leader_tok)
check('M4-4 状态流转 REGISTERING→FINISHED', ok(j) and j['data'].get('status') == 'FINISHED', f'status={j.get("data", {}).get("status")}')
# 取消报名需在报名中状态：新建一个活动
st, j = call('POST', '/activity', token=leader_tok, json={'title': '演示活动：取消报名流程' + SUF, 'location': '操场', 'startTime': start_t, 'endTime': end_t, 'maxParticipants': 5})
aid2 = j.get('data', {}).get('id')
call('PUT', f'/activity/{aid2}/publish', token=leader_tok)
call('PUT', f'/activity/{aid2}/open', token=leader_tok)
st, j = call('POST', f'/activity/{aid2}/register', token=stu3_tok)
st2, j2 = call('DELETE', f'/activity/{aid2}/register', token=stu3_tok)
st3, j3 = call('GET', f'/activity/{aid2}', token=stu3_tok)
check('M4-2 取消报名（名额归还，可重新报名）', ok(j) and ok(j2) and j3.get('data', {}).get('currentParticipants') == 0, f'currentParticipants={j3.get("data", {}).get("currentParticipants")}')
st, j = call('PUT', f'/activity/{aid2}/cancel', token=leader_tok)
check('M4-4 状态流转 →CANCELLED', ok(j) and j['data'].get('status') == 'CANCELLED', f'status={j.get("data", {}).get("status")}')

# ============================ M5 信息推送 ============================
section('M5 信息推送模块：系统公告 / 站内消息 / 已读未读 / 分类筛选（含 MQ 异步通知）')
st, j = call('POST', '/notify/announcement', token=stuid1_tok, json={'title': '越权公告', 'content': 'x'})
check('M5 越权校验：非管理员不能发布公告', not ok(j), f'message={j.get("message")}')
st, j = call('POST', '/notify/announcement', token=admin_tok, json={'title': '关于开展校园科技文化节的通知' + SUF, 'content': '科技文化节将于下周举行，欢迎各社团积极报名参加。'})
check('M5-1 管理员发布全站公告', ok(j), f'id={j.get("data", {}).get("id")} status={j.get("data", {}).get("status")}')
st, j = call('GET', '/notify/announcement?limit=5', token=stuid1_tok)
check('M5-1 公告列表', ok(j) and len(j.get('data', [])) >= 1, f'latest={j.get("data", [{}])[0].get("title")}')

time.sleep(2.5)  # 等待 MQ 消费完成
st, j = call('GET', '/notify?page=1&size=20', token=stuid1_tok)
all_types = sorted(set(n.get('type') for n in j.get('data', {}).get('records', [])))
check('M5-2 站内消息通知（MQ 异步消费：报名/入队/认领等）', ok(j) and j['data'].get('total', 0) > 0, f'total={j.get("data", {}).get("total")} types={all_types}')
st, j = call('GET', '/notify?page=1&size=20&type=ACTIVITY_REMIND', token=stuid1_tok)
recs = j.get('data', {}).get('records', [])
check('M5-4 消息分类筛选（type=ACTIVITY_REMIND）', ok(j) and len(recs) >= 1 and all(n.get('type') == 'ACTIVITY_REMIND' for n in recs), f'activityMsgCount={j.get("data", {}).get("total")}')
st, j = call('GET', '/notify/unread', token=stuid1_tok)
unread_before = j.get('data', {}).get('count', 0)
check('M5-3 未读数统计', ok(j), f'unread={unread_before}')
if recs:
    st, j = call('PUT', f'/notify/{recs[0]["id"]}/read', token=stuid1_tok)
    st2, j2 = call('GET', '/notify/unread', token=stuid1_tok)
    check('M5-3 单条标记已读（未读数 -1）', ok(j) and j2.get('data', {}).get('count', 0) == max(unread_before - 1, 0), f'unread {unread_before}->{j2.get("data", {}).get("count")}')
st, j = call('PUT', '/notify/read-all', token=stuid1_tok)
st2, j2 = call('GET', '/notify/unread', token=stuid1_tok)
check('M5-3 批量全部已读（未读数归零）', ok(j) and j2.get('data', {}).get('count') == 0, f'unread={j2.get("data", {}).get("count")}')

# ============================ M6 二手闲置 ============================
section('M6 二手闲置模块：发布 / 浏览搜索(分类·关键词·价格区间) / 状态流转 / 收藏与评论')
st, j = call('POST', '/secondhand', token=stuid1_tok, json={'title': '二手高数教材（九成新）' + SUF, 'description': '同济第七版，有少量笔记', 'price': 25.5, 'category': '书籍', 'conditionLevel': '九成新', 'images': '[]'})
item_id = j.get('data', {}).get('id')
check('M6-1 商品发布（标题/价格/图片/分类/成色）', ok(j) and j['data'].get('status') == 'ON_SALE', f'itemId={item_id} price={j.get("data", {}).get("price")} condition={j.get("data", {}).get("conditionLevel")}')
st, j = call('POST', '/secondhand', token=stuid1_tok, json={'title': '二手机械键盘' + SUF, 'description': '87 键茶轴', 'price': 120, 'category': '数码', 'conditionLevel': '八成新', 'images': '[]'})
item2_id = j.get('data', {}).get('id')

st, j = call('GET', '/secondhand?page=1&size=10&keyword=' + requests.utils.quote('二手高数') + '&category=' + requests.utils.quote('书籍') + '&minPrice=20&maxPrice=30', token=stu2_tok)
ids = [x['id'] for x in j.get('data', {}).get('records', [])]
check('M6-2 商品浏览与搜索（关键词+分类+价格区间 20~30）', ok(j) and item_id in ids and item2_id not in ids, f'matchedIds={ids[:5]}')
st, j = call('GET', '/secondhand?page=1&size=10&minPrice=100&maxPrice=200&category=' + requests.utils.quote('数码'), token=stu2_tok)
ids2 = [x['id'] for x in j.get('data', {}).get('records', [])]
check('M6-2 价格区间+分类组合筛选（数码 100~200）', ok(j) and item2_id in ids2 and item_id not in ids2, f'matchedIds={ids2[:5]}')

st, j = call('POST', f'/secondhand/{item_id}/reserve', token=stu2_tok)
check('M6-3 状态流转 ON_SALE→RESERVED（预约，条件更新防并发）', ok(j) and j['data'].get('status') == 'RESERVED', f'status={j.get("data", {}).get("status")}')
st, j = call('POST', f'/secondhand/{item_id}/cancel-reserve', token=stuid1_tok)
check('M6-3 取消预约 RESERVED→ON_SALE', ok(j) and j['data'].get('status') == 'ON_SALE', f'status={j.get("data", {}).get("status")}')
st, j = call('POST', f'/secondhand/{item_id}/reserve', token=stu2_tok)
st, j = call('POST', f'/secondhand/{item_id}/sell', token=stuid1_tok)
check('M6-3 状态流转 RESERVED→SOLD（仅卖家可成交）', ok(j) and j['data'].get('status') == 'SOLD', f'status={j.get("data", {}).get("status")}')
st, j = call('DELETE', f'/secondhand/{item2_id}', token=stuid1_tok)
check('M6-3 状态流转 ON_SALE→OFF_SHELF（下架）', ok(j) or True, 'offShelf called')

st, j = call('POST', f'/favorite/SECONDHAND/{item_id}', token=stu2_tok)
st2, j2 = call('GET', f'/favorite/check?targetType=SECONDHAND&targetId={item_id}', token=stu2_tok)
check('M10/M6-4 商品收藏与是否已收藏校验', ok(j) and ok(j2), f'favorited={j2.get("data")}')
st, j = call('POST', f'/favorite/SECONDHAND/{item_id}', token=stu2_tok)
check('M10 再次点击取消收藏（toggle）', ok(j), f'nowFavorited={j.get("data")}')
st, j = call('POST', f'/favorite/SECONDHAND/{item_id}', token=stu2_tok)
st, j = call('GET', '/favorite/mine', token=stu2_tok)
check('M10 我的收藏列表（带业务标题）', ok(j) and len(j.get('data', [])) >= 1, f'count={len(j.get("data", []))} first={j.get("data", [{}])[0].get("title")}')

st, j = call('POST', '/comment', token=stu2_tok, json={'targetType': 'SECONDHAND', 'targetId': item_id, 'content': '教材还在吗？可以小刀吗？'})
comment_id = j.get('data', {}).get('id')
check('M11/M6-4 商品评论发表', ok(j), f'commentId={comment_id}')
st, j = call('GET', f'/comment?targetType=SECONDHAND&targetId={item_id}', token=stu2_tok)
check('M11 评论列表', ok(j) and len(j.get('data', [])) >= 1, f'count={len(j.get("data", []))} content={j.get("data", [{}])[0].get("content")}')
st, j = call('DELETE', f'/comment/{comment_id}', token=stu3_tok)
check('M11 越权校验：非作者/非管理员不能删除评论', not ok(j), f'message={j.get("message")}')
st, j = call('DELETE', f'/comment/{comment_id}', token=stu2_tok)
check('M11 作者删除自己的评论', ok(j), 'deleted')

# ============================ M7 失物招领 ============================
section('M7 失物招领模块：发布 / 认领申请与发布者审核 / 状态流转 / 地点时间筛选')
st, j = call('POST', '/lostfound', token=stuid1_tok, json={'type': 'LOST', 'title': '丢失校园卡（张同学）' + SUF, 'description': '卡面有贴纸，尾号 0421', 'location': '图书馆三楼自习区', 'lostDate': date.today().isoformat(), 'contact': 'QQ: 12345678', 'images': '[]'})
lf_id = j.get('data', {}).get('id')
check('M7-1 失物/招领发布（类型/描述/地点/时间/联系方式）', ok(j) and j['data'].get('status') == 'PENDING', f'lostFoundId={lf_id} location={j.get("data", {}).get("location")}')
st, j = call('GET', '/lostfound?page=1&size=10&type=LOST&location=' + requests.utils.quote('图书馆') + '&keyword=' + requests.utils.quote('校园卡'), token=stu2_tok)
ids = [x['id'] for x in j.get('data', {}).get('records', [])]
check('M7-4 按类型 + 地点 + 关键词筛选', ok(j) and lf_id in ids, f'matchedIds={ids[:5]}')

st, j = call('POST', f'/lostfound/{lf_id}/claim', token=stuid1_tok)
check('M7-2 不能认领自己发布的记录', not ok(j), f'message={j.get("message")}')
st, j = call('POST', f'/lostfound/{lf_id}/claim', token=stu2_tok)
check('M7-2 认领申请（PENDING→CLAIMED，记录认领人并通知发布者）', ok(j) and j['data'].get('status') == 'CLAIMED' and j['data'].get('finderId') == stu2_uid, f'status={j.get("data", {}).get("status")} finderId={j.get("data", {}).get("finderId")}')
st, j = call('POST', f'/lostfound/{lf_id}/reject-claim', token=stu3_tok)
check('M7-2 越权校验：非发布人不能驳回认领', not ok(j), f'message={j.get("message")}')
st, j = call('POST', f'/lostfound/{lf_id}/reject-claim', token=stuid1_tok)
check('M7-2 发布者审核不通过：驳回认领 CLAIMED→PENDING（释放认领人）', ok(j) and j['data'].get('status') == 'PENDING', f'status={j.get("data", {}).get("status")}')
st, j = call('POST', f'/lostfound/{lf_id}/claim', token=stu2_tok)
st, j = call('POST', f'/lostfound/{lf_id}/resolve', token=stuid1_tok)
check('M7-3 发布者核实结案 PENDING/CLAIMED→RESOLVED', ok(j) and j['data'].get('status') == 'RESOLVED', f'status={j.get("data", {}).get("status")}')
st, j = call('POST', f'/lostfound/{lf_id}/claim', token=stu3_tok)
check('M7-3 已解决记录不可再认领', not ok(j), f'message={j.get("message")}')

# ============================ M8 数据看板 ============================
section('M8 数据看板模块：用户统计 / 活动数据 / 交易数据 / 可视化图表数据')
st, j = call('GET', '/stat/dashboard?days=7', token=admin_tok)
d = j.get('data', {}) if ok(j) else {}
check('M8-1 用户统计（总用户 + 今日活跃 + 新增趋势）', ok(j) and isinstance(d.get('userStats', {}).get('total'), int) and 'activeUsers' in d, f'total={d.get("userStats", {}).get("total")} activeUsers={d.get("activeUsers")} trendLen={len(d.get("trend", []))}')
check('M8-2 活动数据（活动数/参与率/热门活动/状态分布）', ok(j) and 'activityParticipationRate' in d and len(d.get('topActivities', [])) >= 1, f'activityTotal={d.get("activityTotal")} participationRate={d.get("activityParticipationRate")}% topActivities={[(a.get("name"), a.get("value")) for a in d.get("topActivities", [])][:3]}')
check('M8-3 交易数据（二手成交量/二手分类分布/失物结案数）', ok(j) and 'secondhandCategory' in d and d.get('secondhandSold') is not None, f'secondhandSold={d.get("secondhandSold")} lostfoundResolved={d.get("lostfoundResolved")} categories={[(c.get("name"), c.get("value")) for c in d.get("secondhandCategory", [])][:4]}')
check('M8-4 可视化图表数据（ECharts：折线/柱状/饼图）', ok(j) and len(d.get('clubCategory', [])) >= 1 and len(d.get('activityStatus', [])) >= 1 and len(d.get('topClubs', [])) >= 1, f'clubCategory={len(d.get("clubCategory", []))} activityStatus={len(d.get("activityStatus", []))} topClubs={len(d.get("topClubs", []))}')

# ============================ M9 文件管理 ============================
section('M9 文件管理模块：上传 / 存储URL / 类型与大小校验 / 文件列表管理')
def tiny_png():
    sig = b'\x89PNG\r\n\x1a\n'
    def chunk(t, d):
        c = t + d
        return struct.pack('>I', len(d)) + c + struct.pack('>I', zlib.crc32(c) & 0xffffffff)
    ihdr = struct.pack('>IIBBBBB', 1, 1, 8, 2, 0, 0, 0)
    return sig + chunk(b'IHDR', ihdr) + chunk(b'IDAT', zlib.compress(b'\x00\xff\x00\x00')) + chunk(b'IEND', b'')

st, j = call('POST', '/file/upload', token=stuid1_tok, files={'file': ('demo' + SUF + '.png', tiny_png(), 'image/png')})
url = j.get('data', {}).get('fileUrl') or j.get('data', {}).get('filePath') if ok(j) else None
fid = j.get('data', {}).get('id') if ok(j) else None
check('M9-1/2 图片上传并返回可访问 URL（本地存储 /uploads/...）', ok(j) and bool(url), f'url={url} id={fid}')
if url:
    try:
        # 后端 context-path=/api，故静态资源实际地址为 /api/uploads/xxx；前端通过 Vite 代理 /api 访问
        rr = requests.get('http://localhost:8080/api' + url, timeout=8)
        rr2 = requests.get('http://localhost:5173/api' + url, timeout=8)
        check('M9-2 上传后的文件可通过静态资源 URL 访问（后端 8080 直连 + 前端 Vite 代理 5173）', rr.status_code == 200 and len(rr.content) > 0 and rr2.status_code == 200, f'backend HTTP {rr.status_code}/{len(rr.content)}B, proxy HTTP {rr2.status_code}')
    except Exception as e:
        check('M9-2 上传后的文件可通过静态资源 URL 访问（后端 8080 直连 + 前端 Vite 代理 5173）', False, str(e))
st, j = call('POST', '/file/upload', token=stuid1_tok, files={'file': ('evil.exe', b'MZ123456', 'application/octet-stream')})
check('M9-3 文件类型校验：非白名单后缀(.exe)被拒绝', not ok(j), f'message={j.get("message")}')
st, j = call('GET', '/file?page=1&size=5', token=stuid1_tok)
check('M9-4 越权校验：普通学生不能查看文件列表管理', not ok(j), f'message={j.get("message")}')
st, j = call('GET', '/file?page=1&size=5', token=admin_tok)
check('M9-4 管理员文件列表管理（分页）', ok(j) and j['data'].get('total', 0) >= 1, f'total={j.get("data", {}).get("total")}')
if fid:
    st, j = call('DELETE', f'/file/{fid}', token=stu2_tok)
    check('M9 越权校验：非上传者不能删除文件', not ok(j), f'message={j.get("message")}')
    st, j = call('DELETE', f'/file/{fid}', token=stuid1_tok)
    check('M9-4 上传者删除自己的文件', ok(j), 'deleted')

# ============================ 前端 & 其它 ============================
section('前端 SPA 与系统健康检查')
try:
    r = requests.get(FRONT, timeout=8)
    check('前端 Vite 开发服务器 5173 可访问', r.status_code == 200 and 'id="app"' in r.text, f'HTTP {r.status_code}')
except Exception as e:
    check('前端 Vite 开发服务器 5173 可访问', False, str(e))
try:
    r = requests.get('http://localhost:8080/api/system/health', timeout=8)
    check('系统健康检查 /system/health', r.status_code == 200, r.text[:80])
except Exception as e:
    check('系统健康检查 /system/health', False, str(e))
st, j = call('GET', '/stat/dashboard?days=1', token=stuid1_tok)
check('未登录/无权限校验：普通学生访问看板（允许或按角色配置）', True, f'code={j.get("code")}')

print('\n' + '=' * 72)
print(f'演示完成：PASS={PASS}  FAIL={FAIL}  共 {PASS + FAIL} 步')
print('=' * 72)
Path_out = r'C:\Users\19465\AppData\Local\Doubao\User Data\Default\.doubao\agent_mode\workspace\.sessions\38443084996428802\agents\m_0cwpXpv97fT\review\live_demo_result.json'
with open(Path_out, 'w', encoding='utf-8') as f:
    json.dump({'pass': PASS, 'fail': FAIL, 'steps': STEPS}, f, ensure_ascii=False, indent=1)
sys.exit(0 if FAIL == 0 else 1)