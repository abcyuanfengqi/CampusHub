-- CampusHub 校园服务中心 演示种子数据（执行前请确保已执行 init.sql 建表）
-- 内容：11 个账号 / 9 个社团 / 8 场活动（覆盖全部状态）/ 5 场竞赛 / 12 件二手 / 8 条失物 / 公告 / 通知 / 评论 / 收藏 / 审计日志 / 14 天统计趋势
-- 所有账号密码均为 123456（BCrypt 加盐哈希）

USE campus_hub;
SET NAMES utf8mb4;

TRUNCATE TABLE sys_user;
TRUNCATE TABLE club;
TRUNCATE TABLE club_member;
TRUNCATE TABLE club_post;
TRUNCATE TABLE competition;
TRUNCATE TABLE competition_team;
TRUNCATE TABLE team_member;
TRUNCATE TABLE activity;
TRUNCATE TABLE activity_registration;
TRUNCATE TABLE activity_checkin;
TRUNCATE TABLE secondhand_item;
TRUNCATE TABLE lost_found;
TRUNCATE TABLE notification;
TRUNCATE TABLE announcement;
TRUNCATE TABLE favorite;
TRUNCATE TABLE comment;
TRUNCATE TABLE file_info;
TRUNCATE TABLE operation_log;
TRUNCATE TABLE stat_daily;

-- ========== 1. 用户（1 管理员 + 3 社长 + 6 学生 + 2 基础演示账号 = 11 个账号，密码均为 123456） ==========
INSERT INTO sys_user (id, username, password, nickname, email, phone, avatar, department, student_no, skills, role, status, create_time) VALUES
(1, 'admin', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '系统管理员', 'admin@cust.edu.cn', '13800000001', NULL, '信息中心', NULL, '系统管理,运维', 'ADMIN', 1, DATE_SUB(NOW(), INTERVAL 90 DAY)),
(2, 'student', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '林同学', 'student@cust.edu.cn', '13800000002', NULL, '计算机科学技术学院', 'S26051420', 'Java,数据结构', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 80 DAY)),
(3, 'leader1', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '林思远', 'leader1@cust.edu.cn', '13800000003', NULL, '计算机科学技术学院', 'S26051401', 'Java,Spring Boot,团队管理', 'CLUB_LEADER', 1, DATE_SUB(NOW(), INTERVAL 70 DAY)),
(4, 'leader2', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '苏婉清', 'leader2@cust.edu.cn', '13800000004', NULL, '艺术设计学院', 'S26051402', '摄影,平面设计,公众号运营', 'CLUB_LEADER', 1, DATE_SUB(NOW(), INTERVAL 65 DAY)),
(5, 'leader3', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '周浩然', 'leader3@cust.edu.cn', '13800000005', NULL, '体育学院', 'S26051403', '篮球,赛事组织,急救', 'CLUB_LEADER', 1, DATE_SUB(NOW(), INTERVAL 60 DAY)),
(6, 'student1', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '杜锦超', 'student1@cust.edu.cn', '13800000006', NULL, '计算机科学技术学院', 'S26051421', 'Java,Vue,算法,UE5', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 40 DAY)),
(7, 'student2', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '王晓彤', 'student2@cust.edu.cn', '13800000007', NULL, '外国语学院', 'S26051422', '英语,演讲,文案', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 35 DAY)),
(8, 'student3', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '李泽宇', 'student3@cust.edu.cn', '13800000008', NULL, '机电工程学院', 'S26051423', '嵌入式,Python,机器人', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 30 DAY)),
(9, 'student4', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '赵一诺', 'student4@cust.edu.cn', '13800000009', NULL, '经济管理学院', 'S26051424', '数据分析,Excel,运营', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 25 DAY)),
(10, 'student5', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '孙嘉怡', 'student5@cust.edu.cn', '13800000010', NULL, '文学院', 'S26051425', '写作,新媒体,摄影', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 20 DAY)),
(11, 'student6', '$2a$10$XKksBZSN6UM6kDSikToc6OLfBsCOR6qyH5UZ4RrbuZzyB1qoUk/Di', '周子涵', 'student6@cust.edu.cn', '13800000011', NULL, '数学与统计学院', 'S26051426', '数学建模,Python,Matlab', 'STUDENT', 1, DATE_SUB(NOW(), INTERVAL 12 DAY));

-- ========== 2. 社团（9 个：7 已批准 + 2 待审批） ==========
INSERT INTO club (id, name, description, category, logo, leader_id, member_count, status, create_time, update_time) VALUES
(1, '计算机协会', '汇聚热爱编程与技术的同学，定期举办技术分享、算法训练与项目实战，欢迎零基础同学加入。', '科技', 'https://picsum.photos/seed/cust-club1/400/400', 3, 6, 'APPROVED', DATE_SUB(NOW(), INTERVAL 55 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2, '摄影协会', '用镜头记录校园四季，不定期组织外拍实践与后期修图分享。', '文艺', 'https://picsum.photos/seed/cust-club2/400/400', 4, 5, 'APPROVED', DATE_SUB(NOW(), INTERVAL 52 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, '篮球社', '每周训练 + 院系友谊赛，欢迎所有热爱篮球的同学。', '体育', 'https://picsum.photos/seed/cust-club3/400/400', 5, 5, 'APPROVED', DATE_SUB(NOW(), INTERVAL 50 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
(4, '青年志愿者协会', '立足校园、服务社区，开展支教、敬老、环保等志愿活动。', '公益', 'https://picsum.photos/seed/cust-club4/400/400', 3, 4, 'APPROVED', DATE_SUB(NOW(), INTERVAL 48 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY)),
(5, '英语演讲社', '每周英语角与即兴演讲训练，备战演讲比赛与外研社杯。', '学术', 'https://picsum.photos/seed/cust-club5/400/400', 4, 4, 'APPROVED', DATE_SUB(NOW(), INTERVAL 45 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY)),
(6, '机器人创客社', '嵌入式、机器人设计与竞赛备战，实验室全天开放。', '科技', 'https://picsum.photos/seed/cust-club6/400/400', 5, 4, 'APPROVED', DATE_SUB(NOW(), INTERVAL 42 DAY), DATE_SUB(NOW(), INTERVAL 8 DAY)),
(7, '羽毛球俱乐部', '每周二、四晚体育馆羽毛球活动，欢迎加入交流。', '体育', NULL, 4, 1, 'PENDING', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(8, '民谣吉他社', '零基础吉他教学 + 校园草坪弹唱会。', '文艺', 'https://picsum.photos/seed/cust-club8/400/400', 3, 3, 'APPROVED', DATE_SUB(NOW(), INTERVAL 40 DAY), DATE_SUB(NOW(), INTERVAL 9 DAY)),
(9, '数学建模协会', '数学建模竞赛培训、真题复盘与队友互选。', '学术', NULL, 5, 1, 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ========== 3. 社团成员（含 2 条待审批入社申请） ==========
INSERT INTO club_member (club_id, user_id, role, status, apply_reason, join_time) VALUES
(1, 3, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 55 DAY)),
(1, 6, 'MEMBER', 'APPROVED', '对后端开发感兴趣，想系统学习 Spring Boot', DATE_SUB(NOW(), INTERVAL 30 DAY)),
(1, 7, 'MEMBER', 'APPROVED', '想学点技术，方便以后找工作', DATE_SUB(NOW(), INTERVAL 28 DAY)),
(1, 8, 'MEMBER', 'APPROVED', '嵌入式方向，希望交流 C 语言与算法', DATE_SUB(NOW(), INTERVAL 25 DAY)),
(1, 9, 'MEMBER', 'APPROVED', '想了解数据分析相关技术', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(1, 10, 'MEMBER', 'APPROVED', '对产品和技术都感兴趣', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(1, 11, 'MEMBER', 'PENDING', '数学专业，想做算法和建模方向的项目', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 4, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 52 DAY)),
(2, 10, 'MEMBER', 'APPROVED', '喜欢拍照，想提升构图和后期', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(2, 11, 'MEMBER', 'APPROVED', '想学摄影记录大学生活', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(2, 6, 'MEMBER', 'APPROVED', '想拍点校园风景', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(2, 7, 'MEMBER', 'PENDING', '希望学习人像摄影和后期修图', DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 5, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 50 DAY)),
(3, 8, 'MEMBER', 'APPROVED', '热爱篮球，想参加院系比赛', DATE_SUB(NOW(), INTERVAL 22 DAY)),
(3, 9, 'MEMBER', 'APPROVED', '打后卫，希望一起训练', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(3, 2, 'MEMBER', 'APPROVED', '每周固定打球', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(3, 6, 'MEMBER', 'APPROVED', '想锻炼身体，减脂增肌', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 3, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 48 DAY)),
(4, 7, 'MEMBER', 'APPROVED', '想参加支教和敬老活动', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(4, 9, 'MEMBER', 'APPROVED', '热心公益，有活动组织经验', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(4, 10, 'MEMBER', 'APPROVED', '希望用文字记录志愿故事', DATE_SUB(NOW(), INTERVAL 12 DAY)),
(5, 4, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 45 DAY)),
(5, 7, 'MEMBER', 'APPROVED', '英语专业，想提升即兴演讲能力', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(5, 2, 'MEMBER', 'APPROVED', '想练口语', DATE_SUB(NOW(), INTERVAL 14 DAY)),
(5, 11, 'MEMBER', 'APPROVED', '准备外研社杯', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(6, 5, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 42 DAY)),
(6, 8, 'MEMBER', 'APPROVED', '做过智能小车，想继续深入', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(6, 11, 'MEMBER', 'APPROVED', '负责算法和建模部分', DATE_SUB(NOW(), INTERVAL 16 DAY)),
(6, 6, 'MEMBER', 'APPROVED', '想学嵌入式开发', DATE_SUB(NOW(), INTERVAL 9 DAY)),
(7, 4, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(8, 3, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 40 DAY)),
(8, 10, 'MEMBER', 'APPROVED', '会一点吉他，想一起玩音乐', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(8, 2, 'MEMBER', 'APPROVED', '零基础，希望学弹唱', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(9, 5, 'LEADER', 'APPROVED', NULL, DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ========== 4. 社团动态 ==========
INSERT INTO club_post (club_id, user_id, title, content, create_time) VALUES
(1, 3, '本学期第一次技术分享会回顾', '周六晚我们分享了 Spring Boot 分层架构与接口鉴权实践，现场 30 多位同学参加，资料已上传群文件。', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(1, 6, '算法训练营第 3 周题单', '本周主题：二分查找与双指针，共 6 道题，欢迎新同学一起打卡。', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 4, '净月潭外拍活动报名预告', '本周六下午将组织净月潭秋色外拍，器材不限，手机也可以参加！', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 5, '新生杯篮球友谊赛圆满结束', '感谢 6 支队伍的积极参与，计算机学院联队获得冠军！', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(4, 7, '敬老院志愿服务活动总结', '我们陪老人聊天、表演节目，还为爷爷奶奶们讲解了手机防诈骗知识。', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(8, 3, '草坪弹唱会时间确定', '下周五晚上 7 点，主楼前草坪，带上歌单一起来。', DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ========== 5. 活动（8 场，覆盖 DRAFT/PUBLISHED/REGISTERING/IN_PROGRESS/FINISHED/CANCELLED） ==========
INSERT INTO activity (id, title, description, club_id, location, start_time, end_time, max_participants, current_participants, cover_image, status, organizer_id, create_time) VALUES
(1, '2026 冬季校园马拉松', '5 公里校园健康跑，沿校园环线设置 3 个补给点，完赛即可领取纪念奖牌。请提前 30 分钟到场检录。', 3, '操场东门外起点', DATE_ADD(NOW(), INTERVAL 5 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 5 DAY), INTERVAL 3 HOUR), 60, 8, 'https://picsum.photos/seed/cust-act1/800/480', 'REGISTERING', 3, DATE_SUB(NOW(), INTERVAL 5 DAY)),
(2, 'AI 编程工作坊：从大模型到 Agent', '手把手体验提示词工程、Function Calling 与 Agent 工作流，自带笔记本电脑。', 1, '计算机楼 305 实验室', DATE_ADD(NOW(), INTERVAL 2 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 2 DAY), INTERVAL 3 HOUR), 25, 5, 'https://picsum.photos/seed/cust-act2/800/480', 'REGISTERING', 3, DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, '摄影外拍实践：净月潭秋色', '指导老师带队，学习逆光人像与风光构图，请自带相机或手机。', 2, '净月潭公园西门', DATE_SUB(NOW(), INTERVAL 2 HOUR), DATE_ADD(NOW(), INTERVAL 3 HOUR), 20, 4, 'https://picsum.photos/seed/cust-act3/800/480', 'IN_PROGRESS', 4, DATE_SUB(NOW(), INTERVAL 6 DAY)),
(4, '新生杯篮球友谊赛', '各学院新生组队参赛，赛制为 5v5 全场，共 6 支队伍。', 3, '体育馆一号篮球场', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(DATE_SUB(NOW(), INTERVAL 10 DAY), INTERVAL -3 HOUR), 30, 6, 'https://picsum.photos/seed/cust-act4/800/480', 'FINISHED', 5, DATE_SUB(NOW(), INTERVAL 16 DAY)),
(5, '志愿者进社区：关爱老人', '走进社区敬老院，陪伴老人聊天、表演节目并普及防诈骗知识。', 4, '世纪街道社区服务中心', DATE_ADD(NOW(), INTERVAL 8 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 8 DAY), INTERVAL 3 HOUR), 20, 0, 'https://picsum.photos/seed/cust-act5/800/480', 'PUBLISHED', 3, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, '期末复习经验分享会', '邀请高年级学长学姐分享各科复习方法。', 1, '待定', DATE_ADD(NOW(), INTERVAL 12 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 12 DAY), INTERVAL 2 HOUR), 40, 0, NULL, 'DRAFT', 6, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(7, '夜跑打卡活动', '原定连续 7 天夜跑打卡，因场地施工取消。', 3, '操场', DATE_ADD(NOW(), INTERVAL 1 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 1 DAY), INTERVAL 1 HOUR), 50, 0, NULL, 'CANCELLED', 5, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(8, '民谣吉他弹唱会', '社团汇报演出 + 现场互动教学，欢迎带上你的吉他和歌单。', 8, '主楼前草坪', DATE_ADD(NOW(), INTERVAL 7 DAY), DATE_ADD(DATE_ADD(NOW(), INTERVAL 7 DAY), INTERVAL 3 HOUR), 40, 6, 'https://picsum.photos/seed/cust-act8/800/480', 'REGISTERING', 3, DATE_SUB(NOW(), INTERVAL 3 DAY));

-- ========== 6. 活动报名（与 current_participants 一致） ==========
INSERT INTO activity_registration (activity_id, user_id, status, register_time, check_in_time) VALUES
-- 活动 1：8 人已报名
(1, 2, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
(1, 6, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
(1, 7, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 3 DAY), NULL),
(1, 8, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(1, 9, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(1, 10, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(1, 11, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(1, 3, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
-- 活动 2：5 人已报名
(2, 6, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(2, 7, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(2, 8, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(2, 11, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(2, 2, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 12 HOUR), NULL),
-- 活动 3：4 人报名，2 人已签到
(3, 6, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(3, 10, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 50 MINUTE)),
(3, 11, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(3, 2, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
-- 活动 4（已结束）：6 人全部签到
(4, 2, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 6, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 12 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 8, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 9, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 10, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 11 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
(4, 11, 'CHECKED_IN', DATE_SUB(NOW(), INTERVAL 10 DAY), DATE_SUB(NOW(), INTERVAL 10 DAY)),
-- 活动 8：6 人已报名
(8, 2, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(8, 6, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 2 DAY), NULL),
(8, 7, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(8, 9, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(8, 10, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 1 DAY), NULL),
(8, 11, 'REGISTERED', DATE_SUB(NOW(), INTERVAL 6 HOUR), NULL);

INSERT INTO activity_checkin (activity_id, user_id, checkin_time, checkin_method) VALUES
(3, 6, DATE_SUB(NOW(), INTERVAL 1 HOUR), 'QR_CODE'),
(3, 10, DATE_SUB(NOW(), INTERVAL 50 MINUTE), 'QR_CODE'),
(4, 2, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE'),
(4, 6, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE'),
(4, 8, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE'),
(4, 9, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE'),
(4, 10, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE'),
(4, 11, DATE_SUB(NOW(), INTERVAL 10 DAY), 'QR_CODE');

-- ========== 7. 竞赛（5 场，覆盖校级/省级/国家级与三种状态） ==========
INSERT INTO competition (id, name, description, organizer, level, register_deadline, start_date, end_date, status, create_time) VALUES
(1, '全国大学生计算机设计大赛', '面向全国高校大学生的计算机设计竞赛，涵盖软件应用与开发、人工智能应用等赛道，每队 2~4 人。', '教育部高校计算机类专业教学指导委员会', 'NATIONAL', DATE_ADD(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 30 DAY), DATE_ADD(CURDATE(), INTERVAL 60 DAY), 'RECRUITING', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(2, '吉林省大学生程序设计竞赛', '以团队为单位参加，3 人一队，5 小时内解决 10 道算法题。', '吉林省教育厅', 'PROVINCE', DATE_ADD(CURDATE(), INTERVAL 5 DAY), DATE_ADD(CURDATE(), INTERVAL 20 DAY), DATE_ADD(CURDATE(), INTERVAL 21 DAY), 'RECRUITING', DATE_SUB(NOW(), INTERVAL 6 DAY)),
(3, '校园 APP 创新设计大赛', '围绕校园生活场景设计一款移动应用或小程序，提交原型与方案文档。', '校团委', 'SCHOOL', DATE_SUB(CURDATE(), INTERVAL 2 DAY), DATE_ADD(CURDATE(), INTERVAL 10 DAY), DATE_ADD(CURDATE(), INTERVAL 30 DAY), 'RECRUITING', DATE_SUB(NOW(), INTERVAL 20 DAY)),
(4, '蓝桥杯省赛模拟赛', '赛前全真模拟，按照正式考试流程进行。', '计算机协会', 'PROVINCE', DATE_SUB(CURDATE(), INTERVAL 3 DAY), DATE_SUB(CURDATE(), INTERVAL 1 DAY), DATE_ADD(CURDATE(), INTERVAL 5 DAY), 'IN_PROGRESS', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(5, '数学建模校赛', '三人一队，72 小时完成一篇建模论文。', '数学与统计学院', 'SCHOOL', DATE_SUB(CURDATE(), INTERVAL 40 DAY), DATE_SUB(CURDATE(), INTERVAL 30 DAY), DATE_SUB(CURDATE(), INTERVAL 20 DAY), 'FINISHED', DATE_SUB(NOW(), INTERVAL 45 DAY));

INSERT INTO competition_team (id, competition_id, name, leader_id, description, member_count, max_members, status, create_time) VALUES
(1, 1, '夜航船', 6, '已有前端和后端，缺一名做 UI 设计和答辩文档的同学', 3, 4, 'RECRUITING', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(2, 1, '代码诗人', 9, '方向：数据分析与可视化，欢迎会 Python 的同学', 2, 4, 'RECRUITING', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(3, 2, '长理一队', 6, '算法方向，已满员', 3, 3, 'FULL', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(4, 2, '香农的信徒', 9, '还差两名队友，一起来刷题', 1, 4, 'RECRUITING', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(5, 3, '校园星火', 7, '做校园二手交易小程序，缺设计与运营', 2, 4, 'RECRUITING', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(6, 4, '蓝桥冲刺队', 8, '每周三次模拟训练', 2, 3, 'RECRUITING', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(7, 5, '数模三人组', 11, '建模 + 编程 + 写作分工明确', 3, 3, 'FINISHED', DATE_SUB(NOW(), INTERVAL 44 DAY));

INSERT INTO team_member (team_id, user_id, role, join_time) VALUES
(1, 6, 'LEADER', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(1, 7, 'MEMBER', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1, 8, 'MEMBER', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(2, 9, 'LEADER', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(2, 10, 'MEMBER', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(3, 6, 'LEADER', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, 8, 'MEMBER', DATE_SUB(NOW(), INTERVAL 4 DAY)),
(3, 11, 'MEMBER', DATE_SUB(NOW(), INTERVAL 3 DAY)),
(4, 9, 'LEADER', DATE_SUB(NOW(), INTERVAL 2 DAY)),
(5, 7, 'LEADER', DATE_SUB(NOW(), INTERVAL 18 DAY)),
(5, 10, 'MEMBER', DATE_SUB(NOW(), INTERVAL 15 DAY)),
(6, 8, 'LEADER', DATE_SUB(NOW(), INTERVAL 8 DAY)),
(6, 11, 'MEMBER', DATE_SUB(NOW(), INTERVAL 7 DAY)),
(7, 11, 'LEADER', DATE_SUB(NOW(), INTERVAL 44 DAY)),
(7, 9, 'MEMBER', DATE_SUB(NOW(), INTERVAL 43 DAY)),
(7, 6, 'MEMBER', DATE_SUB(NOW(), INTERVAL 42 DAY));

-- ========== 8. 二手闲置（12 件：8 在售 / 2 已预约 / 2 已售出） ==========
INSERT INTO secondhand_item (id, title, description, price, category, condition_level, images, seller_id, buyer_id, status, create_time, update_time) VALUES
(1, '高等数学 同济第七版 上册', '大一用过，书页干净，有少量铅笔批注，附送配套练习册。', 18.00, '教材', '九成新', '["https://picsum.photos/seed/cust-sh1/640/480"]', 6, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 6 DAY)),
(2, '罗技 MX Master 3S 无线鼠标', '去年双十一购入，功能一切正常，因换新出，包装盒和接收器都在。', 329.00, '电子产品', '九五新', '["https://picsum.photos/seed/cust-sh2/640/480"]', 7, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, '宿舍小台灯（护眼三档调光）', '可充电，三档亮度调节，毕业清仓。', 25.00, '生活用品', '九成新', '["https://picsum.photos/seed/cust-sh3/640/480"]', 8, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
(4, '考研英语一真题集（2015-2024）', '只做过前两年的题，后面全新，适合准备考研的同学。', 35.00, '教材', '八成新', '["https://picsum.photos/seed/cust-sh4/640/480"]', 9, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
(5, 'iPad 第 9 代 64G WiFi 版', '屏幕无划痕，电池健康，含保护壳和原装充电器。', 1450.00, '电子产品', '九成新', '["https://picsum.photos/seed/cust-sh5/640/480"]', 10, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(6, '尤尼克斯羽毛球拍（双拍）', '入门款，拍线刚换过，适合新手。', 120.00, '生活用品', '九成新', '["https://picsum.photos/seed/cust-sh6/640/480"]', 5, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(7, '蓝牙机械键盘 青轴 87 键', '打字手感很好，宿舍太吵所以出掉。', 89.00, '电子产品', '九五新', '["https://picsum.photos/seed/cust-sh7/640/480"]', 11, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(8, '冬季加厚棉被（1.5m）', '买多了没拆封，全新。', 45.00, '生活用品', '全新', '["https://picsum.photos/seed/cust-sh8/640/480"]', 2, NULL, 'ON_SALE', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(9, '21 速山地自行车', '骑了两年，刹车和变速都保养过，送车锁。', 380.00, '电子产品', '八成新', '["https://picsum.photos/seed/cust-sh9/640/480"]', 3, 6, 'RESERVED', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(10, '大学物理教材 + 实验报告册', '两本一起出，有笔记。', 12.00, '教材', '九成新', '["https://picsum.photos/seed/cust-sh10/640/480"]', 4, 7, 'SOLD', DATE_SUB(NOW(), INTERVAL 8 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(11, '保温杯 500ml 全新未拆', '活动奖品，用不上，低价出。', 30.00, '生活用品', '全新', '["https://picsum.photos/seed/cust-sh11/640/480"]', 8, 9, 'RESERVED', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(12, '蓝牙音箱 小钢炮', '音质不错，续航 8 小时左右。', 59.00, '电子产品', '九成新', '["https://picsum.photos/seed/cust-sh12/640/480"]', 10, 6, 'SOLD', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY));

-- ========== 9. 失物招领（8 条） ==========
INSERT INTO lost_found (id, type, title, description, location, contact, lost_date, images, publisher_id, finder_id, status, create_time, update_time) VALUES
(1, 'LOST', '蓝色校园一卡通（学号 S26051421）', '卡套是透明的，卡背面有姓名贴。捡到请联系，非常感谢！', '第三教学楼 201 教室', '微信 s26051421', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '["https://picsum.photos/seed/cust-lf1/640/480"]', 6, NULL, 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(2, 'FOUND', '黑色雨伞，伞柄有白色贴纸', '在图书馆一楼大厅靠窗座位捡到，已暂交图书馆前台。', '图书馆一楼大厅', '13800000007', DATE_SUB(CURDATE(), INTERVAL 1 DAY), '["https://picsum.photos/seed/cust-lf2/640/480"]', 7, NULL, 'PENDING', DATE_SUB(NOW(), INTERVAL 1 DAY), DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, 'LOST', '白色 AirPods 左耳', '体育馆看台遗失，耳机盒上有一个小草莓挂件。', '体育馆看台', 'QQ 123456789', DATE_SUB(CURDATE(), INTERVAL 3 DAY), '["https://picsum.photos/seed/cust-lf3/640/480"]', 9, 8, 'CLAIMED', DATE_SUB(NOW(), INTERVAL 3 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(4, 'FOUND', '钥匙一串（三把，含宿舍门禁卡）', '二食堂门口捡到，已交至保卫处。', '二食堂门口', '13912345678', DATE_SUB(CURDATE(), INTERVAL 4 DAY), '["https://picsum.photos/seed/cust-lf4/640/480"]', 10, NULL, 'RESOLVED', DATE_SUB(NOW(), INTERVAL 4 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(5, 'LOST', '学生证（王同学）', '在操场跑步时遗失，已有人联系认领。', '操场', '15800000011', DATE_SUB(CURDATE(), INTERVAL 6 DAY), NULL, 11, 2, 'RESOLVED', DATE_SUB(NOW(), INTERVAL 6 DAY), DATE_SUB(NOW(), INTERVAL 4 DAY)),
(6, 'FOUND', 'Kindle 阅读器 黑色保护套', '教辅楼三楼自习室捡到，屏幕显示正常。', '教辅楼 3 楼自习室', '微信 kindle_find', DATE_SUB(CURDATE(), INTERVAL 2 DAY), '["https://picsum.photos/seed/cust-lf6/640/480"]', 8, NULL, 'PENDING', DATE_SUB(NOW(), INTERVAL 2 DAY), DATE_SUB(NOW(), INTERVAL 2 DAY)),
(7, 'LOST', '红色保温杯', '实验楼 401 上完课忘拿了，杯身有姓名缩写。', '实验楼 401', '13600000002', DATE_SUB(CURDATE(), INTERVAL 5 DAY), '["https://picsum.photos/seed/cust-lf7/640/480"]', 2, 11, 'CLAIMED', DATE_SUB(NOW(), INTERVAL 5 DAY), DATE_SUB(NOW(), INTERVAL 3 DAY)),
(8, 'FOUND', '蓝色双肩包 内有课本', '主干道长椅旁捡到，已联系到失主。', '主干道', '18700000009', DATE_SUB(CURDATE(), INTERVAL 7 DAY), NULL, 9, NULL, 'PENDING', DATE_SUB(NOW(), INTERVAL 7 DAY), DATE_SUB(NOW(), INTERVAL 7 DAY));

-- ========== 10. 校园公告 ==========
INSERT INTO announcement (title, content, publisher_id, status, create_time) VALUES
('关于开展 2026 年冬季校园马拉松的通知', '学校将于下周举办冬季校园马拉松，请报名的同学提前 30 分钟到场检录，注意保暖和安全。', 1, 'PUBLISHED', DATE_SUB(NOW(), INTERVAL 3 DAY)),
('第十二周社团活动审批结果公示', '本周共收到社团活动申请 6 项，通过 5 项，详见各社团公告。', 1, 'PUBLISHED', DATE_SUB(NOW(), INTERVAL 5 DAY)),
('关于期末考试周自习室开放安排', '第十二周起教学楼三层至五层自习室延时开放至 22:30。', 1, 'PUBLISHED', DATE_SUB(NOW(), INTERVAL 2 DAY)),
('失物招领处搬迁通知', '失物招领服务点已由行政楼一层搬迁至学生服务中心 102 室。', 1, 'PUBLISHED', DATE_SUB(NOW(), INTERVAL 1 DAY));

-- ========== 11. 站内通知（student1 有 2 条未读） ==========
INSERT INTO notification (user_id, title, content, type, ref_id, is_read, create_time) VALUES
(6, '报名成功', '您已成功报名活动《2026 冬季校园马拉松》，请准时参加', 'ACTIVITY_REMIND', 1, 0, DATE_SUB(NOW(), INTERVAL 2 HOUR)),
(6, '入社申请结果', '您申请加入的社团《摄影协会》已通过，欢迎加入', 'CLUB_JOIN', 2, 0, DATE_SUB(NOW(), INTERVAL 5 HOUR)),
(6, '商品被预约', '您发布的《21 速山地自行车》有同学预约了，请及时确认成交', 'SECONDHAND', 9, 1, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, '交易成功', '您购买的《蓝牙音箱 小钢炮》已确认成交，请与卖家联系', 'TRADE', 12, 1, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(6, '组队新成员', '队员 王晓彤 加入了您的队伍《夜航船》', 'TEAM', 1, 1, DATE_SUB(NOW(), INTERVAL 3 DAY)),
(1, '有社团等待审批', '社团《羽毛球俱乐部》已提交申请，请前往管理后台处理', 'SYSTEM', 7, 0, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(1, '有社团等待审批', '社团《数学建模协会》已提交申请，请前往管理后台处理', 'SYSTEM', 9, 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(3, '社团审批结果', '您的社团《计算机协会》已通过审批', 'CLUB_APPROVAL', 1, 1, DATE_SUB(NOW(), INTERVAL 54 DAY));

-- ========== 12. 收藏 / 评论 / 操作日志 ==========
INSERT INTO favorite (user_id, target_type, target_id, create_time) VALUES
(6, 'ACTIVITY', 1, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(6, 'SECONDHAND', 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, 'LOST_FOUND', 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(7, 'ACTIVITY', 2, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(9, 'ACTIVITY', 8, DATE_SUB(NOW(), INTERVAL 1 DAY));

INSERT INTO comment (user_id, target_type, target_id, content, parent_id, create_time) VALUES
(7, 'ACTIVITY', 1, '去年跑过一次，补给点的姜茶特别暖，今年继续报名！', 0, DATE_SUB(NOW(), INTERVAL 2 DAY)),
(8, 'ACTIVITY', 1, '请问 5 公里有配速要求吗？第一次跑有点紧张。', 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, 'ACTIVITY', 1, '没有配速要求，安全完赛就行，欢迎一起跑～', 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, 'ACTIVITY', 3, '净月潭的光线太棒了，老师讲的逆光人像很实用。', 0, DATE_SUB(NOW(), INTERVAL 1 HOUR)),
(7, 'SECONDHAND', 1, '请问里面有笔记影响使用吗？', 0, DATE_SUB(NOW(), INTERVAL 1 DAY)),
(6, 'SECONDHAND', 1, '只有少量铅笔批注，不影响阅读，可擦掉。', 0, DATE_SUB(NOW(), INTERVAL 20 HOUR)),
(10, 'CLUB_POST', 1, '分享会干货满满，期待下一期！', 0, DATE_SUB(NOW(), INTERVAL 5 DAY));

INSERT INTO operation_log (user_id, module, action, method, params, ip, create_time) VALUES
(1, '社团管理', '审批社团', 'ClubController.approve(..)', '[1,true,"同意"]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 54 DAY)),
(1, '社团管理', '审批社团', 'ClubController.approve(..)', '[2,true,"同意"]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 51 DAY)),
(3, '活动管理', '发布活动', 'ActivityController.publish(..)', '[1]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, '活动管理', '开放报名', 'ActivityController.open(..)', '[1]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 5 DAY)),
(3, '社团管理', '审批入社申请', 'ClubController.approveMember(..)', '[1,7,true]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 28 DAY)),
(5, '活动管理', '结束活动', 'ActivityController.finish(..)', '[4]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 10 DAY)),
(1, '用户管理', '修改用户角色', 'UserController.changeRole(..)', '[3,"CLUB_LEADER"]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 70 DAY)),
(1, '社团管理', '审批社团', 'ClubController.approve(..)', '[3,true,"同意"]', '127.0.0.1', DATE_SUB(NOW(), INTERVAL 49 DAY));

-- ========== 13. 近 14 天统计快照（供 ECharts 趋势图） ==========
INSERT INTO stat_daily (stat_date, new_users, active_users, new_activities, new_secondhand, new_clubs) VALUES
(DATE_SUB(CURDATE(), INTERVAL 13 DAY), 1, 6, 1, 2, 1),
(DATE_SUB(CURDATE(), INTERVAL 12 DAY), 1, 8, 1, 1, 0),
(DATE_SUB(CURDATE(), INTERVAL 11 DAY), 0, 7, 2, 3, 0),
(DATE_SUB(CURDATE(), INTERVAL 10 DAY), 2, 9, 1, 2, 1),
(DATE_SUB(CURDATE(), INTERVAL 9 DAY), 1, 10, 0, 1, 0),
(DATE_SUB(CURDATE(), INTERVAL 8 DAY), 1, 12, 2, 2, 1),
(DATE_SUB(CURDATE(), INTERVAL 7 DAY), 2, 14, 1, 3, 0),
(DATE_SUB(CURDATE(), INTERVAL 6 DAY), 1, 11, 1, 2, 0),
(DATE_SUB(CURDATE(), INTERVAL 5 DAY), 1, 13, 2, 1, 1),
(DATE_SUB(CURDATE(), INTERVAL 4 DAY), 0, 15, 1, 2, 0),
(DATE_SUB(CURDATE(), INTERVAL 3 DAY), 1, 18, 1, 3, 1),
(DATE_SUB(CURDATE(), INTERVAL 2 DAY), 1, 21, 2, 2, 1),
(DATE_SUB(CURDATE(), INTERVAL 1 DAY), 1, 24, 1, 2, 2),
(CURDATE(), 0, 16, 0, 1, 0);

-- 同步 AUTO_INCREMENT 起始值（避免后续插入主键冲突）
ALTER TABLE sys_user AUTO_INCREMENT = 100;
ALTER TABLE club AUTO_INCREMENT = 100;
ALTER TABLE activity AUTO_INCREMENT = 100;
ALTER TABLE competition AUTO_INCREMENT = 100;
ALTER TABLE competition_team AUTO_INCREMENT = 100;
ALTER TABLE secondhand_item AUTO_INCREMENT = 100;
ALTER TABLE lost_found AUTO_INCREMENT = 100;
ALTER TABLE notification AUTO_INCREMENT = 100;
ALTER TABLE announcement AUTO_INCREMENT = 100;
ALTER TABLE club_post AUTO_INCREMENT = 100;
ALTER TABLE comment AUTO_INCREMENT = 100;
ALTER TABLE favorite AUTO_INCREMENT = 100;
ALTER TABLE operation_log AUTO_INCREMENT = 100;