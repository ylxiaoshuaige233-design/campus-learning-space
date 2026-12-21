# 系统技术架构说明

> 对应图：`system-architecture.svg` / `system-architecture.png`
> 依据：`backend/pom.xml`、`backend/src/main/java`、`frontend/package.json`、`frontend/src`、`application*.yml`

## 1. 技术选型

| 层次 | 技术 | 版本/说明 |
| --- | --- | --- |
| 前端框架 | Vue 3 | `<script setup>` 组合式 API |
| 构建工具 | Vite | 5.x，构建产物 239 个模块 |
| 路由 | Vue Router | 29 条路由，含登录守卫与角色守卫 |
| 状态管理 | 无 Pinia / Vuex | 登录态保存在 `localStorage`，页面内用 `ref/computed` |
| HTTP | Axios | `request.js` 统一封装，`baseURL=/api` |
| UI | 自研 CSS | 无第三方组件库，全局变量在 `styles/main.css` |
| 后端框架 | Spring Boot | 3.2.5，Java 17 |
| ORM | MyBatis-Plus | 3.5.7，BaseMapper + XML 聚合查询 |
| 数据库 | MySQL | 8.0.31，InnoDB，utf8mb4 |
| 认证 | JWT | `Authorization: Bearer <token>` |
| 定时任务 | Spring `@Scheduled` | 5 个任务，单机调度 |

> 说明：规划阶段曾列出 Pinia，实际代码未引入。本材料以实际实现为准，不把 Pinia 画入架构图。

## 2. 分层结构

```
浏览器（PC / 手机 / 扫码 H5）
        │  HTTP + JSON
        ▼
Vue 3 单页应用
  ├─ Vue Router：29 条路由、登录守卫、角色首页分流
  ├─ 页面与组件：29 个页面、4 个布局、业务面板组件
  ├─ API 模块：12 个模块 + request.js
  └─ localStorage：token、用户摘要
        │  /api/**（除登录与健康检查）
        ▼
JwtAuthInterceptor → LoginUserContext(ThreadLocal)
        ▼
Controller（19 个）
        ▼
Service 接口 → ServiceImpl（16 个）
        ▼
Mapper（MyBatis-Plus + XML）
        ▼
MySQL 8.0.31（39 表）
```

横切能力：

- `Result<T>`：统一响应结构 `{code, message, data}`。
- `GlobalExceptionHandler`：业务异常、参数异常、非法 JSON、未知路径统一映射。
- `BusinessException` + `ResultCode`：400 / 401 / 403 / 404 / 409 业务码。
- `SystemMapper.selectNow()`：所有业务时间取数据库 `NOW()`，避免多实例时钟偏差。
- `@Scheduled`：座位超时、活动状态、设备状态、教室释放、考勤关闭。

## 3. 请求处理链路

以“学生提交座位预约”为例：

1. 页面调用 `frontend/src/api/seat.js` 的 `createSeatReservation()`。
2. `request.js` 注入 `Authorization: Bearer <token>`，向 `/api/seat-reservations` 发 POST。
3. `JwtAuthInterceptor.preHandle` 解析令牌，写入 `LoginUserContext`。
4. `SeatReservationController.create()` 用 `@Valid` 校验 `SeatReserveRequest`。
5. `SeatReservationServiceImpl.create()` 校验角色、资源开放状态、日期时段、座位与个人时段冲突。
6. 写入 `seat_reservation`、`seat_occupation`、`seat_user_slot`、`seat_reservation_log`。
7. 返回 `Result<SeatReservationVo>`。
8. 前端按 `code` 判断成功或提示，成功后刷新“我的预约”。

## 4. 身份认证与权限

### 4.1 登录

- 接口：`POST /api/auth/login`，请求体 `{username, password}`。
- 密码以 BCrypt 散列存储，登录时 `BCryptPasswordEncoder.matches()` 校验。
- 校验 `sys_user.status = ENABLED`，否则返回 403。
- 签发 JWT，载荷包含用户 ID 与角色；前端保存 token 与用户摘要。

### 4.2 请求鉴权

- 拦截范围：`/api/**`。
- 放行：`/api/auth/login`、`/api/health*`。
- 解析失败、过期、缺失：返回真实 HTTP 401。
- 解析成功：`LoginUserContext` 保存 `userId`、`roleCode`，请求结束清理，避免线程复用串号。

### 4.3 角色与数据归属

- 角色在 Service 内校验：`requireAdmin / requireTeacher / requireStudent / requireOwner`。
- 数据归属按当前登录用户过滤：座位、教室申请、设备借用、报修、信用、通知。
- 他人资源统一按 404 处理，避免通过状态码探测资源是否存在。
- `sys_permission` 与 `sys_role_permission` 已建表并初始化，但当前鉴权使用硬编码角色码，未读取权限点表。

### 4.4 异常语义

| 场景 | HTTP | body.code |
| --- | --- | --- |
| 业务参数不合法 | 200 | 400 |
| 缺少必填查询参数 / 参数类型错误 / 非法 JSON | 400 | 400 |
| 未登录、令牌无效 | 401 | 401 |
| 角色不足 | 200 | 403 |
| 资源不存在或无权查看 | 200 | 404 |
| 状态冲突、重复操作、并发冲突 | 200 | 409 |
| 未知 API 路径 | 404 | 404 |
| 方法不支持 | 405 | — |

> 答辩演示时建议统一表述为“业务码”，避免与真实 HTTP 状态码混淆。

## 5. 部署与运行配置

| 项目 | 当前实现 |
| --- | --- |
| 后端端口 | 8080 |
| 前端开发端口 | 5173（Vite） |
| 跨域 | 仅开发环境放开本地地址 |
| 数据库连接 | `jdbc:mysql://localhost:3306/campus_learning_space` |
| 数据库密码 | 环境变量 `DB_PASSWORD` |
| JWT 密钥 | `JWT_SECRET`；`application-dev.yml` 提供固定开发密钥 |
| Profile | 仅 `dev`，无 `application-prod.yml` |
| 文件上传 | 未实现（`repair_attachment` 未使用） |
| 缓存 / 消息队列 | 未引入 |

## 6. 关键设计取舍

1. **前后端分离**：前端只通过 `/api` 访问，不在页面拼接接口地址。
2. **身份不信任前端**：所有接口从 JWT 取用户身份，不接受前端传 `userId` 作为身份。
3. **数据库约束兜底**：时段占用、报名、签到、信用事件来源均有唯一约束，避免并发写出重复数据。
4. **定时任务条件更新**：每条记录独立事务，更新条件包含状态、版本号与时间，重复扫描不会重复处理。
5. **统计不建汇总表**：直接从业务表聚合，保证演示数据与统计一致。
