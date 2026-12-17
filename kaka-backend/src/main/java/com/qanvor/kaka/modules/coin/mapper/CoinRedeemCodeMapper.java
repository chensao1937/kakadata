package com.qanvor.kaka.modules.coin.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.coin.entity.CoinRedeemCode;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface CoinRedeemCodeMapper extends BaseMapper<CoinRedeemCode> {

    /** 原子核销兑换码，避免并发重复兑换。 */
    @Update("UPDATE t_coin_redeem_code SET used_count=used_count+1, update_time=NOW() "
            + "WHERE id=#{id} AND deleted=0 AND status='ENABLE' "
            + "AND used_count<total_count AND (expire_time IS NULL OR expire_time>NOW())")
    int consume(@Param("id") Long id);
}
