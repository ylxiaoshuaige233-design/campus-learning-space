-- ============================================================
-- 校园学习空间服务平台 —— 初始化演示数据
-- 说明：
--   1. 本脚本只插入必要的演示数据，方便空库后直接启动联调。
--   2. 密码统一为 BCrypt("$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy")
--      对应的明文是 "123456"。上线前必须替换为真实密码散列。
--   3. 信用分值、时间粒度、签到期限等参数在 sys_config 中先放 NULL 或占位值，
--      等需求确认后更新具体值。
--   4. 所有 INSERT 不写 id 值，让自增主键自动分配。
-- ============================================================

USE `campus_learning_space`;

-- ============================================================
-- 1. 三种固定角色
-- ============================================================
INSERT INTO `sys_role` (`role_code`, `role_name`) VALUES
    ('STUDENT', '学生'),
    ('TEACHER', '教师'),
    ('ADMIN',   '管理员');

-- ============================================================
-- 2. 预置权限点（按八个模块分组）
-- ============================================================
INSERT INTO `sys_permission` (`perm_code`, `perm_name`, `module_code`) VALUES
    -- 座位预约
    ('seat:reserve',          '提交座位预约',     'SEAT'),
    ('seat:cancel',           '取消座位预约',     'SEAT'),
    ('seat:checkin',          '到场签到',         'SEAT'),
    ('seat:temporary-leave',  '暂离与返回',       'SEAT'),
    ('seat:finish',           '提前结束',         'SEAT'),

    -- 课堂签到
    ('attendance:course-manage',   '维护课程班级课次', 'ATTENDANCE'),
    ('attendance:list-edit',       '维护签到资格名单', 'ATTENDANCE'),
    ('attendance:task-create',     '发起课堂签到任务', 'ATTENDANCE'),
    ('attendance:leave-review',    '请假审批',         'ATTENDANCE'),
    ('attendance:makeup-review',   '补签审核',         'ATTENDANCE'),
    ('attendance:query-mine',      '查询本人考勤',     'ATTENDANCE'),
    ('attendance:submit',          '提交签到',         'ATTENDANCE'),

    -- 教室预约
    ('room:apply',             '提交教室/研讨室申请', 'ROOM'),
    ('room:apply-cancel',      '取消申请',            'ROOM'),
    ('room:arrive-confirm',    '到场确认',            'ROOM'),
    ('room:audit',             '审核教室申请',        'ROOM'),

    -- 学习活动
    ('activity:publish',       '发布学习活动',        'ACTIVITY'),
    ('activity:enroll',        '活动报名',            'ACTIVITY'),
    ('activity:enroll-cancel', '取消报名',            'ACTIVITY'),
    ('activity:enroll-review','审核报名',            'ACTIVITY'),
    ('activity:sign-task',     '发起活动签到任务',    'ACTIVITY'),
    ('activity:feedback',     '提交活动反馈',        'ACTIVITY'),

    -- 设备借还
    ('equipment:borrow-apply',   '申请借用',        'EQUIPMENT'),
    ('equipment:borrow-cancel',  '取消申请',        'EQUIPMENT'),
    ('equipment:borrow-audit',   '审核借用',        'EQUIPMENT'),
    ('equipment:borrow-pickup',  '领取登记',        'EQUIPMENT'),
    ('equipment:borrow-return',  '归还验收',        'EQUIPMENT'),

    -- 信用
    ('credit:view-mine',    '查看本人信用',       'CREDIT'),
    ('credit:appeal',       '提交申诉',           'CREDIT'),
    ('credit:handle',       '处理申诉/信用',      'CREDIT'),

    -- 报修
    ('repair:submit',       '提交报修',           'REPAIR'),
    ('repair:handle',       '处理报修工单',       'REPAIR'),
    ('repair:pause',        '暂停/恢复资源',      'REPAIR'),

    -- 通知与审计
    ('notice:view-personal','查看个人通知',       'NOTICE'),
    ('notice:announce',     '发布公告',           'NOTICE'),
    ('notice:stats',       '查看统计',           'NOTICE'),
    ('notice:user-manage',  '账号管理',           'NOTICE'),
    ('notice:space-manage', '空间资源管理',       'NOTICE');

-- ============================================================
-- 3. 角色-权限关联（按角色预置；查询时通过 INNER JOIN sys_role_permission 获取）
-- ============================================================

-- 先把 role_code 和 perm_code 映射到各自的 id，然后写入关联。
-- 这里用嵌套子查询保持独立于具体 id 值（因为主键由自增分配）。

-- 学生（STUDENT）
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r, `sys_permission` p
WHERE r.`role_code` = 'STUDENT' AND p.`perm_code` IN (
    'seat:reserve', 'seat:cancel', 'seat:checkin', 'seat:temporary-leave', 'seat:finish',
    'attendance:query-mine', 'attendance:submit', 'attendance:leave-review', 'attendance:makeup-review',
    'room:apply', 'room:apply-cancel', 'room:arrive-confirm',
    'activity:enroll', 'activity:enroll-cancel', 'activity:feedback',
    'equipment:borrow-apply', 'equipment:borrow-cancel',
    'credit:view-mine', 'credit:appeal',
    'repair:submit',
    'notice:view-personal'
);

-- 教师（TEACHER）
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r, `sys_permission` p
WHERE r.`role_code` = 'TEACHER' AND p.`perm_code` IN (
    -- 教师可以提交自己的教室申请、查看自己的考勤相关
    'room:apply', 'room:apply-cancel', 'room:arrive-confirm',
    -- 课程/签到
    'attendance:course-manage', 'attendance:list-edit', 'attendance:task-create',
    'attendance:leave-review', 'attendance:makeup-review',
    'attendance:query-mine', 'attendance:submit',
    -- 活动
    'activity:publish', 'activity:enroll-review', 'activity:sign-task',
    -- 教师也可以参与学生侧的座位预约（可选）
    'seat:reserve', 'seat:cancel', 'seat:checkin', 'seat:temporary-leave', 'seat:finish',
    'activity:enroll', 'activity:enroll-cancel', 'activity:feedback',
    'equipment:borrow-apply', 'equipment:borrow-cancel',
    'credit:view-mine', 'credit:appeal',
    'repair:submit',
    'notice:view-personal', 'notice:stats'
);

-- 管理员（ADMIN）：拥有所有权限
INSERT INTO `sys_role_permission` (`role_id`, `permission_id`)
SELECT r.`id`, p.`id` FROM `sys_role` r, `sys_permission` p
WHERE r.`role_code` = 'ADMIN';

-- ============================================================
-- 4. 演示账号（密码统一 "123456"，上线前必须替换）
-- ============================================================
INSERT INTO `sys_user` (`username`, `password_hash`, `real_name`, `user_no`, `phone`, `role_id`, `status`)
SELECT 'admin',  '$2a$10$9ZoFprd94DErk2bTmFUkA.cx6QlWHeWtU9rFz/bReJDp5C9.rExGu', '系统管理员', 'ADMIN001', '13800000000', r.`id`, 'ENABLED' FROM `sys_role` r WHERE r.`role_code` = 'ADMIN'
UNION ALL
SELECT 'teacher1', '$2a$10$/1WzsmRRJGIqXp3/.fuZ1.xPBqODsacSr/EXlp8c.rWbBSy9U6dm6', '张老师',     'T2026001',    '13800000001', r.`id`, 'ENABLED' FROM `sys_role` r WHERE r.`role_code` = 'TEACHER'
UNION ALL
SELECT 'student1', '$2a$10$Ber75juA0P/Zrw8tH4oWmuLeUS/4sw55l4UUiEkScCkG3m5yns58q', '李同学',     'S20260001',   '13800000002', r.`id`, 'ENABLED' FROM `sys_role` r WHERE r.`role_code` = 'STUDENT'
UNION ALL
SELECT 'student2', '$2a$10$Jhkgh1LMYUaLmfYrgxWP5eLiZ083u6cu/kr62AYH7u81EmmqFz2wu', '王同学',     'S20260002',   '13800000003', r.`id`, 'ENABLED' FROM `sys_role` r WHERE r.`role_code` = 'STUDENT';

-- ============================================================
-- 5. 系统配置参数（业务会在启动时读取；值为 NULL 时表示"尚未确认，不启动该规则"）
-- ============================================================
INSERT INTO `sys_config` (`config_key`, `config_value`, `remark`) VALUES
    ('slot_minutes',               NULL,  '统一时间槽粒度（分钟），Q1 待确认'),
    ('seat_checkin_minutes',       NULL,  '座位预约签到期限（分钟），Q2 待确认'),
    ('temp_leave_minutes',         NULL,  '暂离最长时限（分钟），Q2 待确认'),
    ('room_arrive_minutes',        NULL,  '教室申请到场期限（分钟），Q2 待确认'),
    ('borrow_pending_hours',       NULL,  '设备审核通过后未领取过期时间（小时）'),
    ('attachment_max_bytes',       NULL,  '附件大小上限（字节），Q16 待确认'),
    ('attachment_types',           NULL,  '允许的附件扩展名（逗号分隔），Q16 待确认'),
    ('credit_initial_score',       NULL,  '信用初始分，Q4 待确认'),
    ('credit_deduct_no_show',      NULL,  '座位爽约扣分，Q4 待确认'),
    ('credit_deduct_leave_timeout', NULL, '暂离超时扣分，Q4 待确认'),
    ('credit_deduct_equipment_overdue', NULL, '设备逾期扣分，Q4 待确认'),
    ('credit_reserve_limit',       NULL,  '预约限制阈值（低于此分值触发限制），Q4 待确认'),
    ('seat_reserve_max_minutes',   NULL,  '单次座位预约最长跨度（分钟），Q14 待确认'),
    ('seat_reserve_advance_days',  NULL,  '可提前预约的天数，Q14 待确认'),
    ('seat_reserve_daily_limit',   NULL,  '每日最多预约次数，Q14 待确认'),
    ('equipment_default_days',     NULL,  '设备默认借用天数，Q15 待确认');

-- ============================================================
-- 6. 空间资源（楼栋 → 房间 → 座位）
-- ============================================================
INSERT INTO `building` (`name`, `status`) VALUES
    ('教A楼', 'ENABLED'),
    ('教B楼', 'ENABLED');

-- 房间（STUDY 自习室 / SEMINAR 研讨室 / CLASSROOM 教室）
INSERT INTO `room` (`building_id`, `room_name`, `floor_no`, `room_type`, `capacity`, `equipment_desc`, `status`) VALUES
    -- 教A楼
    ((SELECT `id` FROM `building` WHERE `name` = '教A楼'), 'A101 自习室',   1, 'STUDY',   60, '安静自习区',                                'OPEN'),
    ((SELECT `id` FROM `building` WHERE `name` = '教A楼'), 'A102 研讨室',   1, 'SEMINAR', 10, '白板、投影仪',                              'OPEN'),
    ((SELECT `id` FROM `building` WHERE `name` = '教A楼'), 'A201 教室',     2, 'CLASSROOM', 40, '投影仪、音响',                            'OPEN'),
    -- 教B楼
    ((SELECT `id` FROM `building` WHERE `name` = '教B楼'), 'B301 自习室',   3, 'STUDY',   80, '安静自习区，插座充足',                       'OPEN'),
    ((SELECT `id` FROM `building` WHERE `name` = '教B楼'), 'B401 研讨室',   4, 'SEMINAR', 12, '白板、投影仪、圆桌',                        'OPEN'),
    ((SELECT `id` FROM `building` WHERE `name` = '教B楼'), 'B501 大教室',   5, 'CLASSROOM', 120, '投影仪、音响、阶梯座位',                  'OPEN');

-- 座位（只给两个自习室生成，10 × 6 = 60 个；演示用只生成少量）
INSERT INTO `seat` (`room_id`, `seat_label`, `row_no`, `col_no`, `status`)
SELECT r.`id`,
       CONCAT('A101-', LPAD(n.n + 1, 2, '0'), LPAD(m.m + 1, 2, '0')),
       n.n + 1, m.m + 1,
       'OPEN'
FROM `room` r
CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9) n
CROSS JOIN (SELECT 0 AS m UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) m
WHERE r.`room_name` = 'A101 自习室';

INSERT INTO `seat` (`room_id`, `seat_label`, `row_no`, `col_no`, `status`)
SELECT r.`id`,
       CONCAT('B301-', LPAD(n.n + 1, 2, '0'), LPAD(m.m + 1, 2, '0')),
       n.n + 1, m.m + 1,
       'OPEN'
FROM `room` r
CROSS JOIN (SELECT 0 AS n UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5 UNION ALL SELECT 6 UNION ALL SELECT 7 UNION ALL SELECT 8 UNION ALL SELECT 9 UNION ALL SELECT 10 UNION ALL SELECT 11 UNION ALL SELECT 12 UNION ALL SELECT 13) n
CROSS JOIN (SELECT 0 AS m UNION ALL SELECT 1 UNION ALL SELECT 2 UNION ALL SELECT 3 UNION ALL SELECT 4 UNION ALL SELECT 5) m
WHERE r.`room_name` = 'B301 自习室';

-- ============================================================
-- 7. 设备台账
-- ============================================================
INSERT INTO `equipment` (`name`, `category`, `total_qty`, `available_qty`, `locked_qty`, `borrowed_qty`, `repairing_qty`, `pickup_location`, `status`) VALUES
    ('USB 充电台灯', '台灯',    20, 20, 0, 0, 0, '教A楼 101 前台', 'OPEN'),
    ('多口插线板',   '插线板', 15, 15, 0, 0, 0, '教A楼 101 前台', 'OPEN'),
    ('白板笔套装',   '白板笔', 30, 30, 0, 0, 0, '教A楼 101 前台', 'OPEN');

-- ============================================================
-- 8. 课程与班级（教师 teacher1 负责的一门课）
-- ============================================================
INSERT INTO `course` (`course_name`, `teacher_id`, `semester`, `status`)
SELECT '数据结构', u.`id`, '2026-2027-1', 'OPEN'
FROM `sys_user` u WHERE u.`username` = 'teacher1';

INSERT INTO `course_class` (`course_id`, `class_name`)
SELECT c.`id`, '计算机2601班'
FROM `course` c WHERE c.`course_name` = '数据结构';

-- 把两个学生加入名单
INSERT INTO `course_class_student` (`course_class_id`, `student_id`)
SELECT cc.`id`, u.`id`
FROM `course_class` cc
JOIN `course` c ON cc.`course_id` = c.`id`
CROSS JOIN `sys_user` u
WHERE c.`course_name` = '数据结构' AND u.`username` IN ('student1', 'student2');

-- ============================================================
-- 初始化完毕
-- 后续业务数据（课次、签到任务、活动、借用单等）请通过页面或接口创建，不要在这里写死。
-- ============================================================
