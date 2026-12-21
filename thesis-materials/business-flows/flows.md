# 六张核心业务流程说明

> 对应图：`flow-1-auth.svg` ~ `flow-6-equipment.svg`（同名 PNG 可直接插入论文）。
> 状态名称与 `service/impl`、`task` 中的常量一致；顺序按实际代码执行顺序。

## 流程 1 用户登录与 JWT 身份认证

**代码位置**：`AuthController`、`AuthServiceImpl`、`JwtAuthInterceptor`、`LoginUserContext`、`SecurityConfig`/Web 配置。

| 步骤 | 处理 | 关键规则 |
| --- | --- | --- |
| 1 | 前端提交 `username`、`password` | `@NotBlank`、长度 ≤ 64 |
| 2 | 按用户名查询 `sys_user` 与 `sys_role` | 查不到返回 401，不区分账号或密码错误 |
| 3 | BCrypt 校验 `password_hash` | 失败返回 401 |
| 4 | 校验 `status = ENABLED` | 否则返回 403 |
| 5 | 签发 JWT | 载荷含用户 ID 与角色码 |
| 6 | 返回 `LoginVo` | 前端保存 token 与用户摘要 |
| 7 | 后续请求带 `Authorization: Bearer` | Axios 统一注入 |
| 8 | 拦截器解析令牌 | 放行登录与健康检查 |
| 9 | 写入 `LoginUserContext` | 请求结束清理 ThreadLocal |
| 10 | Controller / Service 执行业务 | 角色与数据归属在 Service 校验 |

**失败分支**：参数错误 400；账号不存在或密码错误 401；账号禁用 403；令牌无效或过期 HTTP 401。

## 流程 2 自习座位预约、签到、暂离及自动释放

**代码位置**：`SeatReservationServiceImpl`、`SeatReservationTimeoutJob`、`SeatRuleServiceImpl`、`CreditEventMapper`。

### 状态机

| 当前状态 | 动作 | 目标状态 | 附加写入 |
| --- | --- | --- | --- |
| — | 提交预约 | `WAIT_CHECKIN` | `seat_occupation`、`seat_user_slot`、流水 `CREATE` |
| `WAIT_CHECKIN` | 签到 | `IN_USE` | `checkin_time`、流水 `CHECKIN` |
| `WAIT_CHECKIN` | 取消 | `CANCELLED` | 删除两张占用表、流水 `CANCEL` |
| `WAIT_CHECKIN` | 超过签到期限 | `RELEASED` | `release_reason=NO_SHOW`、信用事件 `SEAT_NO_SHOW` |
| `IN_USE` | 暂离 | `TEMP_LEAVE` | `leave_start`、`leave_deadline`、流水 `TEMP_LEAVE` |
| `TEMP_LEAVE` | 返回 | `IN_USE` | 清空暂离字段、流水 `RETURN` |
| `TEMP_LEAVE` | 超过暂离期限 | `RELEASED` | `release_reason=LEAVE_TIMEOUT`、信用事件 `TEMP_LEAVE_TIMEOUT` |
| `IN_USE` / 未超期 `TEMP_LEAVE` | 提前结束 | `FINISHED` | `actual_end_time`、流水 `FINISH` |
| `IN_USE` / 未超期 `TEMP_LEAVE` | 到达计划结束 | `FINISHED` | 定时任务写入实际结束时间 |

### 并发与幂等

- 预约写入依赖 `uk_seat_slot`、`uk_user_slot`，冲突返回 409。
- 所有状态变更使用条件更新，条件包含 `status`、`lock_version` 与时间条件。
- 定时任务每条预约独立事务，失败只记录日志，不影响其他记录。
- 信用事件由 `uk_credit_source` 去重；只写事件，不写处置、不扣分。

## 流程 3 课堂二维码签到

**代码位置**：`TeachingServiceImpl`、`ClassAttendanceServiceImpl`、`AttendanceCloseJob`。

| 阶段 | 处理 | 规则 |
| --- | --- | --- |
| 建课次 | 教师提交教学班、教室、日期时间 | 写入 `course_session` 与 `room_occupation` |
| 建任务 | 选择课次创建签到任务 | 一个课次一个任务；生成 `token_value`、`token_expire_at` |
| 展示二维码 | 前端轮询或手动刷新令牌 | 刷新后旧 token 立即失效 |
| 扫码校验 | `GET /sign-info` | 校验登录、名单、令牌、时间窗口 |
| 提交签到 | `POST /sign` | 写入 `attendance_record`，按 `late_after_minutes` 判定 `NORMAL` / `LATE` |
| 结束任务 | 教师关闭或定时关闭 | 未签到学生补 `ABSENT` |
| 请假 | 学生申请 → 教师审核 | `APPROVED` 写 `LEAVE` 并回填 `record_id` |
| 补签 | 学生申请 → 教师审核 | `APPROVED` 写 `MAKEUP` 并回填 `record_id` |

**失败分支**：不在名单 403；令牌失效、错过时间、重复签到 409。

## 流程 4 教室预约申请与管理员审核

**代码位置**：`RoomReservationServiceImpl`、`AdminRoomReservationController`、`RoomReservationReleaseJob`。

### 状态机

| 当前状态 | 动作 | 目标状态 | 附加写入 |
| --- | --- | --- | --- |
| — | 教师提交申请 | `PENDING` | 不写占用 |
| `PENDING` | 管理员通过 | `APPROVED` | `room_occupation`、`arrive_deadline`、通知 |
| `PENDING` | 管理员驳回 | `REJECTED` | `reject_reason`、通知 |
| `APPROVED` | 到场确认 | `ARRIVED` | `arrive_time`、`arrive_operator_id` |
| `ARRIVED` | 结束 | `FINISHED` | `actual_end_time`、释放占用 |
| `PENDING` / `APPROVED` | 申请人取消 | `CANCELLED` | 释放占用 |
| `APPROVED` | 超过到场期限 | `RELEASED` | 定时任务释放占用 |

**并发说明**：审核通过写 `room_occupation` 时依赖 `uk_room_slot`；两个申请同时获批，后写者失败并回滚，不会重复占用。

## 流程 5 学习活动发布、报名、签到与反馈

**代码位置**：`ActivityServiceImpl`、`ActivityStatusJob`。

| 阶段 | 处理 | 规则 |
| --- | --- | --- |
| 发布 | 教师填写活动信息 | 发布即 `PUBLISHED`，写 `room_occupation` |
| 报名 | 学生提交 | `activity_enrollment` 写 `PENDING` |
| 审核 | 教师通过 / 驳回 | `APPROVED` 受容量与 `lock_version` 约束 |
| 取消报名 | 学生操作 | `CANCELLED` |
| 签到任务 | 教师创建 | `READY` → `OPEN` → `CLOSED` |
| 签到 | 学生提交 | 仅 `APPROVED` 报名可写 `activity_sign_record` |
| 结束 | 到达结束时间 | 定时任务置 `FINISHED` |
| 反馈 | 学生提交 | `uk_feedback_once` 限制一活动一学生一条 |
| 取消活动 | 教师操作 | `CANCELLED` 并释放房间占用 |

**边界**：当前实现没有“待审核发布”流程，`PENDING_REVIEW` 仅作为枚举预留，未被业务使用。

## 流程 6 设备借用、审核、领取及归还

**代码位置**：`EquipmentBorrowServiceImpl`、`EquipmentStatusJob`、`EquipmentServiceImpl`。

### 状态机与库存变化

| 当前状态 | 动作 | 目标状态 | available | locked | borrowed |
| --- | --- | --- | --- | --- | --- |
| — | 提交申请 | `PENDING` | — | — | — |
| `PENDING` | 审核通过 | `APPROVED` | −q | +q | — |
| `PENDING` | 审核驳回 | `REJECTED` | — | — | — |
| `PENDING` / `APPROVED` | 取消 | `CANCELLED` | 若已锁定则 +q | 若已锁定则 −q | — |
| `APPROVED` | 领取登记 | `BORROWED` | — | −q | +q |
| `APPROVED` | 锁定超时 | `EXPIRED` | +q | −q | — |
| `BORROWED` | 归还验收 | `RETURNED` | +q | — | −q |
| `BORROWED` | 超过 `due_time` | 状态不变 | — | — | — |

### 逾期信用事件

1. `EquipmentStatusJob` 查询 `status=BORROWED` 且 `due_time < NOW()` 的记录。
2. 条件更新 `overdue_flag` 从 0 到 1，条件包含 `id`、`status=BORROWED`、`overdue_flag=0`、`due_time < NOW()`。
3. 只有更新成功的记录才插入 `credit_event`：
   - `event_type = EQUIPMENT_OVERDUE`
   - `source_type = EQUIPMENT_BORROW`
   - `source_id = equipment_borrow.id`
   - `occur_time` 取数据库当前时间
4. `uk_credit_source(event_type, source_type, source_id)` 保证重复扫描、并发扫描都只有一条事件。
5. 不写 `credit_action`，不扣信用分，不修改库存，不改变借用状态。

**测试证据**：`equipment-overdue-credit-test.js` 23 项通过，覆盖正常逾期、未逾期、`overdue_flag` 已为 1、重复扫描、并发扫描、字段校验、库存与借还记录不变。

## 状态枚举汇总

| 领域 | 状态 |
| --- | --- |
| 座位预约 | `WAIT_CHECKIN`、`IN_USE`、`TEMP_LEAVE`、`FINISHED`、`CANCELLED`、`RELEASED` |
| 课堂考勤 | `NORMAL`、`LATE`、`ABSENT`、`LEAVE`、`MAKEUP` |
| 请假 / 补签 / 申诉 | `PENDING`、`APPROVED`、`REJECTED` |
| 教室预约 | `PENDING`、`REJECTED`、`APPROVED`、`ARRIVED`、`FINISHED`、`CANCELLED`、`RELEASED` |
| 学习活动 | `DRAFT`、`PENDING_REVIEW`（预留）、`PUBLISHED`、`CANCELLED`、`FINISHED` |
| 活动报名 | `PENDING`、`APPROVED`、`REJECTED`、`CANCELLED` |
| 活动签到任务 | `READY`、`OPEN`、`CLOSED` |
| 设备借用 | `PENDING`、`APPROVED`、`REJECTED`、`CANCELLED`、`EXPIRED`、`BORROWED`、`RETURNED` |
| 信用处置 | `VALID`、`REVOKED` |
| 报修 | `PENDING`、`PROCESSING`、`DONE`、`CLOSED` |
| 公告 | `DRAFT`、`PUBLISHED`、`WITHDRAWN` |
