package com.qanvor.kaka.modules.settle.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.settle.entity.WalletAccount;
import com.qanvor.kaka.modules.settle.entity.WalletFlow;
import com.qanvor.kaka.modules.settle.entity.Withdraw;
import com.qanvor.kaka.modules.settle.mapper.WalletAccountMapper;
import com.qanvor.kaka.modules.settle.mapper.WalletFlowMapper;
import com.qanvor.kaka.modules.settle.mapper.WithdrawMapper;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/settle")
@RequiredArgsConstructor
public class SettleController {

    private final WalletAccountMapper walletMapper;
    private final WalletFlowMapper flowMapper;
    private final WithdrawMapper withdrawMapper;
    private final UserMapper userMapper;
    private final JdbcTemplate jdbcTemplate;
    private final SystemConfigService systemConfigService;

    /** R-14：钱包余额只能从服务端账户读取。 */
    @GetMapping("/wallet/my")
    public Result<WalletAccount> myWallet() {
        requireFundPool();
        return Result.ok(ensureWallet(UserContext.currentUserId()));
    }

    @GetMapping("/flows/my")
    public Result<PageResult<WalletFlow>> myFlows(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long size) {
        requireFundPool();
        Page<WalletFlow> p = flowMapper.paginate(Page.of(page, size),
                QueryWrapper.create().where(WalletFlow::getDeleted).eq(false)
                        .and(WalletFlow::getUserId).eq(UserContext.currentUserId())
                        .orderBy(WalletFlow::getCreateTime).desc());
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    /**
     * R-14：客户端 amount 仅作为提现申请金额，可用余额以服务端钱包账户为准。
     * 申请时原子冻结，审核通过才真正扣减，驳回解冻。
     */
    @PostMapping("/withdraw")
    @Transactional
    public Result<Withdraw> applyWithdraw(@RequestBody Withdraw request) {
        requireFundPool();
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        BigDecimal amount = request.getAmount();
        if (amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "提现金额必须大于 0");
        }
        BigDecimal normalized = amount.setScale(2, java.math.RoundingMode.HALF_UP);
        ensureWallet(userId);
        int frozen = jdbcTemplate.update(
                "UPDATE t_wallet_account SET available_amount=available_amount-?, frozen_amount=frozen_amount+?, "
                        + "update_time=NOW() WHERE user_id=? AND available_amount>=? AND deleted=0",
                normalized, normalized, userId, normalized);
        if (frozen != 1) {
            throw new BusinessException(ResultCode.CONFLICT, "可提现余额不足");
        }
        WalletAccount account = ensureWallet(userId);

        WalletFlow flow = new WalletFlow();
        flow.setUserId(userId);
        flow.setType("WITHDRAW_FREEZE");
        flow.setAmount(normalized);
        flow.setBalanceAfter(account.getAvailableAmount());
        flow.setBizNo("WITHDRAW_FREEZE");
        flow.setRemark("提现申请冻结");
        flow.setCreateTime(LocalDateTime.now());
        flow.setUpdateTime(LocalDateTime.now());
        flow.setDeleted(false);
        flowMapper.insert(flow);

        Withdraw withdraw = new Withdraw();
        withdraw.setUserId(userId);
        withdraw.setAmount(normalized);
        withdraw.setAccountInfo(request.getAccountInfo());
        withdraw.setRemark(request.getRemark());
        withdraw.setStatus("PENDING");
        withdraw.setTradeNo(null);
        withdraw.setApplyTime(LocalDateTime.now());
        withdraw.setAuditTime(null);
        withdraw.setCreateTime(LocalDateTime.now());
        withdraw.setUpdateTime(LocalDateTime.now());
        withdraw.setDeleted(false);
        withdrawMapper.insert(withdraw);
        return Result.ok(withdraw);
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/withdraws/admin")
    public Result<PageResult<Map<String, Object>>> adminWithdraws(@RequestParam(defaultValue = "1") long page,
                                                                 @RequestParam(defaultValue = "20") long size,
                                                                 @RequestParam(required = false) String status) {
        QueryWrapper qw = QueryWrapper.create().where(Withdraw::getDeleted).eq(false);
        if (status != null && !status.isBlank()) {
            qw.and(Withdraw::getStatus).eq(status);
        }
        qw.orderBy(Withdraw::getCreateTime).desc();
        Page<Withdraw> p = withdrawMapper.paginate(Page.of(page, size), qw);
        List<Long> userIds = p.getRecords().stream()
                .map(Withdraw::getUserId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        Map<Long, User> users = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectListByQuery(QueryWrapper.create().where(User::getId).in(userIds))
                        .stream()
                        .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));
        List<Map<String, Object>> rows = p.getRecords().stream().map(w -> {
            User user = w.getUserId() == null ? null : users.get(w.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", w.getId());
            row.put("userId", w.getUserId());
            row.put("userAccount", user == null ? "" : user.getAccount());
            row.put("userNickname", user == null ? "" : user.getNickname());
            row.put("amount", w.getAmount());
            row.put("status", w.getStatus());
            row.put("accountInfo", w.getAccountInfo());
            row.put("remark", w.getRemark());
            row.put("tradeNo", w.getTradeNo());
            row.put("applyTime", w.getApplyTime());
            row.put("auditTime", w.getAuditTime());
            row.put("createTime", w.getCreateTime());
            return row;
        }).toList();
        return Result.ok(new PageResult<>(rows, p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/withdraws/admin/{id}/audit")
    @Transactional
    public Result<Void> audit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Withdraw withdraw = withdrawMapper.selectOneById(id);
        if (withdraw == null || Boolean.TRUE.equals(withdraw.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "提现申请不存在");
        }
        if (!"PENDING".equals(withdraw.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该提现申请已审核");
        }
        boolean approve = Boolean.TRUE.equals(body.get("approve"));
        boolean paid = Boolean.TRUE.equals(body.get("paid"));
        BigDecimal amount = withdraw.getAmount();
        Long userId = withdraw.getUserId();
        if (userId == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "提现申请数据异常");
        }
        ensureWallet(userId);

        if (approve) {
            int deducted = jdbcTemplate.update(
                    "UPDATE t_wallet_account SET frozen_amount=frozen_amount-?, update_time=NOW() "
                            + "WHERE user_id=? AND frozen_amount>=? AND deleted=0",
                    amount, userId, amount);
            if (deducted != 1) {
                throw new BusinessException(ResultCode.CONFLICT, "冻结余额异常，无法确认提现");
            }
            WalletAccount account = ensureWallet(userId);
            WalletFlow flow = new WalletFlow();
            flow.setUserId(userId);
            flow.setType("WITHDRAW");
            flow.setAmount(amount.negate());
            flow.setBalanceAfter(account.getAvailableAmount());
            flow.setBizNo(withdraw.getTradeNo() == null ? "WITHDRAW-" + withdraw.getId() : withdraw.getTradeNo());
            flow.setRemark("提现审核通过扣减");
            flow.setCreateTime(LocalDateTime.now());
            flow.setUpdateTime(LocalDateTime.now());
            flow.setDeleted(false);
            flowMapper.insert(flow);
            withdraw.setStatus(paid ? "PAID" : "APPROVED");
        } else {
            int released = jdbcTemplate.update(
                    "UPDATE t_wallet_account SET available_amount=available_amount+?, frozen_amount=frozen_amount-?, "
                            + "update_time=NOW() WHERE user_id=? AND frozen_amount>=? AND deleted=0",
                    amount, amount, userId, amount);
            if (released != 1) {
                throw new BusinessException(ResultCode.CONFLICT, "冻结余额异常，无法驳回提现");
            }
            WalletAccount account = ensureWallet(userId);
            WalletFlow flow = new WalletFlow();
            flow.setUserId(userId);
            flow.setType("WITHDRAW_UNFREEZE");
            flow.setAmount(amount);
            flow.setBalanceAfter(account.getAvailableAmount());
            flow.setBizNo("WITHDRAW_UNFREEZE-" + withdraw.getId());
            flow.setRemark("提现驳回解冻");
            flow.setCreateTime(LocalDateTime.now());
            flow.setUpdateTime(LocalDateTime.now());
            flow.setDeleted(false);
            flowMapper.insert(flow);
            withdraw.setStatus("REJECTED");
        }
        withdraw.setTradeNo(body.get("tradeNo") == null ? null : String.valueOf(body.get("tradeNo")));
        withdraw.setAuditTime(LocalDateTime.now());
        withdraw.setUpdateTime(LocalDateTime.now());
        withdrawMapper.update(withdraw);
        return Result.ok();
    }

    private void requireFundPool() {
        if (!systemConfigService.isFundPoolEnabled()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "资金池已关闭，钱包与提现功能不可用");
        }
    }

    private WalletAccount ensureWallet(Long userId) {
        WalletAccount account = walletMapper.selectOneByQuery(QueryWrapper.create()
                .where(WalletAccount::getUserId).eq(userId)
                .and(WalletAccount::getDeleted).eq(false));
        if (account != null) {
            return account;
        }
        WalletAccount created = new WalletAccount();
        created.setUserId(userId);
        created.setAvailableAmount(BigDecimal.ZERO);
        created.setFrozenAmount(BigDecimal.ZERO);
        created.setTotalAmount(BigDecimal.ZERO);
        created.setCoinAmount(BigDecimal.ZERO);
        created.setCreateTime(LocalDateTime.now());
        created.setUpdateTime(LocalDateTime.now());
        created.setDeleted(false);
        try {
            walletMapper.insert(created);
            return created;
        } catch (Exception e) {
            // 并发首次创建：唯一索引保证只有一条账户，回读即可
            WalletAccount existing = walletMapper.selectOneByQuery(QueryWrapper.create()
                    .where(WalletAccount::getUserId).eq(userId)
                    .and(WalletAccount::getDeleted).eq(false));
            if (existing != null) {
                return existing;
            }
            throw e;
        }
    }
}
