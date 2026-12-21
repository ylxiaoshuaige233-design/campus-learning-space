# 校园学习空间服务平台数据库设计

## 1. 文档说明

本设计依据项目根目录《开题报告》中的数据对象、八大模块、图 1 和图 2。它是建表前的设计，还没有建库脚本，也没有连接数据库。

本次审查后的调整：

- 补上角色权限关联，对应图 1 的“账号角色与权限管理”。权限点按三个固定角色预置，不做成可在线编辑的大型权限配置台。数据归属仍由课程教师、名单和申请人字段判断。
- 把原先无法建立真实外键的 `resource_occupation` 拆成 `seat_occupation` 和 `room_occupation`。同一资源同一时段的唯一约束分别落在座位和房间上。
- 增加 `seat_reservation_log`。预约主表只保留当前状态；签到、暂离、返回、提前结束和超时释放按次追加，避免多次暂离互相覆盖。
- 请假、补签单独建申请表。`attendance_record` 仍保证一个任务一个账号只有一条出勤结果。
- 信用处置增加 `revoked_by_appeal_id`，申诉通过后能指回原事件和原扣分，撤销时不删除原行。
- 增加 `equipment_stock_log`，把锁定数量和借出数量的每次变化记下来。
- 各表补上数据类型、外键、唯一约束和查询索引。
- 验收补充：`repair_ticket` 增加 `quantity` 字段，设备报修需明确坏了多少件才能正确转移台账数量；`seat_reservation` 和 `activity` 增加 `lock_version` 乐观锁；`attendance_task.teacher_id` 明确为冗余存储并说明应用层校验规则；`equipment` 补充 MySQL 8.0.16+ 的 CHECK 约束建议；`sys_config` 补充三类扣分、预约限制阈值、座位预约时长和提前天数的键名。

全库使用 InnoDB、utf8mb4。

**主键方案（本次确定）**：所有业务表使用 BIGINT NOT NULL AUTO_INCREMENT 单列代理主键 `id`。外键字段统一使用 BIGINT NOT NULL 或 BIGINT NULL（按关联是否允许为空），类型必须与被引用主键一致。Java 后端用 `Long` 接收主键；MyBatis-Plus 实体主键加 `@TableId(type = IdType.AUTO)`。不使用 UUID、雪花算法或联合主键（sys_config 除外，见下文）。

**例外**：`sys_config` 表以 `config_key VARCHAR(64)` 为主键，配置项按字符串键查询，不适合自增主键。其余 38 张表均为 BIGINT AUTO_INCREMENT。

状态使用 VARCHAR(32) 存英文代码。业务删除采用停用和状态变更，外键使用 ON DELETE RESTRICT，不级联删除历史。

统一时间粒度的分钟数仍未确定（需求 Q1）。占用使用 occupy_date + slot_index。slot_index 从当天 0 点起按粒度编号，换算放在业务层。

## 2. 表清单

| 表名 | 用途 | 模块 |
| --- | --- | --- |
| `sys_role` | 三种角色 | 账号权限 |
| `sys_permission` | 预置权限点 | 账号权限 |
| `sys_role_permission` | 角色与权限点 | 账号权限 |
| `sys_user` | 登录账号 | 账号权限 |
| `sys_config` | 尚未定稿的时限和分值 | 公共 |
| `building` | 楼栋 | 资源、统计 |
| `room` | 自习室、研讨室、教室 | 资源、教室预约 |
| `seat` | 座位及行列 | 座位预约 |
| `seat_occupation` | 座位的有效时段占用 | 座位预约 |
| `seat_user_slot` | 同一账号的座位时段占用 | 座位预约 |
| `seat_reservation` | 座位预约主记录 | 座位预约 |
| `seat_reservation_log` | 签到、暂离、释放流水 | 座位预约 |
| `course` | 课程及负责教师 | 课堂签到 |
| `course_class` | 教学班 | 课堂签到 |
| `course_class_student` | 班级名单 | 课堂签到 |
| `course_session` | 课次 | 课堂签到、课程占用 |
| `room_occupation` | 房间的有效时段占用 | 课程占用、教室预约、活动 |
| `attendance_task` | 课堂签到任务和当前动态令牌 | 课堂签到 |
| `attendance_record` | 一条有效考勤结果 | 课堂签到 |
| `attendance_leave` | 请假申请与审批 | 课堂签到 |
| `attendance_makeup` | 补签申请与审核 | 课堂签到 |
| `room_reservation` | 研讨室、空闲教室申请 | 教室预约 |
| `activity` | 学习活动 | 学习活动 |
| `activity_enrollment` | 报名与报名审核 | 学习活动 |
| `activity_sign_task` | 活动签到任务 | 学习活动 |
| `activity_sign_record` | 活动签到结果 | 学习活动 |
| `activity_feedback` | 活动文字反馈 | 学习活动 |
| `equipment` | 设备台账和四类数量 | 设备借还 |
| `equipment_borrow` | 借用申请到归还 | 设备借还 |
| `equipment_stock_log` | 库存数量变化流水 | 设备借还 |
| `credit_event` | 一次信用事件 | 信用 |
| `credit_action` | 该事件的唯一处置，即信用记录 | 信用 |
| `credit_appeal` | 申诉 | 信用 |
| `repair_ticket` | 报修工单 | 报修 |
| `repair_attachment` | 报修图片 | 报修 |
| `repair_progress` | 处理进度 | 报修 |
| `notification` | 站内个人消息 | 通知 |
| `announcement` | 公告 | 通知 |
| `operation_log` | 审核、补签、信用变更日志 | 通知与审计 |

共 39 张表。统计不另建汇总表，口径直接读取业务表，见第 7 节。

## 3. 分表设计

### 3.1 `sys_role`

用途：保存学生、教师、管理员。对应图 1 的账号角色管理。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `role_code` | VARCHAR(32) | `STUDENT`、`TEACHER`、`ADMIN` |
| `role_name` | VARCHAR(32) | 显示名称 |

关联：一对多 `sys_user`，一对多 `sys_role_permission`。

唯一约束：`uk_role_code(role_code)`。

### 3.2 `sys_permission`

用途：预置功能权限点，供接口校验角色是否具备某类操作。不存个人特殊授权。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `perm_code` | VARCHAR(64) | 如 `seat:reserve`、`attendance:review`、`room:audit` |
| `perm_name` | VARCHAR(64) | 中文名称 |
| `module_code` | VARCHAR(32) | 八个模块之一：`SEAT`、`ATTENDANCE`、`ROOM`、`ACTIVITY`、`EQUIPMENT`、`CREDIT`、`REPAIR`、`NOTICE` |

关联：一对多 `sys_role_permission`。

唯一约束：`uk_perm_code(perm_code)`。索引：`idx_perm_module(module_code)`。

预置范围与图 1 对齐，例如学生的座位预约、课堂签到、教室申请、活动报名、设备申请、信用申诉、报修提交；教师的课程课次、发起签到、请假补签审核、活动发布和报名审核、本人统计；管理员的账号维护、空间维护、教室审核、设备收发、信用处理、报修处理、公告和全局统计。管理员“活动审核”这个权限点可以预置，但是否在发布流程中调用，仍按需求 Q8。

教师只能操作 `course.teacher_id` 等于自己的课程。这个限制不放进权限点，而放在课程和课次的外键字段上。

### 3.3 `sys_role_permission`

用途：角色拥有哪些权限点。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `role_id` | BIGINT | 外键 `sys_role.id` |
| `permission_id` | BIGINT | 外键 `sys_permission.id` |

关联：多对一角色，多对一权限点。

唯一约束：`uk_role_perm(role_id, permission_id)`。索引：`idx_perm_role(permission_id)`。

### 3.4 `sys_user`

用途：登录账号。一个账号一种角色。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `username` | VARCHAR(64) | 登录名 |
| `password_hash` | VARCHAR(100) | 加盐散列，不存明文 |
| `real_name` | VARCHAR(32) | 姓名 |
| `user_no` | VARCHAR(32) | 学号或工号 |
| `phone` | VARCHAR(20) | 可空 |
| `role_id` | BIGINT | 外键 `sys_role.id` |
| `status` | VARCHAR(16) | `ENABLED`、`DISABLED` |
| `created_at` | DATETIME |  |
| `updated_at` | DATETIME |  |

关联：被预约、名单、课次教师、借还、信用、报修、通知引用。

唯一约束：`uk_username(username)`、`uk_user_no(user_no)`。索引：`idx_user_role(role_id, status)`。

### 3.5 `sys_config`

用途：存放尚未确认的分钟数、附件限制和信用分值。确认前值为空，业务不使用自定默认值拦截用户。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `config_key` | VARCHAR(64) | 主键 |
| `config_value` | VARCHAR(255) | 可空 |
| `remark` | VARCHAR(255) | 含义和单位 |

键包括 `slot_minutes`、`seat_checkin_minutes`、`temp_leave_minutes`、`room_arrive_minutes`、`borrow_pending_hours`、`attachment_max_bytes`、`attachment_types`、`credit_initial_score`、以及三类扣分（`credit_deduct_no_show`、`credit_deduct_leave_timeout`、`credit_deduct_equipment_overdue`）、预约限制阈值（`credit_reserve_limit`）、座位预约最长跨度（`seat_reserve_max_minutes`）、可提前预约天数（`seat_reserve_advance_days`）、每日最多预约次数（`seat_reserve_daily_limit`）。对应需求 Q1、Q2、Q4、Q5、Q14、Q15、Q16。

### 3.6 `building`

用途：按楼栋查询和统计。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `name` | VARCHAR(64) | 楼栋名称 |
| `status` | VARCHAR(16) | `ENABLED`、`DISABLED` |

关联：一对多 `room`。

唯一约束：`uk_building_name(name)`。

校区未在开题报告中出现，不建校区字段。

### 3.7 `room`

用途：自习室、研讨室、普通教室及其开放状态、容量和设备条件。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `building_id` | BIGINT | 外键 `building.id` |
| `room_name` | VARCHAR(64) | 房间名称 |
| `floor_no` | INT | 楼层 |
| `room_type` | VARCHAR(16) | `STUDY`、`SEMINAR`、`CLASSROOM` |
| `capacity` | INT | 容纳人数，审核时与申请人数比较 |
| `equipment_desc` | VARCHAR(255) | 房间已有设备条件，不是可借库存 |
| `status` | VARCHAR(16) | `OPEN`、`PAUSED`、`CLOSED` |

关联：属于楼栋；拥有座位、课次、教室申请、活动。

唯一约束：`uk_building_room(building_id, room_name)`。索引：`idx_room_type_status(room_type, status)`。

自习座位只挂在 `STUDY`。研讨室和空闲教室申请使用 `SEMINAR`、`CLASSROOM`。`PAUSED` 不能新预约、新申请。

### 3.8 `seat`

用途：可视化选座的座位。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `room_id` | BIGINT | 外键 `room.id` |
| `seat_label` | VARCHAR(32) | 座位编号 |
| `row_no` | INT | 行，从 1 开始 |
| `col_no` | INT | 列，从 1 开始 |
| `status` | VARCHAR(16) | `OPEN`、`PAUSED`、`CLOSED` |

关联：属于房间；被 `seat_reservation`、`seat_occupation` 引用。

唯一约束：`uk_room_seat(room_id, seat_label)`、`uk_room_pos(room_id, row_no, col_no)`。索引：`idx_seat_status(room_id, status)`。

### 3.9 `seat_occupation`

用途：当前仍有效的座位时段占用。取消、结束、超时释放时删除这些行。历史留在预约主表和流水表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `seat_id` | BIGINT | 外键 `seat.id` |
| `occupy_date` | DATE | 日期 |
| `slot_index` | INT | 时间槽序号 |
| `reservation_id` | BIGINT | 外键 `seat_reservation.id` |

关联：多对一座位，多对一预约。一个跨槽预约对应多行。

唯一约束：`uk_seat_slot(seat_id, occupy_date, slot_index)`。这是“同一座位同一时段不能重复占用”的数据库约束。索引：`idx_seat_occ_resv(reservation_id)`，用于整单释放。

此表不出现房间、课次和课堂签到。

### 3.10 `seat_user_slot`

用途：当前仍有效的“账号 + 时段”占用，防止同一人重叠预约两份个人座位。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `user_id` | BIGINT | 外键 `sys_user.id` |
| `occupy_date` | DATE | 日期 |
| `slot_index` | INT | 时间槽序号 |
| `reservation_id` | BIGINT | 外键 `seat_reservation.id` |

关联：多对一用户，多对一预约。

唯一约束：`uk_user_slot(user_id, occupy_date, slot_index)`。索引：`idx_user_slot_resv(reservation_id)`。

开题报告只限制个人座位重叠，不限制同一时段再申请研讨室。本表不参与教室和活动。

### 3.11 `seat_reservation`

用途：一次座位预约的当前状态。座位到场签到、暂离和提前结束都改这张表，不写入课堂考勤。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `user_id` | BIGINT | 外键 `sys_user.id` |
| `seat_id` | BIGINT | 外键 `seat.id` |
| `reserve_date` | DATE | 使用日期 |
| `start_time` | TIME | 计划开始 |
| `end_time` | TIME | 计划结束 |
| `status` | VARCHAR(32) | `WAIT_CHECKIN`、`IN_USE`、`TEMP_LEAVE`、`FINISHED`、`CANCELLED`、`RELEASED` |
| `checkin_deadline` | DATETIME | 签到期限 |
| `checkin_time` | DATETIME | 到场签到时间，可空 |
| `leave_start` | DATETIME | 当前暂离开始，可空 |
| `leave_deadline` | DATETIME | 当前暂离期限，可空 |
| `actual_end_time` | DATETIME | 实际结束，可空 |
| `release_reason` | VARCHAR(32) | `NO_SHOW`、`LEAVE_TIMEOUT`，可空 |
| `lock_version` | INT | 乐观锁，每次状态变化 +1。签到、暂离、返回、提前结束和超时释放都改这行，靠它防止并发覆盖 |
| `created_at` | DATETIME |  |
| `updated_at` | DATETIME |  |

关联：一对多占用行、账号槽和流水。可被 `credit_event.source_id` 指向。

索引：`idx_seat_user_date(user_id, reserve_date)`、`idx_seat_checkin_job(status, checkin_deadline)`、`idx_seat_leave_job(status, leave_deadline)`。后两个供超时任务扫描。

已签到使用时长使用 `checkin_time` 到 `actual_end_time`；`actual_end_time` 为空时截止到 `end_time` 所在时刻。

### 3.12 `seat_reservation_log`

用途：追加座位预约的每次状态变化，保留多次暂离和释放原因。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `reservation_id` | BIGINT | 外键 `seat_reservation.id` |
| `action` | VARCHAR(32) | `CREATE`、`CANCEL`、`CHECKIN`、`TEMP_LEAVE`、`RETURN`、`FINISH`、`RELEASE` |
| `operator_id` | BIGINT | 外键 `sys_user.id`，超时任务可用系统任务账号 |
| `remark` | VARCHAR(255) | 释放原因等 |
| `created_at` | DATETIME |  |

关联：多对一预约。只插入，不更新。

索引：`idx_seat_log_resv(reservation_id, created_at)`。

### 3.13 `course`

用途：课程及唯一负责教师。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `course_name` | VARCHAR(64) | 课程名 |
| `teacher_id` | BIGINT | 外键 `sys_user.id` |
| `semester` | VARCHAR(32) | 如 `2026-2027-1` |
| `status` | VARCHAR(16) | `OPEN`、`CLOSED` |

关联：一对多教学班。教师权限过滤使用 `teacher_id`。

索引：`idx_course_teacher(teacher_id, semester)`。

### 3.14 `course_class`

用途：课程下的教学班。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `course_id` | BIGINT | 外键 `course.id` |
| `class_name` | VARCHAR(64) | 班级名称 |

关联：属于课程；一对多名单和课次。

唯一约束：`uk_course_class(course_id, class_name)`。

### 3.15 `course_class_student`

用途：签到资格名单。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `course_class_id` | BIGINT | 外键 `course_class.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |

关联：多对一班级，多对一学生。

唯一约束：`uk_class_student(course_class_id, student_id)`。索引：`idx_student_class(student_id)`。

### 3.16 `course_session`

用途：一次上课。保存时写入房间占用，使该时段成为不可预约的课程占用。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `course_class_id` | BIGINT | 外键 `course_class.id` |
| `room_id` | BIGINT | 外键 `room.id` |
| `session_date` | DATE | 上课日期 |
| `start_time` | TIME | 开始 |
| `end_time` | TIME | 结束 |
| `status` | VARCHAR(16) | `NORMAL`、`ADJUSTED`、`CANCELLED` |

关联：一对一 `attendance_task`；一对多 `room_occupation`（来源类型为课次）。

索引：`idx_session_room_date(room_id, session_date)`、`idx_session_class(course_class_id, session_date)`。

调整课次时，在同一事务中删除旧 `room_occupation`、检查新时段、写入新占用。已取消课次不保留占用。

### 3.17 `room_occupation`

用途：教室、研讨室的当前有效占用。来源只包括课次、已通过的教室申请、已生效的活动。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `room_id` | BIGINT | 外键 `room.id` |
| `occupy_date` | DATE | 日期 |
| `slot_index` | INT | 时间槽 |
| `source_type` | VARCHAR(32) | `COURSE_SESSION`、`ROOM_RESERVATION`、`ACTIVITY` |
| `source_id` | BIGINT | 来源主键。三种来源表不同，不能建单一物理外键 |

关联：多对一房间。服务层按 `source_type` 检查来源存在。

唯一约束：`uk_room_slot(room_id, occupy_date, slot_index)`。索引：`idx_room_occ_source(source_type, source_id)`。

待审核的教室申请不插入本表。审核通过的事务见第 13 节。

### 3.18 `attendance_task`

用途：某课次的课堂签到任务，以及当前正在展示的动态令牌。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `course_session_id` | BIGINT | 外键 `course_session.id` |
| `teacher_id` | BIGINT | 外键 `sys_user.id`。冗余存储，便于按教师查询签到任务。应用层创建任务时必须校验它等于 `course.teacher_id`（通过 `course_session.course_class_id → course_class.course_id → course.teacher_id` 推导），不是数据库自动约束 |
| `late_after_minutes` | INT | 教师设置的迟到区间 |
| `open_time` | DATETIME | 任务开始 |
| `close_time` | DATETIME | 任务结束 |
| `token_value` | VARCHAR(64) | 当前动态令牌 |
| `token_expire_at` | DATETIME | 当前令牌到期 |
| `refresh_seconds` | INT | 刷新周期，具体默认值未确认 |
| `status` | VARCHAR(16) | `OPEN`、`CLOSED` |

关联：属于一个课次；一对多考勤结果、请假和补签。

唯一约束：`uk_task_session(course_session_id)`。索引：`idx_task_teacher(teacher_id, status)`。

二维码内容由任务主键和 `token_value` 组成。刷新时只更新当前令牌，旧令牌立即失效。不另建二维码图片表。学生提交时把当时使用的令牌记入考勤结果，便于核对，但不把历史令牌当作第二套签到记录。

### 3.19 `attendance_record`

用途：一个学生在一个课堂任务中的唯一有效出勤结果。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `task_id` | BIGINT | 外键 `attendance_task.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `result_status` | VARCHAR(16) | `NORMAL`、`LATE`、`ABSENT`、`LEAVE`、`MAKEUP` |
| `sign_time` | DATETIME | 扫码提交时间，可空 |
| `used_token` | VARCHAR(64) | 提交时接受的令牌，可空 |
| `updated_at` | DATETIME |  |

关联：属于任务和学生。没有 `seat_id`，没有信用事件外键。

唯一约束：`uk_task_student(task_id, student_id)`。索引：`idx_att_student(student_id, task_id)`。

请假通过后把 `result_status` 改为 `LEAVE`，补签通过后改为 `MAKEUP`。申请过程本身在下面两张表，不在这里插入第二行。任务结束时为名单中仍无记录的学生补 `ABSENT`，依靠唯一约束保证重复执行不会插入第二行。

### 3.20 `attendance_leave`

用途：请假申请和审批。驳回后再申请会新增一行，原申请保留。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `task_id` | BIGINT | 外键 `attendance_task.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `record_id` | BIGINT | 外键 `attendance_record.id`，审批通过后回填，可空 |
| `reason` | VARCHAR(500) | 请假原因 |
| `status` | VARCHAR(16) | `PENDING`、`APPROVED`、`REJECTED` |
| `reviewer_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `review_time` | DATETIME | 可空 |
| `review_remark` | VARCHAR(255) | 可空 |
| `created_at` | DATETIME |  |

关联：属于课堂任务，不关联座位预约。

索引：`idx_leave_task(task_id, status)`、`idx_leave_student(student_id)`。同一任务同一学生同时只能有一条 `PENDING`，由事务内查询保证；已驳回记录不占用这条限制。

### 3.21 `attendance_makeup`

用途：补签申请和审核。结构与请假申请相同，单独成表，避免补签原因覆盖请假原因。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `task_id` | BIGINT | 外键 `attendance_task.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `record_id` | BIGINT | 外键 `attendance_record.id`，可空 |
| `reason` | VARCHAR(500) | 补签原因 |
| `status` | VARCHAR(16) | `PENDING`、`APPROVED`、`REJECTED` |
| `reviewer_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `review_time` | DATETIME | 可空 |
| `review_remark` | VARCHAR(255) | 可空 |
| `created_at` | DATETIME |  |

关联：属于课堂任务。审核动作同时写入 `operation_log`。

索引：`idx_makeup_task(task_id, status)`、`idx_makeup_student(student_id)`。

### 3.22 `room_reservation`

用途：研讨室和空闲教室申请。图 2 的待审核、驳回、通过、到场、结束和超时都落在本表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `applicant_id` | BIGINT | 外键 `sys_user.id`，学生或教师 |
| `room_id` | BIGINT | 外键 `room.id` |
| `reserve_date` | DATE | 日期 |
| `start_time` | TIME | 开始 |
| `end_time` | TIME | 结束 |
| `people_count` | INT | 人数 |
| `purpose` | VARCHAR(255) | 用途 |
| `status` | VARCHAR(32) | `PENDING`、`REJECTED`、`APPROVED`、`ARRIVED`、`FINISHED`、`CANCELLED`、`RELEASED` |
| `reviewer_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `review_time` | DATETIME | 可空 |
| `reject_reason` | VARCHAR(255) | 驳回时必填 |
| `arrive_deadline` | DATETIME | 通过时按参数写入，供超时扫描；分钟数未确认 |
| `arrive_time` | DATETIME | 到场确认时间，可空 |
| `arrive_operator_id` | BIGINT | 外键 `sys_user.id`，可空。操作人等 Q9 |
| `actual_end_time` | DATETIME | 可空 |
| `release_reason` | VARCHAR(32) | 超时释放原因，可空 |
| `created_at` | DATETIME |  |
| `updated_at` | DATETIME |  |

关联：通过之后一对多 `room_occupation`。待审核和驳回没有占用行。

索引：`idx_room_apply_user(applicant_id, reserve_date)`、`idx_room_apply_audit(status, room_id, reserve_date)`、`idx_room_arrive_job(status, arrive_deadline)`。

### 3.23 `activity`

用途：读书会、辅导讲座、学习交流。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `title` | VARCHAR(128) | 标题 |
| `activity_type` | VARCHAR(32) | `READING`、`LECTURE`、`EXCHANGE` |
| `organizer_id` | BIGINT | 外键 `sys_user.id` |
| `room_id` | BIGINT | 外键 `room.id` |
| `start_time` | DATETIME | 开始 |
| `end_time` | DATETIME | 结束 |
| `capacity` | INT | 人数上限 |
| `enroll_deadline` | DATETIME | 报名截止 |
| `join_condition` | VARCHAR(255) | 参与条件文本。自动判定规则未确认 |
| `status` | VARCHAR(32) | `DRAFT`、`PENDING_REVIEW`、`PUBLISHED`、`CANCELLED`、`FINISHED` |
| `lock_version` | INT | 乐观锁。审核报名时在事务内先锁本行，再统计已通过报名数，防止最后一个名额被并发重复分配 |
| `description` | VARCHAR(1000) | 说明 |
| `created_at` | DATETIME |  |

`PENDING_REVIEW` 只在确认“活动发布还需管理员审核”（需求 Q8）后使用。未确认前，教师发布直接进入 `PUBLISHED`，并在事务内写 `room_occupation`。无论 Q8 如何，报名审核都由 `organizer_id` 处理。

关联：一对多报名、反馈；一对一活动签到任务；生效期间一对多房间占用。

索引：`idx_activity_org(organizer_id, status)`、`idx_activity_room_time(room_id, start_time)`。

### 3.24 `activity_enrollment`

用途：报名及审核。有效名额只统计 `APPROVED`。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `activity_id` | BIGINT | 外键 `activity.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `status` | VARCHAR(16) | `PENDING`、`APPROVED`、`REJECTED`、`CANCELLED` |
| `apply_time` | DATETIME |  |
| `review_time` | DATETIME | 可空 |
| `review_remark` | VARCHAR(255) | 可空 |

关联：属于活动。活动签到记录引用本表，且只能引用 `APPROVED`。

唯一约束：`uk_activity_student(activity_id, student_id)`。索引：`idx_enroll_status(activity_id, status)`。

不保存“剩余名额”字段。审核事务内统计 `APPROVED` 行数，达到 `capacity` 则不能通过。取消改为 `CANCELLED` 后，统计自动恢复名额。

### 3.25 `activity_sign_task`

用途：活动自己的签到任务，不使用课堂任务表，也不使用课堂动态令牌。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `activity_id` | BIGINT | 外键 `activity.id` |
| `organizer_id` | BIGINT | 外键 `sys_user.id` |
| `open_time` | DATETIME |  |
| `close_time` | DATETIME |  |
| `status` | VARCHAR(16) | `READY`、`OPEN`、`CLOSED` |

关联：一对一活动，一对多签到结果。

唯一约束：`uk_sign_activity(activity_id)`。

活动签到已决策不使用动态二维码（原需求 Q7 已关闭），不增加令牌字段，避免和课堂二维码做成同一套。活动签到由教师在活动现场组织，学生手动提交即可。

### 3.26 `activity_sign_record`

用途：已通过报名学生的活动签到。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `sign_task_id` | BIGINT | 外键 `activity_sign_task.id` |
| `enrollment_id` | BIGINT | 外键 `activity_enrollment.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `sign_time` | DATETIME |  |

关联：属于活动签到任务和报名。不写入 `attendance_record`。

唯一约束：`uk_activity_sign(sign_task_id, student_id)`。索引：`idx_activity_sign_enroll(enrollment_id)`。

### 3.27 `activity_feedback`

用途：学生提交一次文字反馈。开题报告没有要求评分。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `activity_id` | BIGINT | 外键 `activity.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `enrollment_id` | BIGINT | 外键 `activity_enrollment.id` |
| `content` | VARCHAR(1000) | 反馈内容 |
| `created_at` | DATETIME |  |

唯一约束：`uk_feedback_once(activity_id, student_id)`。

### 3.28 `equipment`

用途：可借设备台账。数量分成可用、锁定、借出和维修，四者之和等于总数。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `name` | VARCHAR(64) | 名称 |
| `category` | VARCHAR(32) | 台灯、插线板、白板笔等 |
| `total_qty` | INT | 台账总数 |
| `available_qty` | INT | 尚未锁定、可以新审核的数量 |
| `locked_qty` | INT | 已审核通过但未领取 |
| `borrowed_qty` | INT | 已领取未归还 |
| `repairing_qty` | INT | 报修暂停、不可借 |
| `pickup_location` | VARCHAR(128) | 领取地点 |
| `status` | VARCHAR(16) | `OPEN`、`PAUSED` |

约束：四类数量均大于等于 0，且相加等于 `total_qty`。应用更新必须带条件，例如可用数量不少于本次申请数量时才扣减；影响行数为 0 则整单回滚。MySQL 8.0.16+ 可建 `CHECK(available_qty >= 0 AND locked_qty >= 0 AND borrowed_qty >= 0 AND repairing_qty >= 0 AND available_qty + locked_qty + borrowed_qty + repairing_qty = total_qty)`，老版本解析但不生效，此时完全依靠应用层事务内的条件更新和库存流水对账。

索引：`idx_equip_category(category, status)`。

### 3.29 `equipment_borrow`

用途：一次借用从申请、审核、领取到归还的主记录。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `equipment_id` | BIGINT | 外键 `equipment.id` |
| `applicant_id` | BIGINT | 外键 `sys_user.id` |
| `quantity` | INT | 数量 |
| `status` | VARCHAR(16) | `PENDING`、`APPROVED`、`REJECTED`、`CANCELLED`、`EXPIRED`、`BORROWED`、`RETURNED` |
| `reviewer_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `review_time` | DATETIME | 可空 |
| `lock_expire_time` | DATETIME | 通过后未领取的过期时间，可空 |
| `pickup_time` | DATETIME | 可空 |
| `pickup_admin_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `due_time` | DATETIME | 应还时间，领取时写入，可空 |
| `return_time` | DATETIME | 可空 |
| `return_admin_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `return_remark` | VARCHAR(255) | 归还验收说明，可空 |
| `overdue_flag` | TINYINT | 0 未形成逾期事件，1 已形成。防止重复逾期 |

关联：属于设备；一对多库存流水；可被信用事件指向。

索引：`idx_borrow_user(applicant_id, status)`、`idx_borrow_lock_job(status, lock_expire_time)`、`idx_borrow_due_job(status, due_time)`。

数量变化：

| 状态变化 | `available_qty` | `locked_qty` | `borrowed_qty` |
| --- | --- | --- | --- |
| 提交待审核、驳回 | 不变 | 不变 | 不变 |
| 审核通过 | 减少 | 增加 | 不变 |
| 取消或过期 | 增加 | 减少 | 不变 |
| 领取 | 不变 | 减少 | 增加 |
| 归还验收 | 增加 | 不变 | 减少 |

维修暂停从 `available_qty` 转入 `repairing_qty`，不自动收回已借出的数量。

### 3.30 `equipment_stock_log`

用途：每次库存变化的流水，便于核对锁定和借出是否与借还单一致。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `equipment_id` | BIGINT | 外键 `equipment.id` |
| `borrow_id` | BIGINT | 外键 `equipment_borrow.id`，维修调整可空 |
| `change_type` | VARCHAR(32) | `LOCK`、`RELEASE_LOCK`、`PICKUP`、`RETURN`、`TO_REPAIR`、`RESTORE` |
| `quantity` | INT | 本次变化数量 |
| `available_after` | INT | 变化后可用 |
| `locked_after` | INT | 变化后锁定 |
| `borrowed_after` | INT | 变化后借出 |
| `repairing_after` | INT | 变化后维修 |
| `operator_id` | BIGINT | 外键 `sys_user.id` |
| `created_at` | DATETIME |  |

索引：`idx_stock_equip_time(equipment_id, created_at)`、`idx_stock_borrow(borrow_id)`。流水只插入。

### 3.31 `credit_event`

用途：一次座位爽约、暂离超时或设备逾期。课堂缺勤不能插入本表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `user_id` | BIGINT | 外键 `sys_user.id` |
| `event_type` | VARCHAR(32) | `SEAT_NO_SHOW`、`TEMP_LEAVE_TIMEOUT`、`EQUIPMENT_OVERDUE` |
| `source_type` | VARCHAR(32) | `SEAT_RESERVATION`、`EQUIPMENT_BORROW` |
| `source_id` | BIGINT | 预约或借还主键 |
| `occur_time` | DATETIME | 事件确定时间 |

关联：一对一 `credit_action`，一对一 `credit_appeal`。`source_id` 按 `source_type` 指向两张不同的表，因此不建单一物理外键；服务层只允许上述两种来源。

唯一约束：`uk_credit_source(event_type, source_type, source_id)`。索引：`idx_credit_user(user_id, occur_time)`。

### 3.32 `credit_action`

用途：信用记录，也就是一次事件对应的唯一处置。学生查看的扣分明细来自本表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `event_id` | BIGINT | 外键 `credit_event.id` |
| `score_delta` | INT | 记入时的分值变化。具体分值等 Q4，先允许为空 |
| `restrict_until` | DATETIME | 预约限制截止，可空 |
| `status` | VARCHAR(16) | `VALID`、`REVOKED` |
| `revoked_by_appeal_id` | BIGINT | 外键 `credit_appeal.id`，撤销前为空 |
| `revoke_time` | DATETIME | 可空 |

关联：属于一个事件。撤销后行仍保留，`status` 改为 `REVOKED`，并指向通过的申诉。

唯一约束：`uk_action_event(event_id)`。因此不能插入第二条处置。

有效信用分等于初始分加上所有 `VALID` 行的 `score_delta`。不另存可直接修改的余额，避免余额和明细对不上。初始分未确认前不启用预约限制。

### 3.33 `credit_appeal`

用途：学生对某次信用事件的申诉。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `event_id` | BIGINT | 外键 `credit_event.id` |
| `student_id` | BIGINT | 外键 `sys_user.id` |
| `reason` | VARCHAR(500) | 申诉说明 |
| `status` | VARCHAR(16) | `PENDING`、`APPROVED`、`REJECTED` |
| `handler_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `handle_time` | DATETIME | 可空 |
| `handle_remark` | VARCHAR(255) | 可空 |
| `created_at` | DATETIME |  |

关联：属于一个事件。通过后，由 `credit_action.revoked_by_appeal_id` 指回本行。

唯一约束：`uk_appeal_event(event_id)`。当前按一次事件一条申诉设计。若以后允许驳回后再次申诉，再去掉该唯一约束，并另加“未完结申诉只能有一条”的规则。这个选择在编码前可以改，现在固定是为了避免重复撤销。

索引：`idx_appeal_status(status, created_at)`。

申诉通过的同一事务内：更新申诉为 `APPROVED`，把对应 `credit_action` 改为 `REVOKED` 并写入申诉主键和撤销时间，写 `operation_log`。不删除事件，不把扣分改成相反的第二条处置。

### 3.34 `repair_ticket`

用途：房间、座位或设备报修。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `reporter_id` | BIGINT | 外键 `sys_user.id` |
| `target_type` | VARCHAR(16) | `ROOM`、`SEAT`、`EQUIPMENT` |
| `target_id` | BIGINT | 目标主键。三张目标表不同，不建单一外键 |
| `quantity` | INT | 报修数量，`EQUIPMENT` 时必填，`ROOM`、`SEAT` 时可空 |
| `description` | VARCHAR(1000) | 问题说明 |
| `status` | VARCHAR(16) | `PENDING`、`PROCESSING`、`DONE`、`CLOSED` |
| `handler_id` | BIGINT | 外键 `sys_user.id`，可空 |
| `result_feedback` | VARCHAR(500) | 提交人对处理结果的反馈，可空 |
| `pause_resource` | TINYINT | 1 表示已把目标改为暂停 |
| `created_at` | DATETIME |  |
| `updated_at` | DATETIME |  |

关联：一对多附件和进度。服务层按 `target_type` 执行暂停：`ROOM` / `SEAT` 时把 `status` 改为 `PAUSED`；`EQUIPMENT` 时把 `equipment.available_qty` 减去 `quantity`、`repairing_qty` 加上 `quantity`。

`quantity` 字段只对设备类别有意义：一间房或一个座位报修就是单个资源，所以 `ROOM` / `SEAT` 时 `quantity` 允许为空；设备类别按台账计数，需要明确坏了多少件。恢复时反向执行，按 `quantity` 把数量加回 `available_qty`、从 `repairing_qty` 扣回。

索引：`idx_repair_reporter(reporter_id, status)`、`idx_repair_target(target_type, target_id)`、`idx_repair_status(status, created_at)`。

### 3.35 `repair_attachment`

用途：报修图片。类型和大小限制来自 `sys_config`，确认前不接收上传。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `ticket_id` | BIGINT | 外键 `repair_ticket.id` |
| `file_name` | VARCHAR(255) | 原始文件名 |
| `file_path` | VARCHAR(255) | 服务器相对路径 |
| `file_size` | BIGINT | 字节 |
| `content_type` | VARCHAR(64) | 媒体类型 |

索引：`idx_attach_ticket(ticket_id)`。

### 3.36 `repair_progress`

用途：工单处理过程，只追加。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `ticket_id` | BIGINT | 外键 `repair_ticket.id` |
| `operator_id` | BIGINT | 外键 `sys_user.id` |
| `to_status` | VARCHAR(16) | 变更后的状态 |
| `remark` | VARCHAR(500) | 处理说明 |
| `created_at` | DATETIME |  |

索引：`idx_progress_ticket(ticket_id, created_at)`。

### 3.37 `notification`

用途：个人站内消息。审核结果、签到提醒、预约变更、报修进度、活动调整都写本表。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `user_id` | BIGINT | 外键 `sys_user.id` |
| `category` | VARCHAR(32) | `AUDIT`、`CHECKIN`、`RESERVATION`、`REPAIR`、`ACTIVITY`、`CREDIT` |
| `title` | VARCHAR(128) | 标题 |
| `content` | VARCHAR(500) | 内容 |
| `biz_type` | VARCHAR(32) | 业务表类型 |
| `biz_id` | BIGINT | 业务主键 |
| `read_flag` | TINYINT | 0 未读，1 已读 |
| `created_at` | DATETIME |  |

索引：`idx_notice_user(user_id, read_flag, created_at)`。`biz_type + biz_id` 用于从消息回到业务记录，不建外键。

### 3.38 `announcement`

用途：管理员公告。已决策对所有登录用户可见（原需求 Q11 已关闭）；撤回后保留行，查询只取已发布。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `publisher_id` | BIGINT | 外键 `sys_user.id` |
| `title` | VARCHAR(128) |  |
| `content` | VARCHAR(2000) |  |
| `status` | VARCHAR(16) | `DRAFT`、`PUBLISHED`、`WITHDRAWN` |
| `publish_time` | DATETIME | 可空 |

索引：`idx_announce_status(status, publish_time)`。

### 3.39 `operation_log`

用途：关键操作留痕，与业务事务一起提交。

| 字段 | 类型 | 说明 |
| --- | --- | --- |
| `id` | BIGINT | 主键 |
| `operator_id` | BIGINT | 外键 `sys_user.id` |
| `action` | VARCHAR(64) | 如 `ROOM_APPROVE`、`MAKEUP_APPROVE`、`CREDIT_REVOKE` |
| `biz_type` | VARCHAR(32) | 业务类型 |
| `biz_id` | BIGINT | 业务主键 |
| `detail` | VARCHAR(500) | 原因或变更摘要 |
| `created_at` | DATETIME |  |

索引：`idx_oplog_biz(biz_type, biz_id)`、`idx_oplog_operator(operator_id, created_at)`。

必须记录的操作：教室申请审核、活动报名审核、补签审核、信用处置和申诉结果。领取归还、资源暂停和已批准预约调整也写入本表。

## 4. 十条业务与表的对应

| 检查项 | 数据落点 |
| --- | --- |
| 用户、角色、权限 | `sys_user`、`sys_role`、`sys_permission`、`sys_role_permission` |
| 楼栋、房间、座位及状态 | `building`、`room`、`seat` 的 `status` |
| 座位预约、占用、签到、暂离、超时 | `seat_reservation`、`seat_occupation`、`seat_user_slot`、`seat_reservation_log` |
| 课程到补签 | `course` 至 `attendance_makeup`，动态令牌在 `attendance_task` |
| 教室申请和课程占用 | `room_reservation` 与 `room_occupation`；课次也写后者 |
| 活动、报名、审核、活动签到 | `activity`、`activity_enrollment`、`activity_sign_task`、`activity_sign_record` |
| 库存、申请、审核、领取、归还 | `equipment`、`equipment_borrow`、`equipment_stock_log` |
| 信用事件、记录、申诉 | `credit_event`、`credit_action`、`credit_appeal` |
| 报修、附件、处理记录 | `repair_ticket`、`repair_attachment`、`repair_progress` |
| 通知、公告、统计数据 | `notification`、`announcement`；统计读取第 14 节的业务列 |

## 5. 关系

```text
sys_role 1 --- n sys_user
sys_role n --- n sys_permission    经由 sys_role_permission

building 1 --- n room 1 --- n seat

seat_reservation n --- 1 sys_user
seat_reservation n --- 1 seat
seat_reservation 1 --- n seat_occupation
seat_reservation 1 --- n seat_user_slot
seat_reservation 1 --- n seat_reservation_log

course n --- 1 teacher
course 1 --- n course_class 1 --- n course_class_student
course_class 1 --- n course_session n --- 1 room
course_session 1 --- 1 attendance_task
attendance_task 1 --- n attendance_record
attendance_task 1 --- n attendance_leave
attendance_task 1 --- n attendance_makeup
course_session 1 --- n room_occupation

room_reservation n --- 1 room
room_reservation n --- 1 applicant
room_reservation 1 --- n room_occupation     仅通过后、释放前

activity n --- 1 organizer
activity n --- 1 room
activity 1 --- n activity_enrollment
activity 1 --- 1 activity_sign_task 1 --- n activity_sign_record
activity 1 --- n activity_feedback
activity 1 --- n room_occupation            生效期间

equipment 1 --- n equipment_borrow 1 --- n equipment_stock_log

credit_event 1 --- 1 credit_action
credit_event 1 --- 1 credit_appeal
credit_action.revoked_by_appeal_id --> credit_appeal.id

repair_ticket 1 --- n repair_attachment
repair_ticket 1 --- n repair_progress
notification n --- 1 sys_user
```

## 6. 六项关键约束的落实方式

### 6.1 同一资源同一时段不能重复占用

座位使用 `seat_occupation.uk_seat_slot`。房间使用 `room_occupation.uk_room_slot`。课次、已通过教室申请和已生效活动写入同一组房间唯一键，后写入的事务会失败并回滚。占用表只留有效行，释放后删除，座位和房间才能再次被预约。

### 6.2 同一用户不能重复预约冲突时段

`seat_user_slot.uk_user_slot` 保证同一账号、同一日期、同一时间槽只有一行。跨小时预约会占多个槽，后一个重叠预约在插入时失败。该约束只覆盖个人座位。

### 6.3 课堂签到和座位签到分开

座位签到更新 `seat_reservation` 并追加 `seat_reservation_log`。课堂签到只写 `attendance_task`、`attendance_record`、`attendance_leave`、`attendance_makeup`。两组表没有互相的外键。活动签到再使用 `activity_sign_record`。信用事件的 `source_type` 不允许课堂考勤。

### 6.4 教室审核通过时在事务内再次检查

审核事务按下面的顺序执行，任一步失败都回滚，申请保持待审核或改为驳回并写入原因：

1. 锁定该申请行和目标房间行，确认申请仍是 `PENDING`，房间仍是 `OPEN`。
2. 再次比较 `people_count` 与 `room.capacity`。
3. 按统一粒度计算槽序号，检查这些槽是否已有 `room_occupation`，包括课次占用。
4. 插入占用行。唯一约束冲突则回滚，不能留下“已通过但没占上”或“占上一部分槽”。
5. 把申请改为 `APPROVED`，写入审核人、审核时间和 `arrive_deadline`。
6. 写入 `operation_log` 和申请人通知。

页面在提交前的空闲查询只用于展示，不能代替这次检查。

### 6.5 锁定数量和实际借出数量

`locked_qty` 表示已审核未领取，`borrowed_qty` 表示已领取未归还。审核通过只增加锁定；领取登记才从锁定转入借出；取消和过期只释放锁定。每次变化追加 `equipment_stock_log`，并保存变化后的四类数量。逾期扫描只处理 `BORROWED` 且已过 `due_time` 的单据，并把 `overdue_flag` 从 0 改为 1。

### 6.6 申诉通过后追溯并撤销原信用影响

追溯路径是 `credit_appeal.event_id` 到 `credit_event`，再由 `credit_event.source_type/source_id` 回到座位预约或借还单；处置在 `credit_action`。通过申诉时不删除这些行，只把处置改为 `REVOKED`，并填写 `revoked_by_appeal_id` 和 `revoke_time`。此后信用分和预约限制只统计 `VALID` 处置。`event_id` 唯一保证不会再插入一条新的扣分来“冲正”。

## 7. 统计直接读取的列

不建统计结果表。每次查询按楼栋、房间、日期和时段过滤，并能打开来源记录。

| 指标 | 分子相关列 | 分母相关列 |
| --- | --- | --- |
| 座位预约率 | `seat_reservation` 中形成过有效预约的座位和时段 | `seat.status = OPEN` 且房间未暂停的可预约槽 |
| 已签到使用时长占比 | `checkin_time`、`actual_end_time`，空结束时间用 `end_time` | 这些已签到预约的计划时长 |
| 课堂出勤率 | `attendance_record.result_status` | `course_class_student` 的应到人次 |
| 活动参与情况 | `activity_sign_record` | `activity_enrollment.status = APPROVED` |
| 设备借用情况 | `equipment_borrow` 的申请、借出、归还、逾期 | `equipment` 台账数量 |

迟到、补签和请假是否计入出勤分子，仍按需求 Q10 确认后再写进查询说明。房间设备条件文字不参与设备借用统计。
