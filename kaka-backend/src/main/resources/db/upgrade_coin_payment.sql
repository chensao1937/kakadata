-- 卡币支付增强升级脚本（适用于已执行过 kaka_data.sql 的存量库）
-- 执行方式：mysql -u root -p kaka_data < kaka-backend/src/main/resources/db/upgrade_coin_payment.sql

SET @coin_column_exists = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_wallet_account'
      AND COLUMN_NAME = 'coin_amount'
);
SET @coin_alter_sql = IF(
    @coin_column_exists = 0,
    'ALTER TABLE `t_wallet_account` ADD COLUMN `coin_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT ''卡币余额（1 卡币对标 1 积分）'' AFTER `total_amount`',
    'SELECT 1'
);
PREPARE coin_stmt FROM @coin_alter_sql;
EXECUTE coin_stmt;
DEALLOCATE PREPARE coin_stmt;

CREATE TABLE IF NOT EXISTS `t_coin_redeem_code` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT,
    `code`         VARCHAR(64)   NOT NULL COMMENT '兑换码',
    `coin_amount`  DECIMAL(12,2) NOT NULL COMMENT '可兑换卡币数量',
    `total_count`  INT           NOT NULL DEFAULT 1 COMMENT '可兑换次数',
    `used_count`   INT           NOT NULL DEFAULT 0 COMMENT '已兑换次数',
    `status`       VARCHAR(16)   NOT NULL DEFAULT 'ENABLE' COMMENT 'ENABLE/DISABLE',
    `expire_time`  DATETIME      DEFAULT NULL COMMENT '过期时间，为空表示长期有效',
    `remark`       VARCHAR(255)  DEFAULT NULL,
    `create_time`  DATETIME      DEFAULT NULL,
    `update_time`  DATETIME      DEFAULT NULL,
    `deleted`      TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_coin_redeem_code` (`code`),
    KEY `idx_coin_redeem_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '卡币兑换码表';

-- 新增配置键后整包 JSON 可能超过 VARCHAR(500)，扩容为 TEXT。
ALTER TABLE `t_sys_config` MODIFY COLUMN `config_value` TEXT DEFAULT NULL COMMENT '整包配置 JSON，需容纳新增卡币等配置项';

-- 卡币产品：兑换码按产品批量生成，供链动小铺等外部渠道上货。
CREATE TABLE IF NOT EXISTS `t_coin_product` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT,
    `name`         VARCHAR(128)  NOT NULL COMMENT '产品名称',
    `cover`        VARCHAR(500)  DEFAULT NULL COMMENT '封面图地址',
    `price`        DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '外部售价',
    `coin_amount`  DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '每张兑换码可兑换卡币数',
    `remark`       VARCHAR(500)  DEFAULT NULL COMMENT '备注',
    `status`       VARCHAR(16)   NOT NULL DEFAULT 'ENABLE' COMMENT 'ENABLE/DISABLE',
    `create_time`  DATETIME      DEFAULT NULL,
    `update_time`  DATETIME      DEFAULT NULL,
    `deleted`      TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_coin_product_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '卡币产品表';

SET @code_product_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_coin_redeem_code'
      AND COLUMN_NAME = 'product_id'
);
SET @code_product_sql = IF(
    @code_product_col = 0,
    'ALTER TABLE `t_coin_redeem_code` ADD COLUMN `product_id` BIGINT DEFAULT NULL COMMENT ''关联卡币产品 ID'' AFTER `id`',
    'SELECT 1'
);
PREPARE code_product_stmt FROM @code_product_sql;
EXECUTE code_product_stmt;
DEALLOCATE PREPARE code_product_stmt;

SET @code_name_col = (
    SELECT COUNT(*) FROM information_schema.COLUMNS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_coin_redeem_code'
      AND COLUMN_NAME = 'product_name'
);
SET @code_name_sql = IF(
    @code_name_col = 0,
    'ALTER TABLE `t_coin_redeem_code` ADD COLUMN `product_name` VARCHAR(128) DEFAULT NULL COMMENT ''卡币产品名称快照'' AFTER `product_id`',
    'SELECT 1'
);
PREPARE code_name_stmt FROM @code_name_sql;
EXECUTE code_name_stmt;
DEALLOCATE PREPARE code_name_stmt;

SET @code_product_idx = (
    SELECT COUNT(*) FROM information_schema.STATISTICS
    WHERE TABLE_SCHEMA = DATABASE()
      AND TABLE_NAME = 't_coin_redeem_code'
      AND INDEX_NAME = 'idx_coin_redeem_product'
);
SET @code_product_idx_sql = IF(
    @code_product_idx = 0,
    'ALTER TABLE `t_coin_redeem_code` ADD KEY `idx_coin_redeem_product` (`product_id`)',
    'SELECT 1'
);
PREPARE code_product_idx_stmt FROM @code_product_idx_sql;
EXECUTE code_product_idx_stmt;
DEALLOCATE PREPARE code_product_idx_stmt;
