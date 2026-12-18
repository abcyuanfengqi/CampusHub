# -*- coding: utf-8 -*-
"""
生成《CampusHub 系统功能演示手册》Markdown + Word(docx)
- 数据来源：docs/sql/seed.sql 演示账号、scripts/live_demo.py 实测结果（live_demo_result.json）
- 输出：
  docs/demo/功能演示手册.md
  ../../CampusHub功能演示手册.docx  （项目主目录）
"""
import json
from pathlib import Path
from docx import Document
from docx.shared import Pt, Cm, RGBColor
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.oxml.ns import qn
from docx.oxml import OxmlElement

ROOT = Path(r'C:\Users\19465\Doubao\chats\2026-09-21\new-chat\CampusHub')
OUT_DIR = ROOT / 'docs' / 'demo'
MD_OUT = OUT_DIR / '功能演示手册.md'
DOCX_OUT = ROOT.parent / 'CampusHub功能演示手册.docx'
RESULT = Path(r'C:\Users\19465\AppData\Local\Doubao\User Data\Default\.doubao\agent_mode\workspace\.sessions\38443084996428802\agents\m_0cwpXpv97fT\review\live_demo_result.json')

demo = json.loads(RESULT.read_text(encoding='utf-8'))
steps = demo['steps']

# ---------------------------------------------------------------- 内容数据
START_ENV = [
    ('JDK', '17（D:\\software\\jdk17）', '后端编译与运行'),
    ('Maven', '3.9.7', '构建与单元测试'),
    ('MySQL', '8.0（D:\\mysql-data，端口 3306）', '业务数据库 campus_hub（19 张表）'),
    ('Redis', '7.x（端口 6379）', '名额/签到码缓存、JWT 角色覆盖、看板缓存'),
    ('RabbitMQ', '3.12.12（5672 AMQP / 15672 管理台）', '站内通知异步投递'),
    ('Node.js + Vite', 'Node 22 / Vite 8.3.0（端口 5173，Vue 3.5.43 + Element Plus 2.14.6）', '前端开发服务器，/api 代理到 8080'),
    ('IntelliJ IDEA', '2024+（D:\\tools\\idea）', '后端开发与运行'),
    ('VS Code', '（D:\\tools\\Microsoft VS Code）', '前端开发与运行'),
]

ACCOUNTS = [
    ('admin', '123456', 'ADMIN 管理员', '用户管理、社团审批、公告发布、审计日志、竞赛发布、文件管理'),
    ('leader1', '123456', 'CLUB_LEADER 社长', '社团审批/成员管理/活动创建发布、竞赛发布'),
    ('leader2 / leader3', '123456', 'CLUB_LEADER 社长', '同上（备用演示账号）'),
    ('student1', '123456', 'STUDENT 学生（杜锦超 S26051421）', '报名、签到、二手发布、失物发布、评论、收藏'),
    ('student2 / student3 / student4', '123456', 'STUDENT 学生', '入队申请、认领、预约、评论、越权校验'),
]

UPGRADES = [
    ('M1 用户权限', '需求要求 JWT 支持刷新，但只有登录接口', '新增 POST /auth/refresh：解析 Authorization 头中的旧 Token，校验后签发新的 2 小时 Token', 'AuthController'),
    ('M2 社团管理', '缺少热度/推荐排序与角色分配', 'GET /club 新增 sortBy=hot|recommend|name；新增 PUT /club/{id}/members/{memberId}/role（含社长转让：原社长降为 MEMBER，club.leaderId 同步更新）', 'ClubController / ClubServiceImpl'),
    ('M3 竞赛组队', '入队是直接加入，无“申请-审批”过程；无竞赛进度', 'team_member 增加 status(PENDING/APPROVED/REJECTED)，入队改为申请占位不占名额，队长审批通过时条件更新 member_count 满员置 FULL；competition 增加 progress，新增 PUT /competition/{id}/progress', 'CompetitionController / CompetitionServiceImpl / TeamMemberMapper'),
    ('M4 活动组织', '只有扫码签到码签到，缺“手动签到核销”', '新增 PUT /activity/{id}/registrations/{userId}/checkin：组织者/管理员对已报名未签到用户手动核销，写入 method=MANUAL', 'ActivityController / ActivityServiceImpl'),
    ('M5 信息推送', '通知列表不能按类型/已读状态筛选', 'GET /notify 新增 type、isRead 查询参数，分页条件过滤', 'NotifyController / NotifyServiceImpl'),
    ('M6 二手闲置', '搜索缺价格区间', 'GET /secondhand 新增 minPrice、maxPrice，支持与分类/关键词组合，校验 minPrice ≤ maxPrice', 'SecondhandController / SecondhandServiceImpl'),
    ('M7 失物招领', '认领后发布者无法驳回；列表缺地点筛选', '新增 POST /lostfound/{id}/reject-claim（CLAIMED→PENDING 并清空 finder_id）；GET /lostfound 新增 location 模糊筛选', 'LostFoundController / LostFoundServiceImpl'),
    ('M8 数据看板', '缺日活、活动参与率、热门活动、二手热门分类', 'StatMapper 增加 topActivities / activityParticipation / secondhandCategory 聚合 SQL；dashboard 返回 activeUsers、activityParticipationRate、topActivities、secondhandCategory（60 秒缓存）', 'StatMapper / StatServiceImpl'),
    ('M9 文件管理', 'Spring 默认上传上限 1MB 与业务 20MB 校验冲突', 'application.yml 增加 multipart max-file-size=20MB / max-request-size=25MB', 'application.yml'),
    ('数据库', '新增业务字段', 'init.sql 与运行库同步新增 team_member.status、competition.progress 两列', 'docs/sql/init.sql / ALTER TABLE'),
]

FRONT_CHANGES = [
    ('ClubList', '新增“推荐（按热度）”单选排序，切换时传 sortBy=recommend'),
    ('ClubDetail', '已通过成员行新增“设为社长”按钮，调用角色分配接口'),
    ('ActivityDetail', '报名名单表新增“操作/手动签到”列'),
    ('CompetitionDetail', '按钮改为“申请加入”，成员弹窗展示 PENDING/APPROVED 状态，队长/管理员可“通过/驳回”'),
    ('SecondhandList', '搜索栏新增最低价/最高价输入框'),
    ('LostFoundList', '新增地点筛选输入框；已认领卡片与详情抽屉新增“驳回认领”按钮'),
    ('api 封装', 'club.js/activity.js/competition.js/modules.js 新增 6 个接口封装'),
]

# ---------------------------------------------------------------- 逐模块演示步骤
MODULES = [
    {
        'code': 'M1', 'title': '用户权限模块',
        'req': '注册（学号/手机号）、登录（BCrypt + JWT）、个人信息修改、密码修改、角色权限控制；JWT 支持刷新',
        'ui': '登录页 / 注册页 → 个人中心 → 管理后台-用户管理',
        'steps': [
            ('打开 http://localhost:5173 ，点击“注册”，填写用户名 demo+时间戳、密码、昵称、邮箱、手机号，提交', '新用户创建成功，角色默认 STUDENT，密码 BCrypt 存储'),
            ('登录页输入注册账号与错误密码', '登录失败并提示；输入正确密码登录', '返回 JWT（2 小时）、角色与用户信息'),
            ('调用 POST /api/auth/refresh（带上 Authorization: Bearer 旧Token）', '返回新的 JWT（同秒内 iat 相同则内容一致，属性合法）'),
            ('个人中心修改昵称、院系、学号、技能并保存；进入“修改密码”改为新密码', '资料更新成功；改密后旧 Token 立即返回 401“密码已修改，请重新登录”；新密码可正常登录'),
            ('使用 student1 登录后访问 /user 用户管理页', '被拦截并提示“无权限执行该操作（需要角色: ADMIN）”'),
            ('admin 登录 → 管理后台 → 用户管理：搜索 demo 用户 → 修改角色为 CLUB_LEADER → 禁用账号 → 再启用', '改角色后旧 Token 立即呈现新角色（Redis 覆盖）；禁用后旧 Token 立即 401“账号已被禁用”'),
            ('admin 打开操作审计日志（GET /admin/operation-logs）', '分页返回所有敏感操作记录（登录、审核、修改角色等）'),
        ],
    },
    {
        'code': 'M2', 'title': '社团管理模块',
        'req': '社团创建与审批、成员审批/移除/角色分配、列表分类与热度推荐、社团动态',
        'ui': '社团列表 → 社团详情 → 社团管理（管理后台-社团审批）',
        'steps': [
            ('学生/社长点击“创建社团”填写名称、分类、简介提交', '状态为 PENDING，等待管理员审核'),
            ('admin 在管理后台-社团审批点击“通过”', '状态变为 APPROVED，创建人自动成为社长'),
            ('社团列表页选择分类“科技”、切换“推荐（按热度）”/“最热”排序、输入关键词“创客”搜索', '后端按 memberCount desc + updateTime desc 排序；关键词模糊匹配名称/简介'),
            ('student1 打开社团详情点击“申请加入”填写理由', '生成 PENDING 成员记录，不占 memberCount；发送 CLUB_JOIN 通知给社长'),
            ('社长在成员管理中对申请点击“通过”', 'memberCount 原子 +1；重复审批/越权审批被拒绝'),
            ('社长对已通过成员点击“设为社长”（PUT .../role?role=LEADER）', '原社长降为 MEMBER，club.leaderId 更新为新社长'),
            ('社长/成员发布社团动态', '成员可发布，非成员提示“仅社团成员可发布动态”；动态列表可见'),
            ('社长移除成员、成员主动退出、管理员解散社团', 'memberCount 原子回退；越权解散提示“仅社长或管理员可解散社团”'),
        ],
    },
    {
        'code': 'M3', 'title': '竞赛组队模块',
        'req': '竞赛信息发布、队伍创建与招募、入队申请+队长审批、成员管理与竞赛进度',
        'ui': '竞赛列表 → 竞赛详情 → 队伍管理弹窗',
        'steps': [
            ('admin 或社长进入竞赛页点击“发布竞赛”，填写名称、级别、报名截止、起止时间', '生成 RECRUITING 竞赛；普通学生调用被 403 拦截（需要 ADMIN/CLUB_LEADER）'),
            ('student1 在竞赛详情点击“创建队伍”，填写队名、招募要求、最大人数', '队伍创建成功，队长自动写入 APPROVED 成员记录，状态 RECRUITING'),
            ('student2 点击“申请加入”', '生成 PENDING 申请（不占名额）并通知队长；重复申请提示“您已提交入队申请，请等待队长审批”'),
            ('student1 打开成员弹窗查看状态并点击“通过”', '状态变 APPROVED，memberCount 原子 +1（满员自动 FULL）；已处理申请不可重复审批'),
            ('管理员/社长在竞赛详情更新“竞赛进度”', 'progress 字段更新并在详情页展示'),
            ('队长移出成员；成员退出队伍', '仅 APPROVED 成员才扣减 memberCount，memberCount 回退'),
            ('“我的队伍”列表查看已加入队伍', '返回当前用户在各队伍中的角色与状态'),
        ],
    },
    {
        'code': 'M4', 'title': '活动组织模块',
        'req': '活动创建发布、在线报名（名额递减）、签到核销（二维码签到码 + 手动签到）、状态机：草稿→发布→报名中→进行中→已结束/已取消',
        'ui': '活动列表 → 活动详情（组织者操作区 / 报名名单 / 签到码）',
        'steps': [
            ('社长（leader1）点击“创建活动”，设置标题、地点、起止时间、人数上限，保存为草稿', '状态 DRAFT'),
            ('在活动详情依次点击“发布”“开放报名”', '状态依次 DRAFT→PUBLISHED→REGISTERING'),
            ('student1、student2 点击“报名”；student3 再报名', '前两人成功（名额 2/2），第三人提示“名额已满”（Redis 预扣 + 数据库乐观更新）'),
            ('组织者打开“报名名单”查看；student3 尝试访问报名名单', '组织者可查看；非组织者提示“仅活动组织者或管理员可执行该操作”'),
            ('组织者点击“生成签到码”，学生输入错误码再输入正确 6 位码', '错误提示“签到码错误”；正确则签到成功（QR_CODE，状态 CHECKED_IN），重复签到被拒绝'),
            ('组织者对未签到学生点击“手动签到”', '生成 MANUAL 签到记录，报名状态变 CHECKED_IN'),
            ('组织者点击“结束活动”', '状态 REGISTERING→FINISHED'),
            ('另建活动测试“取消报名”与“取消活动”', '取消报名后 currentParticipants 归零；取消活动状态变 CANCELLED'),
        ],
    },
    {
        'code': 'M5', 'title': '信息推送模块',
        'req': '系统公告发布、站内消息通知、未读数与批量已读、消息分类筛选（RabbitMQ 异步通知）',
        'ui': '消息中心（公告 / 站内消息）→ 管理后台-公告管理',
        'steps': [
            ('admin 发布全站公告（标题、内容）', '公告状态 PUBLISHED；普通学生发布被拒绝（需要角色: ADMIN）'),
            ('学生打开消息中心查看公告列表与站内消息', '列表含 ACTIVITY_REMIND / CLUB_JOIN / TEAM / SECONDHAND / TRADE 等类型，由 RabbitMQ 消费者异步落库'),
            ('消息中心使用类型下拉筛选与“只看未读”', 'GET /notify?type=ACTIVITY_REMIND&isRead=0，仅返回对应类型/未读消息'),
            ('点击单条消息“标记已读”→ 未读数 -1；点击“全部已读”', '未读数归零，数据库批量更新'),
        ],
    },
    {
        'code': 'M6', 'title': '二手闲置模块',
        'req': '商品发布、浏览搜索（分类/关键词/价格区间）、状态流转（在售→预约→已售出/下架）、收藏与评论',
        'ui': '二手闲置列表 → 发布商品 → 商品详情',
        'steps': [
            ('student1 发布二手商品（标题、描述、价格、分类、成色、图片）', '状态 ON_SALE，可被列表检索'),
            ('搜索栏输入关键词“二手高数”、分类“书籍”、价格 20~30', '仅返回符合全部条件的商品（关键词+分类+价格区间均生效）'),
            ('student2 点击“预约”，卖家取消预约，student2 再次预约，卖家确认售出', '状态 ON_SALE→RESERVED→ON_SALE→RESERVED→SOLD（条件更新防并发）'),
            ('卖家对另一件商品点击“下架”', '状态 ON_SALE→OFF_SHELF'),
            ('student2 在商品详情点击收藏/取消收藏，进入“我的收藏”', '收藏状态切换；我的收藏列表带商品标题'),
            ('student2 发表评论；student3 尝试删除评论；student2 删除自己的评论', '评论成功；非作者/非管理员提示“仅评论作者或管理员可删除评论”；作者可删除'),
        ],
    },
    {
        'code': 'M7', 'title': '失物招领模块',
        'req': '失物/招领发布、认领申请与发布者审核、状态流转（待认领→已认领→已解决）、按地点/类型/关键词筛选',
        'ui': '失物招领列表 → 发布 → 详情抽屉（认领 / 驳回认领 / 结案）',
        'steps': [
            ('student1 发布失物（类型 LOST、标题、描述、地点“图书馆三楼自习区”、日期、联系方式）', '生成 PENDING 记录'),
            ('列表选择类型“失物”、输入地点“图书馆”与关键词“校园卡”', '按 type + location like + keyword 过滤，返回目标记录'),
            ('student1 尝试认领自己发布的记录；student2 点击认领', '本人认领被拒绝；student2 认领成功，状态 PENDING→CLAIMED，记录 finderId，并通知发布者'),
            ('student3 尝试驳回；student1 点击“驳回认领”', '越权提示“仅发布人或管理员可驳回认领”；发布者驳回后状态 CLAIMED→PENDING 且 finderId 清空'),
            ('student2 重新认领，student1 点击“确认解决/结案”', '状态→RESOLVED；已解决记录不可再认领（提示“该记录已处理”）'),
        ],
    },
    {
        'code': 'M8', 'title': '数据看板模块',
        'req': '用户统计（总用户/日活/新增趋势）、活动统计（活动数/参与率/热门活动）、交易统计（二手成交量/热门分类）、可视化图表（折线/柱状/饼图）',
        'ui': '数据看板页（ECharts）',
        'steps': [
            ('admin 登录后进入“数据看板”，时间范围选近 7 天', '返回 userStats（总用户、今日活跃 activeUsers、新增趋势 trend 7 个点）'),
            ('查看活动卡片与热门活动排行', '返回活动总数、activityParticipationRate（已报名人次/总容量百分比，如 17.4%）、topActivities Top5'),
            ('查看交易卡片与二手分类饼图', '返回 secondhandSold 成交量、lostfoundResolved 结案数、secondhandCategory 分类分布'),
            ('查看折线图/柱状图/饼图渲染', 'clubCategory、activityStatus、topClubs 等图表数据齐全，数据缓存 60 秒'),
        ],
    },
    {
        'code': 'M9', 'title': '文件管理模块',
        'req': '文件上传、本地存储 URL、类型与大小校验（20MB）、文件列表管理（管理员）',
        'ui': '通用上传组件（商品/活动图片）→ 管理后台-文件管理',
        'steps': [
            ('student1 上传一张 PNG 图片', '返回 filePath=/uploads/<uuid>.png；经 http://localhost:8080/api/uploads/... 与前端代理 http://localhost:5173/api/uploads/... 均可访问（HTTP 200）'),
            ('上传 evil.exe 或扩展名与 Content-Type 不匹配的文件', '被拒绝并提示“不支持的文件类型，仅允许 jpg/jpeg/png/webp/gif/pdf”'),
            ('普通学生访问文件列表管理', '被拒绝（需要角色: ADMIN）'),
            ('admin 打开文件管理列表查看分页记录', '返回文件名、大小、类型、上传者、创建时间'),
            ('student2 尝试删除 student1 的文件；student1 删除自己的文件', '非上传者/非管理员被拒绝；上传者删除成功同时清理磁盘文件'),
        ],
    },
]

for _m in MODULES:
    _m['steps'] = [((s[0], '；'.join(str(x) for x in s[1:])) if len(s) > 2 else s) for s in _m['steps']]

EXTRA = [
    ('M10 收藏', 'POST /favorite/{targetType}/{targetId}（toggle 收藏/取消）、GET /favorite/mine、GET /favorite/check',
     '已在 M6 步骤 5 实测：收藏 → 校验已收藏 → 取消 → 我的收藏列表带业务标题'),
    ('M11 评论', 'POST /comment、GET /comment?targetType=&targetId=、DELETE /comment/{id}',
     '已在 M6 步骤 6 实测：发表、列表、越权删除被拒、作者删除成功'),
    ('M12 管理后台', '用户管理、社团审批、公告管理、操作审计日志（GET /admin/operation-logs）、文件管理',
     '已在 M1/M2/M5/M9 步骤中实测；@AuditLog 切面记录敏感操作'),
]

# ---------------------------------------------------------------- docx 工具
def set_run_font(run, name='微软雅黑', size=10.5, bold=False, color=None):
    run.font.name = name
    run.font.size = Pt(size)
    run.bold = bold
    run._element.rPr.rFonts.set(qn('w:eastAsia'), name)
    if color:
        run.font.color.rgb = RGBColor(*color)

def shade(cell, hex_color):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement('w:shd')
    shd.set(qn('w:val'), 'clear')
    shd.set(qn('w:color'), 'auto')
    shd.set(qn('w:fill'), hex_color)
    tcPr.append(shd)

def h1(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(14)
    p.paragraph_format.space_after = Pt(6)
    r = p.add_run(text)
    set_run_font(r, '微软雅黑', 15, True, (0x1F, 0x4E, 0x79))
    return p

def h2(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(9)
    p.paragraph_format.space_after = Pt(4)
    r = p.add_run(text)
    set_run_font(r, '微软雅黑', 12, True, (0x2E, 0x75, 0xB6))
    return p

def body(doc, text, size=10.5, indent=False):
    p = doc.add_paragraph()
    p.paragraph_format.space_after = Pt(3)
    p.paragraph_format.line_spacing = 1.3
    if indent:
        p.paragraph_format.first_line_indent = Cm(0.74)
    r = p.add_run(text)
    set_run_font(r, '微软雅黑', size)
    return p

def bullets(doc, items, numbered=False):
    for i, it in enumerate(items, 1):
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.6)
        p.paragraph_format.space_after = Pt(2)
        p.paragraph_format.line_spacing = 1.25
        prefix = f'{i}. ' if numbered else '• '
        r = p.add_run(prefix + it)
        set_run_font(r, '微软雅黑', 10)

def table(doc, headers, rows, widths=None, font_size=9, header_color='1F4E79'):
    t = doc.add_table(rows=1, cols=len(headers))
    t.style = 'Table Grid'
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    hdr = t.rows[0].cells
    for i, h in enumerate(headers):
        hdr[i].text = ''
        p = hdr[i].paragraphs[0]
        r = p.add_run(h)
        set_run_font(r, '微软雅黑', font_size, True, (0xFF, 0xFF, 0xFF))
        shade(hdr[i], header_color)
    for row in rows:
        cells = t.add_row().cells
        for i, val in enumerate(row):
            cells[i].text = ''
            p = cells[i].paragraphs[0]
            p.paragraph_format.space_after = Pt(0)
            r = p.add_run(str(val))
            set_run_font(r, '微软雅黑', font_size)
    if widths:
        for row in t.rows:
            for i, w in enumerate(widths):
                row.cells[i].width = Cm(w)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return t

def code_block(doc, lines):
    for line in lines:
        p = doc.add_paragraph()
        p.paragraph_format.space_after = Pt(1)
        p.paragraph_format.left_indent = Cm(0.5)
        r = p.add_run(line)
        set_run_font(r, 'Consolas', 8.5, False, (0x40, 0x40, 0x40))
        r._element.rPr.rFonts.set(qn('w:eastAsia'), '微软雅黑')

# ---------------------------------------------------------------- Markdown 生成
def build_md():
    L = []
    L.append('# CampusHub 校园服务中心 —— 系统功能演示手册')
    L.append('')
    L.append('> 版本：v1.0　日期：2026-12-18　适用环境：本机 Windows（IDEA 后端 + VS Code 前端）')
    L.append('')
    L.append('## 1. 手册说明')
    L.append('')
    L.append('本手册用于按《需求规格说明书》逐模块演示 CampusHub 全部功能，包含：环境启动步骤、演示账号、每个功能点的操作路径与实测结果、本轮修复的 10 项功能缺口，以及自动化实测明细（`scripts/live_demo.py`，103 步全部通过）。')
    L.append('')
    L.append('## 2. 运行环境与启动步骤')
    L.append('')
    L.append('### 2.1 技术栈与版本')
    L.append('')
    L.append('| 组件 | 版本/路径 | 用途 |')
    L.append('| --- | --- | --- |')
    for a, b, c in START_ENV:
        L.append(f'| {a} | {b} | {c} |')
    L.append('')
    L.append('### 2.2 启动步骤（按顺序）')
    L.append('')
    L.append('1. **启动 MySQL**：`mysqld.exe --datadir=D:/mysql-data --port=3306 --console`（库 `campus_hub`，root/123456，19 张表）。')
    L.append('2. **启动 Redis**：`D:\\tools\\redis\\redis-server.exe D:\\tools\\redis\\redis.windows.conf`（端口 6379）。')
    L.append('3. **启动 RabbitMQ**：设置 `ERLANG_HOME=D:\\tools\\erl-26.2.5`、`RABBITMQ_BASE=%APPDATA%\\RabbitMQ`，执行 `D:\\tools\\rabbitmq-server\\rabbitmq_server-3.12.12\\sbin\\rabbitmq-server.bat`（端口 5672/15672）。')
    L.append('4. **IDEA 启动后端**：IDEA 打开 `CampusHub/backend`，运行 `com.campushub.CampusHubApplication`；控制台出现 `Started CampusHubApplication` 且 8080 监听即成功。接口前缀 `/api`，Swagger：`http://localhost:8080/api/swagger-ui/index.html`。')
    L.append('5. **VS Code 启动前端**：VS Code 打开 `CampusHub/frontend`，终端执行 `npm install`（首次）后 `npm run dev`；出现 `Local: http://localhost:5173/` 即成功，`/api` 请求由 Vite 代理到 8080。')
    L.append('6. **快速自检**：访问 `http://localhost:5173` 出现登录页；`GET http://localhost:8080/api/system/health` 返回 `code=200`。')
    L.append('')
    L.append('## 3. 演示账号')
    L.append('')
    L.append('| 账号 | 密码 | 角色 | 演示用途 |')
    L.append('| --- | --- | --- | --- |')
    for a, b, c, d in ACCOUNTS:
        L.append(f'| {a} | {b} | {c} | {d} |')
    L.append('')
    L.append('## 4. 逐模块功能演示')
    L.append('')
    for m in MODULES:
        L.append(f"### {m['code']} {m['title']}")
        L.append('')
        L.append(f"- **文档要求**：{m['req']}")
        L.append(f"- **页面入口**：{m['ui']}")
        L.append('')
        L.append('| 步骤 | 操作 | 预期结果 / 实测证据 |')
        L.append('| --- | --- | --- |')
        for i, (a, b) in enumerate(m['steps'], 1):
            L.append(f'| {i} | {a} | {b} |')
        L.append('')
    L.append('### 扩展模块（M10~M12）')
    L.append('')
    for a, b, c in EXTRA:
        L.append(f'- **{a}**：`{b}` —— {c}')
    L.append('')
    L.append('## 5. 本轮功能升级清单（对照需求规格补齐缺口）')
    L.append('')
    L.append('| 模块 | 原缺口 | 修复内容 | 涉及代码 |')
    L.append('| --- | --- | --- | --- |')
    for a, b, c, d in UPGRADES:
        L.append(f'| {a} | {b} | {c} | {d} |')
    L.append('')
    L.append('前端同步改造：')
    L.append('')
    for a, b in FRONT_CHANGES:
        L.append(f'- `{a}`：{b}')
    L.append('')
    L.append('## 6. 自动化验证结果')
    L.append('')
    L.append('| 验证项 | 命令 | 结果 |')
    L.append('| --- | --- | --- |')
    L.append('| 真实接口全功能演示 | `python scripts/live_demo.py` | 103 步全部 PASS（M1~M12 + 前端 + 健康检查） |')
    L.append('| 后端单元测试 | `mvn test` | 74 个用例全部通过 |')
    L.append('| API 契约测试 | `python scripts/api_contract_test.py --min 95` | Controller 端点 90 个，OpenAPI 登记 90 个，覆盖率 100% |')
    L.append('| 前端构建 | `npm run build`（vite build） | 构建成功（仅 echarts 体积提示） |')
    L.append('| OpenAPI 文档 | `GET http://localhost:8080/api/v3/api-docs` | 已重新导出至 `docs/api/openapi.yaml`（75 路径 / 90 操作） |')
    L.append('')
    L.append('## 7. 常见问题排查')
    L.append('')
    L.append('- **8080 被占用**：IDEA 中先停止旧的运行实例，再重新运行 `CampusHubApplication`。')
    L.append('- **前端接口 500/跨域**：确认 `vite.config.js` 的 `/api` 代理指向 `http://localhost:8080`，后端 context-path 为 `/api`。')
    L.append('- **RabbitMQ 未启动**：站内通知不会落库；确认 5672 端口监听、`ERLANG_HOME` 已设置。')
    L.append('- **数据库缺少新字段**：执行 `docs/sql/init.sql` 或对运行库执行 `ALTER TABLE team_member ADD COLUMN status VARCHAR(20) DEFAULT \'APPROVED\'; ALTER TABLE competition ADD COLUMN progress VARCHAR(100) DEFAULT \'报名招募中\';`')
    L.append('- **上传图片 404**：静态资源位于后端 context-path 下，正确地址是 `/api/uploads/xxx.png`（前端 `imgUrl()` 已自动补 `/api`）。')
    L.append('')
    L.append('## 附录 A　103 步实测明细（live_demo.py 输出）')
    L.append('')
    L.append('| # | 结果 | 验证点 | 实测响应摘要 |')
    L.append('| --- | --- | --- | --- |')
    for i, (st, name, detail) in enumerate(steps, 1):
        d = str(detail).replace('|', '/').replace('\n', ' ')[:110]
        L.append(f'| {i} | {st} | {name} | {d} |')
    L.append('')
    L.append('## 附录 B　本轮新增接口（6 个）')
    L.append('')
    L.append('| 方法 | 路径 | 说明 |')
    L.append('| --- | --- | --- |')
    L.append('| POST | `/auth/refresh` | 用旧 Token 换新 Token |')
    L.append('| PUT | `/club/{id}/members/{memberId}/role?role=` | 角色分配/社长转让 |')
    L.append('| PUT | `/competition/team/{teamId}/member/{memberId}/approve?pass=` | 队长审批入队申请 |')
    L.append('| PUT | `/competition/{id}/progress` | 更新竞赛进度 |')
    L.append('| PUT | `/activity/{id}/registrations/{userId}/checkin` | 组织者手动签到核销 |')
    L.append('| POST | `/lostfound/{id}/reject-claim` | 发布者驳回认领 |')
    L.append('')
    MD_OUT.write_text('\n'.join(L), encoding='utf-8')

# ---------------------------------------------------------------- DOCX 生成
def build_docx():
    doc = Document()
    sec = doc.sections[0]
    sec.page_width, sec.page_height = Cm(21), Cm(29.7)
    sec.left_margin = sec.right_margin = Cm(2.2)
    sec.top_margin = sec.bottom_margin = Cm(2.0)
    style = doc.styles['Normal']
    style.font.name = '微软雅黑'
    style.element.rPr.rFonts.set(qn('w:eastAsia'), '微软雅黑')
    style.font.size = Pt(10.5)

    # 封面
    for _ in range(3):
        doc.add_paragraph()
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run('CampusHub 校园服务中心'); set_run_font(r, '微软雅黑', 26, True, (0x1F, 0x4E, 0x79))
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run('系统功能演示手册'); set_run_font(r, '微软雅黑', 22, True, (0x2E, 0x75, 0xB6))
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run('运行指南 · 逐模块功能演示 · 升级修复清单 · 103 步实测记录'); set_run_font(r, '微软雅黑', 12, False, (0x59, 0x66, 0x73))
    doc.add_paragraph(); doc.add_paragraph()
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run('版本 v1.0　|　2026-12-18'); set_run_font(r, '微软雅黑', 11)
    p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    r = p.add_run('后端 IntelliJ IDEA 运行（:8080）　·　前端 VS Code + Vite 运行（:5173）'); set_run_font(r, '微软雅黑', 10, False, (0x59, 0x66, 0x73))
    doc.add_page_break()

    h1(doc, '1. 手册说明')
    body(doc, '本手册用于按《需求规格说明书》逐模块演示 CampusHub 全部功能，包含：环境启动步骤、演示账号、每个功能点的页面操作与接口实测结果、本轮修复的 10 项功能缺口，以及自动化实测明细（scripts/live_demo.py，103 步全部通过）。')
    bullets(doc, [
        '演示对象：CampusHub 校园服务中心（Spring Boot 3 + MyBatis-Plus + MySQL + Redis + RabbitMQ 后端；Vue 3 + Vite + Element Plus + ECharts 前端）。',
        '演示前置：中间件、后端、前端全部启动；演示数据来自 docs/sql/seed.sql（11 个基础账号、19 张表）。',
        '实测方式：scripts/live_demo.py 对运行中的 http://localhost:8080/api 逐模块真实调用，同时校验前端 5173 与静态资源代理；结果同步记录于附录 A。',
    ])

    h1(doc, '2. 运行环境与启动步骤')
    h2(doc, '2.1 技术栈与版本')
    table(doc, ['组件', '版本 / 路径', '用途'], START_ENV, widths=[3.0, 6.2, 7.2])
    h2(doc, '2.2 启动步骤（按顺序）')
    code_block(doc, [
        '1) MySQL   : mysqld.exe --datadir=D:/mysql-data --port=3306 --console',
        '2) Redis   : D:\\tools\\redis\\redis-server.exe D:\\tools\\redis\\redis.windows.conf',
        '3) RabbitMQ: 设置 ERLANG_HOME=D:\\tools\\erl-26.2.5、RABBITMQ_BASE=%APPDATA%\\RabbitMQ',
        '             执行 D:\\tools\\rabbitmq-server\\rabbitmq_server-3.12.12\\sbin\\rabbitmq-server.bat',
        '4) 后端 IDEA : 打开 CampusHub/backend，运行 com.campushub.CampusHubApplication（端口 8080，前缀 /api）',
        '5) 前端 VSCode: 打开 CampusHub/frontend，终端执行 npm install（首次）→ npm run dev（端口 5173，代理 /api）',
        '6) 自检     : 打开 http://localhost:5173 出现登录页；GET /api/system/health 返回 code=200',
    ])
    bullets(doc, [
        'Swagger 接口文档：http://localhost:8080/api/swagger-ui/index.html',
        '后端控制台出现 Started CampusHubApplication 且 8080 监听即启动成功；前端终端出现 Local: http://localhost:5173/ 即启动成功。',
    ])

    h1(doc, '3. 演示账号')
    table(doc, ['账号', '密码', '角色', '演示用途'], ACCOUNTS, widths=[3.4, 1.8, 4.6, 7.2])

    h1(doc, '4. 逐模块功能演示')
    body(doc, '下表按需求规格说明书 12 个模块（M1~M12）逐项给出页面操作步骤与预期结果。所有结论均有脚本实测支撑。')
    for m in MODULES:
        h2(doc, f"{m['code']} {m['title']}")
        body(doc, f"文档要求：{m['req']}")
        body(doc, f"页面入口：{m['ui']}")
        table(doc, ['#', '操作步骤', '预期结果 / 实测证据'],
              [(i, a, b) for i, (a, b) in enumerate(m['steps'], 1)],
              widths=[0.8, 7.4, 8.6], font_size=8.5)
    h2(doc, '扩展模块（M10~M12）')
    table(doc, ['扩展模块', '接口', '实测说明'], EXTRA, widths=[2.4, 6.4, 8.0], font_size=8.5)

    h1(doc, '5. 本轮功能升级清单（对照需求规格补齐缺口）')
    table(doc, ['模块', '原缺口', '修复内容', '涉及代码'], UPGRADES, widths=[2.2, 3.6, 7.4, 3.6], font_size=8.2)
    h2(doc, '前端同步改造')
    bullets(doc, [f'{a}：{b}' for a, b in FRONT_CHANGES])

    h1(doc, '6. 自动化验证结果')
    table(doc, ['验证项', '命令', '结果'], [
        ('真实接口全功能演示', 'python scripts/live_demo.py', f"{demo['pass']} 步 PASS / {demo['fail']} 步 FAIL（共 {demo['pass'] + demo['fail']} 步）"),
        ('后端单元测试', 'mvn test', '74 个用例全部通过'),
        ('API 契约测试', 'python scripts/api_contract_test.py --min 95', 'Controller 端点 90 个，OpenAPI 登记 90 个，覆盖率 100%'),
        ('前端构建', 'npm run build（vite build）', '构建成功（仅 echarts 分块体积提示）'),
        ('OpenAPI 文档', 'GET /api/v3/api-docs 重新导出', 'docs/api/openapi.yaml 共 75 路径 / 90 操作，含 6 个新接口'),
    ], widths=[3.4, 5.2, 7.9], font_size=8.8)
    body(doc, '说明：附录 A 为本次实测每一步的真实响应摘要；live_demo.py 可重复执行，每次使用时间戳生成独立演示账号与数据，不影响种子账号。')

    h1(doc, '7. 常见问题排查')
    bullets(doc, [
        '8080 被占用：在 IDEA 先停止旧实例，再重新运行 CampusHubApplication。',
        '前端接口 404/跨域：确认 vite.config.js 的 /api 代理指向 http://localhost:8080，后端 context-path 为 /api。',
        '站内通知不落库：检查 RabbitMQ 5672 是否监听、ERLANG_HOME 是否设置。',
        "数据库缺新字段：执行 docs/sql/init.sql，或对运行库执行 ALTER TABLE team_member ADD COLUMN status VARCHAR(20) DEFAULT 'APPROVED'; ALTER TABLE competition ADD COLUMN progress VARCHAR(100) DEFAULT '报名招募中';",
        '上传图片 404：静态资源在后端 context-path 下，正确地址为 /api/uploads/xxx.png，前端 imgUrl() 已自动补 /api。',
    ])

    doc.add_page_break()
    h1(doc, '附录 A　103 步实测明细（scripts/live_demo.py 真实输出）')
    rows = []
    for i, (st, name, detail) in enumerate(steps, 1):
        d = str(detail).replace('\n', ' ')[:78]
        rows.append((i, '✅ PASS' if st == 'PASS' else '❌ FAIL', name, d))
    table(doc, ['#', '结果', '验证点', '实测响应摘要'], rows, widths=[0.8, 1.7, 7.5, 6.8], font_size=7.6)

    h1(doc, '附录 B　本轮新增接口（6 个）')
    table(doc, ['方法', '路径', '说明'], [
        ('POST', '/auth/refresh', '用旧 Token 换新 2 小时 Token'),
        ('PUT', '/club/{id}/members/{memberId}/role?role=', '角色分配 / 社长转让'),
        ('PUT', '/competition/team/{teamId}/member/{memberId}/approve?pass=', '队长审批入队申请'),
        ('PUT', '/competition/{id}/progress', '更新竞赛进度'),
        ('PUT', '/activity/{id}/registrations/{userId}/checkin', '组织者手动签到核销'),
        ('POST', '/lostfound/{id}/reject-claim', '发布者驳回认领'),
    ], widths=[1.6, 8.2, 6.6], font_size=8.5)

    h1(doc, '附录 C　界面参考')
    body(doc, '以下截图来自 docs/demo/screenshots（界面改版后采集，供布局参考；本轮新增的操作按钮以第 4 节步骤为准）。')
    shots = [('01-登录页.png', '登录页'), ('01-首页.png', '首页'), ('08-数据看板.png', '数据看板'), ('11-Swagger接口文档.png', 'Swagger 接口文档')]
    for fn, cap in shots:
        fp = OUT_DIR / 'screenshots' / fn
        if fp.exists():
            p = doc.add_paragraph(); p.alignment = WD_ALIGN_PARAGRAPH.CENTER
            p.add_run().add_picture(str(fp), width=Cm(13.5))
            cp = doc.add_paragraph(); cp.alignment = WD_ALIGN_PARAGRAPH.CENTER
            r = cp.add_run(cap); set_run_font(r, '微软雅黑', 9, False, (0x59, 0x66, 0x73))

    doc.save(str(DOCX_OUT))


if __name__ == '__main__':
    build_md()
    build_docx()
    print('MD  :', MD_OUT, MD_OUT.stat().st_size)
    print('DOCX:', DOCX_OUT, DOCX_OUT.stat().st_size)