-- ============================================================
-- 校园学习空间服务平台 —— 创建数据库
-- 目标环境：MySQL 8.0.31
-- 字符集：utf8mb4    排序：utf8mb4_unicode_ci    引擎：InnoDB
-- ============================================================

-- 如果脚本用于全新部署，去掉上一行的 "-- " 即可执行。
-- 本脚本不包含 DROP DATABASE，避免误删已有数据。

CREATE DATABASE IF NOT EXISTS `campus_learning_space`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_unicode_ci;

USE `campus_learning_space`;
