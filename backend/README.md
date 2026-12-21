# 校园学习空间服务平台 — 后端基础工程

Spring Boot 3 + MyBatis-Plus + MySQL 8.0.31 的基础骨架。当前只完成工程搭建、数据源接入和两个健康检查接口，尚未实现业务模块。

## 技术栈

| 项目 | 版本 |
| --- | --- |
| JDK | 17 |
| Spring Boot | 3.2.5 |
| MyBatis-Plus | 3.5.7（`mybatis-plus-spring-boot3-starter`） |
| MySQL | 8.0.31 |
| 构建工具 | Maven 3.10 |

## 目录结构

```
backend/
├── pom.xml
├── README.md
└── src/main/
    ├── java/com/campus/learning/space/
    │   ├── CampusLearningSpaceApplication.java   启动类
    │   ├── common/          统一返回结果 Result、返回码 ResultCode
    │   ├── config/          MyBatis-Plus 配置、开发环境跨域配置
    │   ├── controller/      REST 接口
    │   ├── dto/             请求对象（待各模块开发时补充）
    │   ├── entity/          数据库实体（待各模块开发时补充）
    │   ├── exception/       业务异常与全局异常处理
    │   ├── mapper/          MyBatis-Plus Mapper
    │   ├── service/         业务接口
    │   ├── service/impl/    业务实现
    │   └── vo/              响应对象
    └── resources/
        ├── application.yml      主配置（开发环境激活 dev）
        ├── application-dev.yml  开发环境覆盖配置
        └── logback-spring.xml   日志配置（控制台 + 滚动文件）
```

## 前置条件

1. JDK 17 已安装，`java -version` 显示 17。
2. Maven 已安装，`mvn -version` 可用。
3. MySQL 8.0.31 已启动，端口 3306。
4. 已执行项目根目录 `sql/` 下的三个脚本，数据库 `campus_learning_space` 已建好：
   ```
   01_create_database.sql → 02_create_tables.sql → 03_init_data.sql
   ```

## 配置数据库密码

密码**不写入任何文件**，只从环境变量 `DB_PASSWORD` 读取。

### 临时设置（当前 PowerShell 窗口有效）

```powershell
$env:DB_PASSWORD = "你的root密码"
```

### 永久设置（用户级，重开终端仍有效）

```powershell
[Environment]::SetEnvironmentVariable("DB_PASSWORD", "你的root密码", "User")
```

设置后需要**新开一个终端**才会生效。

## JWT 密钥（可选）

登录令牌的签名密钥从环境变量 `JWT_SECRET` 读取：

```powershell
$env:JWT_SECRET = "至少32位的随机字符串"
```

未配置时应用会在启动时生成随机密钥并打印 WARN，重启后旧令牌全部失效。生产环境必须配置固定值。

## 启动方式

### 方式一：Maven 直接运行

```powershell
cd "d:\project test\campus-learning-space\backend"
mvn spring-boot:run
```

### 方式二：打包后运行

```powershell
cd "d:\project test\campus-learning-space\backend"
mvn clean package -DskipTests
java -jar target\campus-learning-space-1.0.0-SNAPSHOT.jar
```

启动成功后控制台会打印 `Started CampusLearningSpaceApplication in x.x seconds`，服务端口 8080。

## 验证接口

### 1. 服务存活（不访问数据库）

```
GET http://127.0.0.1:8080/api/health
```

预期响应：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "status": "UP",
    "application": "campus-learning-space",
    "serverTime": "2026-11-10T20:00:00"
  },
  "timestamp": "2026-11-10T20:00:00"
}
```

### 2. 数据库连通性（真实执行查询）

```
GET http://127.0.0.1:8080/api/health/db
```

该接口执行 `SELECT DATABASE(), VERSION()`，返回当前库名和 MySQL 版本。

成功：

```json
{
  "code": 200,
  "message": "操作成功",
  "data": {
    "databaseName": "campus_learning_space",
    "version": "8.0.31",
    "status": "UP"
  }
}
```

失败（例如密码未设置）：

```json
{
  "code": 503,
  "message": "数据库连接不可用，请检查 DB_PASSWORD 环境变量与 MySQL 服务状态",
  "timestamp": "2026-11-10T20:00:00"
}
```

> 应用启动阶段不会强制建立数据库连接（`initialization-fail-timeout: -1`），因此数据库未就绪时应用仍能启动，便于先验证工程结构。

## 登录接口

```
POST http://127.0.0.1:8080/api/auth/login
Content-Type: application/json; charset=utf-8
```

请求体只有两个字段：

```json
{
  "username": "admin",
  "password": "123456"
}
```

成功响应：

```json
{
  "code": 200,
  "message": "登录成功",
  "data": {
    "token": "eyJhbGciOiJIUzI1NiJ9...",
    "tokenType": "Bearer",
    "expiresIn": 7200,
    "user": {
      "id": 1,
      "username": "admin",
      "realName": "系统管理员",
      "userNo": "ADMIN001",
      "phone": "13800000000",
      "roleCode": "ADMIN",
      "roleName": "管理员",
      "permissions": ["activity:publish", "seat:reserve"]
    }
  },
  "timestamp": "2026-11-18T13:00:00"
}
```

失败响应：

| 场景 | code | message |
| --- | --- | --- |
| 账号或密码错误 | 401 | 用户名或密码错误 |
| 账号已停用 | 403 | 账号已停用，请联系管理员 |
| 参数为空 | 400 | 账号不能为空 / 密码不能为空 |

说明：
- 账号不存在与密码错误返回同一句提示，避免通过响应差异枚举账号。
- 返回结构中没有 `passwordHash` 字段。
- 令牌校验拦截器将在下一个模块（权限拦截）中接入，当前只签发令牌。

## 统一返回结构

所有接口返回 `Result<T>`：

| 字段 | 说明 |
| --- | --- |
| code | 业务码，200 成功；400 参数错误；404 接口不存在；405 方法不支持；500 服务异常；503 数据库不可用 |
| message | 提示信息 |
| data | 业务数据，失败时省略（`default-property-inclusion: non_null`） |
| timestamp | 服务端响应时间 |

## 日志

- 控制台输出 INFO 及以上，业务包 `com.campus.learning.space` 为 DEBUG。
- 文件输出到 `logs/campus-learning-space.log`，按天和 20MB 滚动，保留 15 天。
- 可通过环境变量 `LOG_PATH` 修改日志目录。

## 跨域

`CorsConfig` 标注 `@Profile("dev")`，只在 dev 环境放开 `http://localhost:*` 和 `http://127.0.0.1:*`。生产环境需要另行配置，不会自动放开。

## 常见问题

### 1. `java -jar` 直接崩溃，退出码 -1073740791

原因是 PATH 里的 `java` 指向了 `C:\Program Files\Common Files\Oracle\Java\javapath\java.exe`（Oracle 的启动器），而不是 JDK 17。用完整路径运行：

```powershell
& "$env:JAVA_HOME\bin\java.exe" -jar target\campus-learning-space-1.0.0-SNAPSHOT.jar
```

长期修复：把 `%JAVA_HOME%\bin` 调整到 PATH 中 `C:\Program Files\Common Files\Oracle\Java\javapath` 之前。

### 2. `/api/health/db` 返回 503，日志显示 `Access denied for user 'root'@'localhost' (using password: NO)`

表示网络、驱动、库名都正确，只是没有传密码。设置 `DB_PASSWORD` 环境变量后重启应用即可。

### 3. 启动时报 `Unknown database 'campus_learning_space'`

先执行项目根目录 `sql/` 下的三个脚本建库建表。

### 4. 演示账号登录提示“用户名或密码错误”

`sql/03_init_data.sql` 早期版本的 BCrypt 散列**不对应**文档所写的明文 `123456`，该问题已在脚本中修正。

- 如果数据库是**新初始化的**，直接用修正后的 `03_init_data.sql` 即可解决。
- 如果数据库**已经执行过旧的 03 脚本**，不要再重跑整个初始化脚本，只执行 `sql/04_fix_demo_passwords.sql`。该脚本只更新 4 个演示账号的 `password_hash`，不含 DROP / TRUNCATE / DELETE，可安全重复执行。

## 当前进度

- [x] Spring Boot 工程可启动
- [x] MySQL 数据源配置（密码读环境变量）
- [x] MyBatis-Plus 配置（分页插件、自增主键策略）
- [x] `GET /api/health`
- [x] `GET /api/health/db`
- [x] `POST /api/auth/login`（账号密码登录、角色与权限返回、JWT 签发）
- [ ] 令牌校验拦截与角色鉴权
- [ ] 用户与权限管理
- [ ] 座位预约模块
- [ ] 课堂签到模块
- [ ] 教室预约模块
- [ ] 学习活动模块
- [ ] 设备借还模块
- [ ] 信用与申诉模块
- [ ] 报修模块
