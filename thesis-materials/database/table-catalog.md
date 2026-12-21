# 数据库表结构总表（39 张）

> 依据：`sql/02_create_tables.sql`（860 行）与实际 `information_schema`。
> 统计：39 表 / 294 字段 / 70 物理外键 / 23 组唯一约束。
> 约定：“空”列中 N 表示 NOT NULL，Y 表示允许 NULL。

## 1. 账号与权限域（4）

### 1.1 sys_role 角色表

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| role_code | VARCHAR(32) | N | — | STUDENT / TEACHER / ADMIN |
| role_name | VARCHAR(32) | N | — | 显示名称 |

- 唯一：`uk_role_code(role_code)`。
- 初始化：3 行。

### 1.2 sys_permission 权限点表（未参与鉴权）

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| perm_code | VARCHAR(64) | N | — | 权限编码，如 seat:reserve |
| perm_name | VARCHAR(64) | N | — | 中文名称 |
| module_code | VARCHAR(32) | N | — | SEAT / ATTENDANCE / ROOM / ACTIVITY / EQUIPMENT / CREDIT / REPAIR / NOTICE |

- 唯一：`uk_perm_code(perm_code)`；索引：`idx_perm_module(module_code)`。
- 初始化：38 行；当前代码未读取。

### 1.3 sys_role_permission 角色权限关联

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| role_id | BIGINT | N | — | FK → sys_role.id |
| permission_id | BIGINT | N | — | FK → sys_permission.id |

- 唯一：`uk_role_perm(role_id, permission_id)`；索引：`idx_perm_role(permission_id)`。
- 外键：`fk_rp_role`、`fk_rp_permission`，ON DELETE RESTRICT。
- 初始化：87 行；当前代码未读取。

### 1.4 sys_user 登录账号

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| username | VARCHAR(64) | N | — | 登录名 |
| password_hash | VARCHAR(100) | N | — | BCrypt 散列 |
| real_name | VARCHAR(32) | N | — | 姓名 |
| user_no | VARCHAR(32) | N | — | 学号或工号 |
| phone | VARCHAR(20) | Y | NULL | 手机号 |
| role_id | BIGINT | N | — | FK → sys_role.id |
| status | VARCHAR(16) | N | ENABLED | ENABLED / DISABLED |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

- 唯一：`uk_username`、`uk_user_no`；索引：`idx_user_role(role_id, status)`；外键：`fk_user_role`。

## 2. 基础资源域（4）

### 2.1 sys_config 系统配置

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| config_key | VARCHAR(64) | N | — | 主键，配置键 |
| config_value | VARCHAR(255) | Y | NULL | 配置值，空表示未确认 |
| remark | VARCHAR(255) | N | — | 含义与单位 |

- 主键为业务键；初始化 16 项。

### 2.2 building 楼栋

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| name | VARCHAR(64) | N | — | 楼栋名称 |
| status | VARCHAR(16) | N | ENABLED | ENABLED / DISABLED |

- 唯一：`uk_building_name(name)`；初始化 2 行。

### 2.3 room 房间

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| building_id | BIGINT | N | — | FK → building.id |
| room_name | VARCHAR(64) | N | — | 房间名称 |
| floor_no | INT | N | — | 楼层 |
| room_type | VARCHAR(16) | N | — | STUDY / SEMINAR / CLASSROOM |
| capacity | INT | N | — | 容纳人数 |
| equipment_desc | VARCHAR(255) | Y | NULL | 设备条件文字 |
| status | VARCHAR(16) | N | OPEN | OPEN / PAUSED / CLOSED |

- 唯一：`uk_building_room(building_id, room_name)`；索引：`idx_room_type_status`；外键：`fk_room_building`。
- 初始化 6 行。

### 2.4 seat 座位

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| room_id | BIGINT | N | — | FK → room.id |
| seat_label | VARCHAR(32) | N | — | 座位编号 |
| row_no | INT | N | — | 行号 |
| col_no | INT | N | — | 列号 |
| status | VARCHAR(16) | N | OPEN | OPEN / PAUSED / CLOSED |

- 唯一：`uk_room_seat(room_id, seat_label)`、`uk_room_pos(room_id, row_no, col_no)`；索引：`idx_seat_status`；外键：`fk_seat_room`。
- 初始化 144 行。

## 3. 座位预约域（4）

### 3.1 seat_reservation 座位预约主记录

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | N | — | FK → sys_user.id |
| seat_id | BIGINT | N | — | FK → seat.id |
| reserve_date | DATE | N | — | 使用日期 |
| start_time | TIME | N | — | 计划开始 |
| end_time | TIME | N | — | 计划结束 |
| status | VARCHAR(32) | N | WAIT_CHECKIN | WAIT_CHECKIN / IN_USE / TEMP_LEAVE / FINISHED / CANCELLED / RELEASED |
| checkin_deadline | DATETIME | N | — | 签到期限 |
| checkin_time | DATETIME | Y | NULL | 签到时间 |
| leave_start | DATETIME | Y | NULL | 当前暂离开始 |
| leave_deadline | DATETIME | Y | NULL | 当前暂离期限 |
| actual_end_time | DATETIME | Y | NULL | 实际结束 |
| release_reason | VARCHAR(32) | Y | NULL | NO_SHOW / LEAVE_TIMEOUT |
| lock_version | INT | N | 0 | 乐观锁 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

- 索引：`idx_seat_user_date`、`idx_seat_checkin_job`、`idx_seat_leave_job`；外键：`fk_seat_resv_user`、`fk_seat_resv_seat`。

### 3.2 seat_occupation 座位时段占用

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| seat_id | BIGINT | N | — | FK → seat.id |
| occupy_date | DATE | N | — | 日期 |
| slot_index | INT | N | — | 时段序号 |
| reservation_id | BIGINT | N | — | FK → seat_reservation.id |

- 唯一：`uk_seat_slot(seat_id, occupy_date, slot_index)`；索引：`idx_seat_occ_resv`；外键：`fk_seat_occ_seat`、`fk_seat_occ_resv`（CASCADE）。

### 3.3 seat_user_slot 用户座位时段占用

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | N | — | FK → sys_user.id |
| occupy_date | DATE | N | — | 日期 |
| slot_index | INT | N | — | 时段序号 |
| reservation_id | BIGINT | N | — | FK → seat_reservation.id |

- 唯一：`uk_user_slot(user_id, occupy_date, slot_index)`；索引：`idx_user_slot_resv`；外键：`fk_user_slot_user`、`fk_user_slot_resv`（CASCADE）。

### 3.4 seat_reservation_log 座位预约流水

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| reservation_id | BIGINT | N | — | FK → seat_reservation.id |
| action | VARCHAR(32) | N | — | CREATE / CANCEL / CHECKIN / TEMP_LEAVE / RETURN / FINISH / RELEASE |
| operator_id | BIGINT | N | — | FK → sys_user.id（超时任务用系统账号 id=1） |
| remark | VARCHAR(255) | Y | NULL | 释放原因等 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_seat_log_resv(reservation_id, created_at)`；外键：`fk_seat_log_resv`（CASCADE）、`fk_seat_log_user`。

## 4. 课堂签到域（8）

### 4.1 course 课程

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| course_name | VARCHAR(64) | N | — | 课程名 |
| teacher_id | BIGINT | N | — | FK → sys_user.id |
| semester | VARCHAR(32) | N | — | 学期 |
| status | VARCHAR(16) | N | OPEN | OPEN / CLOSED |

- 索引：`idx_course_teacher`；外键：`fk_course_teacher`。

### 4.2 course_class 教学班

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| course_id | BIGINT | N | — | FK → course.id |
| class_name | VARCHAR(64) | N | — | 班级名称 |

- 唯一：`uk_course_class(course_id, class_name)`；外键：`fk_class_course`。

### 4.3 course_class_student 班级名单

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| course_class_id | BIGINT | N | — | FK → course_class.id |
| student_id | BIGINT | N | — | FK → sys_user.id |

- 唯一：`uk_class_student(course_class_id, student_id)`；索引：`idx_student_class`；外键：`fk_ccs_class`（CASCADE）、`fk_ccs_student`。

### 4.4 course_session 课次

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| course_class_id | BIGINT | N | — | FK → course_class.id |
| room_id | BIGINT | N | — | FK → room.id |
| session_date | DATE | N | — | 上课日期 |
| start_time | TIME | N | — | 开始 |
| end_time | TIME | N | — | 结束 |
| status | VARCHAR(16) | N | NORMAL | NORMAL / ADJUSTED / CANCELLED |

- 索引：`idx_session_room_date`、`idx_session_class`；外键：`fk_session_class`、`fk_session_room`。
- 保存时写入 `room_occupation`（source_type=COURSE_SESSION）。

### 4.5 attendance_task 课堂签到任务

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| course_session_id | BIGINT | N | — | FK → course_session.id |
| teacher_id | BIGINT | N | — | FK → sys_user.id（冗余，应用层校验） |
| late_after_minutes | INT | N | 10 | 迟到区间 |
| open_time | DATETIME | N | — | 任务开始 |
| close_time | DATETIME | N | — | 任务结束 |
| token_value | VARCHAR(64) | N | — | 当前动态令牌 |
| token_expire_at | DATETIME | N | — | 令牌到期 |
| refresh_seconds | INT | N | 60 | 刷新周期 |
| status | VARCHAR(16) | N | OPEN | OPEN / CLOSED |

- 唯一：`uk_task_session(course_session_id)`；索引：`idx_task_teacher`；外键：`fk_task_session`、`fk_task_teacher`。

### 4.6 attendance_record 出勤结果

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| task_id | BIGINT | N | — | FK → attendance_task.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| result_status | VARCHAR(16) | N | — | NORMAL / LATE / ABSENT / LEAVE / MAKEUP |
| sign_time | DATETIME | Y | NULL | 扫码提交时间 |
| used_token | VARCHAR(64) | Y | NULL | 提交时令牌 |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

- 唯一：`uk_task_student(task_id, student_id)`；索引：`idx_att_student`；外键：`fk_record_task`（CASCADE）、`fk_record_student`。

### 4.7 attendance_leave 请假申请

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| task_id | BIGINT | N | — | FK → attendance_task.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| record_id | BIGINT | Y | NULL | FK → attendance_record.id，通过后回填 |
| reason | VARCHAR(500) | N | — | 请假原因 |
| status | VARCHAR(16) | N | PENDING | PENDING / APPROVED / REJECTED |
| reviewer_id | BIGINT | Y | NULL | FK → sys_user.id |
| review_time | DATETIME | Y | NULL | 审核时间 |
| review_remark | VARCHAR(255) | Y | NULL | 审核备注 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_leave_task`、`idx_leave_student`；外键：`fk_leave_task`（CASCADE）、`fk_leave_student`、`fk_leave_record`（SET NULL）、`fk_leave_reviewer`（SET NULL）。

### 4.8 attendance_makeup 补签申请

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| task_id | BIGINT | N | — | FK → attendance_task.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| record_id | BIGINT | Y | NULL | FK → attendance_record.id |
| reason | VARCHAR(500) | N | — | 补签原因 |
| status | VARCHAR(16) | N | PENDING | PENDING / APPROVED / REJECTED |
| reviewer_id | BIGINT | Y | NULL | FK → sys_user.id |
| review_time | DATETIME | Y | NULL | 审核时间 |
| review_remark | VARCHAR(255) | Y | NULL | 审核备注 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_makeup_task`、`idx_makeup_student`；外键：`fk_makeup_task`（CASCADE）、`fk_makeup_student`、`fk_makeup_record`（SET NULL）、`fk_makeup_reviewer`（SET NULL）。

## 5. 教室预约域（2）

### 5.1 room_reservation 教室预约申请

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| applicant_id | BIGINT | N | — | FK → sys_user.id |
| room_id | BIGINT | N | — | FK → room.id |
| reserve_date | DATE | N | — | 日期 |
| start_time | TIME | N | — | 开始 |
| end_time | TIME | N | — | 结束 |
| people_count | INT | N | — | 人数 |
| purpose | VARCHAR(255) | N | — | 用途 |
| status | VARCHAR(32) | N | PENDING | PENDING / REJECTED / APPROVED / ARRIVED / FINISHED / CANCELLED / RELEASED |
| reviewer_id | BIGINT | Y | NULL | FK → sys_user.id |
| review_time | DATETIME | Y | NULL | 审核时间 |
| reject_reason | VARCHAR(255) | Y | NULL | 驳回原因 |
| arrive_deadline | DATETIME | Y | NULL | 到场期限 |
| arrive_time | DATETIME | Y | NULL | 到场时间 |
| arrive_operator_id | BIGINT | Y | NULL | FK → sys_user.id |
| actual_end_time | DATETIME | Y | NULL | 实际结束 |
| release_reason | VARCHAR(32) | Y | NULL | 释放原因 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

- 索引：`idx_room_apply_user`、`idx_room_apply_audit`、`idx_room_arrive_job`；外键：`fk_room_applicant`、`fk_room_resv_room`、`fk_room_reviewer`（SET NULL）、`fk_room_arrive_op`（SET NULL）。

### 5.2 room_occupation 房间时段占用

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| room_id | BIGINT | N | — | FK → room.id |
| occupy_date | DATE | N | — | 日期 |
| slot_index | INT | N | — | 时段序号 |
| source_type | VARCHAR(32) | N | — | COURSE_SESSION / ROOM_RESERVATION / ACTIVITY |
| source_id | BIGINT | N | — | 来源主键（多态，无外键） |

- 唯一：`uk_room_slot(room_id, occupy_date, slot_index)`；索引：`idx_room_occ_source`；外键：`fk_room_occ_room`。

## 6. 学习活动域（5）

### 6.1 activity 学习活动

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| title | VARCHAR(128) | N | — | 标题 |
| activity_type | VARCHAR(32) | N | — | READING / LECTURE / EXCHANGE |
| organizer_id | BIGINT | N | — | FK → sys_user.id |
| room_id | BIGINT | N | — | FK → room.id |
| start_time | DATETIME | N | — | 开始 |
| end_time | DATETIME | N | — | 结束 |
| capacity | INT | N | — | 人数上限 |
| enroll_deadline | DATETIME | N | — | 报名截止 |
| join_condition | VARCHAR(255) | Y | NULL | 参与条件 |
| status | VARCHAR(32) | N | DRAFT | DRAFT / PENDING_REVIEW / PUBLISHED / CANCELLED / FINISHED |
| lock_version | INT | N | 0 | 乐观锁 |
| description | VARCHAR(1000) | Y | NULL | 活动说明 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_activity_org`、`idx_activity_room_time`；外键：`fk_activity_org`、`fk_activity_room`。

### 6.2 activity_enrollment 活动报名

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| activity_id | BIGINT | N | — | FK → activity.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| status | VARCHAR(16) | N | PENDING | PENDING / APPROVED / REJECTED / CANCELLED |
| apply_time | DATETIME | N | CURRENT_TIMESTAMP | 申请时间 |
| review_time | DATETIME | Y | NULL | 审核时间 |
| review_remark | VARCHAR(255) | Y | NULL | 审核备注 |

- 唯一：`uk_activity_student(activity_id, student_id)`；索引：`idx_enroll_status`；外键：`fk_enroll_activity`（CASCADE）、`fk_enroll_student`。

### 6.3 activity_sign_task 活动签到任务

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| activity_id | BIGINT | N | — | FK → activity.id |
| organizer_id | BIGINT | N | — | FK → sys_user.id |
| open_time | DATETIME | N | — | 签到开始 |
| close_time | DATETIME | N | — | 签到结束 |
| status | VARCHAR(16) | N | READY | READY / OPEN / CLOSED |

- 唯一：`uk_sign_activity(activity_id)`；外键：`fk_asign_activity`（CASCADE）、`fk_asign_organizer`。

### 6.4 activity_sign_record 活动签到结果

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| sign_task_id | BIGINT | N | — | FK → activity_sign_task.id |
| enrollment_id | BIGINT | N | — | FK → activity_enrollment.id（必须 APPROVED） |
| student_id | BIGINT | N | — | FK → sys_user.id |
| sign_time | DATETIME | N | CURRENT_TIMESTAMP | 签到时间 |

- 唯一：`uk_activity_sign(sign_task_id, student_id)`；索引：`idx_activity_sign_enroll`；外键：`fk_asigrec_task`（CASCADE）、`fk_asigrec_enroll`、`fk_asigrec_student`。

### 6.5 activity_feedback 活动反馈

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| activity_id | BIGINT | N | — | FK → activity.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| enrollment_id | BIGINT | N | — | FK → activity_enrollment.id |
| content | VARCHAR(1000) | N | — | 反馈内容 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 唯一：`uk_feedback_once(activity_id, student_id)`；外键：`fk_fb_activity`（CASCADE）、`fk_fb_student`、`fk_fb_enroll`。

## 7. 设备借还域（3）

### 7.1 equipment 设备台账

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| name | VARCHAR(64) | N | — | 设备名称 |
| category | VARCHAR(32) | N | — | 分类 |
| total_qty | INT | N | — | 台账总数 |
| available_qty | INT | N | — | 可用数量 |
| locked_qty | INT | N | 0 | 已审核未领取 |
| borrowed_qty | INT | N | 0 | 已领取未归还 |
| repairing_qty | INT | N | 0 | 维修暂停 |
| pickup_location | VARCHAR(128) | N | — | 领取地点 |
| status | VARCHAR(16) | N | OPEN | OPEN / PAUSED |

- 索引：`idx_equip_category`；CHECK：`chk_equip_qty_nonneg`、`chk_equip_qty_sum`（四项之和等于总数）、`chk_equip_total_positive`。
- 初始化 3 行。

### 7.2 equipment_borrow 设备借用

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| equipment_id | BIGINT | N | — | FK → equipment.id |
| applicant_id | BIGINT | N | — | FK → sys_user.id |
| quantity | INT | N | — | 数量 |
| status | VARCHAR(16) | N | PENDING | PENDING / APPROVED / REJECTED / CANCELLED / EXPIRED / BORROWED / RETURNED |
| reviewer_id | BIGINT | Y | NULL | FK → sys_user.id |
| review_time | DATETIME | Y | NULL | 审核时间 |
| lock_expire_time | DATETIME | Y | NULL | 锁定过期时间 |
| pickup_time | DATETIME | Y | NULL | 领取时间 |
| pickup_admin_id | BIGINT | Y | NULL | FK → sys_user.id |
| due_time | DATETIME | Y | NULL | 应还时间 |
| return_time | DATETIME | Y | NULL | 实际归还 |
| return_admin_id | BIGINT | Y | NULL | FK → sys_user.id |
| return_remark | VARCHAR(255) | Y | NULL | 归还验收说明 |
| overdue_flag | TINYINT | N | 0 | 0 未逾期 / 1 已形成逾期事件 |

- 索引：`idx_borrow_user`、`idx_borrow_lock_job`、`idx_borrow_due_job`；外键：`fk_borrow_equip`、`fk_borrow_applicant`、`fk_borrow_reviewer`、`fk_borrow_pickup_op`、`fk_borrow_return_op`；CHECK：`chk_borrow_qty_positive`。

### 7.3 equipment_stock_log 库存变化流水

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| equipment_id | BIGINT | N | — | FK → equipment.id |
| borrow_id | BIGINT | Y | NULL | FK → equipment_borrow.id |
| change_type | VARCHAR(32) | N | — | LOCK / RELEASE_LOCK / PICKUP / RETURN / TO_REPAIR / RESTORE |
| quantity | INT | N | — | 变化数量 |
| available_after | INT | N | — | 变化后可用 |
| locked_after | INT | N | — | 变化后锁定 |
| borrowed_after | INT | N | — | 变化后借出 |
| repairing_after | INT | N | — | 变化后维修 |
| operator_id | BIGINT | N | — | FK → sys_user.id |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_stock_equip_time`、`idx_stock_borrow`；外键：`fk_stock_equip`、`fk_stock_borrow`（SET NULL）、`fk_stock_operator`。

## 8. 信用管理域（3）

### 8.1 credit_event 信用事件

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | N | — | FK → sys_user.id |
| event_type | VARCHAR(32) | N | — | SEAT_NO_SHOW / TEMP_LEAVE_TIMEOUT / EQUIPMENT_OVERDUE |
| source_type | VARCHAR(32) | N | — | SEAT_RESERVATION / EQUIPMENT_BORROW |
| source_id | BIGINT | N | — | 来源主键（逻辑引用） |
| occur_time | DATETIME | N | — | 事件确定时间 |

- 唯一：`uk_credit_source(event_type, source_type, source_id)`；索引：`idx_credit_user`；外键：`fk_credit_event_user`。

### 8.2 credit_appeal 信用申诉

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| event_id | BIGINT | N | — | FK → credit_event.id |
| student_id | BIGINT | N | — | FK → sys_user.id |
| reason | VARCHAR(500) | N | — | 申诉说明 |
| status | VARCHAR(16) | N | PENDING | PENDING / APPROVED / REJECTED |
| handler_id | BIGINT | Y | NULL | FK → sys_user.id |
| handle_time | DATETIME | Y | NULL | 处理时间 |
| handle_remark | VARCHAR(255) | Y | NULL | 处理备注 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 唯一：`uk_appeal_event(event_id)`；索引：`idx_appeal_status`；外键：`fk_appeal_event`（CASCADE）、`fk_appeal_student`、`fk_appeal_handler`（SET NULL）。

### 8.3 credit_action 信用处置

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| event_id | BIGINT | N | — | FK → credit_event.id |
| score_delta | INT | Y | NULL | 分值变化，空表示未定 |
| restrict_until | DATETIME | Y | NULL | 预约限制截止 |
| status | VARCHAR(16) | N | VALID | VALID / REVOKED |
| revoked_by_appeal_id | BIGINT | Y | NULL | FK → credit_appeal.id |
| revoke_time | DATETIME | Y | NULL | 撤销时间 |

- 唯一：`uk_action_event(event_id)`；外键：`fk_credit_action_event`（CASCADE）、`fk_credit_action_appeal`（SET NULL）。

## 9. 报修管理域（3）

### 9.1 repair_ticket 报修工单

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| reporter_id | BIGINT | N | — | FK → sys_user.id |
| target_type | VARCHAR(16) | N | — | ROOM / SEAT / EQUIPMENT |
| target_id | BIGINT | N | — | 目标主键（逻辑引用） |
| quantity | INT | Y | NULL | 设备报修数量 |
| description | VARCHAR(1000) | N | — | 问题说明 |
| status | VARCHAR(16) | N | PENDING | PENDING / PROCESSING / DONE / CLOSED |
| handler_id | BIGINT | Y | NULL | FK → sys_user.id |
| result_feedback | VARCHAR(500) | Y | NULL | 提交人反馈 |
| pause_resource | TINYINT | N | 0 | 是否已暂停目标资源 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP ON UPDATE | 更新时间 |

- 索引：`idx_repair_reporter`、`idx_repair_target`、`idx_repair_status`；外键：`fk_repair_reporter`、`fk_repair_handler`（SET NULL）。

### 9.2 repair_attachment 报修附件（未使用）

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| ticket_id | BIGINT | N | — | FK → repair_ticket.id |
| file_name | VARCHAR(255) | N | — | 原始文件名 |
| file_path | VARCHAR(255) | N | — | 服务器相对路径 |
| file_size | BIGINT | N | — | 字节数 |
| content_type | VARCHAR(64) | N | — | 媒体类型 |

- 索引：`idx_attach_ticket`；外键：`fk_attach_ticket`（CASCADE）。
- 当前代码无上传/读取入口。

### 9.3 repair_progress 报修进度

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| ticket_id | BIGINT | N | — | FK → repair_ticket.id |
| operator_id | BIGINT | N | — | FK → sys_user.id |
| to_status | VARCHAR(16) | N | — | 变更后状态 |
| remark | VARCHAR(500) | N | — | 处理说明 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_progress_ticket`；外键：`fk_progress_ticket`（CASCADE）、`fk_progress_op`。

## 10. 通知与审计域（3）

### 10.1 notification 个人通知

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| user_id | BIGINT | N | — | FK → sys_user.id |
| category | VARCHAR(32) | N | — | AUDIT / CHECKIN / RESERVATION / REPAIR / ACTIVITY / CREDIT |
| title | VARCHAR(128) | N | — | 标题 |
| content | VARCHAR(500) | N | — | 内容 |
| biz_type | VARCHAR(32) | Y | NULL | 业务表类型 |
| biz_id | BIGINT | Y | NULL | 业务主键 |
| read_flag | TINYINT | N | 0 | 0 未读 / 1 已读 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_notice_user(user_id, read_flag, created_at)`；外键：`fk_notice_user`（CASCADE）。

### 10.2 announcement 公告

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| publisher_id | BIGINT | N | — | FK → sys_user.id |
| title | VARCHAR(128) | N | — | 标题 |
| content | VARCHAR(2000) | N | — | 正文 |
| status | VARCHAR(16) | N | DRAFT | DRAFT / PUBLISHED / WITHDRAWN |
| publish_time | DATETIME | Y | NULL | 发布时间 |

- 索引：`idx_announce_status`；外键：`fk_announce_publisher`。

### 10.3 operation_log 操作日志

| 字段 | 类型 | 空 | 默认 | 说明 |
| --- | --- | --- | --- | --- |
| id | BIGINT | N | AUTO_INCREMENT | 主键 |
| operator_id | BIGINT | N | — | FK → sys_user.id |
| action | VARCHAR(64) | N | — | ROOM_APPROVE / MAKEUP_APPROVE / CREDIT_REVOKE 等 |
| biz_type | VARCHAR(32) | N | — | 业务类型 |
| biz_id | BIGINT | N | — | 业务主键 |
| detail | VARCHAR(500) | Y | NULL | 原因或摘要 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP | 创建时间 |

- 索引：`idx_oplog_biz`、`idx_oplog_operator`；外键：`fk_oplog_operator`。

## 11. 初始化数据概览

| 表 | 行数 | 说明 |
| --- | --- | --- |
| sys_role | 3 | STUDENT / TEACHER / ADMIN |
| sys_user | 4 | admin、teacher1、student1、student2（密码 123456，BCrypt） |
| sys_permission | 38 | 权限点（未参与鉴权） |
| sys_role_permission | 87 | 角色权限关联（未参与鉴权） |
| sys_config | 16 | 预约与信用相关参数 |
| building | 2 | 楼栋 |
| room | 6 | 自习室、研讨室、教室 |
| seat | 144 | 座位 |
| course | 1 | 演示课程 |
| course_class | 1 | 教学班 |
| course_class_student | 2 | 选课学生 |
| equipment | 3 | 台灯、插线板、白板笔 |
| 其余业务表 | 0 | 无业务测试数据残留 |
