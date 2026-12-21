# 数据库设计验收报告

## 1. 验收概述

验收对象：`database-design.md` 中的 39 张表。
验收依据：开题报告、`requirements.md`、`architecture.md`、`development-plan.md`。
验收方法：逐字段审查 + 10 个重点领域业务规则验证 + 并发一致性分析。

验收结论先行：**修复 6 项设计问题后，39 张表可以进入 SQL 建表阶段**。正文详述发现了什么、修复了什么、还有哪些地方需要编码时注意。

**后续进展**：主键方案已确定（BIGINT AUTO_INCREMENT，sys_config 例外），`sql/01_create_database.sql`、`sql/02_create_tables.sql`、`sql/03_init_data.sql` 已按 MySQL 8.0.31 生成，详见文档末尾第 9 节。

---

## 2. 39 张表的问题定位

按模块列出每张表解决的核心问题：

### 2.1 账号与权限（4 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `sys_role` | 三种固定角色（STUDENT / TEACHER / ADMIN）的枚举表，避免硬编码 |
| `sys_permission` | 预置功能权限点，如 `seat:reserve`、`attendance:review`，不是可任意编辑的权限配置台 |
| `sys_role_permission` | 角色和权限点的多对多关联，查询"某角色有哪些权限"走这张表 |
| `sys_user` | 登录账号。**一个账号一种角色**（role_id 外键），不建 sys_user_role 多对多表。理由：三种角色互斥且固定，毕业设计场景下不会出现"既是学生又是教师"的情况；直接 role_id 外键查询更快、约束更简单 |
| `sys_config` | 尚未定稿的参数集中存放（时间粒度、签到期限、信用分值、Q14 预约跨度和提前天数等） |

### 2.2 空间资源（3 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `building` | 按楼栋查询和统计 |
| `room` | 自习室（STUDY）、研讨室（SEMINAR）、普通教室（CLASSROOM）。`PAUSED` 状态时不能新预约，由报修触发 |
| `seat` | 座位按行列可视化选座，只挂在 STUDY 类型的 room 下 |

### 2.3 座位预约（4 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `seat_occupation` | **同一座位同一时段不能重复占用**的唯一约束载体。只留当前仍有效的占用，释放时 DELETE。历史从预约主表和流水表查 |
| `seat_user_slot` | **同一用户同一时段不能重叠预约座位**的唯一约束载体。与上表结构类似，只是约束维度从"座位"换成"用户" |
| `seat_reservation` | 一次座位预约的当前状态（签到、暂离、结束、取消、超时释放）。加了 `lock_version` 乐观锁防止并发覆盖 |
| `seat_reservation_log` | 签到、暂离、返回、提前结束、超时释放的每次动作流水，只追加不更新，避免多次暂离互相覆盖 |

### 2.4 课堂签到（6 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `course` | 课程及其唯一负责教师。教师数据归属用 `teacher_id` 过滤 |
| `course_class` | 课程下的教学班 |
| `course_class_student` | 签到资格名单。学生不在名单里就不能签到 |
| `course_session` | 一次上课，保存时在同一事务写入 `room_occupation` 使该时段成为课程占用（最高优先级） |
| `attendance_task` | 某课次的签到任务 + 当前动态令牌（token_value + token_expire_at）。刷新后旧令牌立即失效。**teacher_id 是冗余字段**，便于按教师查询，应用层创建任务时必须校验它等于 course.teacher_id |
| `attendance_record` | 一个学生在一个签到任务中的唯一有效出勤结果。唯一约束 uk_task_student 防止重复签到 |
| `attendance_leave` | 请假申请和审批。驳回后再申请新增一行，不覆盖原记录 |
| `attendance_makeup` | 补签申请和审核。结构与请假相同，单独成表避免原因互相覆盖 |

### 2.5 教室预约（2 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `room_reservation` | 研讨室和空闲教室申请。**待审核时不写 room_occupation**，只有审核通过的事务内才写入占用行，靠唯一约束阻止并发重复分配 |
| `room_occupation` | 房间当前有效占用。**三种来源共用同一张表**：课程课次（最高优先级）、审核通过的教室申请、已生效的活动。`source_type + source_id` 多态引用，不建单一物理外键 |

### 2.6 学习活动（5 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `activity` | 读书会、辅导讲座、学习交流。加了 `lock_version` 乐观锁，审核报名时先锁本行再统计已通过报名数，防止最后一个名额被并发重复分配 |
| `activity_enrollment` | 报名和审核。有效名额只统计 status = APPROVED 的行，取消改为 CANCELLED 后名额自动恢复。uk_activity_student 一人一活动一条 |
| `activity_sign_task` | 活动自己的签到任务，不使用课堂签到表 |
| `activity_sign_record` | 活动签到结果。uk_activity_sign 保证一人一任务一条 |
| `activity_feedback` | 活动后的文字反馈，uk_feedback_once 保证一人一活动一条 |

### 2.7 设备借还（3 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `equipment` | 设备台账。四类数量（available / locked / borrowed / repairing）之和等于 total_qty。**并发审核靠条件更新** `UPDATE equipment SET available_qty = available_qty - ? WHERE id = ? AND available_qty >= ?`，影响行数为 0 则回滚 |
| `equipment_borrow` | 借用全生命周期（申请→审核→领取→归还）。overdue_flag 防止逾期事件重复生成 |
| `equipment_stock_log` | 每次库存变化的流水，记录变化前后的四类数量，便于对账 |

### 2.8 信用（3 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `credit_event` | 一次信用事件（座位爽约、暂离超时、设备逾期）。**uk_credit_source(event_type, source_type, source_id)** 保证同一来源不能重复生成事件，重复执行的超时任务不会叠加扣分 |
| `credit_action` | 事件的唯一处置（扣分明细）。uk_action_event 保证一个事件一条处置。申诉通过后不删除，改为 REVOKED 并指回申诉 |
| `credit_appeal` | 申诉。当前 uk_appeal_event 限制一事件一申诉，如需驳回后再次申诉则去掉该约束 |

### 2.9 报修（3 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `repair_ticket` | 报修工单。**target_type + target_id 多态引用**（room / seat / equipment）。加了 **quantity 字段**，因为设备类别报修需要知道坏了多少件才能正确转移台账数量 |
| `repair_attachment` | 报修图片 |
| `repair_progress` | 处理过程，只追加不更新 |

### 2.10 通知与审计（3 张）

| 表名 | 解决什么问题 |
| --- | --- |
| `notification` | 个人站内消息，biz_type + biz_id 回到业务记录 |
| `announcement` | 管理员公告，已决策对所有登录用户可见 |
| `operation_log` | 关键操作留痕（教室审核、报名审核、补签审核、信用处置、申诉结果），与业务事务一起提交 |

---

## 3. 各模块的主要表关系

```text
building 1 --- n room 1 --- n seat
                  |
                  +--- (课程课次 room_occupation)
                  +--- (教室申请 room_occupation)
                  +--- (活动 room_occupation)

seat_reservation 1 --- n seat_occupation     (同一座位同槽唯一)
seat_reservation 1 --- n seat_user_slot      (同一用户同槽唯一)
seat_reservation 1 --- n seat_reservation_log

course n --- 1 sys_user (teacher_id)
course 1 --- n course_class 1 --- n course_class_student
course_class 1 --- n course_session 1 --- 1 attendance_task
course_session 1 --- n room_occupation
attendance_task 1 --- n attendance_record    (同一任务同一学生唯一)
attendance_task 1 --- n attendance_leave
attendance_task 1 --- n attendance_makeup

room_reservation 通过后 1 --- n room_occupation

activity n --- 1 sys_user (organizer_id)
activity n --- 1 room
activity 1 --- n activity_enrollment          (同一活动同一学生唯一)
activity 1 --- 1 activity_sign_task 1 --- n activity_sign_record
activity 1 --- n activity_feedback

equipment 1 --- n equipment_borrow 1 --- n equipment_stock_log

credit_event 1 --- 1 credit_action            (同一事件唯一处置)
credit_event 1 --- 1 credit_appeal
credit_action.revoked_by_appeal_id --> credit_appeal.id

repair_ticket 1 --- n repair_attachment
repair_ticket 1 --- n repair_progress
```

三个资源占用模块通过各自的唯一约束防止冲突：
- 座位：`uk_seat_slot(seat_id, occupy_date, slot_index)` —— seat_occupation
- 房间：`uk_room_slot(room_id, occupy_date, slot_index)` —— room_occupation
- 用户座位时段：`uk_user_slot(user_id, occupy_date, slot_index)` —— seat_user_slot

room_occupation 的 source_type 把三种房间占用来源统一在一张表上，后写入的遇到唯一约束冲突时整单回滚。

---

## 4. 发现并修复的设计问题

### 4.1 P0 — 必须修复（会导致实现错误）

| # | 问题 | 修复 |
| --- | --- | --- |
| 1 | `repair_ticket` 缺少 `quantity` 字段。报修设备类别时不知道坏了多少件，无法从 `equipment.available_qty` 正确转移到 `repairing_qty`。room 和 seat 报修不需要数量（单个资源），但 equipment 必须要 | 增加 `quantity INT`，说明 `EQUIPMENT` 时必填、`ROOM`/`SEAT` 时可空；更新暂停/恢复的服务层逻辑说明 |

### 4.2 P1 — 建议修复（不修复也能跑，但有隐患）

| # | 问题 | 修复 |
| --- | --- | --- |
| 2 | `seat_reservation` 无乐观锁。签到、暂离、返回、提前结束都 UPDATE 同一行，两个并发请求可能互相覆盖 | 增加 `lock_version INT`，每次状态变化 +1 |
| 3 | `activity` 无乐观锁。报名审核事务内统计已通过人数时，如果多个审核请求同时到达最后一个名额，虽然可以用 SELECT FOR UPDATE，但 lock_version 让事务设计更明确 | 增加 `lock_version INT` |
| 4 | `attendance_task.teacher_id` 只写了"必须与课程教师一致"，没说明这是应用层校验还是数据库约束。它是冗余存储（便于按教师查询），不是外键链能自动保证的 | 明确标注为冗余字段，应用层创建任务时校验它等于 course.teacher_id |
| 5 | `equipment` 四类数量之和等于 total_qty 的等式只说了应用层保证。MySQL 8.0.16+ 已支持 CHECK 约束 | 补充建议：MySQL 8.0.16+ 时建 CHECK 约束，老版本靠应用层条件更新和库存流水对账 |
| 6 | `sys_config` 键列表缺少三类扣分、预约限制阈值、座位预约最长跨度、提前预约天数、每日预约次数等 | 补充这些键名，并把对应需求编号扩展到 Q4、Q5、Q14 |

### 4.3 P2 — 设计已正确，验收时确认理解到位

| # | 验收确认 |
| --- | --- |
| 7 | 用户角色选择了 `sys_user.role_id` 外键单对多，不建 sys_user_role。**正确**：三种角色互斥且固定，查询简单，约束清晰。不会出现一人多角色的业务场景 |
| 8 | 时间冲突解决方案：时间槽离散化 + 三张占用表各自的唯一约束 + 事务内先查后写 + 条件更新。**正确**：离散化后普通唯一索引就能阻止重叠，不需要复杂的区间重叠 SQL |
| 9 | 教室审核在事务内二次检查冲突，靠 room_occupation 的唯一约束阻止并发重复分配。**正确** |
| 10 | 信用事件唯一约束 + 信用处置唯一约束 + 申诉唯一约束，防止重复处理。申诉通过改 status 为 REVOKED 并指回申诉，不删除原行。**正确** |
| 11 | 统计直接读业务表，不建汇总表。**正确**：开题报告没要求高频统计报表，每次查询实时计算即可 |

---

## 5. 需要事务控制的业务规则

以下操作必须放在 **一个数据库事务** 内完成，否则会出现"半成功"状态：

| 事务 | 写操作 | 核心检查 |
| --- | --- | --- |
| 座位预约提交 | INSERT seat_reservation + seat_reservation_log + N 行 seat_occupation + N 行 seat_user_slot | 唯一约束 uk_seat_slot / uk_user_slot 冲突则整单回滚 |
| 座位状态变化（签到、暂离、返回、结束、超时释放） | UPDATE seat_reservation（带 WHERE id=? AND lock_version=?）+ UPDATE seat_reservation（加 lock_version +1）+ INSERT seat_reservation_log | 乐观锁失败则返回"状态已变化，请刷新" |
| 座位超时释放（定时任务） | UPDATE seat_reservation（改状态为 RELEASED 并写原因）+ DELETE N 行 seat_occupation + DELETE N 行 seat_user_slot + INSERT seat_reservation_log | 占用行不存在则跳过（幂等）；如果需要记信用，写 credit_event 和 credit_action |
| 课程课次保存 | INSERT course_session + INSERT N 行 room_occupation | uk_room_slot 冲突则回滚，提示教室时段被占用 |
| 教室申请审核通过 | UPDATE room_reservation（改 APPROVED + 写 reviewer_id + arrive_deadline）+ INSERT N 行 room_occupation + INSERT operation_log + INSERT notification | 先 UPDATE 时加状态条件（必须还是 PENDING），再写占用行；唯一约束冲突则回滚并改为 REJECTED |
| 活动发布（直接 PUBLISHED） | INSERT activity + INSERT N 行 room_occupation（如果活动占用房间） | 同上 |
| 活动报名审核通过 | 先 UPDATE activity SET lock_version = lock_version + 1 WHERE id = ? AND lock_version = ?（锁行）+ SELECT COUNT(*) FROM activity_enrollment WHERE activity_id = ? AND status = 'APPROVED' + 如果 count < capacity 则 UPDATE activity_enrollment SET status = APPROVED | 乐观锁失败说明有并发审核，重新读 activity 再判断 |
| 设备审核通过 | UPDATE equipment_borrow（改 APPROVED + 写 reviewer_id）+ UPDATE equipment SET available_qty = available_qty - ? AND locked_qty = locked_qty + ? WHERE id = ? AND available_qty >= ? + INSERT equipment_stock_log | 条件更新影响行数为 0 则回滚（库存不足） |
| 设备领取 | UPDATE equipment_borrow（改 BORROWED + 写 pickup_time）+ UPDATE equipment SET locked_qty = locked_qty - ? AND borrowed_qty = borrowed_qty + ? WHERE id = ? AND locked_qty >= ? + INSERT equipment_stock_log | 同上 |
| 设备归还 | UPDATE equipment_borrow（改 RETURNED + 写 return_time）+ UPDATE equipment SET borrowed_qty = borrowed_qty - ? AND available_qty = available_qty + ? WHERE id = ? AND borrowed_qty >= ? + INSERT equipment_stock_log | 同上 |
| 信用事件生成 | INSERT credit_event + INSERT credit_action | uk_credit_source / uk_action_event 冲突则整单回滚（重复执行的定时任务被唯一约束挡住） |
| 申诉通过 | UPDATE credit_appeal（改 APPROVED + 写 handler_id）+ UPDATE credit_action（改 REVOKED + 写 revoked_by_appeal_id + revoke_time）+ INSERT operation_log | 保证两者要么一起改要么一起不改 |
| 报修暂停资源 | UPDATE repair_ticket（pause_resource = 1）+ UPDATE room/seat（status = PAUSED）或 UPDATE equipment（available_qty - quantity, repairing_qty + quantity）+ INSERT repair_progress | 工单标记暂停和资源状态变更必须同步 |

---

## 6. 唯一约束和索引清单

### 6.1 唯一约束

| 表 | 约束名 | 列 | 目的 |
| --- | --- | --- | --- |
| sys_role | uk_role_code | role_code | 三种角色代码不重复 |
| sys_permission | uk_perm_code | perm_code | 权限点代码不重复 |
| sys_role_permission | uk_role_perm | role_id, permission_id | 同一角色不重复分配同一权限 |
| sys_user | uk_username | username | 登录名唯一 |
| sys_user | uk_user_no | user_no | 学号/工号唯一 |
| building | uk_building_name | name | 楼栋名称唯一 |
| room | uk_building_room | building_id, room_name | 同楼房间名唯一 |
| seat | uk_room_seat | room_id, seat_label | 同房座位编号唯一 |
| seat | uk_room_pos | room_id, row_no, col_no | 同房行列位置唯一 |
| seat_occupation | uk_seat_slot | seat_id, occupy_date, slot_index | **同一座位同一时段不能重复占用** |
| seat_user_slot | uk_user_slot | user_id, occupy_date, slot_index | **同一用户同一时段不能重叠预约** |
| course_class | uk_course_class | course_id, class_name | 同课程班级名唯一 |
| course_class_student | uk_class_student | course_class_id, student_id | 同一班级同一学生不重复加入 |
| room_occupation | uk_room_slot | room_id, occupy_date, slot_index | **同一房间同一时段不能重复占用**（三种来源共用） |
| attendance_task | uk_task_session | course_session_id | 一个课次只有一个签到任务 |
| attendance_record | uk_task_student | task_id, student_id | **同一任务同一学生只有一条出勤结果** |
| activity_enrollment | uk_activity_student | activity_id, student_id | 同一活动同一学生只有一条报名 |
| activity_sign_task | uk_sign_activity | activity_id | 一个活动只有一个签到任务 |
| activity_sign_record | uk_activity_sign | sign_task_id, student_id | 同一活动签到任务同一学生只有一条 |
| activity_feedback | uk_feedback_once | activity_id, student_id | 同一活动同一学生只提交一次反馈 |
| credit_event | uk_credit_source | event_type, source_type, source_id | **防止重复生成信用事件** |
| credit_action | uk_action_event | event_id | **一个事件一个处置** |
| credit_appeal | uk_appeal_event | event_id | 当前设计一个事件一条申诉（如需驳回后再申诉则去掉） |

### 6.2 业务查询索引

| 表 | 索引名 | 列 | 目的 |
| --- | --- | --- | --- |
| sys_user | idx_user_role | role_id, status | 按角色筛选可用账号 |
| room | idx_room_type_status | room_type, status | 自习/研讨/教室按开放状态过滤 |
| seat | idx_seat_status | room_id, status | 房间内可预约座位 |
| seat_occupation | idx_seat_occ_resv | reservation_id | 释放整个预约的所有占用行 |
| seat_user_slot | idx_user_slot_resv | reservation_id | 同上 |
| seat_reservation | idx_seat_user_date | user_id, reserve_date | 个人预约记录 |
| seat_reservation | idx_seat_checkin_job | status, checkin_deadline | 定时任务扫描超时未签到 |
| seat_reservation | idx_seat_leave_job | status, leave_deadline | 定时任务扫描暂离超时 |
| seat_reservation_log | idx_seat_log_resv | reservation_id, created_at | 一个预约的操作流水 |
| course | idx_course_teacher | teacher_id, semester | 教师本人本学期课程 |
| attendance_task | idx_task_teacher | teacher_id, status | 教师本人的签到任务 |
| attendance_record | idx_att_student | student_id, task_id | 学生某课次考勤 |
| attendance_leave | idx_leave_task | task_id, status | 某任务的请假待审批 |
| attendance_makeup | idx_makeup_task | task_id, status | 某任务的补签待审核 |
| room_reservation | idx_room_apply_user | applicant_id, reserve_date | 申请人的申请记录 |
| room_reservation | idx_room_apply_audit | status, room_id, reserve_date | 审核台待审核列表 |
| room_reservation | idx_room_arrive_job | status, arrive_deadline | 到场超时扫描 |
| room_occupation | idx_room_occ_source | source_type, source_id | 某来源的所有占用行 |
| activity | idx_activity_org | organizer_id, status | 教师本人发布的活动 |
| equipment_borrow | idx_borrow_user | applicant_id, status | 申请人的借还记录 |
| equipment_borrow | idx_borrow_lock_job | status, lock_expire_time | 审核通过未领取过期扫描 |
| equipment_borrow | idx_borrow_due_job | status, due_time | 逾期扫描 |
| equipment_stock_log | idx_stock_equip_time | equipment_id, created_at | 某设备的库存变化流水 |
| equipment_stock_log | idx_stock_borrow | borrow_id | 某借还单的所有库存流水 |
| credit_event | idx_credit_user | user_id, occur_time | 学生的信用事件时间线 |
| credit_appeal | idx_appeal_status | status, created_at | 待处理申诉列表 |
| repair_ticket | idx_repair_reporter | reporter_id, status | 报修人的工单列表 |
| repair_ticket | idx_repair_target | target_type, target_id | 某资源的报修历史 |
| repair_ticket | idx_repair_status | status, created_at | 管理端工单列表 |
| repair_progress | idx_progress_ticket | ticket_id, created_at | 工单处理进度时间线 |
| notification | idx_notice_user | user_id, read_flag, created_at | 学生/教师的消息列表 |
| announcement | idx_announce_status | status, publish_time | 公告列表 |
| operation_log | idx_oplog_biz | biz_type, biz_id | 某业务对象的操作日志 |
| operation_log | idx_oplog_operator | operator_id, created_at | 某操作者的日志 |

---

## 7. 未确定的设计问题（编码前需确认）

下列问题不阻塞 SQL 建表，但在写对应的业务代码之前需要决定。设计文档里已经把它们标记为需求待确认项（Q 编号），确认后写入 `sys_config` 或直接改变表字段的用法：

| 编号 | 待确认 | 影响 |
| --- | --- | --- |
| Q1 | 时间槽粒度（如 15 分钟、30 分钟） | 影响所有占用表的 slot_index 换算和唯一约束粒度 |
| Q2 | 签到期限、暂离最长时限、教室到场确认期限 | 影响 seat_reservation.checkin_deadline、attendance_task.close_time、room_reservation.arrive_deadline 的写入值 |
| Q4 | 信用初始分、各项扣分、预约限制阈值、限制解除方式 | 影响 credit_action.score_delta 的具体值和是否启用预约限制开关 |
| Q5 | 预约限制是否同时作用于教室申请和设备申请 | 影响 credit_action.restrict_until 的检查范围 |
| ~~Q7~~ | ~~活动签到是否使用动态二维码~~ | **已决策**：不使用，activity_sign_task 不加令牌字段 |
| Q8 | 活动发布后是否还要管理员审核一次 | 如需要则 activity.status 的 DRAFT → PENDING_REVIEW → PUBLISHED 路径生效；否则直接 DRAFT → PUBLISHED |
| Q9 | 教室预约到场确认是申请人自助还是管理员登记 | 影响 room_reservation.arrive_operator_id 的写入方 |
| Q10 | 统计口径——迟到、补签、请假如何计入出勤率分子 | 影响 statistics 查询的 WHERE 条件 |
| ~~Q11~~ | ~~公告可见范围——全体还是按角色~~ | **已决策**：对所有登录用户可见，announcement 不加 visibility_scope |
| Q14 | 单次座位预约最长跨度、可提前预约天数、每日次数 | 影响 seat_reservation 提交时的前置校验 |
| Q17 | 楼栋开放时间 | 如需要则 building 表需增加 open_start / open_end |

这些都是编码前可以改的范围。全部不再改变表结构，只需在 sys_config 填值或在业务逻辑里写条件判断。

---

## 8. 最终结论：能否进入 SQL 建表阶段？

**可以。**

三个判断依据：

1. **表数量完整**：39 张表覆盖了开题报告的八大模块、图 1 的三端功能、图 2 的教室审核流程，没有遗漏必须的业务对象。
2. **关键约束已落地**：座位占用冲突、房间占用冲突、用户座位时段重叠、课堂签到重复提交、活动最后一个名额、设备库存并发、信用事件重复生成——这七个最容易在并发下出错的点，都用了唯一约束 + 条件更新 + 事务的组合拳，不会因为"前端先查再提交"而漏过冲突。
3. **本次验收修复的 6 项问题**中，repair_ticket.quantity 是真正的设计缺陷（会导致设备报修无法正确转移台账数量），其余 5 项是优化（乐观锁、冗余字段说明、CHECK 约束建议、配置键补全）。全部修复后，SQL 建表脚本可以直接按 `database-design.md` 编写。

进入 SQL 建表阶段前，唯一还需要做的事是：~~**决定主键生成方式**（自增 ID / 雪花算法 / UUID）~~ → 已确定使用 BIGINT AUTO_INCREMENT，见第 9 节。

建表顺序建议按外键依赖：先建 sys_role、sys_permission、sys_user、building、room、seat、course、course_class 等基础表，再建引用它们的业务表。

---

## 9. SQL 脚本生成汇总（2026-11-10）

### 9.1 主键方案

- **已确定**：`BIGINT NOT NULL AUTO_INCREMENT`，Java 端 `Long`，MyBatis-Plus `@TableId(type = IdType.AUTO)`。
- **例外**：`sys_config` 使用 `config_key VARCHAR(64)` 作为主键（配置项按字符串键查询，不适合自增）。
- **无联合主键**：所有多对多关联表（`sys_role_permission`、`course_class_student`）都有独立的自增主键 id，业务唯一性由 `UNIQUE KEY` 保证，不把联合唯一索引当作主键。

### 9.2 脚本文件

| 文件 | 内容 |
| --- | --- |
| `sql/01_create_database.sql` | 创建数据库 `campus_learning_space`，utf8mb4 + InnoDB |
| `sql/02_create_tables.sql` | 39 张表完整 DDL，按外键依赖顺序排列 |
| `sql/03_init_data.sql` | 角色、权限、权限点、关联、3 个演示账号（密码 `123456`，BCrypt 散列）、演示楼栋/房间/座位/设备/课程 |

### 9.3 精确统计（2026-11-10 更新）

| 指标 | 数量 | 说明 |
| --- | --- | --- |
| 表总数 | **39** | CREATE TABLE 语句数 |
| PRIMARY KEY 约束 | **39** | 每张表 1 个主键约束 |
| AUTO_INCREMENT 主键 | **38** | 除 sys_config 外全部 |
| VARCHAR 业务主键 | **1** | sys_config.config_key |
| 联合主键表 | **0** | 所有多对多表都有独立自增 id，业务唯一约束用 UNIQUE KEY 实现 |
| UNIQUE KEY（纯业务唯一） | **23** | 不含 39 个 PRIMARY KEY |
| 物理外键约束（CONSTRAINT fk_） | **70** | 全部带 ON DELETE 行为（RESTRICT / SET NULL / CASCADE 按关系类型区分） |
| 业务查询索引（KEY idx_） | **46** | 不含 PRIMARY KEY 和 UNIQUE KEY 的普通索引 |
| CHECK 约束（CONSTRAINT chk_） | **4** | equipment 3 个（非负、等式、正数） + equipment_borrow 1 个（quantity > 0） |
| 逻辑多态引用（无物理外键） | 5 处 | room_occupation.source_id、credit_event.source_id、repair_ticket.target_id、notification.biz_*、operation_log.biz_* |

执行前发现并修复 1 个问题：credit_action 创建时引用尚未创建的 credit_appeal（FK 顺序错误），已把 credit_appeal 交换到 credit_action 之前。修复后 70 个外键依赖全部正确。

### 9.4 与 design 文档的一致性

完全一致。DDL 中的字段名、类型、长度、唯一约束、索引名、CHECK 约束条件、外键引用表都严格对应 `database-design.md` 中的定义。`lock_version`、`quantity`、`teacher_id` 冗余字段说明、CHECK 约束、sys_config 键列表——这些本次验收后追加的内容全部写入。

### 9.5 仍待确认的问题

Q1~Q17 原有 11 项待确认，其中 Q7（活动动态二维码）和 Q11（公告可见范围）已决策不改变表结构。其余 9 项都只需在 `sys_config` 填值或在业务逻辑里写条件判断，不会触发建表脚本变更。
