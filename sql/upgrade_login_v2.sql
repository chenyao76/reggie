-- ============================================================
-- 瑞吉外卖登录功能增强升级脚本（员工端 + 客户端）
-- 适用：已经执行过旧版 db_reggie.sql 的数据库，只需执行一次
-- 内容：
--   1. employee 表增加登录失败计数与锁定截止时间字段
--   2. 初始管理员密码更新为 admin123（字母 + 数字，符合复杂性策略）
--   3. 新增测试员工 test01 / test1234（用于验证 5 次失败锁定）
-- 注意：如果重新执行了新版 db_reggie.sql，则无需再执行本脚本
-- ============================================================

USE `reggie`;
SET NAMES utf8mb4;

-- 1. 员工登录失败锁定字段
ALTER TABLE `employee`
  ADD COLUMN `failed_attempts` int NOT NULL DEFAULT 0 COMMENT '连续登录失败次数' AFTER `status`,
  ADD COLUMN `first_fail_time` datetime DEFAULT NULL COMMENT '本轮首次登录失败时间' AFTER `failed_attempts`,
  ADD COLUMN `lock_until` datetime DEFAULT NULL COMMENT '账号锁定截止时间' AFTER `first_fail_time`;

-- 2. 管理员初始密码改为 admin123，并清空历史失败记录
UPDATE `employee`
SET `password` = '0192023a7bbd73250516f069df18b500',
    `failed_attempts` = 0,
    `first_fail_time` = NULL,
    `lock_until` = NULL
WHERE `username` = 'admin';

-- 3. 测试员工账号（已存在则跳过，密码 test1234）
INSERT IGNORE INTO `employee`
(`id`, `name`, `username`, `password`, `phone`, `sex`, `id_number`, `status`, `failed_attempts`, `first_fail_time`, `lock_until`, `create_time`, `update_time`, `create_user`, `update_user`)
VALUES
(2, '测试员工', 'test01', '16d7a4fca7442dda3ad93c9a726597e4', '13800138001', '1', '110101199202022345', 1, 0, NULL, NULL, NOW(), NOW(), 1, 1);
