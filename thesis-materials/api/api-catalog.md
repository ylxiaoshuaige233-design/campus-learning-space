# 统一 API 接口清单

> 依据：当前 `backend/src/main/java/com/campus/learning/space/controller` 下 19 个 Controller 的实际方法。
> 合计 **96 个接口**。除 `POST /api/auth/login` 与 `/api/health*` 外，全部要求 `Authorization: Bearer <JWT>`。
> “角色”为 Service 内实际校验结果；“本人”表示按登录用户过滤数据归属。

## 1. 账号与公共（8）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 1 | POST | `/api/auth/login` | 账号密码登录 | Body：`username`、`password` | `LoginVo`（token、userId、realName、roleCode） | 公开 | 否 |
| 2 | GET | `/api/auth/me` | 当前登录用户 | 无 | `LoginUserVo` | 登录用户 | 是 |
| 3 | GET | `/api/spaces/buildings` | 开放楼栋列表 | 无 | `List<BuildingVo>` | 登录用户 | 是 |
| 4 | GET | `/api/spaces/buildings/{id}` | 楼栋详情 | Path：`id` | `BuildingVo` | 登录用户 | 是 |
| 5 | GET | `/api/spaces/rooms` | 房间列表 | Query：`buildingId`、`status`、`roomType` 均可选 | `List<RoomVo>` | 登录用户 | 是 |
| 6 | GET | `/api/spaces/seats` | 座位面板 | Query：`roomId` 必填；`date`、`startTime`、`endTime` 可选 | `SeatPanelVo` | 登录用户 | 是 |
| 7 | GET | `/api/health` | 服务存活检查 | 无 | `HealthVo` | 公开 | 否 |
| 8 | GET | `/api/health/db` | 数据库连通检查 | 无 | `DbHealthVo` | 公开 | 否 |

## 2. 自习座位预约（9）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 9 | GET | `/api/seat-reservations/rules` | 当前预约规则 | 无 | `SeatRuleVo` | 学生 / 教师 | 是 |
| 10 | POST | `/api/seat-reservations` | 提交预约 | Body：`seatId`、`reserveDate`、`startTime`、`endTime` | `SeatReservationVo` | 学生 / 教师 | 是 |
| 11 | GET | `/api/seat-reservations` | 我的预约 | Query：`date`、`status` 可选 | `List<SeatReservationVo>` | 本人 | 是 |
| 12 | GET | `/api/seat-reservations/{id}` | 我的预约详情 | Path：`id` | `SeatReservationVo` | 本人 | 是 |
| 13 | POST | `/api/seat-reservations/{id}/cancel` | 取消预约 | Path：`id` | `SeatReservationVo` | 本人 | 是 |
| 14 | POST | `/api/seat-reservations/{id}/check-in` | 到场签到 | Path：`id` | `SeatReservationVo` | 本人 | 是 |
| 15 | POST | `/api/seat-reservations/{id}/leave` | 暂离 | Path：`id` | `SeatReservationVo` | 本人 | 是 |
| 16 | POST | `/api/seat-reservations/{id}/return` | 暂离后返回 | Path：`id` | `SeatReservationVo` | 本人 | 是 |
| 17 | POST | `/api/seat-reservations/{id}/finish` | 提前结束 | Path：`id` | `SeatReservationVo` | 本人 | 是 |

## 3. 课堂扫码签到（15）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 18 | GET | `/api/teaching/courses` | 我的课程 | 无 | `List<TeacherCourseVo>` | 教师 | 是 |
| 19 | GET | `/api/teaching/classes/{classId}/students` | 教学班名单 | Path：`classId` | `List<ClassStudentVo>` | 教师（本人课程） | 是 |
| 20 | GET | `/api/teaching/classes/{classId}/sessions` | 教学班课次 | Path：`classId` | `List<SessionVo>` | 教师（本人课程） | 是 |
| 21 | POST | `/api/teaching/sessions` | 创建课次 | Body：`courseClassId`、`roomId`、`sessionDate`、`startTime`、`endTime` | `SessionVo` | 教师 | 是 |
| 22 | POST | `/api/class-attendance/tasks` | 创建签到任务 | Body：`courseSessionId` | `QrVo` | 教师（本人课次） | 是 |
| 23 | GET | `/api/class-attendance/tasks/{taskId}` | 任务详情与统计 | Path：`taskId` | `TaskDetailVo` | 教师（本人任务） | 是 |
| 24 | GET | `/api/class-attendance/tasks/{taskId}/token` | 获取 / 刷新二维码令牌 | Path：`taskId` | `QrVo` | 教师（本人任务） | 是 |
| 25 | POST | `/api/class-attendance/tasks/{taskId}/close` | 结束签到 | Path：`taskId` | `null` | 教师（本人任务） | 是 |
| 26 | GET | `/api/class-attendance/sign-info` | 扫码后校验并取任务摘要 | Query：`taskId` 必填，`token` 可选 | `SignInfoVo` | 学生 | 是 |
| 27 | POST | `/api/class-attendance/sign` | 提交签到 | Body：`taskId`、`token` | `SignInfoVo` | 学生（名单内） | 是 |
| 28 | GET | `/api/class-attendance/my` | 我的课程与考勤 | 无 | `StudentHomeVo` | 学生 | 是 |
| 29 | POST | `/api/class-attendance/leave` | 提交请假 | Body：`taskId`、`reason` | `null` | 学生 | 是 |
| 30 | POST | `/api/class-attendance/makeup` | 提交补签 | Body：`taskId`、`reason` | `null` | 学生 | 是 |
| 31 | POST | `/api/class-attendance/leaves/{id}/review` | 审核请假 | Path：`id`；Body：`approved`、`remark` | `null` | 教师 | 是 |
| 32 | POST | `/api/class-attendance/makeups/{id}/review` | 审核补签 | Path：`id`；Body：`approved`、`remark` | `null` | 教师 | 是 |

## 4. 教室预约（8）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 33 | GET | `/api/room-reservations/available-rooms` | 查询可用房间 | Query：`reserveDate`、`startTime`、`endTime`、`peopleCount`、`buildingId`、`roomType`、`keyword` 均可选 | `List<RoomVo>` | 教师 | 是 |
| 34 | POST | `/api/room-reservations` | 提交教室申请 | Body：`roomId`、`reserveDate`、`startTime`、`endTime`、`peopleCount`、`purpose` | `RoomReservationVo` | 教师 | 是 |
| 35 | GET | `/api/room-reservations/my` | 我的教室申请 | Query：`status`、`date` 可选 | `List<RoomReservationVo>` | 本人 | 是 |
| 36 | POST | `/api/room-reservations/{id}/cancel` | 取消申请 | Path：`id` | `RoomReservationVo` | 本人 | 是 |
| 37 | GET | `/api/admin/room-reservations` | 全部申请 | Query：`status`、`date`、`roomId` 可选 | `List<RoomReservationVo>` | 管理员 | 是 |
| 38 | GET | `/api/admin/room-reservations/occupancy` | 房间占用视图 | Query：`date` 必填；`buildingId`、`roomId` 可选 | `RoomOccupancyVo` | 管理员 | 是 |
| 39 | GET | `/api/admin/room-reservations/{id}` | 申请详情 | Path：`id` | `RoomReservationVo` | 管理员 | 是 |
| 40 | POST | `/api/admin/room-reservations/{id}/review` | 审核申请 | Path：`id`；Body：`approved`、`rejectReason` | `RoomReservationVo` | 管理员 | 是 |

## 5. 学习活动（13）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 41 | POST | `/api/activities` | 发布活动 | Body：`title`、`activityType`、`roomId`、`startTime`、`endTime`、`capacity`、`enrollDeadline`、`joinCondition`、`description` | `ActivityVo` | 教师 | 是 |
| 42 | GET | `/api/activities/mine` | 我发布的活动 | Query：`status` 可选 | `List<ActivityVo>` | 教师 | 是 |
| 43 | GET | `/api/activities/{id}/manage` | 活动管理详情 | Path：`id` | `ActivityManageVo` | 教师（本人） | 是 |
| 44 | POST | `/api/activities/{id}/cancel` | 取消活动 | Path：`id` | `ActivityVo` | 教师（本人） | 是 |
| 45 | POST | `/api/activities/{id}/enrollments/{enrollmentId}/review` | 审核报名 | Path：`id`、`enrollmentId`；Body：`approved`、`remark` | `ActivityManageVo` | 教师（本人） | 是 |
| 46 | POST | `/api/activities/{id}/sign-task` | 创建活动签到任务 | Path：`id`；Body：`openTime`、`closeTime` | `ActivitySignTaskVo` | 教师（本人） | 是 |
| 47 | GET | `/api/activities` | 可报名活动列表 | Query：`activityType`、`keyword` 可选 | `List<ActivityVo>` | 学生 | 是 |
| 48 | GET | `/api/activities/my` | 我的报名 | 无 | `List<ActivityVo>` | 学生 | 是 |
| 49 | GET | `/api/activities/{id}` | 活动详情 | Path：`id` | `ActivityVo` | 学生 | 是 |
| 50 | POST | `/api/activities/{id}/enroll` | 报名 | Path：`id` | `ActivityVo` | 学生 | 是 |
| 51 | POST | `/api/activities/{id}/cancel-enrollment` | 取消报名 | Path：`id` | `ActivityVo` | 学生 | 是 |
| 52 | POST | `/api/activities/{id}/sign` | 活动签到 | Path：`id` | `ActivityVo` | 学生（已通过报名） | 是 |
| 53 | POST | `/api/activities/{id}/feedback` | 提交反馈 | Path：`id`；Body：`content` | `ActivityVo` | 学生 | 是 |

## 6. 设备借还（12）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 54 | GET | `/api/equipments` | 设备目录 / 台账 | Query：`category`、`status`、`keyword` 可选 | `List<EquipmentVo>` | 登录用户 | 是 |
| 55 | POST | `/api/equipments` | 新增设备 | Body：`name`、`category`、`totalQty`、`pickupLocation` | `EquipmentVo` | 管理员 | 是 |
| 56 | PUT | `/api/equipments/{id}` | 编辑设备 | Path：`id`；Body：`name`、`category`、`pickupLocation`、`status` | `EquipmentVo` | 管理员 | 是 |
| 57 | POST | `/api/equipments/{id}/stock-adjust` | 库存调整 | Path：`id`；Body：`delta` | `EquipmentVo` | 管理员 | 是 |
| 58 | POST | `/api/equipments/{equipmentId}/borrow` | 提交借用 | Path：`equipmentId`；Body：`quantity` | `EquipmentBorrowVo` | 学生 / 教师 | 是 |
| 59 | GET | `/api/equipment-borrows/my` | 我的借用 | Query：`status` 可选 | `List<EquipmentBorrowVo>` | 学生 / 教师 | 是 |
| 60 | POST | `/api/equipment-borrows/{id}/cancel` | 取消借用申请 | Path：`id` | `EquipmentBorrowVo` | 本人 | 是 |
| 61 | GET | `/api/equipment-borrows` | 全部借用记录 | Query：`status`、`keyword`、`overdueOnly` 可选 | `List<EquipmentBorrowVo>` | 管理员 | 是 |
| 62 | GET | `/api/equipment-borrows/{id}` | 借用详情 | Path：`id` | `EquipmentBorrowVo` | 本人 / 管理员 | 是 |
| 63 | POST | `/api/equipment-borrows/{id}/review` | 审核借用 | Path：`id`；Body：`approved`、`remark` | `EquipmentBorrowVo` | 管理员 | 是 |
| 64 | POST | `/api/equipment-borrows/{id}/pickup` | 领取登记 | Path：`id` | `EquipmentBorrowVo` | 管理员 | 是 |
| 65 | POST | `/api/equipment-borrows/{id}/return` | 归还验收 | Path：`id`；Body：`remark` 可选 | `EquipmentBorrowVo` | 管理员 | 是 |

## 7. 信用管理（8）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 66 | GET | `/api/credits/my/summary` | 本人信用概览 | 无 | `CreditSummaryVo` | 学生 / 教师 | 是 |
| 67 | GET | `/api/credits/my/events` | 本人信用事件 | Query：`eventType` 可选 | `List<CreditEventVo>` | 学生 / 教师 | 是 |
| 68 | GET | `/api/credits/events/{id}` | 信用事件详情 | Path：`id` | `CreditEventVo` | 本人 / 管理员 | 是 |
| 69 | POST | `/api/credits/events/{id}/appeal` | 提交申诉 | Path：`id`；Body：`reason` | `CreditAppealVo` | 本人 | 是 |
| 70 | GET | `/api/admin/credits/events` | 全部信用事件 | Query：`keyword`、`eventType`、`actionStatus`、`appealStatus`、`startDate`、`endDate` 均可选 | `List<CreditEventVo>` | 管理员 | 是 |
| 71 | POST | `/api/admin/credits/events/{id}/action` | 信用处置 | Path：`id`；Body：`restrictUntil`、`remark` | `CreditEventVo` | 管理员 | 是 |
| 72 | GET | `/api/admin/credits/appeals` | 申诉列表 | Query：`status`、`keyword` 可选 | `List<CreditAppealVo>` | 管理员 | 是 |
| 73 | POST | `/api/admin/credits/appeals/{id}/review` | 审核申诉 | Path：`id`；Body：`approved`、`remark` | `CreditAppealVo` | 管理员 | 是 |

## 8. 报修管理（9）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 74 | POST | `/api/repairs` | 提交报修 | Body：`targetType`、`targetId`、`quantity`、`description` | `RepairTicketVo` | 学生 / 教师 | 是 |
| 75 | GET | `/api/repairs/my` | 我的报修 | Query：`status`、`targetType` 可选 | `List<RepairTicketVo>` | 学生 / 教师 | 是 |
| 76 | GET | `/api/repairs/{id}` | 报修详情 | Path：`id` | `RepairTicketVo` | 本人 / 管理员 | 是 |
| 77 | GET | `/api/admin/repairs` | 全部工单 | Query：`status`、`targetType`、`keyword`、`startDate`、`endDate` 可选 | `List<RepairTicketVo>` | 管理员 | 是 |
| 78 | GET | `/api/admin/repairs/stats` | 工单状态计数 | Query 同上（不含 status） | `RepairStatsVo` | 管理员 | 是 |
| 79 | POST | `/api/admin/repairs/{id}/accept` | 受理工单 | Path：`id`；Body：`remark` 可选 | `RepairTicketVo` | 管理员 | 是 |
| 80 | POST | `/api/admin/repairs/{id}/notes` | 追加处理说明 | Path：`id`；Body：`remark` | `RepairTicketVo` | 管理员 | 是 |
| 81 | POST | `/api/admin/repairs/{id}/complete` | 完成维修 | Path：`id`；Body：`remark` 可选 | `RepairTicketVo` | 管理员 | 是 |
| 82 | POST | `/api/admin/repairs/{id}/close` | 关闭工单 | Path：`id`；Body：`remark` 可选 | `RepairTicketVo` | 管理员 | 是 |

## 9. 通知与公告（12）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 83 | GET | `/api/notifications` | 我的通知 | Query：`category`、`readFlag` 可选 | `List<NotificationVo>` | 本人 | 是 |
| 84 | GET | `/api/notifications/unread-count` | 未读数量 | 无 | `NotificationSummaryVo` | 本人 | 是 |
| 85 | GET | `/api/notifications/{id}` | 通知详情 | Path：`id` | `NotificationVo` | 本人 | 是 |
| 86 | POST | `/api/notifications/{id}/read` | 标记单条已读 | Path：`id` | `NotificationVo` | 本人 | 是 |
| 87 | POST | `/api/notifications/read-all` | 全部标记已读 | 无 | `Integer`（影响行数） | 本人 | 是 |
| 88 | GET | `/api/announcements` | 已发布公告列表 | Query：`keyword` 可选 | `List<AnnouncementVo>` | 登录用户 | 是 |
| 89 | GET | `/api/announcements/{id}` | 公告详情 | Path：`id` | `AnnouncementVo` | 登录用户 | 是 |
| 90 | GET | `/api/admin/announcements` | 全部公告 | Query：`status`、`keyword` 可选 | `List<AnnouncementVo>` | 管理员 | 是 |
| 91 | POST | `/api/admin/announcements` | 创建公告 | Body：`title`、`content`、`publishNow` | `AnnouncementVo` | 管理员 | 是 |
| 92 | PUT | `/api/admin/announcements/{id}` | 编辑公告 | Path：`id`；Body：`title`、`content` | `AnnouncementVo` | 管理员 | 是 |
| 93 | POST | `/api/admin/announcements/{id}/publish` | 发布公告 | Path：`id` | `AnnouncementVo` | 管理员 | 是 |
| 94 | POST | `/api/admin/announcements/{id}/withdraw` | 下架公告 | Path：`id` | `AnnouncementVo` | 管理员 | 是 |

## 10. 数据统计（2）

| # | 方法 | 路径 | 用途 | 参数 / 请求体 | 返回 data | 角色 | JWT |
| --- | --- | --- | --- | --- | --- | --- | --- |
| 95 | GET | `/api/admin/statistics/overview` | 综合统计总览 | Query：`startDate`、`endDate` 可选 | `StatisticsOverviewVo` | 管理员 | 是 |
| 96 | GET | `/api/admin/statistics/trends` | 近 7 天趋势 | 无 | `StatisticsTrendVo` | 管理员 | 是 |

## 11. 模块分布统计

| 模块 | 接口数 | 占比 |
| --- | --- | --- |
| 账号与公共 | 8 | 8.3% |
| 自习座位预约 | 9 | 9.4% |
| 课堂扫码签到 | 15 | 15.6% |
| 教室预约 | 8 | 8.3% |
| 学习活动 | 13 | 13.5% |
| 设备借还 | 12 | 12.5% |
| 信用管理 | 8 | 8.3% |
| 报修管理 | 9 | 9.4% |
| 通知与公告 | 12 | 12.5% |
| 数据统计 | 2 | 2.1% |
| **合计** | **96** | **100%** |

## 12. 通用约定

- 响应统一为 `{ code, message, data }`；`code=200` 表示成功。
- 分页：当前通知与公告列表未分页，直接返回全量数组。
- 时间格式：日期 `yyyy-MM-dd`，时间 `HH:mm`，日期时间 `yyyy-MM-dd HH:mm:ss`。
- 状态字段均为英文枚举，前端负责显示文案。
- 405 方法不支持由 Spring 默认处理；未知路径由全局异常处理返回 404。
