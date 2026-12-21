-- ============================================================
-- 校园学习空间服务平台 —— 修复演示账号密码散列
-- 目标环境：MySQL 8.0.31
-- 适用场景：数据库已执行过 03_init_data.sql，但 sys_user.password_hash
--           与文档约定的测试密码 "123456" 不匹配。
-- 特性：只 UPDATE 演示账号的 password_hash；
--       不建表、不删表、不删用户、不执行 DROP / TRUNCATE / DELETE。
-- ============================================================

USE `campus_learning_space`;

-- ------------------------------------------------------------
-- 第 1 步：执行前查看当前状态
-- 预期：能看到 4 个演示账号，password_hash 为旧的错误散列。
--       如果某个 username 不存在，下面 UPDATE 的影响行数会是 0，
--       此时请回到 03_init_data.sql 补插该账号，而不是在此新增账号。
-- ------------------------------------------------------------
SELECT `id`, `username`, `real_name`, `user_no`, `status`, `role_id`, `password_hash`
FROM `sys_user`
WHERE `username` IN ('admin', 'teacher1', 'student1', 'student2')
ORDER BY `id`;

-- ------------------------------------------------------------
-- 第 2 步：逐个账号精确更新，明文均为 123456
-- 每个散列由项目实际使用的 BCryptPasswordEncoder 生成，强度 10，自带随机盐。
-- 四个账号使用各自独立的散列，不要复用同一串。
-- ------------------------------------------------------------

-- admin / 管理员
UPDATE `sys_user`
SET `password_hash` = '$2a$10$9ZoFprd94DErk2bTmFUkA.cx6QlWHeWtU9rFz/bReJDp5C9.rExGu'
WHERE `username` = 'admin';

-- teacher1 / 教师
UPDATE `sys_user`
SET `password_hash` = '$2a$10$/1WzsmRRJGIqXp3/.fuZ1.xPBqODsacSr/EXlp8c.rWbBSy9U6dm6'
WHERE `username` = 'teacher1';

-- student1 / 学生
UPDATE `sys_user`
SET `password_hash` = '$2a$10$Ber75juA0P/Zrw8tH4oWmuLeUS/4sw55l4UUiEkScCkG3m5yns58q'
WHERE `username` = 'student1';

-- student2 / 学生
UPDATE `sys_user`
SET `password_hash` = '$2a$10$Jhkgh1LMYUaLmfYrgxWP5eLiZ083u6cu/kr62AYH7u81EmmqFz2wu'
WHERE `username` = 'student2';

-- ------------------------------------------------------------
-- 第 3 步：执行后验证
-- 预期：4 行，password_hash 均以 $2a$10$ 开头，且与第 1 步的值不同。
-- 账号数量与角色未发生变化。
-- ------------------------------------------------------------
SELECT `id`, `username`, `real_name`, `user_no`, `status`, `role_id`, `password_hash`
FROM `sys_user`
WHERE `username` IN ('admin', 'teacher1', 'student1', 'student2')
ORDER BY `id`;

-- ------------------------------------------------------------
-- 执行后的登录验证（在应用侧进行，不要在 SQL 里比对散列）
--   POST /api/auth/login
--   {"username":"admin","password":"123456"}
-- 预期 code=200，data.token 非空，data.user.roleCode=ADMIN。
-- ------------------------------------------------------------
