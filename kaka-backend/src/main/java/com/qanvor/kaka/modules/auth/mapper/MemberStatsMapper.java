package com.qanvor.kaka.modules.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/** 会员统计聚合查询：统计值由数据库计算，避免全表加载到内存。 */
@Mapper
public interface MemberStatsMapper {

    @Select("SELECT COUNT(*) AS totalMembers, "
            + "COALESCE(SUM(CASE WHEN status = 'ENABLE' THEN 1 ELSE 0 END), 0) AS enabledMembers, "
            + "COALESCE(SUM(CASE WHEN create_time >= #{monthStart} THEN 1 ELSE 0 END), 0) AS newMembersThisMonth "
            + "FROM t_user WHERE role = 'BUYER' AND deleted = 0")
    Map<String, Object> memberSummary(@Param("monthStart") LocalDateTime monthStart);

    @Select("SELECT COUNT(*) AS totalOrders, "
            + "COALESCE(SUM(CASE WHEN o.status IN ('TO_SHIP','SHIPPED','COMPLETED','REFUNDING','REFUNDED') THEN 1 ELSE 0 END), 0) AS paidOrders, "
            + "COALESCE(SUM(CASE WHEN o.status = 'COMPLETED' THEN 1 ELSE 0 END), 0) AS completedOrders, "
            + "COALESCE(SUM(CASE WHEN o.status IN ('TO_SHIP','SHIPPED','COMPLETED') "
            + "THEN COALESCE(o.pay_amount_callback, o.pay_amount) ELSE 0 END), 0) AS totalSales "
            + "FROM t_order o JOIN t_user u ON u.id = o.buyer_user_id AND u.role = 'BUYER' AND u.deleted = 0 "
            + "WHERE o.deleted = 0")
    Map<String, Object> orderSummary();

    @Select("SELECT COALESCE(NULLIF(o.status, ''), 'UNKNOWN') AS name, COUNT(*) AS value "
            + "FROM t_order o JOIN t_user u ON u.id = o.buyer_user_id AND u.role = 'BUYER' AND u.deleted = 0 "
            + "WHERE o.deleted = 0 GROUP BY name ORDER BY value DESC, name ASC")
    List<Map<String, Object>> statusDistribution();

    @Select("SELECT COALESCE(NULLIF(o.pay_channel, ''), 'UNKNOWN') AS name, COUNT(*) AS value "
            + "FROM t_order o JOIN t_user u ON u.id = o.buyer_user_id AND u.role = 'BUYER' AND u.deleted = 0 "
            + "WHERE o.deleted = 0 GROUP BY name ORDER BY value DESC, name ASC")
    List<Map<String, Object>> channelDistribution();

    @Select("SELECT u.account AS account, u.nickname AS nickname, COUNT(*) AS orderCount, "
            + "COALESCE(SUM(CASE WHEN o.status IN ('TO_SHIP','SHIPPED','COMPLETED') "
            + "THEN COALESCE(o.pay_amount_callback, o.pay_amount) ELSE 0 END), 0) AS totalSpend "
            + "FROM t_order o JOIN t_user u ON u.id = o.buyer_user_id AND u.role = 'BUYER' AND u.deleted = 0 "
            + "WHERE o.deleted = 0 GROUP BY u.id, u.account, u.nickname "
            + "HAVING totalSpend > 0 ORDER BY totalSpend DESC LIMIT 5")
    List<Map<String, Object>> topMembers();
}
