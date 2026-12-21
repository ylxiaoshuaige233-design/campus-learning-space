# 实体类目录

放置与数据库表一一对应的 MyBatis-Plus 实体类。

已建表 39 张，但按开发计划分模块推进，暂不一次性生成全部实体类。
后续每个模块开发时再建对应实体，例如：

- `SysUser` 对应 sys_user
- `Seat` 对应 seat
- `SeatReservation` 对应 seat_reservation

规范：
- 类名与表名驼峰对应，使用 `@TableName("表名")`
- 主键字段使用 `@TableId(type = IdType.AUTO)`，Java 类型为 `Long`
- 外键字段同样为 `Long`，与数据库 BIGINT 保持一致
- 时间字段使用 `LocalDateTime` / `LocalDate` / `LocalTime`
