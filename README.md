# 校园学习空间服务平台

面向学生、教师和管理员的校园学习空间服务系统，围绕自习座位、课堂签到、教室预约、学习活动、设备借还、信用申诉、设施报修和通知统计等业务组织前后端功能。

## 技术栈

- 前端：Vue 3、Vite 5、Vue Router、Axios
- 后端：Java 17、Spring Boot 3.2.5、MyBatis-Plus、JWT
- 数据库：MySQL（脚本目标版本为 8.0.31）
- 构建工具：Maven、npm

## 目录结构

```text
campus-learning-space/
├── frontend/          Vue 3 + Vite 前端
├── backend/           Spring Boot 后端
├── sql/               建库、建表及演示数据脚本
├── thesis-materials/  项目设计、测试与演示材料
└── *.md               需求、架构、数据库及开发文档
```

## 环境准备

- JDK 17
- Maven
- Node.js 与 npm
- MySQL 8.0.31 或兼容版本

按顺序执行 `sql/` 目录中的脚本：

1. `01_create_database.sql`
2. `02_create_tables.sql`
3. `03_init_data.sql`

`04_fix_demo_passwords.sql` 仅用于修复已经执行过旧版初始化脚本的数据库，不是新数据库的必选步骤。

数据库密码通过环境变量 `DB_PASSWORD` 提供。JWT 密钥可通过 `JWT_SECRET` 配置；真实密码和生产密钥不要写入仓库。

PowerShell 示例：

```powershell
$env:DB_PASSWORD = "你的数据库密码"
$env:JWT_SECRET = "至少32位的随机字符串"
```

## 启动后端

```powershell
cd backend
mvn spring-boot:run
```

后端默认监听 `8080` 端口，健康检查接口为 `GET /api/health`。

## 启动前端

另开一个终端：

```powershell
cd frontend
npm install
npm run dev
```

前端默认监听 `5173` 端口，并将 `/api` 请求代理到 `http://127.0.0.1:8080`。

## 演示数据说明

初始化脚本包含演示角色、账号、空间和设备数据。演示密码仅用于本地联调；部署到实际环境前应更换演示凭据，并按需调整初始化数据。

## 更多文档

- `requirements.md`：需求说明
- `architecture.md`：架构说明
- `database-design.md`：数据库设计
- `backend/README.md`：后端配置、接口与故障排查说明
- `thesis-materials/README.md`：设计、测试和演示材料索引
