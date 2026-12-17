-- =====================================================================
-- KakaData 业务流程测试数据（MySQL 8）
-- 执行方式：mysql -h127.0.0.1 -P3306 -uqanvor -p kaka_data < test_data.sql
-- 特点：全部使用固定 ID（1001+）与 INSERT IGNORE，重复执行不会产生重复数据。
-- 测试账号统一密码：Test@123456（admin 仍为 admin123）
-- 卡密密文由 AesUtil（AES/ECB/PKCS5Padding，密钥 kaka-demo-aes-16）加密。
-- 业务链路：商户入驻 → 分类/商品上架审核 → 导入卡密 → 买家下单支付
--           → 自动/人工发货 → 优惠码/佣金 → 售后工单 → 资金流水/提现审核
-- =====================================================================

USE `kaka_data`;

-- ---------------------------------------------------------------------
-- 1. 用户：2 个商户 + 3 个买家（其中 1 个禁用）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_user`
(`id`,`account`,`password_hash`,`nickname`,`phone`,`email`,`role`,`real_name`,`status`,`merchant_id`,`bind_guest_id`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'merchant01','$2a$10$prixaNUvtcgVwj80JCOSMOeujTTW.uzLwjv5.fKGTQLo2Kj/Dtd/i','星海数码','13800001001','merchant01@example.com','MERCHANT','星海数码工作室','ENABLE',1001,NULL,'2026-11-01 09:00:00','2026-12-08 10:00:00',0),
(1002,'merchant02','$2a$10$prixaNUvtcgVwj80JCOSMOeujTTW.uzLwjv5.fKGTQLo2Kj/Dtd/i','云悦会员','13800001002','merchant02@example.com','MERCHANT','云悦网络科技','ENABLE',1002,NULL,'2026-11-02 10:30:00','2026-12-07 11:20:00',0),
(1003,'buyer01','$2a$10$prixaNUvtcgVwj80JCOSMOeujTTW.uzLwjv5.fKGTQLo2Kj/Dtd/i','小林','13800001003','buyer01@example.com','BUYER',NULL,'ENABLE',NULL,NULL,'2026-11-10 14:00:00','2026-12-08 09:15:00',0),
(1004,'buyer02','$2a$10$prixaNUvtcgVwj80JCOSMOeujTTW.uzLwjv5.fKGTQLo2Kj/Dtd/i','阿杰','13800001004','buyer02@example.com','BUYER',NULL,'ENABLE',NULL,NULL,'2026-11-12 16:20:00','2026-12-07 18:40:00',0),
(1005,'buyer03','$2a$10$prixaNUvtcgVwj80JCOSMOeujTTW.uzLwjv5.fKGTQLo2Kj/Dtd/i','待激活用户',NULL,NULL,'BUYER',NULL,'DISABLE',NULL,NULL,'2026-12-01 08:00:00','2026-12-01 08:00:00',0);

-- ---------------------------------------------------------------------
-- 2. 分类：扩展两级分类
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_category`
(`id`,`name`,`parent_id`,`sort`,`status`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'游戏点券',3,1,'ENABLE','2026-11-01 09:10:00','2026-11-01 09:10:00',0),
(1002,'视频会员',2,2,'ENABLE','2026-11-01 09:12:00','2026-11-01 09:12:00',0);

-- ---------------------------------------------------------------------
-- 3. 商品：5 个已审核上架 + 1 个待审核 + 1 个已驳回
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_product`
(`id`,`category_id`,`merchant_id`,`group_name`,`name`,`description`,`price`,`face_value`,`stock`,`deliver_type`,`status`,`audit_status`,`image_url`,`sales_count`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1002,1001,'影音会员','网易云音乐黑胶VIP月卡','月卡直充，下单后自动发送卡密，支持自助兑换。',12.80,15.00,4,'AUTO','ON_SHELF','APPROVED',NULL,4,'2026-11-03 10:00:00','2026-12-08 09:00:00',0),
(1002,1001,1001,'游戏充值','Steam 50元充值卡','官方充值卡，自动发货，到账快。',48.50,50.00,5,'AUTO','ON_SHELF','APPROVED',NULL,1,'2026-11-03 11:00:00','2026-12-07 15:30:00',0),
(1003,1002,1002,'影音会员','腾讯视频VIP月卡','限时特惠，自动发货，即买即用。',15.00,20.00,4,'AUTO','ON_SHELF','APPROVED',NULL,1,'2026-11-04 09:00:00','2026-12-06 12:00:00',0),
(1004,1001,1001,'游戏激活码','游戏激活码-限定版','限量激活码，人工核对后发货。',88.00,100.00,3,'MANUAL','ON_SHELF','APPROVED',NULL,1,'2026-11-05 14:00:00','2026-12-08 16:00:00',0),
(1005,4,1002,'话费充值','三网话费30元充值','支持移动/联通/电信，人工充值。',29.20,30.00,8,'AUTO','ON_SHELF','APPROVED',NULL,0,'2026-11-06 09:00:00','2026-12-01 10:00:00',0),
(1006,1001,1001,'账号点卡','待审核测试商品','用于演示商品审核流程。',9.90,10.00,5,'AUTO','OFF_SHELF','PENDING',NULL,0,'2026-12-08 11:00:00','2026-12-08 11:00:00',0),
(1007,1001,1002,'账号点卡','已驳回测试商品','用于演示审核驳回状态。',6.60,8.00,2,'AUTO','OFF_SHELF','REJECTED',NULL,0,'2026-12-07 11:00:00','2026-12-07 15:00:00',0);

-- ---------------------------------------------------------------------
-- 4. 卡密批次与卡密：3 个批次，共 19 张（含待售/已售/已使用/退款回收）
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_card_batch`
(`id`,`product_id`,`merchant_id`,`batch_no`,`import_user_id`,`card_count`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1001,1001,'BATCH-TEST-1001',1001,8,'黑胶VIP月卡首批','2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1002,1002,1001,'BATCH-TEST-1002',1001,6,'Steam充值卡首批','2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1003,1003,1002,'BATCH-TEST-1003',1002,5,'腾讯视频月卡首批','2026-11-12 09:00:00','2026-11-12 09:00:00',0);

INSERT IGNORE INTO `t_card_secret`
(`id`,`batch_id`,`product_id`,`card_cipher`,`status`,`order_id`,`sold_time`,`used_time`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1001,1001,'eyOyiuqSv34dGgH9JfwFtbed6i6cODypTtKSgT6Ao14=','SOLD',1004,'2026-12-01 10:05:00',NULL,'2026-11-10 09:00:00','2026-12-01 10:05:00',0),
(1002,1001,1001,'k+DdR9GEvO/c9z4HQqIMfnoM4ubm2SSIeRJ/oB36YP4=','REFUND_RECOVERED',1006,'2026-11-28 15:20:00',NULL,'2026-11-10 09:00:00','2026-11-29 09:30:00',0),
(1003,1001,1001,'p2oknXb3CYnENL0fvQ5Ug9NlG7itqZXo5NojrITpMeE=','SOLD',1009,'2026-12-05 09:12:00',NULL,'2026-11-10 09:00:00','2026-12-05 09:12:00',0),
(1004,1001,1001,'bpAlCq5u/CuZBLb2hlZfQicJOuN3Pkiuz9kBHicsTV8=','USED',1009,'2026-12-05 09:12:00','2026-12-06 12:00:00','2026-11-10 09:00:00','2026-12-06 12:00:00',0),
(1005,1001,1001,'0pimIRDHt70H2WqPg68S5KddGrILONsC4xgNLsrqDPU=','UNSOLD',NULL,NULL,NULL,'2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1006,1001,1001,'ctjh8Tvuna7Nu0h4pMB9RH/x/uvxdp82UBa9U9b68FQ=','UNSOLD',NULL,NULL,NULL,'2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1007,1001,1001,'yynpZaGLOA0Bvn36rcITLA4yZb8HFgUb1/rlrQLpcRY=','UNSOLD',NULL,NULL,NULL,'2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1008,1001,1001,'iKM2xpKouaFFgZ/8j5OnuC5yFMNH/cfPjKNfIdyM/tU=','UNSOLD',NULL,NULL,NULL,'2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1009,1002,1002,'aOajaDP65n5jzIXWquK2j0ej1HN6bSLO+SCXDHWRIRI=','SOLD',1003,'2026-12-03 14:00:00',NULL,'2026-11-11 09:00:00','2026-12-03 14:00:00',0),
(1010,1002,1002,'peinuyqlQUfgn8qpDEXjWugpv3rmk0shmsTzaCLKISk=','UNSOLD',NULL,NULL,NULL,'2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1011,1002,1002,'BxHaAbB5p9t0lNkH+diNnnQOpcI/h6Eb2kDtPzFpAMg=','UNSOLD',NULL,NULL,NULL,'2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1012,1002,1002,'S9Xsy1CDy9yHVRKNhCmcwjGCDrT0zqm3ljweaFuwhJ4=','UNSOLD',NULL,NULL,NULL,'2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1013,1002,1002,'KEhIcqfl6d+B0hUynuRYFmAYyjsdwrPqxlqJWMbyc+Q=','UNSOLD',NULL,NULL,NULL,'2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1014,1002,1002,'SgSmfzElWZVf1bHUjAYFmxJsMikwa7IPmtfaSLqAJvU=','UNSOLD',NULL,NULL,NULL,'2026-11-11 09:00:00','2026-11-11 09:00:00',0),
(1015,1003,1003,'to459TKmrtKtvFvR8MWAw9c0tWzOflrfcMdf8B2KDLc=','SOLD',1005,'2026-12-07 11:00:00',NULL,'2026-11-12 09:00:00','2026-12-07 11:00:00',0),
(1016,1003,1003,'UiKIHipCgJTH1LBIshvtLb9P46bm/mCGND2SXCp2VNA=','UNSOLD',NULL,NULL,NULL,'2026-11-12 09:00:00','2026-11-12 09:00:00',0),
(1017,1003,1003,'o3a7vy9cgYrDvgv86jFT3jmndrp43+pfCjB3rd9LF+M=','UNSOLD',NULL,NULL,NULL,'2026-11-12 09:00:00','2026-11-12 09:00:00',0),
(1018,1003,1003,'O1HMIBBBDafoczPEqPIvlY01kg91XWraBURieFfwcV8=','UNSOLD',NULL,NULL,NULL,'2026-11-12 09:00:00','2026-11-12 09:00:00',0),
(1019,1003,1003,'hA/KwLd39BqWhSv8cv81h9z7ege4zV1/G/rU2rHJL/o=','UNSOLD',NULL,NULL,NULL,'2026-11-12 09:00:00','2026-11-12 09:00:00',0);

-- ---------------------------------------------------------------------
-- 5. 订单：覆盖待支付/待发货/已发货/已完成/退款中/已退款/关闭/异常
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_order`
(`id`,`order_no`,`buyer_user_id`,`guest_id`,`guest_contact`,`product_id`,`product_name`,`deliver_type`,`quantity`,`unit_price`,`pay_amount`,`discount_amount`,`coupon_code`,`status`,`pay_channel`,`trade_no`,`pay_amount_callback`,`pay_time`,`deliver_time`,`finish_time`,`expire_time`,`remark`,`delivered_content`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'TESTORD2026120001',1003,NULL,'buyer01@example.com',1001,'网易云音乐黑胶VIP月卡','AUTO',1,12.80,12.80,0.00,NULL,'PENDING_PAY','ALIPAY',NULL,NULL,NULL,NULL,NULL,'2026-12-09 18:00:00','待支付测试单',NULL,'2026-12-09 09:00:00','2026-12-09 09:00:00',0),
(1002,'TESTORD2026120002',1003,NULL,'buyer01@example.com',1004,'游戏激活码-限定版','MANUAL',1,88.00,88.00,0.00,NULL,'TO_SHIP','WECHAT','TEST-TRADE-1002',88.00,'2026-12-08 16:00:00',NULL,NULL,NULL,'人工发货测试单',NULL,'2026-12-08 15:58:00','2026-12-08 16:00:00',0),
(1003,'TESTORD2026120003',1004,NULL,'buyer02@example.com',1002,'Steam 50元充值卡','AUTO',1,48.50,48.50,0.00,NULL,'SHIPPED','ALIPAY','TEST-TRADE-1003',48.50,'2026-12-03 13:58:00','2026-12-03 14:00:00',NULL,NULL,'已发货测试单','TESTCARD1009----CODE7063','2026-12-03 13:55:00','2026-12-03 14:00:00',0),
(1004,'TESTORD2026120004',1003,NULL,'buyer01@example.com',1001,'网易云音乐黑胶VIP月卡','AUTO',1,12.80,7.80,5.00,'TESTVIP5','COMPLETED','ALIPAY','TEST-TRADE-1004',7.80,'2026-12-01 10:04:00','2026-12-01 10:05:00','2026-12-06 10:05:00',NULL,'使用5元优惠券','TESTCARD1001----CODE7007','2026-12-01 10:00:00','2026-12-06 10:05:00',0),
(1005,'TESTORD2026120005',1004,NULL,'buyer02@example.com',1003,'腾讯视频VIP月卡','AUTO',1,15.00,15.00,0.00,NULL,'REFUNDING','WECHAT','TEST-TRADE-1005',15.00,'2026-12-07 10:58:00','2026-12-07 11:00:00',NULL,NULL,'退款审核中','TESTCARD1015----CODE7105','2026-12-07 10:55:00','2026-12-08 09:30:00',0),
(1006,'TESTORD2026120006',NULL,'GUEST-TEST-006','guest6@example.com',1001,'网易云音乐黑胶VIP月卡','AUTO',1,12.80,12.80,0.00,NULL,'REFUNDED','ALIPAY','TEST-TRADE-1006',12.80,'2026-11-28 15:18:00','2026-11-28 15:20:00',NULL,NULL,'游客退款单，卡密已回收','TESTCARD1002----CODE7014','2026-11-28 15:15:00','2026-11-29 09:30:00',0),
(1007,'TESTORD2026120007',1004,NULL,'buyer02@example.com',1002,'Steam 50元充值卡','AUTO',1,48.50,48.50,0.00,NULL,'CLOSED',NULL,NULL,NULL,NULL,NULL,NULL,'2026-11-20 10:30:00','支付超时关闭',NULL,'2026-11-20 10:00:00','2026-11-20 10:30:00',0),
(1008,'TESTORD2026120008',1003,NULL,'buyer01@example.com',1005,'三网话费30元充值','AUTO',1,29.20,29.20,0.00,NULL,'ABNORMAL','USDT_TEST','TEST-TRADE-1008',28.00,'2026-12-02 09:00:00',NULL,NULL,NULL,'回调金额与应付金额不一致',NULL,'2026-12-02 08:58:00','2026-12-02 09:05:00',0),
(1009,'TESTORD2026120009',NULL,'GUEST-TEST-009','guest9@example.com',1001,'网易云音乐黑胶VIP月卡','AUTO',2,12.80,23.60,2.00,'TESTVIP2','COMPLETED','WECHAT','TEST-TRADE-1009',23.60,'2026-12-05 09:10:00','2026-12-05 09:12:00','2026-12-10 09:12:00',NULL,'游客购买2件，使用2元券','TESTCARD1003----CODE7021\nTESTCARD1004----CODE7028','2026-12-05 09:05:00','2026-12-10 09:12:00',0),
(1010,'TESTORD2026120010',NULL,'GUEST-TEST-010','guest10@example.com',1003,'腾讯视频VIP月卡','AUTO',1,15.00,15.00,0.00,NULL,'PENDING_PAY','ALIPAY',NULL,NULL,NULL,NULL,NULL,'2026-12-09 20:00:00','游客待支付',NULL,'2026-12-09 09:30:00','2026-12-09 09:30:00',0);

-- ---------------------------------------------------------------------
-- 6. 订单明细：卡密与订单一一对应
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_order_item`
(`id`,`order_id`,`product_id`,`card_secret_id`,`deliver_content`,`quantity`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1003,1002,1009,'TESTCARD1009----CODE7063',1,'2026-12-03 14:00:00','2026-12-03 14:00:00',0),
(1002,1004,1001,1001,'TESTCARD1001----CODE7007',1,'2026-12-01 10:05:00','2026-12-01 10:05:00',0),
(1003,1005,1003,1015,'TESTCARD1015----CODE7105',1,'2026-12-07 11:00:00','2026-12-07 11:00:00',0),
(1004,1006,1001,1002,'TESTCARD1002----CODE7014',1,'2026-11-28 15:20:00','2026-11-28 15:20:00',0),
(1005,1009,1001,1003,'TESTCARD1003----CODE7021',1,'2026-12-05 09:12:00','2026-12-05 09:12:00',0),
(1006,1009,1001,1004,'TESTCARD1004----CODE7028',1,'2026-12-05 09:12:00','2026-12-05 09:12:00',0);

-- ---------------------------------------------------------------------
-- 7. 优惠码与使用记录
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_coupon`
(`id`,`code`,`name`,`type`,`value`,`min_amount`,`valid_start`,`valid_end`,`total_count`,`used_count`,`status`,`scope`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'TESTVIP5','新客立减5元','AMOUNT_OFF',5.00,0.00,'2026-01-01 00:00:00','2026-12-31 23:59:59',100,1,'ENABLE','ALL','2026-11-20 10:00:00','2026-12-01 10:00:00',0),
(1002,'TESTVIP2','无门槛2元券','AMOUNT_OFF',2.00,0.00,'2026-01-01 00:00:00','2026-12-31 23:59:59',200,1,'ENABLE','ALL','2026-11-20 10:00:00','2026-12-05 09:00:00',0),
(1003,'TESTSEASON95','会员95折','PERCENT_OFF',0.95,0.00,'2026-12-01 00:00:00','2026-12-31 23:59:59',50,0,'ENABLE','CATEGORY:1002','2026-12-01 09:00:00','2026-12-01 09:00:00',0);

INSERT IGNORE INTO `t_coupon_usage`
(`id`,`coupon_id`,`order_id`,`user_id`,`discount_amount`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1001,1004,1003,5.00,'2026-12-01 10:05:00','2026-12-01 10:05:00',0),
(1002,1002,1009,NULL,2.00,'2026-12-05 09:12:00','2026-12-05 09:12:00',0);

-- ---------------------------------------------------------------------
-- 8. 售后工单：待处理 / 已解决 / 已关闭
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_aftersale_ticket`
(`id`,`ticket_no`,`order_id`,`user_id`,`type`,`reason`,`images`,`status`,`reply`,`handle_time`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'TK202612081001',1005,1004,'REFUND','卡密无法使用，申请退款','[]','PENDING',NULL,NULL,'2026-12-08 09:20:00','2026-12-08 09:20:00',0),
(1002,'TK202612051002',1004,1003,'REISSUE','误删卡密，申请重新发送','[]','RESOLVED','已重新发送卡密，请查收邮件。','2026-12-06 11:00:00','2026-12-05 18:30:00','2026-12-06 11:00:00',0),
(1003,'TK202611201003',1007,1004,'OTHER','重复支付咨询，订单已关闭无需处理','[]','CLOSED','订单已自动关闭，无需重复支付。','2026-11-21 10:00:00','2026-11-20 11:00:00','2026-11-21 10:00:00',0);

-- ---------------------------------------------------------------------
-- 9. 资金流水与分销佣金
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_wallet_flow`
(`id`,`user_id`,`order_id`,`type`,`amount`,`balance_after`,`biz_no`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1001,1004,'ORDER_IN',7.80,1580.50,'WF-TEST-1001','订单收入（已扣优惠券）','2026-12-01 10:05:00','2026-12-01 10:05:00',0),
(1002,1001,1006,'REFUND',-12.80,1567.70,'WF-TEST-1002','订单退款支出','2026-11-29 09:30:00','2026-11-29 09:30:00',0),
(1003,1001,1009,'COMMISSION',1.18,1568.88,'WF-TEST-1003','分销佣金收入','2026-12-05 09:12:00','2026-12-05 09:12:00',0),
(1004,1001,NULL,'WITHDRAW',-500.00,1068.88,'WD-TEST-1001','提现申请','2026-12-08 09:00:00','2026-12-08 09:00:00',0),
(1005,1002,1003,'ORDER_IN',15.00,620.00,'WF-TEST-1005','订单收入','2026-12-03 14:00:00','2026-12-03 14:00:00',0),
(1006,1003,1004,'ORDER_OUT',-7.80,92.20,'WF-TEST-1006','买家支付','2026-12-01 10:05:00','2026-12-01 10:05:00',0),
(1007,1004,1003,'ORDER_OUT',-48.50,41.50,'WF-TEST-1007','买家支付','2026-12-03 14:00:00','2026-12-03 14:00:00',0),
(1008,1004,NULL,'RECHARGE',100.00,141.50,'WF-TEST-1008','账户充值','2026-11-30 10:00:00','2026-11-30 10:00:00',0);

INSERT IGNORE INTO `t_commission_record`
(`id`,`order_id`,`user_id`,`parent_id`,`level`,`rate`,`amount`,`status`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1004,1002,NULL,1,5.00,0.39,'SETTLED','2026-12-01 10:05:00','2026-12-06 10:05:00',0),
(1002,1009,1002,NULL,1,5.00,1.18,'SETTLED','2026-12-05 09:12:00','2026-12-10 09:12:00',0);

-- ---------------------------------------------------------------------
-- 10. 提现审核：待审核 / 已通过 / 已打款
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_withdraw`
(`id`,`user_id`,`amount`,`status`,`account_info`,`remark`,`trade_no`,`apply_time`,`audit_time`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1001,500.00,'PENDING','{"type":"ALIPAY","account":"merchant01@example.com"}','12月首周结算','WD-TEST-1001','2026-12-08 09:00:00',NULL,'2026-12-08 09:00:00','2026-12-08 09:00:00',0),
(1002,1002,300.00,'APPROVED','{"type":"WECHAT","account":"merchant02@example.com"}','已通过待打款',NULL,'2026-12-05 10:00:00','2026-12-06 11:00:00','2026-12-05 10:00:00','2026-12-06 11:00:00',0),
(1003,1001,800.00,'PAID','{"type":"BANK","account":"6222****8888"}','11月结算已打款','WD-TEST-1003','2026-11-28 10:00:00','2026-11-29 09:00:00','2026-11-28 10:00:00','2026-11-29 09:30:00',0);

-- ---------------------------------------------------------------------
-- 11. 通知模板、支付通道、公告、操作日志
-- ---------------------------------------------------------------------
INSERT IGNORE INTO `t_notice_template`
(`id`,`code`,`name`,`channel`,`title`,`content`,`variables`,`status`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'TEST_WITHDRAW_AUDIT','提现审核通知','SITE','提现审核结果','您的提现申请 ${tradeNo} 审核结果：${status}','tradeNo,status','ENABLE','2026-11-20 10:00:00','2026-11-20 10:00:00',0),
(1002,'TEST_REFUND_NOTICE','退款结果通知','EMAIL','退款已处理','订单 ${orderNo} 的退款已处理，金额 ${amount}','orderNo,amount','ENABLE','2026-11-20 10:00:00','2026-11-20 10:00:00',0);

INSERT IGNORE INTO `t_payment_channel`
(`id`,`code`,`name`,`type`,`gateway_url`,`app_id`,`app_key`,`merchant_no`,`config_json`,`status`,`sort`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'USDT_TEST','USDT（测试通道）','USDT','https://sandbox.example.com/pay','test-app-id','test-app-key','test-merchant','{"network":"TRC20"}','ENABLE',3,'2026-11-01 10:00:00','2026-12-01 10:00:00',0),
(1002,'BANK_TEST','银行转账（测试）','OTHER','https://sandbox.example.com/bank','','','','{}','DISABLE',4,'2026-11-01 10:00:00','2026-11-01 10:00:00',0);

INSERT IGNORE INTO `t_announcement`
(`id`,`title`,`content`,`type`,`status`,`sort`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'12月会员日：全场会员商品限时优惠','会员类商品限时折扣，数量有限，售完即止。','NEWS','ENABLE',2,'2026-12-01 09:00:00','2026-12-01 09:00:00',0),
(1002,'系统维护公告：12月15日 02:00-04:00','维护期间发卡与支付功能暂停，请提前安排下单。','NOTICE','ENABLE',1,'2026-12-08 09:00:00','2026-12-08 09:00:00',0);

INSERT IGNORE INTO `t_operation_log`
(`id`,`user_id`,`action`,`target`,`detail`,`ip`,`create_time`,`update_time`,`deleted`) VALUES
(1001,1,'PRODUCT_AUDIT','PRODUCT:1001','审核通过商品：网易云音乐黑胶VIP月卡','127.0.0.1','2026-11-03 10:05:00','2026-11-03 10:05:00',0),
(1002,1001,'CARD_IMPORT','BATCH:1001','导入卡密 8 张','127.0.0.1','2026-11-10 09:00:00','2026-11-10 09:00:00',0),
(1003,1001,'ORDER_SHIP','ORDER:1002','人工发货完成','127.0.0.1','2026-12-08 16:10:00','2026-12-08 16:10:00',0),
(1004,1,'WITHDRAW_AUDIT','WITHDRAW:1002','提现申请审核通过','127.0.0.1','2026-12-06 11:00:00','2026-12-06 11:00:00',0);

INSERT IGNORE INTO `t_sys_config`
(`id`,`config_key`,`config_value`,`remark`,`create_time`,`update_time`,`deleted`) VALUES
(1001,'test.seed_version','2026-12-09-01','测试数据版本号','2026-12-09 09:00:00','2026-12-09 09:00:00',0);
