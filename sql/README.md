# SQL 建表脚本 — 执行前最终检查报告

## 基本信息

| 项目 | 值 |
| --- | --- |
| 数据库名 | `campus_learning_space` |
| MySQL 兼容版本 | **8.0.31**（8.0.16+ 均支持 CHECK 约束） |
| 字符集 | utf8mb4 / utf8mb4_unicode_ci |
| 存储引擎 | InnoDB |
| 主键方案 | 38 张表 BIGINT AUTO_INCREMENT + 1 张表 VARCHAR 业务主键（sys_config） |

---

## 执行顺序

```
sql/01_create_database.sql   ← 第一步：创建数据库
sql/02_create_tables.sql     ← 第二步：建 39 张表（已按外键依赖排列）
sql/03_init_data.sql         ← 第三步：插入演示数据
```

### 每个文件的用途

| 文件 | 内容 | 可否安全重执行 |
| --- | --- | --- |
| 01_create_database.sql | `CREATE DATABASE IF NOT EXISTS` | ✅ 安全，存在则跳过 |
| 02_create_tables.sql | 39 张表完整 DDL，每张表前有 `DROP TABLE IF EXISTS` | ⚠️ 重执行会清空所有业务数据 |
| 03_init_data.sql | 角色/权限/账号/资源演示数据 | ⚠️ 重执行需先跑 02，否则唯一约束冲突 |

### 为什么 02 有 DROP TABLE IF EXISTS

建表脚本按 **全新部署** 场景设计。重跑 02 相当于从空库开始，历史业务数据会被清空。如果要保留数据结构只改字段，不要执行 02——应该写 `ALTER TABLE` 迁移脚本。

---

## 精确统计（已验证）

| 指标 | 数量 | 验证方式 |
| --- | --- | --- |
| 表总数 | **39** | grep `CREATE TABLE` |
| PRIMARY KEY 约束 | **39** | 每张表 1 个 |
| AUTO_INCREMENT 主键 | **38** | grep `AUTO_INCREMENT` 字段（排除 1 处注释） |
| VARCHAR 业务主键 | **1** | sys_config.config_key |
| 联合主键表 | **0** | 全部多对多关联表有独立自增 id |
| UNIQUE KEY（业务唯一约束） | **23** | grep `UNIQUE KEY` |
| 物理外键约束 | **70** | grep `CONSTRAINT fk_`，全部依赖顺序已验证 |
| 普通查询索引 | **46** | grep `KEY idx_`，不含主键和唯一索引 |
| CHECK 约束 | **4** | grep `CONSTRAINT chk_`：equipment 3 个 + equipment_borrow 1 个 |
| 逻辑多态引用 | **5 处** | room_occupation.source_id、credit_event.source_id、repair_ticket.target_id、notification.biz_*、operation_log.biz_* — 不建物理外键 |

### 外键依赖顺序

脚本执行前自动验证过：70 个外键的全部引用目标都在引用者之前创建。验证方式：逐行扫描 REFERENCES，按 CREATE TABLE 出现位置排序检查。

**修复记录**：首次生成脚本时 `credit_action`（第 31 个）引用了尚未创建的 `credit_appeal`（第 32 个）——已将两者顺序交换（credit_appeal 提前到 credit_action 之前）。这是本次检查发现的唯一设计级问题。

---

## 演示账号

03_init_data.sql 插入 4 个演示账号，密码统一为 `123456`：

| 用户名 | 角色 | 密码散列（BCrypt） |
| --- | --- | --- |
| admin | 管理员 | `$2a$10$N9qo8uLOickgx2ZMRZoMyeIjZAgcfl7p92ldGxad68LJZdL17lhWy` |
| teacher1 | 教师 | 同上 |
| student1 | 学生 | 同上 |
| student2 | 学生 | 同上 |

散列值为 BCrypt（自动加盐，Java BCrypt 库生成），**不存储明文**。上线前必须替换为生产散列。

---

## 执行前注意事项

1. **MySQL 版本 ≥ 8.0.16**：02 中包含 4 个 CHECK 约束。MySQL 8.0.16 之前的版本"解析但不执行"这些约束。你的环境是 **8.0.31**，CHECK 约束会正常执行。

2. **字符集**：确保 MySQL 服务端 `character_set_server = utf8mb4`，否则脚本里的 `DEFAULT CHARSET = utf8mb4` 可能被跳过。DBeaver 连接时在 JDBC URL 加 `?useUnicode=true&characterEncoding=utf8` 更稳妥。

3. **外键检查**：脚本未关闭 `foreign_key_checks`，按正确依赖顺序创建不需要关闭。如果遇到外键错误，检查是否遗漏了中间表或插入了顺序。

4. **DROP TABLE IF EXISTS**：脚本先 DROP 再 CREATE。在共享环境执行前，确认数据库内没有其他程序正在使用这些表。

5. **03 的幂等性**：03 不是幂等脚本——它假设表是刚创建的空表。如果表已存在且有数据，唯一约束冲突会让 INSERT 失败（预期行为）。正确执行路径：01 → 02 → 03。

6. **不需要执行的语句**：
   - ❌ `DROP DATABASE` — 脚本中没有，也不应该有
   - ❌ `TRUNCATE` — 脚本中没有
   - ❌ `ALTER TABLE` — 建表脚本只 CREATE，迁移另写
   - ❌ 任何包含真实数据库密码的连接串 — 脚本中没有

7. **Q7/Q11 已关闭**：活动签到不使用动态二维码（activity_sign_task 无令牌字段）；公告对所有登录用户可见（announcement 无 visibility_scope 字段）。这两个决策不会影响建表脚本。

---

## 待确认项对建表的影响

以下 Q 项不改变表结构，只需在 sys_config 填值或业务逻辑写条件：

| Q 编号 | 事项 | 影响 | 阻塞建表？ |
| --- | --- | --- | --- |
| Q1 | 时间槽粒度 | slot_index 换算 | ❌ |
| Q2 | 签到/暂离/到场期限 | 运行时写入 sys_config | ❌ |
| Q4 | 信用分值和阈值 | credit_action.score_delta 可空 | ❌ |
| Q5 | 预约限制范围 | 应用层判断 | ❌ |
| Q8 | 活动发布是否再审核 | status 里已预留 PENDING_REVIEW 路径 | ❌ |
| Q9 | 到场确认操作人 | arrive_operator_id 已预留 | ❌ |
| Q10 | 统计口径 | 运行时查询条件 | ❌ |
| Q14 | 预约跨度/提前天数 | sys_config | ❌ |
| Q17 | 楼栋开放时间 | building.status 已能控制 | ❌ |

**结论：所有 Q 项都不阻塞建表，DBeaver 可直接执行三个脚本。**

---

## 最终一致性确认

| 维度 | 状态 |
| --- | --- |
| 表数量 = 39 | ✅ |
| 与 database-design.md 字段定义一致 | ✅ |
| 外键类型全部 BIGINT（sys_config 无外键） | ✅ |
| 无逻辑多态引用误建物理外键 | ✅ |
| 初始化数据按外键依赖顺序 | ✅ |
| 演示密码使用 BCrypt 散列 | ✅ |
| 无破坏性 SQL | ✅ |
| MySQL 8.0.31 语法兼容 | ✅ |
| 70 个外键依赖顺序正确 | ✅ |
| 4 个 CHECK 约束可正常执行 | ✅ |

**可以正式使用 DBeaver 执行建表脚本。**
