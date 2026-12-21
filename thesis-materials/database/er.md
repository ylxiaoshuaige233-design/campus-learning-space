# 数据库 ER 说明

> 对应图：`er-overview.svg`、`er-seat.svg`、`er-attendance.svg`、`er-room.svg`、`er-activity.svg`、`er-equipment.svg`、`er-credit.svg`、`er-repair.svg`、`er-notice.svg`（同名 PNG 可直接插入论文）
> 核对方式：读取 `sql/02_create_tables.sql`，并用 `information_schema` 实测表、字段与外键。

## 1. 实测规模

| 指标 | 数量 |
| --- | --- |
| 表 | 39 |
| 字段 | 294 |
| 物理外键 | 70 |
| 唯一约束 | 23 组 |
| 存储引擎 / 字符集 | 全部 InnoDB / utf8mb4 |
| 主键方案 | 38 张表 `BIGINT AUTO_INCREMENT`，`sys_config` 使用 `config_key` 业务主键 |

## 2. 十个业务域与表归属

| 域 | 表数 | 表 |
| --- | --- | --- |
| 账号与权限 | 4 | `sys_role`、`sys_user`、`sys_permission`、`sys_role_permission` |
| 基础资源 | 4 | `sys_config`、`building`、`room`、`seat` |
| 座位预约 | 4 | `seat_reservation`、`seat_occupation`、`seat_user_slot`、`seat_reservation_log` |
| 课堂签到 | 8 | `course`、`course_class`、`course_class_student`、`course_session`、`attendance_task`、`attendance_record`、`attendance_leave`、`attendance_makeup` |
| 教室预约 | 2 | `room_reservation`、`room_occupation` |
| 学习活动 | 5 | `activity`、`activity_enrollment`、`activity_sign_task`、`activity_sign_record`、`activity_feedback` |
| 设备借还 | 3 | `equipment`、`equipment_borrow`、`equipment_stock_log` |
| 信用管理 | 3 | `credit_event`、`credit_action`、`credit_appeal` |
| 报修管理 | 3 | `repair_ticket`、`repair_attachment`、`repair_progress` |
| 通知与审计 | 3 | `notification`、`announcement`、`operation_log` |
| **合计** | **39** | |

## 3. 关系判定依据

本材料不按表名猜测关系，全部按下述依据绘制：

1. **物理外键**：来自 `information_schema.key_column_usage` 中 `referenced_table_name IS NOT NULL` 的记录，共 70 条。
2. **唯一约束**：来自 `information_schema.statistics` 中 `non_unique = 0` 的业务唯一键，用于判断一对一、时段唯一、报名唯一等。
3. **多态逻辑引用**：字段注释明确写“不建物理外键”的列，用红色虚线表示，并在图中标注来源类型。

### 3.1 多态逻辑引用（无物理外键）

| 字段 | 取值 | 指向 |
| --- | --- | --- |
| `room_occupation.source_type` / `source_id` | `COURSE_SESSION` / `ROOM_RESERVATION` / `ACTIVITY` | `course_session.id` / `room_reservation.id` / `activity.id` |
| `credit_event.source_type` / `source_id` | `SEAT_RESERVATION` / `EQUIPMENT_BORROW` | `seat_reservation.id` / `equipment_borrow.id` |
| `repair_ticket.target_type` / `target_id` | `ROOM` / `SEAT` / `EQUIPMENT` | `room.id` / `seat.id` / `equipment.id` |
| `notification.biz_type` / `biz_id` | 业务表类型 | 对应业务主键 |
| `operation_log.biz_type` / `biz_id` | 业务表类型 | 对应业务主键 |

> 答辩说明：多态引用不建外键，是为了让同一张占用表服务课次、教室申请、活动三类来源，避免为每种来源建一张占用表。

### 3.2 一对一关系

| 关系 | 依据 |
| --- | --- |
| `attendance_task` ↔ `course_session` | `uk_task_session(course_session_id)` |
| `activity_sign_task` ↔ `activity` | `uk_sign_activity(activity_id)` |
| `credit_action` ↔ `credit_event` | `uk_action_event(event_id)` |
| `credit_appeal` ↔ `credit_event` | `uk_appeal_event(event_id)` |

### 3.3 关键唯一约束

| 约束 | 表 | 作用 |
| --- | --- | --- |
| `uk_seat_slot` | `seat_occupation` | 同一座位同一时段只能被一条预约占用 |
| `uk_user_slot` | `seat_user_slot` | 同一用户同一时段只能有一条预约 |
| `uk_room_pos` | `seat` | 房间内行列位置唯一 |
| `uk_room_slot` | `room_occupation` | 房间时段唯一，课次/教室/活动共享 |
| `uk_task_student` | `attendance_record` | 一个任务一个学生一条出勤结果 |
| `uk_task_session` | `attendance_task` | 一个课次一个签到任务 |
| `uk_class_student` | `course_class_student` | 班级名单不重复 |
| `uk_activity_student` | `activity_enrollment` | 一个活动一个学生一条报名 |
| `uk_activity_sign` | `activity_sign_record` | 一个签到任务一个学生一条记录 |
| `uk_feedback_once` | `activity_feedback` | 一个活动一个学生一条反馈 |
| `uk_credit_source` | `credit_event` | 同一业务来源只产生一条信用事件（幂等核心） |
| `uk_role_perm` | `sys_role_permission` | 角色权限不重复 |
| `uk_username` / `uk_user_no` | `sys_user` | 登录名、学号/工号唯一 |

## 4. 各分域图说明

### 4.1 座位预约域（`er-seat.svg`）

- 主记录 `seat_reservation` 承载状态、签到期限、暂离期限与乐观锁。
- `seat_occupation` 与 `seat_user_slot` 是“座位维度”和“用户维度”的两张占用表，唯一约束分别落在座位与用户上。
- `seat_reservation_log` 只追加，保留创建、取消、签到、暂离、返回、结束、释放流水。
- `room → seat → seat_reservation` 构成资源链；`sys_user → seat_reservation` 确定归属。

### 4.2 课堂签到域（`er-attendance.svg`）

- 链路：`course → course_class → course_session → attendance_task → attendance_record`。
- `course_class_student` 是签到资格名单；`attendance_task.teacher_id` 为冗余字段，应用层校验必须等于课程负责教师。
- `attendance_leave`、`attendance_makeup` 各自独立，审批通过后回填 `record_id`。
- 课次写入 `room_occupation`，因此课堂与教室预约、活动共享房间时段。

### 4.3 教室预约域（`er-room.svg`）

- `room_reservation` 保存申请、审核、到场、结束与释放信息。
- 审核通过时才写 `room_occupation`，申请阶段不占房。
- `room_occupation.source_id` 是多态逻辑引用。

### 4.4 学习活动域（`er-activity.svg`）

- 活动发布即写 `room_occupation`。
- 报名与审核在 `activity_enrollment`；签到任务与签到记录各自唯一。
- 反馈同时引用活动、学生与报名，唯一键防止重复反馈。

### 4.5 设备借还域（`er-equipment.svg`）

- 台账四类数量受 CHECK 约束，和恒等于 `total_qty`。
- 借用记录保存审核、锁定、领取、到期、归还与逾期标记。
- 库存流水只追加，记录每次变化后的四类数量，便于追溯。

### 4.6 信用域（`er-credit.svg`）

- `credit_event` 由座位超时与设备逾期写入，`uk_credit_source` 保证幂等。
- `credit_action` 与事件一对一；申诉通过时撤销处置但不删除历史。
- 业务来源为逻辑引用。

### 4.7 报修域（`er-repair.svg`）

- `repair_ticket` 的 `target_type` + `target_id` 指向房间、座位或设备。
- `repair_progress` 只追加；`repair_attachment` 未使用。

### 4.8 通知与审计域（`er-notice.svg`）

- `notification` 按用户隔离，`read_flag` 表示已读；业务关联使用 `biz_type` + `biz_id`。
- `announcement` 由管理员发布与下架。
- `operation_log` 记录审核、补签、信用变更等关键操作，与业务事务同提交。

## 5. 未使用表说明

| 表 | 状态 | 原因 | 论文表述建议 |
| --- | --- | --- | --- |
| `sys_permission` | 已建表、已初始化 38 条权限点 | 当前鉴权使用硬编码角色码，未读取权限点 | 说明为“预置的细粒度权限模型，当前版本按角色控制” |
| `sys_role_permission` | 已建表、已初始化 87 条关联 | 同上 | 同上 |
| `repair_attachment` | 已建表、无代码引用 | 报修图片上传未在范围内实现 | 说明为“预留附件能力，当前版本以文字描述报修” |

其余 36 张表均有实体类并被实际业务读写；36 个实体类与表一一对应（`@TableName`）。

## 6. 与设计文档的差异

- 设计文档中的 `seat_occupation`、`seat_user_slot`、`room_occupation` 均已落地，未出现“同一资源两种占用表并存”的冗余。
- 设计文档预留的权限点表未接入运行时，属于设计先行的预留结构。
- 物理外键总数 70，与设计阶段的表关系一致；差异仅在评论、索引命名等细节。
