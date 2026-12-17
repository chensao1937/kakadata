-- 性能优化索引脚本（适用于已执行过 kaka_data.sql 的存量库）
-- 执行方式：mysql -u root -p kaka_data < kaka-backend/src/main/resources/db/upgrade_performance.sql
-- 所有索引均按名称幂等创建，重复执行不会产生重复索引。

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order'
      AND INDEX_NAME = 'idx_order_deleted_buyer_time'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_order_deleted_buyer_time` ON `t_order` (`deleted`, `buyer_user_id`, `create_time`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order'
      AND INDEX_NAME = 'idx_order_deleted_status_time'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_order_deleted_status_time` ON `t_order` (`deleted`, `status`, `create_time`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order'
      AND INDEX_NAME = 'idx_order_status_expire'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_order_status_expire` ON `t_order` (`status`, `expire_time`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_order'
      AND INDEX_NAME = 'idx_order_paycode_status'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_order_paycode_status` ON `t_order` (`payment_code`, `status`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_product'
      AND INDEX_NAME = 'idx_product_public_list'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_product_public_list` ON `t_product` (`deleted`, `status`, `audit_status`, `sales_count`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;

SET @idx_exists = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE() AND TABLE_NAME = 't_wallet_flow'
      AND INDEX_NAME = 'idx_wallet_flow_coin'
);
SET @idx_sql = IF(@idx_exists = 0,
    'CREATE INDEX `idx_wallet_flow_coin` ON `t_wallet_flow` (`user_id`, `type`, `create_time`)',
    'SELECT 1');
PREPARE idx_stmt FROM @idx_sql; EXECUTE idx_stmt; DEALLOCATE PREPARE idx_stmt;
