package com.qanvor.kaka.modules.coin.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.coin.dto.CoinAccountView;
import com.qanvor.kaka.modules.coin.dto.CoinCodeGenerateRequest;
import com.qanvor.kaka.modules.coin.entity.CoinProduct;
import com.qanvor.kaka.modules.coin.entity.CoinRedeemCode;
import com.qanvor.kaka.modules.coin.mapper.CoinProductMapper;
import com.qanvor.kaka.modules.coin.mapper.CoinRedeemCodeMapper;
import com.qanvor.kaka.modules.settle.entity.WalletAccount;
import com.qanvor.kaka.modules.settle.entity.WalletFlow;
import com.qanvor.kaka.modules.settle.mapper.WalletAccountMapper;
import com.qanvor.kaka.modules.settle.mapper.WalletFlowMapper;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * 卡币账户、兑换码与卡币支付。卡币余额独立存放于 t_wallet_account.coin_amount，
 * 不影响卖家可提现余额 available_amount。
 */
@Service
@RequiredArgsConstructor
public class CoinService {

    private static final String CODE_ALPHABET = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";

    private final WalletAccountMapper walletMapper;
    private final WalletFlowMapper flowMapper;
    private final CoinProductMapper productMapper;
    private final CoinRedeemCodeMapper redeemCodeMapper;
    private final SystemConfigService systemConfigService;
    private final SecureRandom secureRandom = new SecureRandom();

    /** 用户侧卡币能力统一受开关控制；关闭时保持原有在线/线下支付链路不变。 */
    public void requireCoinPayEnabled() {
        if (!systemConfigService.isCoinPayEnabled()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "卡币支付已关闭");
        }
    }

    public CoinAccountView account(Long userId, long page, long size) {
        requireCoinPayEnabled();
        Long currentUserId = requireUserId(userId);
        WalletAccount account = ensureWallet(currentUserId);

        Map<String, Object> totals = flowMapper.sumCoinFlows(currentUserId);
        BigDecimal coinInTotal = totals.get("coinInTotal") == null
                ? BigDecimal.ZERO : new BigDecimal(totals.get("coinInTotal").toString());
        BigDecimal coinOutTotal = totals.get("coinOutTotal") == null
                ? BigDecimal.ZERO : new BigDecimal(totals.get("coinOutTotal").toString());

        Page<WalletFlow> flowPage = flowMapper.paginate(Page.of(page, size), QueryWrapper.create()
                .where(WalletFlow::getDeleted).eq(false)
                .and(WalletFlow::getUserId).eq(currentUserId)
                .and(WalletFlow::getType).in("COIN_REDEEM", "COIN_PAY", "COIN_REFUND")
                .orderBy(WalletFlow::getCreateTime).desc());

        CoinAccountView view = new CoinAccountView();
        view.setCoinAmount(account.getCoinAmount());
        view.setAvailableAmount(account.getAvailableAmount());
        view.setFrozenAmount(account.getFrozenAmount());
        view.setTotalAmount(account.getTotalAmount());
        view.setCoinInTotal(coinInTotal);
        view.setCoinOutTotal(coinOutTotal);
        view.setFlows(flowPage.getRecords());
        view.setFlowPage(new PageResult<>(flowPage.getRecords(), flowPage.getTotalRow(), page, size));
        return view;
    }

    /** 输入兑换码直接增加卡币余额；兑换码一次性核销，并发兑换只有一个请求成功。 */
    @Transactional
    public void redeem(Long userId, String code) {
        requireCoinPayEnabled();
        Long currentUserId = requireUserId(userId);
        String normalized = code == null ? "" : code.trim().toUpperCase(Locale.ROOT);
        if (normalized.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请输入兑换码");
        }
        CoinRedeemCode record = redeemCodeMapper.selectOneByQuery(QueryWrapper.create()
                .where(CoinRedeemCode::getCode).eq(normalized)
                .and(CoinRedeemCode::getDeleted).eq(false));
        if (record == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "兑换码不存在");
        }
        int consumed = redeemCodeMapper.consume(record.getId());
        if (consumed != 1) {
            throw new BusinessException(ResultCode.CONFLICT, "兑换码已使用、已过期或已禁用");
        }
        BigDecimal amount = normalizeAmount(record.getCoinAmount());
        ensureWallet(currentUserId);
        int credited = walletMapper.creditCoin(currentUserId, amount);
        if (credited != 1) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "卡币账户更新失败");
        }
        WalletAccount account = ensureWallet(currentUserId);
        writeFlow(currentUserId, null, "COIN_REDEEM", amount,
                account.getCoinAmount(), normalized, "兑换码兑换卡币");
    }

    /** 下单预额支付：原子扣减卡币余额，余额不足时订单创建整体回滚。 */
    @Transactional
    public void debitForOrder(Long userId, Long orderId, String orderNo, BigDecimal amount) {
        requireCoinPayEnabled();
        Long currentUserId = requireUserId(userId);
        BigDecimal normalized = normalizeAmount(amount);
        ensureWallet(currentUserId);
        int deducted = walletMapper.debitCoin(currentUserId, normalized);
        if (deducted != 1) {
            throw new BusinessException(ResultCode.CONFLICT, "卡币余额不足，请先兑换卡币");
        }
        WalletAccount account = ensureWallet(currentUserId);
        String bizNo = "COIN-" + orderNo;
        writeFlow(currentUserId, orderId, "COIN_PAY", normalized.negate(),
                account.getCoinAmount(), bizNo, "卡币支付订单 " + orderNo);
    }

    /** 卡币订单审核退款时回款；退款仍可执行，不受卡币支付开关当前状态影响。 */
    @Transactional
    public void refundForOrder(Long userId, Long orderId, String orderNo, BigDecimal amount) {
        if (userId == null || amount == null || amount.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }
        BigDecimal normalized = normalizeAmount(amount);
        ensureWallet(userId);
        int credited = walletMapper.creditCoin(userId, normalized);
        if (credited != 1) {
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "卡币退款入账失败");
        }
        WalletAccount account = ensureWallet(userId);
        String bizNo = "COIN_REFUND-" + orderNo;
        writeFlow(userId, orderId, "COIN_REFUND", normalized,
                account.getCoinAmount(), bizNo, "卡币订单退款 " + orderNo);
    }

    public PageResult<CoinRedeemCode> adminList(long page, long size, String status, Long productId, Boolean redeemed) {
        QueryWrapper query = QueryWrapper.create()
                .where(CoinRedeemCode::getDeleted).eq(false);
        if (status != null && !status.isBlank()) {
            query.and(CoinRedeemCode::getStatus).eq(normalizeStatus(status));
        }
        if (productId != null) {
            query.and(CoinRedeemCode::getProductId).eq(productId);
        }
        if (redeemed != null) {
            if (redeemed) {
                query.and(CoinRedeemCode::getUsedCount).gt(0);
            } else {
                query.and(CoinRedeemCode::getUsedCount).eq(0);
            }
        }
        query.orderBy(CoinRedeemCode::getCreateTime).desc();
        Page<CoinRedeemCode> result = redeemCodeMapper.paginate(Page.of(page, size), query);
        List<CoinRedeemCode> records = result.getRecords().stream()
                .peek(code -> code.setRedeemed(code.getUsedCount() != null && code.getUsedCount() > 0))
                .toList();
        return new PageResult<>(records, result.getTotalRow(), page, size);
    }

    /** 按产品导出可上货兑换码：仅未使用、未过期且启用的码，前端一行一个复制。 */
    public List<CoinRedeemCode> exportCodes(Long productId, String status) {
        QueryWrapper query = QueryWrapper.create()
                .where(CoinRedeemCode::getDeleted).eq(false)
                .and(CoinRedeemCode::getStatus).eq(
                        status == null || status.isBlank() ? "ENABLE" : normalizeStatus(status));
        if (productId != null) {
            query.and(CoinRedeemCode::getProductId).eq(productId);
        }
        query.orderBy(CoinRedeemCode::getCreateTime).desc();
        LocalDateTime now = LocalDateTime.now();
        List<CoinRedeemCode> available = new ArrayList<>();
        for (CoinRedeemCode code : redeemCodeMapper.selectListByQuery(query)) {
            int used = code.getUsedCount() == null ? 0 : code.getUsedCount();
            int total = code.getTotalCount() == null ? 1 : code.getTotalCount();
            if (used >= total) {
                continue;
            }
            if (code.getExpireTime() != null && !code.getExpireTime().isAfter(now)) {
                continue;
            }
            available.add(code);
        }
        return available;
    }

    /** 管理员批量生成兑换码，供链动小铺等外部渠道发放。 */
    @Transactional
    public List<CoinRedeemCode> generateCodes(CoinCodeGenerateRequest request) {
        if (request.getProductId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择卡币产品");
        }
        CoinProduct product = productMapper.selectOneById(request.getProductId());
        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "卡币产品不存在");
        }
        if (!"ENABLE".equals(product.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "卡币产品已禁用，无法生成兑换码");
        }
        BigDecimal amount = normalizeAmount(product.getCoinAmount());
        int count = request.getCount() == null ? 1 : request.getCount();
        if (count < 1 || count > 1000) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "生成数量需在 1-1000 之间");
        }
        if (request.getExpireTime() != null && request.getExpireTime().isBefore(LocalDateTime.now())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "过期时间不能早于当前时间");
        }
        LocalDateTime now = LocalDateTime.now();
        List<CoinRedeemCode> codes = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CoinRedeemCode code = new CoinRedeemCode();
            code.setCode(generateCode());
            code.setProductId(product.getId());
            code.setProductName(product.getName());
            code.setCoinAmount(amount);
            code.setTotalCount(1);
            code.setUsedCount(0);
            code.setStatus("ENABLE");
            code.setExpireTime(request.getExpireTime());
            code.setRemark(request.getRemark() == null ? null : request.getRemark().trim());
            code.setCreateTime(now);
            code.setUpdateTime(now);
            code.setDeleted(false);
            redeemCodeMapper.insert(code);
            codes.add(code);
        }
        return codes;
    }

    @Transactional
    public void updateStatus(Long id, String status) {
        String normalized = normalizeStatus(status);
        CoinRedeemCode code = redeemCodeMapper.selectOneById(id);
        if (code == null || Boolean.TRUE.equals(code.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "兑换码不存在");
        }
        code.setStatus(normalized);
        code.setUpdateTime(LocalDateTime.now());
        redeemCodeMapper.update(code);
    }

    public List<CoinProduct> adminProducts() {
        return productMapper.selectListByQuery(QueryWrapper.create()
                .where(CoinProduct::getDeleted).eq(false)
                .orderBy(CoinProduct::getCreateTime).desc());
    }

    /** 新增或编辑卡币产品；产品上的可兑换卡币数决定生成兑换码时的面额。 */
    @Transactional
    public CoinProduct saveProduct(CoinProduct request) {
        String name = request.getName() == null ? "" : request.getName().trim();
        if (name.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请输入产品名称");
        }
        BigDecimal price = request.getPrice() == null ? BigDecimal.ZERO
                : request.getPrice().setScale(2, RoundingMode.HALF_UP);
        if (price.compareTo(BigDecimal.ZERO) < 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "价格不能小于 0");
        }
        BigDecimal coinAmount = normalizeAmount(request.getCoinAmount());
        LocalDateTime now = LocalDateTime.now();
        String cover = request.getCover() == null ? null : request.getCover().trim();
        String remark = request.getRemark() == null ? null : request.getRemark().trim();

        if (request.getId() == null) {
            CoinProduct created = new CoinProduct();
            created.setName(name);
            created.setCover(cover);
            created.setPrice(price);
            created.setCoinAmount(coinAmount);
            created.setRemark(remark);
            created.setStatus("ENABLE");
            created.setCreateTime(now);
            created.setUpdateTime(now);
            created.setDeleted(false);
            productMapper.insert(created);
            return created;
        }

        CoinProduct existing = productMapper.selectOneById(request.getId());
        if (existing == null || Boolean.TRUE.equals(existing.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "卡币产品不存在");
        }
        existing.setName(name);
        existing.setCover(cover);
        existing.setPrice(price);
        existing.setCoinAmount(coinAmount);
        existing.setRemark(remark);
        existing.setStatus(normalizeStatus(existing.getStatus() == null ? "ENABLE" : existing.getStatus()));
        existing.setUpdateTime(now);
        productMapper.update(existing);
        return existing;
    }

    @Transactional
    public void updateProductStatus(Long id, String status) {
        CoinProduct product = productMapper.selectOneById(id);
        if (product == null || Boolean.TRUE.equals(product.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "卡币产品不存在");
        }
        product.setStatus(normalizeStatus(status));
        product.setUpdateTime(LocalDateTime.now());
        productMapper.update(product);
    }

    private String normalizeStatus(String status) {
        String normalized = status == null ? "" : status.trim().toUpperCase(Locale.ROOT);
        if (!"ENABLE".equals(normalized) && !"DISABLE".equals(normalized)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 ENABLE 或 DISABLE");
        }
        return normalized;
    }

    private Long requireUserId(Long userId) {
        if (userId == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请先登录");
        }
        return userId;
    }

    private BigDecimal normalizeAmount(BigDecimal amount) {
        if (amount == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "卡币数量不能为空");
        }
        BigDecimal normalized = amount.setScale(2, RoundingMode.HALF_UP);
        if (normalized.compareTo(BigDecimal.ZERO) <= 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "卡币数量必须大于 0");
        }
        return normalized;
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
            WalletAccount existing = walletMapper.selectOneByQuery(QueryWrapper.create()
                    .where(WalletAccount::getUserId).eq(userId)
                    .and(WalletAccount::getDeleted).eq(false));
            if (existing != null) {
                return existing;
            }
            throw e;
        }
    }

    private void writeFlow(Long userId, Long orderId, String type, BigDecimal amount,
                           BigDecimal balanceAfter, String bizNo, String remark) {
        LocalDateTime now = LocalDateTime.now();
        WalletFlow flow = new WalletFlow();
        flow.setUserId(userId);
        flow.setOrderId(orderId);
        flow.setType(type);
        flow.setAmount(amount);
        flow.setBalanceAfter(balanceAfter);
        flow.setBizNo(bizNo);
        flow.setRemark(remark);
        flow.setCreateTime(now);
        flow.setUpdateTime(now);
        flow.setDeleted(false);
        flowMapper.insert(flow);
    }

    private String generateCode() {
        StringBuilder builder = new StringBuilder("KK");
        for (int i = 0; i < 10; i++) {
            builder.append(CODE_ALPHABET.charAt(secureRandom.nextInt(CODE_ALPHABET.length())));
        }
        return builder.toString();
    }
}
