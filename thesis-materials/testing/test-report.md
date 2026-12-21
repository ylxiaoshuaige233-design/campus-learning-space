# 测试报告

> 本报告整合项目验收阶段真实执行过的测试记录，不新增未执行结论。
> 执行环境：Windows、Java 17、Maven、Node.js + Vite 5、MySQL 8.0.31、Microsoft Edge。
> 材料整理阶段未修改业务代码，未重新执行下列命令；结果引用自验收阶段原始输出。

## 1. 构建与单元测试

| 项目 | 命令 | 结果 |
| --- | --- | --- |
| 后端单元测试 | `mvn clean test` | BUILD SUCCESS，Tests run: 6，Failures: 0，Errors: 0 |
| 后端打包 | `mvn clean package` | BUILD SUCCESS，jar 29,553,997 字节 |
| 前端构建 | `npm run build` | 成功，239 modules transformed，dist 74 个文件约 549 KB |
| 服务启动 | `java -jar` + `GET /api/health/db` | HTTP 200，MySQL 8.0.31，库名正确 |

## 2. 接口回归

| 项目 | 脚本 | 结果 |
| --- | --- | --- |
| 全接口回归 | `final-acceptance-api.js` | 77 / 77 通过 |
| 通知与统计接口 | `notice-stat-api-test.js` | 全部通过 |
| 通知业务链路 | `final-notification-flow.js` | 32 / 32 通过 |
| 设备逾期信用事件 | `equipment-overdue-credit-test.js` | 23 / 23 通过 |
| 设备借还回归 | `equipment-regression-api.js` | 通过 |
| 报修接口 | `repair-api-test.js` | 通过 |
| 信用接口 | `credit-api-test.js` | 通过 |

覆盖的断言类型：

- 正常流程：登录、预约、签到、审核、领取、归还、发布、报名、反馈、报修、公告、统计。
- 异常分支：缺参、类型错误、非法 JSON、未知路径、方法不支持。
- 权限分支：未登录 401、角色不足 403、越权数据 404、状态冲突 409。
- 幂等：通知重复已读、公告重复发布 / 下架、逾期事件重复扫描。

## 3. 权限与安全测试

| 场景 | 预期 | 实测 |
| --- | --- | --- |
| 无令牌访问 `/api/seat-reservations` | HTTP 401 | 通过 |
| 伪造 / 过期令牌 | HTTP 401 | 通过 |
| 学生访问 `/api/admin/statistics/*` | 业务码 403 | 通过 |
| 教师访问 `/api/equipment-borrows`（管理员总表） | 业务码 403 | 通过 |
| 学生查看他人通知 | 业务码 404 | 通过 |
| 学生查看他人座位预约 | 业务码 404 | 通过 |
| 教师审核非本人课程请假 | 业务码 403 | 通过 |
| 未登录访问登录页以外路由 | 前端跳转登录并记录 redirect | 通过 |
| 已登录访问 `/login` | 回角色首页 | 通过 |

## 4. 并发与重复操作

| 场景 | 预期 | 实测 |
| --- | --- | --- |
| 同座同时段两人预约 | 1 成功、1 返回 409 | 通过 |
| 同一用户同时段两笔预约 | 1 成功、1 返回 409 | 通过 |
| 公告并发发布 | 1 成功、1 返回 409 | 通过 |
| 公告并发下架 | 1 成功、1 返回 409 | 通过 |
| 通知全部已读重复调用 | 幂等成功 | 通过 |
| 设备逾期并发扫描 | 只产生 1 条 `EQUIPMENT_OVERDUE` | 通过 |
| 设备逾期重复扫描 | 不新增事件 | 通过 |

## 5. 浏览器与三端验收

| 项目 | 脚本 | 结果 |
| --- | --- | --- |
| 三角色 PC 与手机端巡检 | `final-acceptance-browser.js` | 93 / 93 通过 |
| 通知与统计页面 | `notice-stat-browser.js`、`notice-stat-browser-extra.js` | 通过 |
| 设备页面 | `equipment-browser.js` | 通过 |
| 信用页面 | `credit-browser.js` | 通过 |
| 报修页面 | `repair-browser.js` | 通过 |
| 移动端布局 | 390×844 视口 | 关键页面无横向溢出 |

验收范围：登录 / 退出 / 刷新登录态、三端首页、八大模块主要页面、角色拦截、空状态、操作反馈、手机端布局。

## 6. 数据库核查

| 项目 | 结果 |
| --- | --- |
| 表数量 | 39 |
| 字段数量 | 294 |
| 物理外键 | 70 |
| 唯一约束 | 23 组 |
| 存储引擎 / 字符集 | 全部 InnoDB / utf8mb4 |
| 演示账号 | admin、teacher1、student1、student2，密码 `123456`，BCrypt 存储 |
| 业务表残留 | 座位、课堂、教室、活动、设备、信用、报修、通知、公告、日志均为 0 行 |
| 设备库存基线 | 台灯 20、插线板 15、白板笔 30，四类数量之和等于总数 |

> `information_schema.table_rows` 对 InnoDB 是估算值，个别小表可能显示与实际不一致；验收以 `COUNT(*)` 精确结果为准。

## 7. 专项：设备逾期写入信用事件

修复后验证项（23 项全部通过）：

1. 正常逾期产生 `EQUIPMENT_OVERDUE`。
2. 未逾期不产生事件。
3. `overdue_flag` 已为 1 时不重复产生。
4. 定时任务重复扫描不产生重复事件。
5. 并发扫描同一借用记录只产生一条事件。
6. `credit_event.user_id`、`event_type`、`source_type`、`source_id`、`occur_time` 正确。
7. `credit_action` 不产生记录。
8. 信用管理页面能展示设备逾期事件。
9. 设备库存与原借还记录不受影响。
10. 测试后按明确 ID 清理，恢复数据库基线。

## 8. 未覆盖或需人工确认

| 项目 | 说明 |
| --- | --- |
| 压力测试 | 仅做并发请求验证，未做长时间高并发压测 |
| 浏览器兼容 | 以 Edge 为主，未做 Firefox / Safari 全量回归 |
| 移动端真机 | 使用浏览器视口模拟，未做真机测试 |
| 文件上传 | 未实现，无对应测试 |
| 生产配置 | 无 `application-prod.yml`，未做生产部署验证 |
| 无障碍与国际化 | 未纳入本轮范围 |

## 9. 证据位置

- 原始截图：`thesis-materials/screenshots/`（35 张，按角色归档）。
- 原始截图来源：`.screenshots/acceptance/`。
- 测试脚本：`C:\Users\lenovo\AppData\Local\Temp\room-res-test`（临时目录，未纳入仓库）。
- 验收报告：`.trae/specs/final-acceptance/acceptance-report.md`。
- 通知与统计清单：`.trae/specs/notification-statistics-v1/checklist.md`。

> 答辩前如需可复现证据，建议把上述脚本复制到项目 `scripts/` 目录，并保留每次执行的日志文件。
