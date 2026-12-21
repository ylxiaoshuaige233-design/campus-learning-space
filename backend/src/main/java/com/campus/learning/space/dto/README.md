# DTO 目录

放置接口的请求对象（入参），与实体类分离，避免把数据库结构直接暴露给前端。

规范：
- 类名以 `Request` 或 `DTO` 结尾，例如 `SeatReservationRequest`
- 使用 Jakarta Validation 注解做基础校验：`@NotNull`、`@NotBlank`、`@Min`、`@Future` 等
- Controller 方法参数加 `@Valid` 才会触发校验
- 不在 DTO 中放置数据库自增主键以外的敏感字段
