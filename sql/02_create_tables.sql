-- ============================================================
-- 校园学习空间服务平台 —— 创建 39 张业务表
-- 目标环境：MySQL 8.0.31  (InnoDB + utf8mb4)
-- 主键：除 sys_config 外全部 BIGINT AUTO_INCREMENT
-- 顺序：按外键依赖从小到大，先基础后业务
-- ============================================================

USE `campus_learning_space`;

-- ============================================================
-- 第一组：基础表（无外键依赖）
-- ============================================================

-- 3.1 sys_role — 固定三种角色
DROP TABLE IF EXISTS `sys_role`;
CREATE TABLE `sys_role` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_code`   VARCHAR(32)  NOT NULL                 COMMENT 'STUDENT / TEACHER / ADMIN',
    `role_name`   VARCHAR(32)  NOT NULL                 COMMENT '显示名称',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_code` (`role_code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '角色表（三种固定角色）';

-- 3.2 sys_permission — 预置权限点
DROP TABLE IF EXISTS `sys_permission`;
CREATE TABLE `sys_permission` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `perm_code`    VARCHAR(64)  NOT NULL                 COMMENT '如 seat:reserve、attendance:review',
    `perm_name`    VARCHAR(64)  NOT NULL                 COMMENT '中文名称',
    `module_code`  VARCHAR(32)  NOT NULL                 COMMENT 'SEAT / ATTENDANCE / ROOM / ACTIVITY / EQUIPMENT / CREDIT / REPAIR / NOTICE',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_perm_code` (`perm_code`),
    KEY `idx_perm_module` (`module_code`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '预置权限点';

-- 3.5 sys_config — 参数表（唯一例外：VARCHAR 主键）
DROP TABLE IF EXISTS `sys_config`;
CREATE TABLE `sys_config` (
    `config_key`   VARCHAR(64)  NOT NULL COMMENT '配置项键名',
    `config_value` VARCHAR(255) NULL     COMMENT '配置值（可空表示尚未确认）',
    `remark`       VARCHAR(255) NOT NULL COMMENT '含义和单位',
    PRIMARY KEY (`config_key`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '系统配置参数（主键为业务键 config_key）';

-- 3.6 building — 楼栋
DROP TABLE IF EXISTS `building`;
CREATE TABLE `building` (
    `id`      BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`    VARCHAR(64)  NOT NULL                 COMMENT '楼栋名称',
    `status`  VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED / DISABLED',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_building_name` (`name`)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '楼栋';


-- ============================================================
-- 第二组：依赖基础表
-- ============================================================

-- 3.4 sys_user — 登录账号
DROP TABLE IF EXISTS `sys_user`;
CREATE TABLE `sys_user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `username`      VARCHAR(64)  NOT NULL                 COMMENT '登录名',
    `password_hash` VARCHAR(100) NOT NULL                 COMMENT '加盐散列（BCrypt 结果）',
    `real_name`     VARCHAR(32)  NOT NULL                 COMMENT '姓名',
    `user_no`       VARCHAR(32)  NOT NULL                 COMMENT '学号或工号',
    `phone`         VARCHAR(20)  NULL                     COMMENT '手机号（可空）',
    `role_id`       BIGINT       NOT NULL                 COMMENT '外键 sys_role.id',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'ENABLED' COMMENT 'ENABLED / DISABLED',
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_username` (`username`),
    UNIQUE KEY `uk_user_no` (`user_no`),
    KEY `idx_user_role` (`role_id`, `status`),
    CONSTRAINT `fk_user_role` FOREIGN KEY (`role_id`) REFERENCES `sys_role` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '登录账号';

-- 3.3 sys_role_permission — 角色与权限点的多对多关联
DROP TABLE IF EXISTS `sys_role_permission`;
CREATE TABLE `sys_role_permission` (
    `id`           BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `role_id`      BIGINT   NOT NULL                 COMMENT '外键 sys_role.id',
    `permission_id` BIGINT  NOT NULL                 COMMENT '外键 sys_permission.id',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_role_perm` (`role_id`, `permission_id`),
    KEY `idx_perm_role` (`permission_id`),
    CONSTRAINT `fk_rp_role`       FOREIGN KEY (`role_id`)       REFERENCES `sys_role`      (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_rp_permission` FOREIGN KEY (`permission_id`) REFERENCES `sys_permission` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '角色-权限点关联';

-- 3.7 room — 房间
DROP TABLE IF EXISTS `room`;
CREATE TABLE `room` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `building_id`   BIGINT       NOT NULL                 COMMENT '外键 building.id',
    `room_name`     VARCHAR(64)  NOT NULL                 COMMENT '房间名称',
    `floor_no`      INT          NOT NULL                 COMMENT '楼层',
    `room_type`     VARCHAR(16)  NOT NULL                 COMMENT 'STUDY / SEMINAR / CLASSROOM',
    `capacity`      INT          NOT NULL                 COMMENT '容纳人数',
    `equipment_desc` VARCHAR(255) NULL                     COMMENT '房间已有设备条件（文字）',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'OPEN'   COMMENT 'OPEN / PAUSED / CLOSED',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_building_room` (`building_id`, `room_name`),
    KEY `idx_room_type_status` (`room_type`, `status`),
    CONSTRAINT `fk_room_building` FOREIGN KEY (`building_id`) REFERENCES `building` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '自习室/研讨室/教室';

-- 3.8 seat — 座位
DROP TABLE IF EXISTS `seat`;
CREATE TABLE `seat` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `room_id`    BIGINT       NOT NULL                 COMMENT '外键 room.id',
    `seat_label` VARCHAR(32)  NOT NULL                 COMMENT '座位编号',
    `row_no`     INT          NOT NULL                 COMMENT '行（从 1 开始）',
    `col_no`     INT          NOT NULL                 COMMENT '列（从 1 开始）',
    `status`     VARCHAR(16)  NOT NULL DEFAULT 'OPEN'   COMMENT 'OPEN / PAUSED / CLOSED',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_room_seat`  (`room_id`, `seat_label`),
    UNIQUE KEY `uk_room_pos`   (`room_id`, `row_no`, `col_no`),
    KEY `idx_seat_status` (`room_id`, `status`),
    CONSTRAINT `fk_seat_room` FOREIGN KEY (`room_id`) REFERENCES `room` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '座位';


-- ============================================================
-- 第三组：房间占用（逻辑多态引用，无物理外键）
-- 先于引用它的业务表创建
-- ============================================================

-- 3.17 room_occupation — 房间的有效时段占用（三种来源共用）
DROP TABLE IF EXISTS `room_occupation`;
CREATE TABLE `room_occupation` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `room_id`     BIGINT       NOT NULL                 COMMENT '外键 room.id',
    `occupy_date` DATE         NOT NULL                 COMMENT '日期',
    `slot_index`  INT          NOT NULL                 COMMENT '时间槽序号（从当天 0 点开始）',
    `source_type` VARCHAR(32)  NOT NULL                 COMMENT 'COURSE_SESSION / ROOM_RESERVATION / ACTIVITY',
    `source_id`   BIGINT       NOT NULL                 COMMENT '来源表主键（多态，不建物理外键）',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_room_slot` (`room_id`, `occupy_date`, `slot_index`),
    KEY `idx_room_occ_source` (`source_type`, `source_id`),
    CONSTRAINT `fk_room_occ_room` FOREIGN KEY (`room_id`) REFERENCES `room` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '房间有效时段占用（课次/教室申请/活动共用）';


-- ============================================================
-- 第四组：座位预约（4 张表）
-- ============================================================

-- 3.11 seat_reservation — 座位预约主记录
DROP TABLE IF EXISTS `seat_reservation`;
CREATE TABLE `seat_reservation` (
    `id`                  BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`             BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `seat_id`             BIGINT       NOT NULL                 COMMENT '外键 seat.id',
    `reserve_date`        DATE         NOT NULL                 COMMENT '使用日期',
    `start_time`          TIME         NOT NULL                 COMMENT '计划开始',
    `end_time`            TIME         NOT NULL                 COMMENT '计划结束',
    `status`              VARCHAR(32)  NOT NULL DEFAULT 'WAIT_CHECKIN' COMMENT 'WAIT_CHECKIN / IN_USE / TEMP_LEAVE / FINISHED / CANCELLED / RELEASED',
    `checkin_deadline`    DATETIME     NOT NULL                 COMMENT '签到期限',
    `checkin_time`        DATETIME     NULL                     COMMENT '到场签到时间',
    `leave_start`         DATETIME     NULL                     COMMENT '当前暂离开始',
    `leave_deadline`      DATETIME     NULL                     COMMENT '当前暂离期限',
    `actual_end_time`     DATETIME     NULL                     COMMENT '实际结束时间',
    `release_reason`      VARCHAR(32)  NULL                     COMMENT 'NO_SHOW / LEAVE_TIMEOUT',
    `lock_version`        INT          NOT NULL DEFAULT 0       COMMENT '乐观锁，状态变化 +1',
    `created_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`          DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_seat_user_date`    (`user_id`, `reserve_date`),
    KEY `idx_seat_checkin_job`  (`status`, `checkin_deadline`),
    KEY `idx_seat_leave_job`    (`status`, `leave_deadline`),
    CONSTRAINT `fk_seat_resv_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_seat_resv_seat` FOREIGN KEY (`seat_id`) REFERENCES `seat`    (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '座位预约主记录';

-- 3.9 seat_occupation — 座位的有效时段占用
DROP TABLE IF EXISTS `seat_occupation`;
CREATE TABLE `seat_occupation` (
    `id`             BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `seat_id`        BIGINT   NOT NULL                 COMMENT '外键 seat.id',
    `occupy_date`    DATE     NOT NULL                 COMMENT '日期',
    `slot_index`     INT      NOT NULL                 COMMENT '时间槽序号',
    `reservation_id` BIGINT   NOT NULL                 COMMENT '外键 seat_reservation.id',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_seat_slot` (`seat_id`, `occupy_date`, `slot_index`),
    KEY `idx_seat_occ_resv` (`reservation_id`),
    CONSTRAINT `fk_seat_occ_seat`  FOREIGN KEY (`seat_id`)        REFERENCES `seat`              (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_seat_occ_resv`  FOREIGN KEY (`reservation_id`) REFERENCES `seat_reservation`  (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '座位有效时段占用';

-- 3.10 seat_user_slot — 同一账号的座位时段占用（防止个人重叠）
DROP TABLE IF EXISTS `seat_user_slot`;
CREATE TABLE `seat_user_slot` (
    `id`             BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`        BIGINT   NOT NULL                 COMMENT '外键 sys_user.id',
    `occupy_date`    DATE     NOT NULL                 COMMENT '日期',
    `slot_index`     INT      NOT NULL                 COMMENT '时间槽序号',
    `reservation_id` BIGINT   NOT NULL                 COMMENT '外键 seat_reservation.id',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_slot` (`user_id`, `occupy_date`, `slot_index`),
    KEY `idx_user_slot_resv` (`reservation_id`),
    CONSTRAINT `fk_user_slot_user` FOREIGN KEY (`user_id`)        REFERENCES `sys_user`           (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_user_slot_resv` FOREIGN KEY (`reservation_id`) REFERENCES `seat_reservation`   (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '用户座位时段占用（防止同一人重叠预约）';

-- 3.12 seat_reservation_log — 座位预约流水（只追加）
DROP TABLE IF EXISTS `seat_reservation_log`;
CREATE TABLE `seat_reservation_log` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reservation_id` BIGINT       NOT NULL                 COMMENT '外键 seat_reservation.id',
    `action`         VARCHAR(32)  NOT NULL                 COMMENT 'CREATE / CANCEL / CHECKIN / TEMP_LEAVE / RETURN / FINISH / RELEASE',
    `operator_id`    BIGINT       NOT NULL                 COMMENT '外键 sys_user.id（超时任务可用系统账号）',
    `remark`         VARCHAR(255) NULL                     COMMENT '释放原因等',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_seat_log_resv` (`reservation_id`, `created_at`),
    CONSTRAINT `fk_seat_log_resv`  FOREIGN KEY (`reservation_id`) REFERENCES `seat_reservation` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_seat_log_user`  FOREIGN KEY (`operator_id`)    REFERENCES `sys_user`         (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '座位预约操作流水';


-- ============================================================
-- 第五组：课堂签到（4 张表 + 课次 2 张 + 名单 1 张 = 7 张）
-- ============================================================

-- 3.13 course — 课程
DROP TABLE IF EXISTS `course`;
CREATE TABLE `course` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_name` VARCHAR(64)  NOT NULL                 COMMENT '课程名',
    `teacher_id`  BIGINT       NOT NULL                 COMMENT '外键 sys_user.id（负责教师）',
    `semester`    VARCHAR(32)  NOT NULL                 COMMENT '如 2026-2027-1',
    `status`      VARCHAR(16)  NOT NULL DEFAULT 'OPEN'   COMMENT 'OPEN / CLOSED',
    PRIMARY KEY (`id`),
    KEY `idx_course_teacher` (`teacher_id`, `semester`),
    CONSTRAINT `fk_course_teacher` FOREIGN KEY (`teacher_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '课程';

-- 3.14 course_class — 教学班
DROP TABLE IF EXISTS `course_class`;
CREATE TABLE `course_class` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_id`  BIGINT       NOT NULL                 COMMENT '外键 course.id',
    `class_name` VARCHAR(64)  NOT NULL                 COMMENT '班级名称',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_course_class` (`course_id`, `class_name`),
    CONSTRAINT `fk_class_course` FOREIGN KEY (`course_id`) REFERENCES `course` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '教学班';

-- 3.15 course_class_student — 签到资格名单
DROP TABLE IF EXISTS `course_class_student`;
CREATE TABLE `course_class_student` (
    `id`             BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_class_id` BIGINT  NOT NULL                 COMMENT '外键 course_class.id',
    `student_id`     BIGINT   NOT NULL                 COMMENT '外键 sys_user.id',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_class_student` (`course_class_id`, `student_id`),
    KEY `idx_student_class` (`student_id`),
    CONSTRAINT `fk_ccs_class`   FOREIGN KEY (`course_class_id`) REFERENCES `course_class` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_ccs_student` FOREIGN KEY (`student_id`)      REFERENCES `sys_user`    (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '教学班签到资格名单';

-- 3.16 course_session — 课次
DROP TABLE IF EXISTS `course_session`;
CREATE TABLE `course_session` (
    `id`              BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_class_id` BIGINT       NOT NULL                 COMMENT '外键 course_class.id',
    `room_id`         BIGINT       NOT NULL                 COMMENT '外键 room.id',
    `session_date`    DATE         NOT NULL                 COMMENT '上课日期',
    `start_time`      TIME         NOT NULL                 COMMENT '开始',
    `end_time`        TIME         NOT NULL                 COMMENT '结束',
    `status`          VARCHAR(16)  NOT NULL DEFAULT 'NORMAL' COMMENT 'NORMAL / ADJUSTED / CANCELLED',
    PRIMARY KEY (`id`),
    KEY `idx_session_room_date` (`room_id`, `session_date`),
    KEY `idx_session_class`     (`course_class_id`, `session_date`),
    CONSTRAINT `fk_session_class` FOREIGN KEY (`course_class_id`) REFERENCES `course_class` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_session_room`  FOREIGN KEY (`room_id`)         REFERENCES `room`          (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '课次（保存时写入 room_occupation）';

-- 3.18 attendance_task — 课堂签到任务（含当前动态令牌）
DROP TABLE IF EXISTS `attendance_task`;
CREATE TABLE `attendance_task` (
    `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `course_session_id`  BIGINT       NOT NULL                 COMMENT '外键 course_session.id',
    `teacher_id`         BIGINT       NOT NULL                 COMMENT '外键 sys_user.id（冗余，应用层校验必须等于 course.teacher_id）',
    `late_after_minutes` INT          NOT NULL DEFAULT 10      COMMENT '迟到区间（分钟）',
    `open_time`          DATETIME     NOT NULL                 COMMENT '任务开始',
    `close_time`         DATETIME     NOT NULL                 COMMENT '任务结束',
    `token_value`        VARCHAR(64)  NOT NULL                 COMMENT '当前动态令牌',
    `token_expire_at`    DATETIME     NOT NULL                 COMMENT '当前令牌到期',
    `refresh_seconds`    INT          NOT NULL DEFAULT 60      COMMENT '刷新周期（秒）',
    `status`             VARCHAR(16)  NOT NULL DEFAULT 'OPEN'  COMMENT 'OPEN / CLOSED',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_session` (`course_session_id`),
    KEY `idx_task_teacher` (`teacher_id`, `status`),
    CONSTRAINT `fk_task_session` FOREIGN KEY (`course_session_id`) REFERENCES `course_session` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_task_teacher` FOREIGN KEY (`teacher_id`)        REFERENCES `sys_user`      (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '课堂签到任务';

-- 3.19 attendance_record — 出勤结果（一个任务一个学生唯一）
DROP TABLE IF EXISTS `attendance_record`;
CREATE TABLE `attendance_record` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`       BIGINT       NOT NULL                 COMMENT '外键 attendance_task.id',
    `student_id`    BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `result_status` VARCHAR(16)  NOT NULL                 COMMENT 'NORMAL / LATE / ABSENT / LEAVE / MAKEUP',
    `sign_time`     DATETIME     NULL                     COMMENT '扫码提交时间',
    `used_token`    VARCHAR(64)  NULL                     COMMENT '提交时使用的令牌',
    `updated_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_task_student` (`task_id`, `student_id`),
    KEY `idx_att_student` (`student_id`, `task_id`),
    CONSTRAINT `fk_record_task`    FOREIGN KEY (`task_id`)    REFERENCES `attendance_task` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_record_student` FOREIGN KEY (`student_id`) REFERENCES `sys_user`       (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '课堂出勤结果（唯一）';

-- 3.20 attendance_leave — 请假申请
DROP TABLE IF EXISTS `attendance_leave`;
CREATE TABLE `attendance_leave` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`      BIGINT       NOT NULL                 COMMENT '外键 attendance_task.id',
    `student_id`   BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `record_id`    BIGINT       NULL                     COMMENT '外键 attendance_record.id（审批通过后回填）',
    `reason`       VARCHAR(500) NOT NULL                 COMMENT '请假原因',
    `status`       VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
    `reviewer_id`  BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `review_time`  DATETIME     NULL,
    `review_remark` VARCHAR(255) NULL,
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_leave_task`    (`task_id`, `status`),
    KEY `idx_leave_student` (`student_id`),
    CONSTRAINT `fk_leave_task`     FOREIGN KEY (`task_id`)     REFERENCES `attendance_task`  (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_leave_student` FOREIGN KEY (`student_id`)  REFERENCES `sys_user`         (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_leave_record`  FOREIGN KEY (`record_id`)   REFERENCES `attendance_record`(`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_leave_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user`         (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '请假申请';

-- 3.21 attendance_makeup — 补签申请
DROP TABLE IF EXISTS `attendance_makeup`;
CREATE TABLE `attendance_makeup` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `task_id`       BIGINT       NOT NULL                 COMMENT '外键 attendance_task.id',
    `student_id`    BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `record_id`     BIGINT       NULL                     COMMENT '外键 attendance_record.id（审批通过后回填）',
    `reason`        VARCHAR(500) NOT NULL                 COMMENT '补签原因',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
    `reviewer_id`   BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `review_time`   DATETIME     NULL,
    `review_remark` VARCHAR(255) NULL,
    `created_at`    DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_makeup_task`    (`task_id`, `status`),
    KEY `idx_makeup_student` (`student_id`),
    CONSTRAINT `fk_makeup_task`     FOREIGN KEY (`task_id`)     REFERENCES `attendance_task`   (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_makeup_student`  FOREIGN KEY (`student_id`)  REFERENCES `sys_user`          (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_makeup_record`   FOREIGN KEY (`record_id`)   REFERENCES `attendance_record` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_makeup_reviewer` FOREIGN KEY (`reviewer_id`) REFERENCES `sys_user`          (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '补签申请';


-- ============================================================
-- 第六组：教室预约
-- ============================================================

-- 3.22 room_reservation — 研讨室/空闲教室申请
DROP TABLE IF EXISTS `room_reservation`;
CREATE TABLE `room_reservation` (
    `id`                 BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `applicant_id`       BIGINT       NOT NULL                 COMMENT '外键 sys_user.id（学生或教师）',
    `room_id`            BIGINT       NOT NULL                 COMMENT '外键 room.id',
    `reserve_date`       DATE         NOT NULL                 COMMENT '日期',
    `start_time`         TIME         NOT NULL                 COMMENT '开始',
    `end_time`           TIME         NOT NULL                 COMMENT '结束',
    `people_count`       INT          NOT NULL                 COMMENT '人数',
    `purpose`            VARCHAR(255) NOT NULL                 COMMENT '用途',
    `status`             VARCHAR(32)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / REJECTED / APPROVED / ARRIVED / FINISHED / CANCELLED / RELEASED',
    `reviewer_id`        BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `review_time`        DATETIME     NULL,
    `reject_reason`      VARCHAR(255) NULL                     COMMENT '驳回原因',
    `arrive_deadline`    DATETIME     NULL                     COMMENT '到场期限（通过时写入）',
    `arrive_time`        DATETIME     NULL                     COMMENT '到场确认时间',
    `arrive_operator_id` BIGINT       NULL                     COMMENT '外键 sys_user.id（到场操作人，等 Q9）',
    `actual_end_time`    DATETIME     NULL                     COMMENT '实际结束',
    `release_reason`     VARCHAR(32)  NULL                     COMMENT '超时释放原因',
    `created_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`         DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_room_apply_user`  (`applicant_id`, `reserve_date`),
    KEY `idx_room_apply_audit` (`status`, `room_id`, `reserve_date`),
    KEY `idx_room_arrive_job`  (`status`, `arrive_deadline`),
    CONSTRAINT `fk_room_applicant` FOREIGN KEY (`applicant_id`)       REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_room_resv_room`  FOREIGN KEY (`room_id`)            REFERENCES `room`     (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_room_reviewer`   FOREIGN KEY (`reviewer_id`)        REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_room_arrive_op`  FOREIGN KEY (`arrive_operator_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '研讨室/空闲教室申请';


-- ============================================================
-- 第七组：学习活动（5 张表）
-- ============================================================

-- 3.23 activity — 学习活动
DROP TABLE IF EXISTS `activity`;
CREATE TABLE `activity` (
    `id`                BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `title`             VARCHAR(128) NOT NULL                 COMMENT '标题',
    `activity_type`     VARCHAR(32)  NOT NULL                 COMMENT 'READING / LECTURE / EXCHANGE',
    `organizer_id`      BIGINT       NOT NULL                 COMMENT '外键 sys_user.id（发布教师）',
    `room_id`           BIGINT       NOT NULL                 COMMENT '外键 room.id',
    `start_time`        DATETIME     NOT NULL                 COMMENT '开始',
    `end_time`          DATETIME     NOT NULL                 COMMENT '结束',
    `capacity`          INT          NOT NULL                 COMMENT '人数上限',
    `enroll_deadline`   DATETIME     NOT NULL                 COMMENT '报名截止',
    `join_condition`    VARCHAR(255) NULL                     COMMENT '参与条件（文字）',
    `status`            VARCHAR(32)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PENDING_REVIEW / PUBLISHED / CANCELLED / FINISHED',
    `lock_version`      INT          NOT NULL DEFAULT 0       COMMENT '乐观锁（报名审核时锁行）',
    `description`       VARCHAR(1000) NULL                    COMMENT '活动说明',
    `created_at`        DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_activity_org`      (`organizer_id`, `status`),
    KEY `idx_activity_room_time` (`room_id`, `start_time`),
    CONSTRAINT `fk_activity_org`   FOREIGN KEY (`organizer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_activity_room`  FOREIGN KEY (`room_id`)      REFERENCES `room`     (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '学习活动';

-- 3.24 activity_enrollment — 报名与审核
DROP TABLE IF EXISTS `activity_enrollment`;
CREATE TABLE `activity_enrollment` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id` BIGINT       NOT NULL                 COMMENT '外键 activity.id',
    `student_id`  BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `status`      VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELLED',
    `apply_time`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `review_time` DATETIME     NULL,
    `review_remark` VARCHAR(255) NULL,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_student` (`activity_id`, `student_id`),
    KEY `idx_enroll_status` (`activity_id`, `status`),
    CONSTRAINT `fk_enroll_activity` FOREIGN KEY (`activity_id`) REFERENCES `activity` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_enroll_student`  FOREIGN KEY (`student_id`)  REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动报名';

-- 3.25 activity_sign_task — 活动签到任务
DROP TABLE IF EXISTS `activity_sign_task`;
CREATE TABLE `activity_sign_task` (
    `id`            BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id`   BIGINT   NOT NULL                 COMMENT '外键 activity.id',
    `organizer_id`  BIGINT   NOT NULL                 COMMENT '外键 sys_user.id',
    `open_time`     DATETIME NOT NULL                 COMMENT '签到开始',
    `close_time`    DATETIME NOT NULL                 COMMENT '签到结束',
    `status`        VARCHAR(16) NOT NULL DEFAULT 'READY' COMMENT 'READY / OPEN / CLOSED',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_sign_activity` (`activity_id`),
    CONSTRAINT `fk_asign_activity` FOREIGN KEY (`activity_id`)  REFERENCES `activity` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_asign_organizer` FOREIGN KEY (`organizer_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动签到任务';

-- 3.26 activity_sign_record — 活动签到结果
DROP TABLE IF EXISTS `activity_sign_record`;
CREATE TABLE `activity_sign_record` (
    `id`            BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `sign_task_id`  BIGINT   NOT NULL                 COMMENT '外键 activity_sign_task.id',
    `enrollment_id` BIGINT   NOT NULL                 COMMENT '外键 activity_enrollment.id（只能引用 APPROVED）',
    `student_id`    BIGINT   NOT NULL                 COMMENT '外键 sys_user.id',
    `sign_time`     DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_activity_sign` (`sign_task_id`, `student_id`),
    KEY `idx_activity_sign_enroll` (`enrollment_id`),
    CONSTRAINT `fk_asigrec_task`   FOREIGN KEY (`sign_task_id`)  REFERENCES `activity_sign_task` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_asigrec_enroll` FOREIGN KEY (`enrollment_id`) REFERENCES `activity_enrollment` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_asigrec_student` FOREIGN KEY (`student_id`)   REFERENCES `sys_user`          (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动签到结果';

-- 3.27 activity_feedback — 活动反馈
DROP TABLE IF EXISTS `activity_feedback`;
CREATE TABLE `activity_feedback` (
    `id`            BIGINT        NOT NULL AUTO_INCREMENT COMMENT '主键',
    `activity_id`   BIGINT        NOT NULL                 COMMENT '外键 activity.id',
    `student_id`    BIGINT        NOT NULL                 COMMENT '外键 sys_user.id',
    `enrollment_id` BIGINT        NOT NULL                 COMMENT '外键 activity_enrollment.id',
    `content`       VARCHAR(1000) NOT NULL                 COMMENT '反馈内容',
    `created_at`    DATETIME      NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_feedback_once` (`activity_id`, `student_id`),
    CONSTRAINT `fk_fb_activity` FOREIGN KEY (`activity_id`)   REFERENCES `activity`           (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_fb_student`  FOREIGN KEY (`student_id`)    REFERENCES `sys_user`            (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_fb_enroll`   FOREIGN KEY (`enrollment_id`) REFERENCES `activity_enrollment`  (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '活动反馈';


-- ============================================================
-- 第八组：设备借还（3 张表，含 CHECK 约束）
-- ============================================================

-- 3.28 equipment — 设备台账
DROP TABLE IF EXISTS `equipment`;
CREATE TABLE `equipment` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `name`           VARCHAR(64)  NOT NULL                 COMMENT '设备名称',
    `category`       VARCHAR(32)  NOT NULL                 COMMENT '台灯/插线板/白板笔等',
    `total_qty`      INT          NOT NULL                 COMMENT '台账总数',
    `available_qty`  INT          NOT NULL                 COMMENT '可用数量',
    `locked_qty`     INT          NOT NULL DEFAULT 0       COMMENT '已审核未领取',
    `borrowed_qty`   INT          NOT NULL DEFAULT 0       COMMENT '已领取未归还',
    `repairing_qty`  INT          NOT NULL DEFAULT 0       COMMENT '维修暂停',
    `pickup_location` VARCHAR(128) NOT NULL                COMMENT '领取地点',
    `status`         VARCHAR(16)  NOT NULL DEFAULT 'OPEN'   COMMENT 'OPEN / PAUSED',
    PRIMARY KEY (`id`),
    KEY `idx_equip_category` (`category`, `status`),
    -- MySQL 8.0.16+ CHECK 约束会被解析并执行
    CONSTRAINT `chk_equip_qty_nonneg` CHECK (
        `available_qty` >= 0 AND `locked_qty` >= 0 AND `borrowed_qty` >= 0 AND `repairing_qty` >= 0
    ),
    CONSTRAINT `chk_equip_qty_sum` CHECK (
        `available_qty` + `locked_qty` + `borrowed_qty` + `repairing_qty` = `total_qty`
    ),
    CONSTRAINT `chk_equip_total_positive` CHECK (`total_qty` > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '设备台账';

-- 3.29 equipment_borrow — 借用主记录
DROP TABLE IF EXISTS `equipment_borrow`;
CREATE TABLE `equipment_borrow` (
    `id`               BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `equipment_id`     BIGINT       NOT NULL                 COMMENT '外键 equipment.id',
    `applicant_id`     BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `quantity`         INT          NOT NULL                 COMMENT '数量',
    `status`           VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CANCELLED / EXPIRED / BORROWED / RETURNED',
    `reviewer_id`      BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `review_time`      DATETIME     NULL,
    `lock_expire_time` DATETIME     NULL                     COMMENT '通过后未领取的过期时间',
    `pickup_time`      DATETIME     NULL                     COMMENT '领取时间',
    `pickup_admin_id`  BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `due_time`         DATETIME     NULL                     COMMENT '应还时间（领取时写入）',
    `return_time`      DATETIME     NULL                     COMMENT '实际归还',
    `return_admin_id`  BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `return_remark`    VARCHAR(255) NULL                     COMMENT '归还验收说明',
    `overdue_flag`     TINYINT      NOT NULL DEFAULT 0       COMMENT '0 未形成逾期事件 / 1 已形成（防重复）',
    PRIMARY KEY (`id`),
    KEY `idx_borrow_user`    (`applicant_id`, `status`),
    KEY `idx_borrow_lock_job` (`status`, `lock_expire_time`),
    KEY `idx_borrow_due_job`  (`status`, `due_time`),
    CONSTRAINT `fk_borrow_equip`  FOREIGN KEY (`equipment_id`)    REFERENCES `equipment` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_borrow_applicant` FOREIGN KEY (`applicant_id`)  REFERENCES `sys_user`  (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_borrow_reviewer`   FOREIGN KEY (`reviewer_id`)   REFERENCES `sys_user`  (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_borrow_pickup_op`  FOREIGN KEY (`pickup_admin_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_borrow_return_op`   FOREIGN KEY (`return_admin_id`) REFERENCES `sys_user` (`id`) ON DELETE SET NULL,
    CONSTRAINT `chk_borrow_qty_positive` CHECK (`quantity` > 0)
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '设备借用主记录';

-- 3.30 equipment_stock_log — 库存变化流水（只追加）
DROP TABLE IF EXISTS `equipment_stock_log`;
CREATE TABLE `equipment_stock_log` (
    `id`               BIGINT   NOT NULL AUTO_INCREMENT COMMENT '主键',
    `equipment_id`     BIGINT   NOT NULL                 COMMENT '外键 equipment.id',
    `borrow_id`        BIGINT   NULL                     COMMENT '外键 equipment_borrow.id（维修调整可空）',
    `change_type`      VARCHAR(32) NOT NULL                COMMENT 'LOCK / RELEASE_LOCK / PICKUP / RETURN / TO_REPAIR / RESTORE',
    `quantity`         INT      NOT NULL                 COMMENT '本次变化数量',
    `available_after`  INT      NOT NULL                 COMMENT '变化后可用',
    `locked_after`     INT      NOT NULL                 COMMENT '变化后锁定',
    `borrowed_after`   INT      NOT NULL                 COMMENT '变化后借出',
    `repairing_after`  INT      NOT NULL                 COMMENT '变化后维修',
    `operator_id`      BIGINT   NOT NULL                 COMMENT '外键 sys_user.id',
    `created_at`       DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_stock_equip_time` (`equipment_id`, `created_at`),
    KEY `idx_stock_borrow` (`borrow_id`),
    CONSTRAINT `fk_stock_equip`   FOREIGN KEY (`equipment_id`) REFERENCES `equipment`       (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_stock_borrow`  FOREIGN KEY (`borrow_id`)    REFERENCES `equipment_borrow` (`id`) ON DELETE SET NULL,
    CONSTRAINT `fk_stock_operator` FOREIGN KEY (`operator_id`)  REFERENCES `sys_user`        (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '设备库存变化流水';


-- ============================================================
-- 第九组：信用（3 张表）
-- ============================================================

-- 3.31 credit_event — 信用事件
DROP TABLE IF EXISTS `credit_event`;
CREATE TABLE `credit_event` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`     BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `event_type`  VARCHAR(32)  NOT NULL                 COMMENT 'SEAT_NO_SHOW / TEMP_LEAVE_TIMEOUT / EQUIPMENT_OVERDUE',
    `source_type` VARCHAR(32)  NOT NULL                 COMMENT 'SEAT_RESERVATION / EQUIPMENT_BORROW',
    `source_id`   BIGINT       NOT NULL                 COMMENT '来源表主键（逻辑引用，不建物理外键）',
    `occur_time`  DATETIME     NOT NULL                 COMMENT '事件确定时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_credit_source` (`event_type`, `source_type`, `source_id`),
    KEY `idx_credit_user` (`user_id`, `occur_time`),
    CONSTRAINT `fk_credit_event_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '信用事件';

-- 3.32 credit_appeal — 信用申诉（注：因 credit_action 需引用它，故提前到 credit_action 之前创建）
DROP TABLE IF EXISTS `credit_appeal`;
CREATE TABLE `credit_appeal` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `event_id`     BIGINT       NOT NULL                 COMMENT '外键 credit_event.id',
    `student_id`   BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `reason`       VARCHAR(500) NOT NULL                 COMMENT '申诉说明',
    `status`       VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
    `handler_id`   BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `handle_time`  DATETIME     NULL,
    `handle_remark` VARCHAR(255) NULL,
    `created_at`   DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_appeal_event` (`event_id`),
    KEY `idx_appeal_status` (`status`, `created_at`),
    CONSTRAINT `fk_appeal_event`   FOREIGN KEY (`event_id`)   REFERENCES `credit_event` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_appeal_student` FOREIGN KEY (`student_id`) REFERENCES `sys_user`    (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_appeal_handler` FOREIGN KEY (`handler_id`) REFERENCES `sys_user`    (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '信用申诉';

-- 3.33 credit_action — 信用处置（一个事件一个处置）
DROP TABLE IF EXISTS `credit_action`;
CREATE TABLE `credit_action` (
    `id`                     BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `event_id`               BIGINT       NOT NULL                 COMMENT '外键 credit_event.id',
    `score_delta`            INT          NULL                     COMMENT '分值变化（可空表示尚未确认分值）',
    `restrict_until`         DATETIME     NULL                     COMMENT '预约限制截止',
    `status`                 VARCHAR(16)  NOT NULL DEFAULT 'VALID' COMMENT 'VALID / REVOKED',
    `revoked_by_appeal_id`   BIGINT       NULL                     COMMENT '外键 credit_appeal.id（撤销前为空）',
    `revoke_time`            DATETIME     NULL                     COMMENT '撤销时间',
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_action_event` (`event_id`),
    CONSTRAINT `fk_credit_action_event` FOREIGN KEY (`event_id`)             REFERENCES `credit_event`  (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_credit_action_appeal` FOREIGN KEY (`revoked_by_appeal_id`) REFERENCES `credit_appeal` (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '信用处置（唯一）';


-- ============================================================
-- 第十组：报修（3 张表）
-- ============================================================

-- 3.34 repair_ticket — 报修工单
DROP TABLE IF EXISTS `repair_ticket`;
CREATE TABLE `repair_ticket` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `reporter_id`    BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `target_type`    VARCHAR(16)  NOT NULL                 COMMENT 'ROOM / SEAT / EQUIPMENT',
    `target_id`      BIGINT       NOT NULL                 COMMENT '目标主键（逻辑引用，不建物理外键）',
    `quantity`       INT          NULL                     COMMENT '报修数量（EQUIPMENT 必填，ROOM/SEAT 可空）',
    `description`    VARCHAR(1000) NOT NULL                COMMENT '问题说明',
    `status`         VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / PROCESSING / DONE / CLOSED',
    `handler_id`     BIGINT       NULL                     COMMENT '外键 sys_user.id',
    `result_feedback` VARCHAR(500) NULL                     COMMENT '提交人对处理结果的反馈',
    `pause_resource` TINYINT      NOT NULL DEFAULT 0       COMMENT '0 未暂停 / 1 已把目标改为暂停',
    `created_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    `updated_at`     DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_repair_reporter` (`reporter_id`, `status`),
    KEY `idx_repair_target`   (`target_type`, `target_id`),
    KEY `idx_repair_status`   (`status`, `created_at`),
    CONSTRAINT `fk_repair_reporter` FOREIGN KEY (`reporter_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT,
    CONSTRAINT `fk_repair_handler`  FOREIGN KEY (`handler_id`)  REFERENCES `sys_user` (`id`) ON DELETE SET NULL
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '报修工单';

-- 3.35 repair_attachment — 报修图片
DROP TABLE IF EXISTS `repair_attachment`;
CREATE TABLE `repair_attachment` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`     BIGINT       NOT NULL                 COMMENT '外键 repair_ticket.id',
    `file_name`     VARCHAR(255) NOT NULL                 COMMENT '原始文件名',
    `file_path`     VARCHAR(255) NOT NULL                 COMMENT '服务器相对路径',
    `file_size`     BIGINT       NOT NULL                 COMMENT '字节数',
    `content_type`  VARCHAR(64)  NOT NULL                 COMMENT '媒体类型（如 image/jpeg）',
    PRIMARY KEY (`id`),
    KEY `idx_attach_ticket` (`ticket_id`),
    CONSTRAINT `fk_attach_ticket` FOREIGN KEY (`ticket_id`) REFERENCES `repair_ticket` (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '报修附件';

-- 3.36 repair_progress — 报修处理进度（只追加）
DROP TABLE IF EXISTS `repair_progress`;
CREATE TABLE `repair_progress` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `ticket_id`   BIGINT       NOT NULL                 COMMENT '外键 repair_ticket.id',
    `operator_id` BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `to_status`   VARCHAR(16)  NOT NULL                 COMMENT '变更后状态',
    `remark`      VARCHAR(500) NOT NULL                 COMMENT '处理说明',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_progress_ticket` (`ticket_id`, `created_at`),
    CONSTRAINT `fk_progress_ticket` FOREIGN KEY (`ticket_id`)   REFERENCES `repair_ticket` (`id`) ON DELETE CASCADE,
    CONSTRAINT `fk_progress_op`     FOREIGN KEY (`operator_id`) REFERENCES `sys_user`      (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '报修处理进度';


-- ============================================================
-- 第十一组：通知与审计（3 张表）
-- ============================================================

-- 3.37 notification — 个人站内消息
DROP TABLE IF EXISTS `notification`;
CREATE TABLE `notification` (
    `id`         BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`    BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `category`   VARCHAR(32)  NOT NULL                 COMMENT 'AUDIT / CHECKIN / RESERVATION / REPAIR / ACTIVITY / CREDIT',
    `title`      VARCHAR(128) NOT NULL                 COMMENT '标题',
    `content`    VARCHAR(500) NOT NULL                 COMMENT '内容',
    `biz_type`   VARCHAR(32)  NULL                     COMMENT '业务表类型（逻辑引用）',
    `biz_id`     BIGINT       NULL                     COMMENT '业务主键（逻辑引用）',
    `read_flag`  TINYINT      NOT NULL DEFAULT 0       COMMENT '0 未读 / 1 已读',
    `created_at` DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_notice_user` (`user_id`, `read_flag`, `created_at`),
    CONSTRAINT `fk_notice_user` FOREIGN KEY (`user_id`) REFERENCES `sys_user` (`id`) ON DELETE CASCADE
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '个人站内通知';

-- 3.38 announcement — 管理员公告
DROP TABLE IF EXISTS `announcement`;
CREATE TABLE `announcement` (
    `id`           BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `publisher_id` BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `title`        VARCHAR(128) NOT NULL                 COMMENT '标题',
    `content`      VARCHAR(2000) NOT NULL                COMMENT '公告内容',
    `status`       VARCHAR(16)  NOT NULL DEFAULT 'DRAFT' COMMENT 'DRAFT / PUBLISHED / WITHDRAWN',
    `publish_time` DATETIME     NULL                     COMMENT '发布时间',
    PRIMARY KEY (`id`),
    KEY `idx_announce_status` (`status`, `publish_time`),
    CONSTRAINT `fk_announce_publisher` FOREIGN KEY (`publisher_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '公告';

-- 3.39 operation_log — 关键操作日志（与业务事务同提交）
DROP TABLE IF EXISTS `operation_log`;
CREATE TABLE `operation_log` (
    `id`          BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `operator_id` BIGINT       NOT NULL                 COMMENT '外键 sys_user.id',
    `action`      VARCHAR(64)  NOT NULL                 COMMENT '如 ROOM_APPROVE / MAKEUP_APPROVE / CREDIT_REVOKE',
    `biz_type`    VARCHAR(32)  NOT NULL                 COMMENT '业务类型',
    `biz_id`      BIGINT       NOT NULL                 COMMENT '业务主键',
    `detail`      VARCHAR(500) NULL                     COMMENT '原因或变更摘要',
    `created_at`  DATETIME     NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (`id`),
    KEY `idx_oplog_biz`     (`biz_type`, `biz_id`),
    KEY `idx_oplog_operator` (`operator_id`, `created_at`),
    CONSTRAINT `fk_oplog_operator` FOREIGN KEY (`operator_id`) REFERENCES `sys_user` (`id`) ON DELETE RESTRICT
) ENGINE = InnoDB
  DEFAULT CHARSET = utf8mb4
  COLLATE = utf8mb4_unicode_ci
  COMMENT = '关键操作审计日志';

-- ============================================================
-- 全部 39 张表创建完毕
-- ============================================================
