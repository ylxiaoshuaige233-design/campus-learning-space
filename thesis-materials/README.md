# 毕业设计材料索引

本目录材料全部依据当前真实代码、真实数据库与既有测试记录生成。生成过程未修改任何业务代码，未执行 DDL/DML，未清理业务数据。

## 1. 材料清单

| 目录 | 内容 | 主要文件 |
| --- | --- | --- |
| `architecture/` | 系统技术架构 | `system-architecture.svg/png`、`architecture.md` |
| `function-structure/` | 功能结构与角色矩阵 | `function-structure.svg/png`、`function-structure.md` |
| `database/` | ER 图与 39 表结构 | `er-overview`、`er-seat`、`er-attendance`、`er-room`、`er-activity`、`er-equipment`、`er-credit`、`er-repair`、`er-notice`（各含 SVG/PNG）、`er.md`、`table-catalog.md` |
| `business-flows/` | 六张核心业务流程图 | `flow-1-auth` ~ `flow-6-equipment`（各含 SVG/PNG）、`flows.md` |
| `api/` | 统一接口清单 | `api-catalog.md` |
| `testing/` | 测试报告 | `test-report.md` |
| `screenshots/` | 页面截图归档 | `admin/`、`teacher/`、`student/`、`common/`、`index.md` |

共 17 张图，每张同时提供可编辑 `.svg` 与论文用 2 倍分辨率 `.png`。

## 2. 图形与论文章节对应建议

| 论文章节 | 使用材料 |
| --- | --- |
| 系统总体设计 | `architecture/system-architecture.png` |
| 功能模块设计 | `function-structure/function-structure.png`、`function-structure.md` |
| 数据库设计 | `database/er-overview.png` + 对应分域 ER 图 + `table-catalog.md` |
| 核心业务实现 | 六张流程图 + `flows.md` 状态机表 |
| 系统实现（接口） | `api/api-catalog.md` |
| 系统测试 | `testing/test-report.md` + 截图 |
| 系统展示 | `screenshots/` |

## 3. 真实规模核对

| 指标 | 实测值 | 核对方式 |
| --- | --- | --- |
| 数据库表 | 39 | `information_schema.tables` |
| 字段 | 294 | `information_schema.columns` |
| 物理外键 | 70 | `information_schema.key_column_usage` |
| 唯一约束 | 23 组 | `information_schema.statistics` |
| Controller | 19 | 源码文件清单 |
| 接口方法 | 96 | 逐个 Controller 方法统计 |
| 前端路由 | 29 | `frontend/src/router/index.js` |
| 后端 Java 文件 | 216 | 源码统计 |
| 实体类 | 36 | `entity` 目录 |

> 早期验收报告写“约 96 个接口”，本次按方法逐个核对为 **96 个**，与清单一致。

## 4. 39 张表核查结论

- 36 张表有实体类并被业务读写。
- 3 张表未参与当前业务：
  - `sys_permission`、`sys_role_permission`：权限点已预置，鉴权仍使用硬编码角色码。
  - `repair_attachment`：报修图片上传未实现。
- 全部表的字段、主键、外键、唯一约束、索引与默认值见 [table-catalog.md](database/table-catalog.md)。

## 5. API 模块分布

| 模块 | 接口数 |
| --- | --- |
| 账号与公共 | 8 |
| 自习座位预约 | 9 |
| 课堂扫码签到 | 15 |
| 教室预约 | 8 |
| 学习活动 | 13 |
| 设备借还 | 12 |
| 信用管理 | 8 |
| 报修管理 | 9 |
| 通知与公告 | 12 |
| 数据统计 | 2 |
| **合计** | **96** |

## 6. 测试记录覆盖范围

已执行并通过：`mvn clean test`（6/6）、`mvn clean package`、`npm run build`（239 模块）、接口回归 77/77、浏览器巡检 93/93、通知链路 32/32、设备逾期专项 23/23、并发与权限用例、数据库结构与基线核查。

未覆盖：压力测试、Firefox/Safari 全量兼容、真机测试、生产部署验证。

## 7. 需人工确认的事项

| 编号 | 事项 | 说明 | 建议 |
| --- | --- | --- | --- |
| C1 | 前端未使用 Pinia | 任务说明中列出 Pinia，但实际代码无 Pinia/Vuex，登录态用 `localStorage` + 组件状态 | 论文按实际写“localStorage + 组合式 API”，或答辩时说明未引入全局状态库 |
| C2 | 统计“8 类”口径 | 实际统计页为“用户 + 7 类业务”（座位、课堂、教室、活动、设备、信用、报修）+ 趋势，并非 8 类业务 | 确认“8 类”是否把用户数计入；若否，需补第 8 类或调整表述 |
| C3 | 3 张未使用表 | 权限点两张表、报修附件表已建未用 | 论文中明确说明为预留结构，避免被追问“39 张是否都用上” |
| C4 | 登录历史记录 | 未实现登录日志表，`operation_log` 只记关键业务操作 | 论文不要写“登录审计” |
| C5 | 测试可复现性 | 测试脚本仍在系统临时目录，未纳入仓库 | 答辩前复制到 `scripts/` 并保留执行日志 |
| C6 | 移动端截图 | 只有 9 张移动端截图，未覆盖全部模块 | 若答辩要求每模块移动端，需要补拍 |
| C7 | 业务错误 HTTP 状态 | 多数业务错误为 HTTP 200 + body.code | 统一口径为“业务码”，避免与真实 HTTP 状态混淆 |
| C8 | 生产配置 | 仅有 dev profile，JWT 开发密钥已提交 | 论文写“开发环境配置”，不要声称已具备生产部署方案 |

## 8. 复现图形的方法

1. 直接使用 `.svg` 在浏览器打开即可查看与编辑（任意文本编辑器可改文字与坐标）。
2. 若需重新导出 PNG：使用 Edge 无头模式以 2 倍缩放截取 SVG 画布，或导入 Visio / draw.io / Illustrator 后导出。
3. 图中所有数量与状态均可在源码或数据库中找到对应，不依赖生成脚本。

## 9. 生成约束声明

- 未修改 `backend/`、`frontend/`、`sql/` 下任何文件。
- 未执行建表、删表、清库或业务数据变更。
- 未处理 P3 优化项。
- 图中未出现规划中但未实现的功能（Excel 导出、群发通知、WebSocket、第三方图表库、文件上传等）。
