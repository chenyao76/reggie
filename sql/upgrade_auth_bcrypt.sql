-- ============================================================
-- 认证升级脚本：把历史 MD5 密码升级为 BCrypt 哈希
-- 适用场景：已执行过旧版 db_reggie.sql / upgrade_login_v2.sql 的数据库
-- 执行后初始账号不变：admin / admin123，test01 / test1234
-- ============================================================

USE `reggie`;

SET NAMES utf8mb4;

-- MySQL 无法在 SQL 中直接生成 BCrypt，这里写入由 BCryptPasswordEncoder(strength=10) 预生成的哈希。
UPDATE `employee`
SET `password` = '$2a$10$QLYbFUHks/5Hr1jO04sXP.GuvpIPfJ5FGCi9sRf5zmlQxZGiIdvGO',
    `failed_attempts` = 0,
    `first_fail_time` = NULL,
    `lock_until` = NULL
WHERE `username` = 'admin';

UPDATE `employee`
SET `password` = '$2a$10$/5MX5nzOE4S58./kxt9sSuvY/2G8XjA/d0R9aCxh5DD.O8BLexPZm',
    `failed_attempts` = 0,
    `first_fail_time` = NULL,
    `lock_until` = NULL
WHERE `username` = 'test01';

-- 若已有其他员工账号，请让管理员登录后通过 /admin/auth/changePassword 修改一次密码，
-- 后端会自动用 BCrypt 重新哈希；或按上述格式手工写入 BCrypt 值（60 位）。
