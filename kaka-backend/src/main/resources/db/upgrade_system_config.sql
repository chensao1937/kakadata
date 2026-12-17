-- 系统配置宽表迁移脚本（适用于已执行过 kaka_data.sql 的存量库）
-- 执行方式：mysql -u <user> -p kaka_data < kaka-backend/src/main/resources/db/upgrade_system_config.sql
-- 幂等：表已存在时只补充缺失数据，不覆盖宽表中已有的值。

CREATE TABLE IF NOT EXISTS `t_system_config` (
    `id`                      BIGINT       NOT NULL AUTO_INCREMENT,
    `system_name`             VARCHAR(128) NOT NULL DEFAULT 'KakaData 发卡平台' COMMENT '系统名称',
    `site_name`               VARCHAR(128) DEFAULT '' COMMENT '网站名称',
    `logo`                    VARCHAR(512) DEFAULT '' COMMENT '应用 Logo',
    `site_logo`               VARCHAR(512) DEFAULT '' COMMENT '网站 Logo',
    `theme_style`             VARCHAR(16)  NOT NULL DEFAULT 'light' COMMENT 'light / dark',
    `primary_color`           VARCHAR(16)  NOT NULL DEFAULT '#4f46e5' COMMENT '主题色',
    `online_payment_enabled`  TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '在线支付开关',
    `fund_pool_enabled`       TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '资金池开关',
    `coin_pay_enabled`        TINYINT(1)   NOT NULL DEFAULT 0 COMMENT '卡币支付开关',
    `coin_purchase_url`       VARCHAR(512) DEFAULT '' COMMENT '卡币购买链接',
    `allow_shop_application`  TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '允许开店开关',
    `service_phone`           VARCHAR(64)  DEFAULT '' COMMENT '客服电话',
    `complaint_phone`         VARCHAR(64)  DEFAULT '' COMMENT '投诉电话',
    `service_email`           VARCHAR(128) DEFAULT '' COMMENT '客服邮箱',
    `icp_no`                  VARCHAR(128) DEFAULT '' COMMENT 'ICP 备案号',
    `police_no`               VARCHAR(128) DEFAULT '' COMMENT '公安备案号',
    `wechat_qr`               VARCHAR(512) DEFAULT '' COMMENT '微信公众号二维码',
    `mini_program_qr`         VARCHAR(512) DEFAULT '' COMMENT '小程序二维码',
    `create_time`             DATETIME     DEFAULT NULL,
    `update_time`             DATETIME     DEFAULT NULL,
    `deleted`                 TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统配置宽表（表单项逐字段存储）';

-- 从旧版整包 JSON（t_sys_config.config_key='system'）迁移到宽表；仅当宽表尚无有效行时执行。
INSERT INTO `t_system_config` (
    `system_name`, `site_name`, `logo`, `site_logo`, `theme_style`, `primary_color`,
    `online_payment_enabled`, `fund_pool_enabled`, `coin_pay_enabled`, `coin_purchase_url`,
    `allow_shop_application`, `service_phone`, `complaint_phone`, `service_email`,
    `icp_no`, `police_no`, `wechat_qr`, `mini_program_qr`,
    `create_time`, `update_time`, `deleted`
)
SELECT
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.systemName')), 'KakaData 发卡平台'),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.siteName')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.logo')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.siteLogo')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.themeStyle')), 'light'),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.primaryColor')), '#4f46e5'),
    COALESCE(CAST(JSON_EXTRACT(config_value, '$.onlinePaymentEnabled') AS UNSIGNED), 1),
    COALESCE(CAST(JSON_EXTRACT(config_value, '$.fundPoolEnabled') AS UNSIGNED), 1),
    COALESCE(CAST(JSON_EXTRACT(config_value, '$.coinPayEnabled') AS UNSIGNED), 0),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.coinPurchaseUrl')), ''),
    COALESCE(CAST(JSON_EXTRACT(config_value, '$.allowShopApplication') AS UNSIGNED), 1),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.servicePhone')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.complaintPhone')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.serviceEmail')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.icpNo')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.policeNo')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.wechatQr')), ''),
    COALESCE(JSON_UNQUOTE(JSON_EXTRACT(config_value, '$.miniProgramQr')), ''),
    NOW(), NOW(), 0
FROM `t_sys_config`
WHERE config_key = 'system' AND deleted = 0
  AND config_value IS NOT NULL
  AND NOT EXISTS (SELECT 1 FROM (SELECT * FROM `t_system_config` WHERE deleted = 0) AS existing);
