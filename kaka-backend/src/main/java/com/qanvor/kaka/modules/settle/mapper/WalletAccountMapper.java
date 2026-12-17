package com.qanvor.kaka.modules.settle.mapper;

import com.mybatisflex.core.BaseMapper;
import com.qanvor.kaka.modules.settle.entity.WalletAccount;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.math.BigDecimal;

@Mapper
public interface WalletAccountMapper extends BaseMapper<WalletAccount> {

    /** 原子增加卡币余额，与钱包创建共用同一 MyBatis 事务连接。 */
    @Update("UPDATE t_wallet_account SET coin_amount=coin_amount+#{amount}, update_time=NOW() "
            + "WHERE user_id=#{userId} AND deleted=0")
    int creditCoin(@Param("userId") Long userId, @Param("amount") BigDecimal amount);

    /** 原子扣减卡币余额，余额不足时不更新。 */
    @Update("UPDATE t_wallet_account SET coin_amount=coin_amount-#{amount}, update_time=NOW() "
            + "WHERE user_id=#{userId} AND coin_amount>=#{amount} AND deleted=0")
    int debitCoin(@Param("userId") Long userId, @Param("amount") BigDecimal amount);
}
