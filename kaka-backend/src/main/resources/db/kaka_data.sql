-- =====================================================================
-- 发卡网（KakaData）MySQL 8 建表脚本 + 初始字典数据
-- 数据库：kaka_data    字符集：utf8mb4    引擎：InnoDB
-- 说明：管理员账号由后端启动初始化器（DataInitializer）自动创建，
--       默认账号 admin / admin123，首次登录后请立即修改密码。
-- =====================================================================

CREATE DATABASE IF NOT EXISTS `kaka_data`
    DEFAULT CHARACTER SET utf8mb4
    DEFAULT COLLATE utf8mb4_general_ci;

USE `kaka_data`;

-- ---------------------------------------------------------------------
-- 用户表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_user`;
CREATE TABLE `t_user` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `account`       VARCHAR(64)  NOT NULL COMMENT '登录账号',
    `password_hash` VARCHAR(128) NOT NULL COMMENT 'BCrypt 密码哈希',
    `nickname`      VARCHAR(64)  DEFAULT NULL COMMENT '昵称',
    `phone`         VARCHAR(32)  DEFAULT NULL COMMENT '手机号',
    `email`         VARCHAR(128) DEFAULT NULL COMMENT '邮箱',
    `role`          VARCHAR(16)  NOT NULL DEFAULT 'BUYER' COMMENT 'ADMIN / MERCHANT / BUYER',
    `real_name`     VARCHAR(64)  DEFAULT NULL COMMENT '实名主体名称',
    `id_card`       VARCHAR(255) DEFAULT NULL COMMENT '身份证号（加密存储）',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'ENABLE' COMMENT 'ENABLE / DISABLE',
    `token_version` INT          NOT NULL DEFAULT 0 COMMENT '令牌版本，修改密码或登出后递增',
    `merchant_id`   BIGINT       DEFAULT NULL COMMENT '关联商户 ID',
    `bind_guest_id` BIGINT       DEFAULT NULL COMMENT '绑定访客订单标识',
    `create_time`   DATETIME     DEFAULT NULL,
    `update_time`   DATETIME     DEFAULT NULL,
    `deleted`       TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_user_account` (`account`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '用户表';

-- ---------------------------------------------------------------------
-- 告知同意记录表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_consent`;
CREATE TABLE `t_consent` (
    `id`             BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`        BIGINT       DEFAULT NULL COMMENT '已登录用户 ID',
    `identifier`     VARCHAR(128) DEFAULT NULL COMMENT '未登录用户的邮箱/手机号标识',
    `policy_version` VARCHAR(64)  NOT NULL COMMENT '隐私政策版本',
    `scene`          VARCHAR(32)  NOT NULL COMMENT 'REGISTER/REALNAME/PII_EXPORT/PURCHASE 等',
    `agreed`         TINYINT(1)   NOT NULL DEFAULT 1 COMMENT '是否同意',
    `consent_time`   DATETIME     DEFAULT NULL COMMENT '同意时间',
    `create_time`    DATETIME     DEFAULT NULL,
    `update_time`    DATETIME     DEFAULT NULL,
    `deleted`        TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_consent_user` (`user_id`),
    KEY `idx_consent_identifier` (`identifier`),
    KEY `idx_consent_scene` (`scene`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '隐私政策与敏感信息同意记录';

-- ---------------------------------------------------------------------
-- 开铺申请表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_shop_application`;
CREATE TABLE `t_shop_application` (
    `id`            BIGINT       NOT NULL AUTO_INCREMENT COMMENT '主键',
    `user_id`       BIGINT       NOT NULL COMMENT '申请用户 ID',
    `shop_name`     VARCHAR(100) NOT NULL COMMENT '店铺名称',
    `contact_name`  VARCHAR(64)  DEFAULT NULL COMMENT '联系人',
    `contact_phone` VARCHAR(32)  DEFAULT NULL COMMENT '联系电话',
    `business_scope` VARCHAR(255) DEFAULT NULL COMMENT '经营范围',
    `real_name`      VARCHAR(255) DEFAULT NULL COMMENT '真实姓名（加密存储）',
    `id_card`        VARCHAR(255) DEFAULT NULL COMMENT '身份证号（加密存储）',
    `remark`        TEXT         DEFAULT NULL COMMENT '补充说明',
    `wechat_qr`     VARCHAR(255) DEFAULT NULL COMMENT '微信收款码访问路径',
    `alipay_qr`     VARCHAR(255) DEFAULT NULL COMMENT '支付宝收款码访问路径',
    `status`        VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED / CLOSED',
    `reject_reason` VARCHAR(500) DEFAULT NULL COMMENT '拒绝原因',
    `audit_time`    DATETIME     DEFAULT NULL COMMENT '审核时间',
    `create_time`   DATETIME     DEFAULT NULL,
    `update_time`   DATETIME     DEFAULT NULL,
    `deleted`       TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_shop_application_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '开铺申请表';

-- ---------------------------------------------------------------------
-- 商品分类表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_category`;
CREATE TABLE `t_category` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `name`       VARCHAR(64) NOT NULL COMMENT '分类名称',
    `parent_id`  BIGINT      DEFAULT NULL COMMENT '父分类 ID',
    `sort`       INT         DEFAULT 0 COMMENT '排序',
    `status`     VARCHAR(16) NOT NULL DEFAULT 'ENABLE' COMMENT 'ENABLE / DISABLE',
    `create_time` DATETIME   DEFAULT NULL,
    `update_time` DATETIME   DEFAULT NULL,
    `deleted`    TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商品分类表';

-- ---------------------------------------------------------------------
-- 商品表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_product`;
CREATE TABLE `t_product` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT,
    `category_id`  BIGINT        NOT NULL COMMENT '分类 ID',
    `merchant_id`  BIGINT        DEFAULT NULL COMMENT '商户 ID',
    `group_name`   VARCHAR(64)   DEFAULT NULL COMMENT '商品分组',
    `name`         VARCHAR(128)  NOT NULL COMMENT '商品名称',
    `description`  TEXT          COMMENT '商品描述',
    `price`        DECIMAL(10,2) NOT NULL COMMENT '售价',
    `face_value`   DECIMAL(10,2) DEFAULT NULL COMMENT '面值',
    `stock`        INT           NOT NULL DEFAULT 0 COMMENT '冗余库存',
    `deliver_type` VARCHAR(16)   NOT NULL DEFAULT 'AUTO' COMMENT 'AUTO 自动 / MANUAL 人工',
    `status`       VARCHAR(16)   NOT NULL DEFAULT 'OFF_SHELF' COMMENT 'ON_SHELF / OFF_SHELF',
    `audit_status` VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING / APPROVED / REJECTED',
    `image_url`    VARCHAR(255)  DEFAULT NULL COMMENT '封面图相对路径',
    `external_link` VARCHAR(512)  DEFAULT NULL COMMENT '外部购买链接',
    `package_url`  VARCHAR(512)  DEFAULT NULL COMMENT '数字产品/应用软件压缩包私有地址',
    `sales_count`  INT           NOT NULL DEFAULT 0 COMMENT '销量',
    `create_time`  DATETIME      DEFAULT NULL,
    `update_time`  DATETIME      DEFAULT NULL,
    `deleted`      TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_product_category` (`category_id`),
    KEY `idx_product_merchant` (`merchant_id`),
    KEY `idx_product_public_list` (`deleted`, `status`, `audit_status`, `sales_count`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '商品表';

-- ---------------------------------------------------------------------
-- 卡密批次表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_card_batch`;
CREATE TABLE `t_card_batch` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `product_id`    BIGINT      NOT NULL,
    `merchant_id`   BIGINT      DEFAULT NULL,
    `batch_no`      VARCHAR(32) NOT NULL COMMENT '批次号',
    `import_user_id` BIGINT     DEFAULT NULL COMMENT '导入人',
    `card_count`    INT         NOT NULL DEFAULT 0 COMMENT '卡密数量',
    `remark`        VARCHAR(255) DEFAULT NULL,
    `create_time`   DATETIME    DEFAULT NULL,
    `update_time`   DATETIME    DEFAULT NULL,
    `deleted`       TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_batch_product` (`product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '卡密批次表';

-- ---------------------------------------------------------------------
-- 卡密表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_card_secret`;
CREATE TABLE `t_card_secret` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `batch_id`    BIGINT      NOT NULL,
    `product_id`  BIGINT      NOT NULL,
    `card_cipher` TEXT        NOT NULL COMMENT '卡密密文（AES 加密 Base64）',
    `status`      VARCHAR(20) NOT NULL DEFAULT 'UNSOLD' COMMENT 'UNSOLD/SOLD/USED/FROZEN/VOID/REFUND_RECOVERED',
    `order_id`    BIGINT      DEFAULT NULL,
    `sold_time`   DATETIME    DEFAULT NULL,
    `used_time`   DATETIME    DEFAULT NULL,
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_secret_product` (`product_id`),
    KEY `idx_secret_batch` (`batch_id`),
    KEY `idx_secret_status` (`status`),
    KEY `idx_secret_order` (`order_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '卡密表';

-- ---------------------------------------------------------------------
-- 订单表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_order`;
CREATE TABLE `t_order` (
    `id`                  BIGINT        NOT NULL AUTO_INCREMENT,
    `order_no`            VARCHAR(32)   NOT NULL COMMENT '订单号',
    `buyer_user_id`       BIGINT        DEFAULT NULL COMMENT '登录买家 ID',
    `guest_id`            VARCHAR(64)   DEFAULT NULL COMMENT '游客标识',
    `guest_contact`       VARCHAR(128)  DEFAULT NULL COMMENT '买家联系方式',
    `product_id`          BIGINT        NOT NULL,
    `product_name`        VARCHAR(128)  DEFAULT NULL COMMENT '商品名称快照',
    `deliver_type`        VARCHAR(16)   DEFAULT NULL,
    `quantity`            INT           NOT NULL DEFAULT 1,
    `unit_price`          DECIMAL(10,2) DEFAULT NULL,
    `pay_amount`          DECIMAL(10,2) NOT NULL COMMENT '应付金额',
    `discount_amount`     DECIMAL(10,2) DEFAULT 0 COMMENT '优惠金额',
    `coupon_code`         VARCHAR(32)   DEFAULT NULL,
    `status`              VARCHAR(20)   NOT NULL DEFAULT 'PENDING_PAY' COMMENT 'PENDING_PAY/WAIT_SELLER_CONFIRM/TO_SHIP/SHIPPED/COMPLETED/REFUNDING/REFUNDED/CLOSED/ABNORMAL',
    `pre_refund_status`   VARCHAR(20)   DEFAULT NULL COMMENT '申请退款前状态，审核驳回时恢复；与终态解耦',
    `mail_status`         VARCHAR(16)   NOT NULL DEFAULT 'NONE' COMMENT 'NONE/PENDING/SENT/FAILED/DEAD，邮件通知状态与订单终态分离',
    `pay_voucher`         VARCHAR(512)  DEFAULT NULL COMMENT '管理端确认线下收款的交易凭证',
    `payment_code`        VARCHAR(6)    DEFAULT NULL COMMENT '线下支付码',
    `pay_confirm_token`   VARCHAR(64)   DEFAULT NULL COMMENT '邮件支付确认令牌',
    `pay_channel`         VARCHAR(32)   DEFAULT NULL,
    `trade_no`            VARCHAR(64)   DEFAULT NULL COMMENT '第三方交易号',
    `pay_amount_callback`  DECIMAL(10,2) DEFAULT NULL COMMENT '回调金额',
    `pay_time`            DATETIME      DEFAULT NULL,
    `deliver_time`        DATETIME      DEFAULT NULL,
    `finish_time`         DATETIME      DEFAULT NULL,
    `expire_time`         DATETIME      DEFAULT NULL COMMENT '支付超时时间',
    `remark`              VARCHAR(255)  DEFAULT NULL,
    `delivered_content`   TEXT          COMMENT '发货内容快照',
    `download_url`        VARCHAR(512)  DEFAULT NULL COMMENT '商品压缩包下载地址（仅购买用户可访问）',
    `create_time`         DATETIME      DEFAULT NULL,
    `update_time`         DATETIME      DEFAULT NULL,
    `deleted`             TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_order_no` (`order_no`),
    UNIQUE KEY `uk_order_trade_no` (`trade_no`),
    KEY `idx_order_buyer` (`buyer_user_id`),
    KEY `idx_order_status` (`status`),
    KEY `idx_order_product` (`product_id`),
    KEY `idx_order_payment_code` (`payment_code`),
    KEY `idx_order_deleted_buyer_time` (`deleted`, `buyer_user_id`, `create_time`),
    KEY `idx_order_deleted_status_time` (`deleted`, `status`, `create_time`),
    KEY `idx_order_status_expire` (`status`, `expire_time`),
    KEY `idx_order_paycode_status` (`payment_code`, `status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单表';

-- ---------------------------------------------------------------------
-- 订单明细表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_order_item`;
CREATE TABLE `t_order_item` (
    `id`            BIGINT      NOT NULL AUTO_INCREMENT,
    `order_id`      BIGINT      NOT NULL,
    `product_id`    BIGINT      DEFAULT NULL,
    `card_secret_id` BIGINT     DEFAULT NULL,
    `deliver_content` TEXT      COMMENT '发货内容快照',
    `quantity`      INT         DEFAULT 1,
    `create_time`   DATETIME    DEFAULT NULL,
    `update_time`   DATETIME    DEFAULT NULL,
    `deleted`       TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_item_order` (`order_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '订单明细表';
-- 注意：一个订单只允许一条明细；旧 test_data.sql 中订单 1009 有两行明细，
-- 增量导入测试数据前需由数据负责组去重，否则唯一索引会拒绝插入。

-- ---------------------------------------------------------------------
-- 售后工单表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_aftersale_ticket`;
CREATE TABLE `t_aftersale_ticket` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `ticket_no`   VARCHAR(32) DEFAULT NULL COMMENT '工单号',
    `order_id`    BIGINT      NOT NULL,
    `user_id`     BIGINT      DEFAULT NULL,
    `type`        VARCHAR(16) NOT NULL COMMENT 'REFUND / REISSUE / OTHER',
    `reason`      VARCHAR(500) DEFAULT NULL,
    `images`      VARCHAR(500) DEFAULT NULL COMMENT '凭证图 JSON 数组',
    `status`      VARCHAR(16) NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/PROCESSING/RESOLVED/CLOSED',
    `reply`       TEXT        COMMENT '处理回复',
    `handle_time` DATETIME    DEFAULT NULL,
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_ticket_no` (`ticket_no`),
    KEY `idx_ticket_order` (`order_id`),
    KEY `idx_ticket_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '售后工单表';

-- ---------------------------------------------------------------------
-- 资金流水表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_wallet_flow`;
CREATE TABLE `t_wallet_flow` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT,
    `user_id`      BIGINT        NOT NULL,
    `order_id`    BIGINT        DEFAULT NULL,
    `type`         VARCHAR(16)   NOT NULL COMMENT 'RECHARGE/ORDER_IN/ORDER_OUT/REFUND/COMMISSION/WITHDRAW/COIN_REDEEM/COIN_PAY/COIN_REFUND',
    `amount`       DECIMAL(10,2) NOT NULL,
    `balance_after` DECIMAL(10,2) DEFAULT NULL,
    `biz_no`       VARCHAR(64)   DEFAULT NULL,
    `remark`       VARCHAR(255)  DEFAULT NULL,
    `create_time`  DATETIME      DEFAULT NULL,
    `update_time`  DATETIME      DEFAULT NULL,
    `deleted`      TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_flow_user` (`user_id`),
    KEY `idx_wallet_flow_coin` (`user_id`, `type`, `create_time`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '资金流水表';

-- ---------------------------------------------------------------------
-- 提现申请表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_withdraw`;
CREATE TABLE `t_withdraw` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT        NOT NULL,
    `amount`      DECIMAL(10,2) NOT NULL,
    `status`      VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/APPROVED/REJECTED/PAID',
    `account_info` VARCHAR(500) DEFAULT NULL COMMENT '收款账户 JSON',
    `remark`      VARCHAR(255)  DEFAULT NULL,
    `trade_no`    VARCHAR(64)   DEFAULT NULL,
    `apply_time`  DATETIME      DEFAULT NULL,
    `audit_time`  DATETIME      DEFAULT NULL,
    `create_time` DATETIME      DEFAULT NULL,
    `update_time` DATETIME      DEFAULT NULL,
    `deleted`     TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_withdraw_user` (`user_id`),
    KEY `idx_withdraw_status` (`status`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '提现申请表';

-- ---------------------------------------------------------------------
-- 钱包账户表（R-14）：余额与冻结金额均由服务端记账；卡币余额与可提现余额隔离
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_wallet_account`;
CREATE TABLE `t_wallet_account` (
    `id`              BIGINT        NOT NULL AUTO_INCREMENT,
    `user_id`         BIGINT        NOT NULL COMMENT '所属用户/商户 ID',
    `available_amount` DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '可提现余额',
    `frozen_amount`   DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '提现申请冻结金额',
    `total_amount`    DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '累计收入',
    `coin_amount`     DECIMAL(12,2) NOT NULL DEFAULT 0 COMMENT '卡币余额（1 卡币对标 1 积分）',
    `create_time`     DATETIME      DEFAULT NULL,
    `update_time`     DATETIME      DEFAULT NULL,
    `deleted`         TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_wallet_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '钱包账户表';

-- ---------------------------------------------------------------------
-- 卡币产品表：用于链动小铺等外部渠道上货，兑换码按产品批量生成
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_coin_product`;
CREATE TABLE `t_coin_product` (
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

-- ---------------------------------------------------------------------
-- 卡币兑换码表：兑换码由外部渠道（如链动小铺）发放，服务端一次性核销
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_coin_redeem_code`;
CREATE TABLE `t_coin_redeem_code` (
    `id`           BIGINT        NOT NULL AUTO_INCREMENT,
    `product_id`   BIGINT        DEFAULT NULL COMMENT '关联卡币产品 ID',
    `product_name` VARCHAR(128)  DEFAULT NULL COMMENT '卡币产品名称快照',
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
    KEY `idx_coin_redeem_status` (`status`),
    KEY `idx_coin_redeem_product` (`product_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '卡币兑换码表';

-- ---------------------------------------------------------------------
-- 支付回调流水表（R-07）：验签/去重/业务处理结果全量留痕
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_payment_callback_log`;
CREATE TABLE `t_payment_callback_log` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT,
    `channel`     VARCHAR(32)   DEFAULT NULL COMMENT '通道编码',
    `trade_no`    VARCHAR(64)   DEFAULT NULL COMMENT '网关交易号',
    `nonce`       VARCHAR(64)   DEFAULT NULL COMMENT '回调随机数',
    `order_no`    VARCHAR(64)   DEFAULT NULL COMMENT '订单号',
    `amount`      DECIMAL(10,2) DEFAULT NULL COMMENT '回调金额',
    `result`      VARCHAR(16)   NOT NULL COMMENT 'SUCCESS/DUPLICATE/REJECTED',
    `detail`      VARCHAR(500)  DEFAULT NULL COMMENT '处理结果或拒绝原因',
    `create_time` DATETIME      DEFAULT NULL,
    `update_time` DATETIME      DEFAULT NULL,
    `deleted`     TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_callback_trade` (`channel`, `trade_no`),
    KEY `idx_callback_order` (`order_no`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '支付回调流水表';

-- ---------------------------------------------------------------------
-- 邮件 outbox 表（R-25）：终态与通知状态分离，失败进入重试队列
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_mail_outbox`;
CREATE TABLE `t_mail_outbox` (
    `id`             BIGINT   NOT NULL AUTO_INCREMENT,
    `biz_type`       VARCHAR(64)  NOT NULL COMMENT 'ORDER_PAY_CONFIRMED_EMAIL/ORDER_CARD_DELIVERED_EMAIL/ORDER_PAY_CONFIRM_LINK',
    `order_id`       BIGINT       DEFAULT NULL,
    `recipient`      VARCHAR(128) NOT NULL,
    `subject`        VARCHAR(255) DEFAULT NULL,
    `content`        TEXT         COMMENT '邮件正文（HTML 或纯文本）',
    `status`         VARCHAR(16)  NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SENDING/SENT/FAILED/DEAD',
    `retry_count`    INT          NOT NULL DEFAULT 0,
    `next_retry_time` DATETIME    DEFAULT NULL,
    `last_error`     VARCHAR(500) DEFAULT NULL,
    `create_time`    DATETIME     DEFAULT NULL,
    `update_time`    DATETIME     DEFAULT NULL,
    `deleted`        TINYINT(1)   NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_mail_status_retry` (`status`, `next_retry_time`),
    KEY `idx_mail_order` (`order_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '邮件发件箱表';

-- ---------------------------------------------------------------------
-- 优惠码表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_coupon`;
CREATE TABLE `t_coupon` (
    `id`          BIGINT        NOT NULL AUTO_INCREMENT,
    `code`        VARCHAR(32)   NOT NULL COMMENT '优惠码',
    `name`        VARCHAR(64)   DEFAULT NULL,
    `type`        VARCHAR(16)   NOT NULL COMMENT 'AMOUNT_OFF / PERCENT_OFF',
    `value`       DECIMAL(10,2) NOT NULL COMMENT '满减金额或折扣比例',
    `min_amount`  DECIMAL(10,2) DEFAULT 0 COMMENT '最低消费',
    `valid_start` DATETIME      DEFAULT NULL,
    `valid_end`   DATETIME      DEFAULT NULL,
    `total_count` INT           DEFAULT 0 COMMENT '发放总量',
    `used_count`  INT           NOT NULL DEFAULT 0,
    `status`      VARCHAR(16)   NOT NULL DEFAULT 'ENABLE',
    `scope`       VARCHAR(128)  DEFAULT 'ALL' COMMENT '适用范围',
    `merchant_id` BIGINT        DEFAULT NULL COMMENT '所属商户，为空表示平台券',
    `create_time` DATETIME      DEFAULT NULL,
    `update_time` DATETIME      DEFAULT NULL,
    `deleted`     TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_coupon_code` (`code`),
    KEY `idx_coupon_merchant` (`merchant_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '优惠码表';

-- ---------------------------------------------------------------------
-- 优惠码使用记录表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_coupon_usage`;
CREATE TABLE `t_coupon_usage` (
    `id`             BIGINT        NOT NULL AUTO_INCREMENT,
    `coupon_id`      BIGINT        NOT NULL,
    `order_id`       BIGINT        NOT NULL,
    `user_id`        BIGINT        DEFAULT NULL,
    `discount_amount` DECIMAL(10,2) DEFAULT NULL,
    `create_time`    DATETIME      DEFAULT NULL,
    `update_time`    DATETIME      DEFAULT NULL,
    `deleted`        TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_usage_coupon` (`coupon_id`),
    KEY `idx_usage_order` (`order_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '优惠码使用记录表';

-- ---------------------------------------------------------------------
-- 分销佣金记录表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_commission_record`;
CREATE TABLE `t_commission_record` (
    `id`         BIGINT        NOT NULL AUTO_INCREMENT,
    `order_id`   BIGINT        NOT NULL,
    `user_id`    BIGINT        NOT NULL COMMENT '获佣用户',
    `parent_id`  BIGINT        DEFAULT NULL,
    `level`      INT           DEFAULT 1 COMMENT '分销层级',
    `rate`       DECIMAL(5,2)  DEFAULT NULL COMMENT '佣金比例',
    `amount`     DECIMAL(10,2) DEFAULT NULL,
    `status`     VARCHAR(16)   NOT NULL DEFAULT 'PENDING' COMMENT 'PENDING/SETTLED/INVALID',
    `create_time` DATETIME     DEFAULT NULL,
    `update_time` DATETIME     DEFAULT NULL,
    `deleted`    TINYINT(1)    NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_commission_order` (`order_id`),
    KEY `idx_commission_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '分销佣金记录表';

-- ---------------------------------------------------------------------
-- 通知模板表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_notice_template`;
CREATE TABLE `t_notice_template` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `code`        VARCHAR(32) NOT NULL COMMENT '模板编码',
    `name`        VARCHAR(64) NOT NULL,
    `channel`     VARCHAR(16) NOT NULL COMMENT 'SMS/EMAIL/SITE/TELEGRAM',
    `title`       VARCHAR(128) DEFAULT NULL,
    `content`     TEXT        COMMENT '模板内容，变量用 ${var} 占位',
    `variables`   VARCHAR(255) DEFAULT NULL COMMENT '可用变量，逗号分隔',
    `status`      VARCHAR(16) NOT NULL DEFAULT 'ENABLE',
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_template_code` (`code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '通知模板表';

-- ---------------------------------------------------------------------
-- 支付通道表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_payment_channel`;
CREATE TABLE `t_payment_channel` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `code`        VARCHAR(32) NOT NULL COMMENT '通道编码',
    `name`        VARCHAR(64) NOT NULL,
    `type`        VARCHAR(16) NOT NULL COMMENT 'ALIPAY/WECHAT/USDT/OTHER',
    `gateway_url` VARCHAR(255) DEFAULT NULL,
    `app_id`      VARCHAR(128) DEFAULT NULL,
    `app_key`     VARCHAR(255) DEFAULT '__APP_KEY_REQUIRED__' COMMENT '生产必须通过管理端/环境变量注入真实密钥，默认值视为未配置',
    `merchant_no` VARCHAR(128) DEFAULT NULL,
    `config_json` TEXT        COMMENT '扩展配置 JSON',
    `status`      VARCHAR(16) NOT NULL DEFAULT 'DISABLE',
    `sort`        INT         DEFAULT 0,
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_channel_code` (`code`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '支付通道表';

-- ---------------------------------------------------------------------
-- 公告表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_announcement`;
CREATE TABLE `t_announcement` (
    `id`         BIGINT      NOT NULL AUTO_INCREMENT,
    `title`      VARCHAR(128) NOT NULL,
    `content`    TEXT,
    `type`       VARCHAR(16) NOT NULL DEFAULT 'NOTICE' COMMENT 'NOTICE/NEWS',
    `status`     VARCHAR(16) NOT NULL DEFAULT 'ENABLE',
    `sort`       INT         DEFAULT 0,
    `create_time` DATETIME   DEFAULT NULL,
    `update_time` DATETIME   DEFAULT NULL,
    `deleted`    TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '公告表';

-- ---------------------------------------------------------------------
-- 系统配置表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_sys_config`;
CREATE TABLE `t_sys_config` (
    `id`           BIGINT      NOT NULL AUTO_INCREMENT,
    `config_key`   VARCHAR(64) NOT NULL,
    `config_value` TEXT       DEFAULT NULL COMMENT '整包配置 JSON，需容纳新增卡币等配置项',
    `remark`       VARCHAR(255) DEFAULT NULL,
    `create_time`  DATETIME    DEFAULT NULL,
    `update_time`  DATETIME    DEFAULT NULL,
    `deleted`      TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    UNIQUE KEY `uk_config_key` (`config_key`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '系统配置表';

-- ---------------------------------------------------------------------
-- 操作日志表
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_operation_log`;
CREATE TABLE `t_operation_log` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT      DEFAULT NULL,
    `action`      VARCHAR(64) DEFAULT NULL,
    `target`      VARCHAR(128) DEFAULT NULL,
    `detail`      TEXT,
    `ip`          VARCHAR(64) DEFAULT NULL,
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_log_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '操作日志表';

-- ----------------------------------------------------------------------
-- 登录日志表
-- ----------------------------------------------------------------------
DROP TABLE IF EXISTS `t_login_log`;
CREATE TABLE `t_login_log` (
    `id`          BIGINT      NOT NULL AUTO_INCREMENT,
    `user_id`     BIGINT      DEFAULT NULL COMMENT '用户 ID，失败且账号不存在时为空',
    `account`     VARCHAR(64) DEFAULT NULL COMMENT '登录账号',
    `role`        VARCHAR(16) DEFAULT NULL COMMENT '登录角色',
    `ip`          VARCHAR(64) DEFAULT NULL COMMENT '来源 IP',
    `user_agent`  VARCHAR(512) DEFAULT NULL COMMENT '浏览器 User-Agent',
    `status`      VARCHAR(16) NOT NULL COMMENT 'SUCCESS / FAIL',
    `reason`      VARCHAR(255) DEFAULT NULL COMMENT '失败原因',
    `login_time`  DATETIME    DEFAULT NULL COMMENT '登录时间',
    `create_time` DATETIME    DEFAULT NULL,
    `update_time` DATETIME    DEFAULT NULL,
    `deleted`     TINYINT(1)  NOT NULL DEFAULT 0,
    PRIMARY KEY (`id`),
    KEY `idx_login_account` (`account`),
    KEY `idx_login_status` (`status`),
    KEY `idx_login_time` (`login_time`),
    KEY `idx_login_user` (`user_id`)
) ENGINE = InnoDB DEFAULT CHARSET = utf8mb4 COMMENT = '登录日志表';

-- =====================================================================
-- 初始字典数据
-- =====================================================================
INSERT INTO `t_category` (`name`, `parent_id`, `sort`, `status`, `create_time`, `update_time`, `deleted`) VALUES
('账号点卡', NULL, 1, 'ENABLE', NOW(), NOW(), 0),
('软件会员', NULL, 2, 'ENABLE', NOW(), NOW(), 0),
('游戏充值', NULL, 3, 'ENABLE', NOW(), NOW(), 0),
('话费流量', NULL, 4, 'ENABLE', NOW(), NOW(), 0),
('数字产品', NULL, 5, 'ENABLE', NOW(), NOW(), 0),
('应用软件', NULL, 6, 'ENABLE', NOW(), NOW(), 0);

-- ---------------------------------------------------------------------
-- 系统配置宽表：系统配置页面每个表单项对应一个独立字段
-- ---------------------------------------------------------------------
DROP TABLE IF EXISTS `t_system_config`;
CREATE TABLE `t_system_config` (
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

INSERT INTO `t_sys_config` (`config_key`, `config_value`, `remark`, `create_time`, `update_time`, `deleted`) VALUES
('site.name', 'KakaData 发卡平台', '站点名称', NOW(), NOW(), 0),
('site.service_qq', '', '客服 QQ / 微信号', NOW(), NOW(), 0),
('order.unpaid_timeout_minutes', '30', '未支付订单超时关闭分钟数', NOW(), NOW(), 0),
('settle.commission_rate', '0.05', '平台抽成比例（占位，二期按商户配置）', NOW(), NOW(), 0);

INSERT INTO `t_notice_template` (`code`, `name`, `channel`, `title`, `content`, `variables`, `status`, `create_time`, `update_time`, `deleted`) VALUES
('ORDER_PAID', '订单支付成功通知', 'SITE', '支付成功', '订单 ${orderNo} 支付成功，商品 ${productName}，正在为您发货。', 'orderNo,productName', 'ENABLE', NOW(), NOW(), 0),
('ORDER_DELIVERED', '发货通知', 'SITE', '您的订单已发货', '订单 ${orderNo} 发货内容：${content}', 'orderNo,content', 'ENABLE', NOW(), NOW(), 0);

-- 在线支付通道初始化：AppKey 一律使用占位符，生产环境必须注入真实密钥，
-- 否则创建支付单/回调验签都会被拒绝（R-07）。本地 MOCK 收银台默认关闭，
-- 如需测试需设置 kaka.payment.mock-enabled=true 并配置真实 AppKey。
INSERT INTO `t_payment_channel` (`code`, `name`, `type`, `gateway_url`, `app_id`, `merchant_no`, `app_key`, `config_json`, `status`, `sort`, `create_time`, `update_time`, `deleted`) VALUES
('ALIPAY', '支付宝', 'ALIPAY', '/api/pay/mock', '__APP_ID_REQUIRED__', '__MERCHANT_REQUIRED__', '__APP_KEY_REQUIRED__', '{"mode":"MOCK","sandbox":true}', 'ENABLE', 1, NOW(), NOW(), 0),
('WECHAT', '微信支付', 'WECHAT', '/api/pay/mock', '__APP_ID_REQUIRED__', '__MERCHANT_REQUIRED__', '__APP_KEY_REQUIRED__', '{"mode":"MOCK","sandbox":true}', 'ENABLE', 2, NOW(), NOW(), 0),
('PAYPAL', 'PayPal', 'PAYPAL', '/api/pay/mock', '__APP_ID_REQUIRED__', '__MERCHANT_REQUIRED__', '__APP_KEY_REQUIRED__', '{"mode":"MOCK","sandbox":true}', 'ENABLE', 3, NOW(), NOW(), 0);

INSERT INTO `t_announcement` (`title`, `content`, `type`, `status`, `sort`, `create_time`, `update_time`, `deleted`) VALUES
('欢迎使用 KakaData 发卡平台', '平台支持虚拟商品自动发货、卡密管理、订单售后与分销结算。支付通道需在管理后台配置后启用。', 'NOTICE', 'ENABLE', 1, NOW(), NOW(), 0);

-- 订单支付确认邮件模板（增量执行可重复运行）
INSERT INTO `t_notice_template` (`code`, `name`, `channel`, `title`, `content`, `variables`, `status`, `create_time`, `update_time`, `deleted`) VALUES
('ORDER_PAY_CONFIRMED_EMAIL', '订单支付确认邮件', 'EMAIL', '${appName}订单支付完成通知', '<table border="1" cellspacing="0" cellpadding="8" style="border-collapse:collapse;width:100%;max-width:640px;font-family:Arial,sans-serif;font-size:14px;"><tr><td colspan="2" style="background:#f5f7fa;font-weight:bold;">${appName} 订单支付完成通知</td></tr><tr><td style="width:120px;background:#fafafa;">订单号</td><td>${orderNo}</td></tr><tr><td style="background:#fafafa;">商品</td><td>${productName}</td></tr><tr><td style="background:#fafafa;">数量</td><td>${quantity}</td></tr><tr><td style="background:#fafafa;">支付金额</td><td>¥${payAmount}</td></tr><tr><td style="background:#fafafa;">支付方式</td><td>${payChannel}</td></tr><tr><td style="background:#fafafa;">支付码</td><td>${paymentCode}</td></tr><tr><td style="background:#fafafa;">支付时间</td><td>${payTime}</td></tr><tr><td style="background:#fafafa;">交付方式</td><td>${deliverType}</td></tr><tr><td style="background:#fafafa;vertical-align:top;">交付信息</td><td style="white-space:normal;">${deliveredContent}</td></tr></table><p style="margin-top:16px;color:#666;">请妥善保管，如有问题请联系客服。</p>', 'appName,orderNo,productName,quantity,payAmount,payChannel,paymentCode,payTime,deliverType,deliveredContent', 'ENABLE', NOW(), NOW(), 0)
ON DUPLICATE KEY UPDATE `name`=VALUES(`name`), `channel`=VALUES(`channel`), `title`=VALUES(`title`), `content`=VALUES(`content`), `variables`=VALUES(`variables`), `status`=VALUES(`status`), `deleted`=0, `update_time`=NOW();

-- 订单交付（卡密）邮件模板（增量执行可重复运行）
INSERT INTO `t_notice_template` (`code`, `name`, `channel`, `title`, `content`, `variables`, `status`, `create_time`, `update_time`, `deleted`) VALUES
('ORDER_CARD_DELIVERED_EMAIL', '订单交付通知邮件', 'EMAIL', '${appName}订单交付通知', '<table border="1" cellspacing="0" cellpadding="8" style="border-collapse:collapse;width:100%;max-width:640px;font-family:Arial,sans-serif;font-size:14px;"><tr><td colspan="2" style="background:#f5f7fa;font-weight:bold;">${appName} 订单交付通知</td></tr><tr><td style="width:120px;background:#fafafa;">订单号</td><td>${orderNo}</td></tr><tr><td style="background:#fafafa;">下单时间</td><td>${createTime}</td></tr><tr><td style="background:#fafafa;">商品名称</td><td>${productName}</td></tr><tr><td style="background:#fafafa;">数量</td><td>${quantity}</td></tr><tr><td style="background:#fafafa;">单价</td><td>¥${unitPrice}</td></tr><tr><td style="background:#fafafa;">支付金额</td><td>¥${payAmount}</td></tr><tr><td style="background:#fafafa;">支付方式</td><td>${payChannel}</td></tr><tr><td style="background:#fafafa;">支付码</td><td>${paymentCode}</td></tr><tr><td style="background:#fafafa;">支付时间</td><td>${payTime}</td></tr><tr><td style="background:#fafafa;">交付方式</td><td>${deliverType}</td></tr><tr><td style="background:#fafafa;vertical-align:top;">交付信息</td><td style="white-space:normal;">${deliveredContent}</td></tr></table><p style="margin-top:16px;color:#666;">请妥善保管交付信息，如有问题请联系客服。</p>', 'appName,orderNo,createTime,productName,quantity,unitPrice,payAmount,payChannel,paymentCode,payTime,deliverType,deliveredContent', 'ENABLE', NOW(), NOW(), 0)
ON DUPLICATE KEY UPDATE `name`=VALUES(`name`), `channel`=VALUES(`channel`), `title`=VALUES(`title`), `content`=VALUES(`content`), `variables`=VALUES(`variables`), `status`=VALUES(`status`), `deleted`=0, `update_time`=NOW();
