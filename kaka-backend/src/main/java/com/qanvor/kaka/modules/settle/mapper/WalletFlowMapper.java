package com.qanvor.kaka.modules.settle.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.settle.entity.WalletFlow;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.Map;

@Mapper
public interface WalletFlowMapper extends BaseMapper<WalletFlow> {

    /** 一次 SQL 聚合卡币收支合计，避免把用户全部流水加载到内存。 */
    @Select("SELECT "
            + "COALESCE(SUM(CASE WHEN amount > 0 THEN amount ELSE 0 END), 0) AS coinInTotal, "
            + "COALESCE(SUM(CASE WHEN amount < 0 THEN -amount ELSE 0 END), 0) AS coinOutTotal "
            + "FROM t_wallet_flow WHERE user_id = #{userId} AND deleted = 0 "
            + "AND type IN ('COIN_REDEEM', 'COIN_PAY', 'COIN_REFUND')")
    Map<String, Object> sumCoinFlows(@Param("userId") Long userId);
}
