package com.qanvor.kaka.modules.card.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.common.util.AesUtil;
import com.qanvor.kaka.modules.card.entity.CardBatch;
import com.qanvor.kaka.modules.card.entity.CardSecret;
import com.qanvor.kaka.modules.card.mapper.CardBatchMapper;
import com.qanvor.kaka.modules.card.mapper.CardSecretMapper;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.mapper.OrderMapper;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.product.mapper.ProductMapper;
import com.qanvor.kaka.security.MerchantScope;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class CardService {

    private final CardBatchMapper batchMapper;
    private final CardSecretMapper secretMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;
    private final MerchantScope merchantScope;

    @Transactional
    public CardBatch importCards(Long productId, String content, String remark) {
        Product product = productMapper.selectOneById(productId);
        if (product == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "商品不存在");
        }
        merchantScope.ensureProductOwned(productId);
        Set<String> plainSet = new LinkedHashSet<>();
        for (String line : content.split("\\r?\\n")) {
            String plain = line == null ? "" : line.trim();
            if (!plain.isEmpty()) {
                plainSet.add(plain);
            }
        }
        if (plainSet.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "未导入有效卡密");
        }

        CardBatch batch = new CardBatch();
        batch.setProductId(productId);
        batch.setMerchantId(product.getMerchantId());
        batch.setBatchNo("B" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss")));
        batch.setCardCount(plainSet.size());
        batch.setRemark(remark);
        batch.setCreateTime(LocalDateTime.now());
        batch.setUpdateTime(LocalDateTime.now());
        batch.setDeleted(false);
        batchMapper.insert(batch);

        LocalDateTime now = LocalDateTime.now();
        for (String plain : plainSet) {
            CardSecret secret = new CardSecret();
            secret.setBatchId(batch.getId());
            secret.setProductId(productId);
            secret.setCardCipher(AesUtil.encrypt(plain));
            secret.setStatus("UNSOLD");
            secret.setCreateTime(now);
            secret.setUpdateTime(now);
            secret.setDeleted(false);
            secretMapper.insert(secret);
        }
        refreshStock(productId);
        return batch;
    }

    public PageResult<CardBatch> batchList(Long productId, long pageNum, long pageSize) {
        QueryWrapper qw = QueryWrapper.create().where(CardBatch::getDeleted).eq(false);
        Long merchantId = merchantScope.currentMerchantId();
        if (merchantId != null) {
            qw.and(CardBatch::getMerchantId).eq(merchantId);
        }
        if (productId != null) {
            qw.and(CardBatch::getProductId).eq(productId);
        }
        qw.orderBy(CardBatch::getCreateTime).desc();
        Page<CardBatch> page = batchMapper.paginate(Page.of(pageNum, pageSize), qw);
        return new PageResult<>(page.getRecords(), page.getTotalRow(), pageNum, pageSize);
    }

    public PageResult<CardSecret> cardList(Long productId, Long batchId, String status, long pageNum, long pageSize) {
        QueryWrapper qw = QueryWrapper.create().where(CardSecret::getDeleted).eq(false);
        List<Long> ownedProductIds = merchantScope.currentProductIds();
        if (ownedProductIds != null) {
            if (ownedProductIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, pageNum, pageSize);
            }
            qw.and(CardSecret::getProductId).in(ownedProductIds);
        }
        if (productId != null) {
            qw.and(CardSecret::getProductId).eq(productId);
        }
        if (batchId != null) {
            qw.and(CardSecret::getBatchId).eq(batchId);
        }
        if (status != null && !status.isBlank()) {
            qw.and(CardSecret::getStatus).eq(status);
        }
        qw.orderBy(CardSecret::getId).desc();
        Page<CardSecret> page = secretMapper.paginate(Page.of(pageNum, pageSize), qw);
        // 列表不返回明文，仅展示脱敏后片段
        page.getRecords().forEach(c -> c.setCardCipher(mask(AesUtil.decryptOrNull(c.getCardCipher()))));
        List<Long> orderIds = page.getRecords().stream()
                .map(CardSecret::getOrderId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        if (!orderIds.isEmpty()) {
            Map<Long, String> orderNoMap = new HashMap<>();
            orderMapper.selectListByQuery(QueryWrapper.create().where(Order::getId).in(orderIds))
                    .forEach(o -> orderNoMap.put(o.getId(), o.getOrderNo()));
            page.getRecords().forEach(c -> c.setOrderNo(orderNoMap.get(c.getOrderId())));
        }
        return new PageResult<>(page.getRecords(), page.getTotalRow(), pageNum, pageSize);
    }

    /**
     * 为订单原子分配卡密；返回解密后的明文卡密列表。
     */
    @Transactional
    public List<String> allocate(Long productId, Long orderId, int count) {
        List<String> plainList = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            CardSecret card = pickOneUnsold(productId);
            if (card == null) {
                throw new BusinessException(ResultCode.CONFLICT, "商品库存不足");
            }
            boolean updated = UpdateChain.of(secretMapper)
                    .set(CardSecret::getStatus, "SOLD")
                    .set(CardSecret::getOrderId, orderId)
                    .set(CardSecret::getSoldTime, LocalDateTime.now())
                    .where(CardSecret::getId).eq(card.getId())
                    .and(CardSecret::getStatus).eq("UNSOLD")
                    .update();
            if (!updated) {
                i--;
                continue;
            }
            plainList.add(AesUtil.decrypt(card.getCardCipher()));
        }
        refreshStock(productId);
        return plainList;
    }

    /**
     * 兼容旧调用名的退款回收入口。
     * R-08：退款审核通过时卡密只能进入 REFUND_RECOVERED，绝不回到 UNSOLD。
     */
    @Transactional
    public void releaseByOrder(Long orderId) {
        markRefundRecoveredByOrder(orderId);
    }

    /** 订单是否存在已交付卡密（含已使用/已回收状态），用于退款限制判定。 */
    public boolean hasDeliveredCards(Long orderId) {
        if (orderId == null) {
            return false;
        }
        Long count = secretMapper.selectCountByQuery(QueryWrapper.create()
                .where(CardSecret::getOrderId).eq(orderId)
                .and(CardSecret::getStatus).in("SOLD", "USED", "REFUND_RECOVERED", "VOID"));
        return count != null && count > 0;
    }

    /** 退款通过：已售卡密统一置 REFUND_RECOVERED，并刷新涉及商品的库存。 */
    @Transactional
    public void markRefundRecoveredByOrder(Long orderId) {
        if (orderId == null) {
            return;
        }
        List<Long> productIds = secretMapper.selectListByQuery(QueryWrapper.create()
                        .where(CardSecret::getOrderId).eq(orderId)
                        .and(CardSecret::getStatus).in("SOLD", "USED", "FROZEN"))
                .stream().map(CardSecret::getProductId).filter(java.util.Objects::nonNull).distinct().toList();
        UpdateChain.of(secretMapper)
                .set(CardSecret::getStatus, "REFUND_RECOVERED")
                .where(CardSecret::getOrderId).eq(orderId)
                .and(CardSecret::getStatus).in("SOLD", "USED", "FROZEN")
                .update();
        productIds.forEach(this::refreshStock);
    }

    @Transactional
    public void recycle(Long cardId) {
        CardSecret card = secretMapper.selectOneById(cardId);
        if (card == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "卡密不存在");
        }
        merchantScope.ensureProductOwned(card.getProductId());
        UpdateChain.of(secretMapper)
                .set(CardSecret::getStatus, "REFUND_RECOVERED")
                .where(CardSecret::getId).eq(cardId)
                .update();
        refreshStock(card.getProductId());
    }

    private CardSecret pickOneUnsold(Long productId) {
        QueryWrapper qw = QueryWrapper.create()
                .where(CardSecret::getProductId).eq(productId)
                .and(CardSecret::getStatus).eq("UNSOLD")
                .orderBy(CardSecret::getId).asc();
        return secretMapper.selectOneByQuery(qw);
    }

    private void refreshStock(Long productId) {
        long unsold = secretMapper.selectCountByQuery(
                QueryWrapper.create().where(CardSecret::getProductId).eq(productId)
                        .and(CardSecret::getStatus).eq("UNSOLD"));
        Product product = productMapper.selectOneById(productId);
        if (product != null) {
            product.setStock((int) unsold);
            productMapper.update(product);
        }
    }

    private String mask(String plain) {
        if (plain == null) {
            return "";
        }
        if (plain.length() <= 4) {
            return "****";
        }
        return plain.substring(0, 2) + "****" + plain.substring(plain.length() - 2);
    }
}
