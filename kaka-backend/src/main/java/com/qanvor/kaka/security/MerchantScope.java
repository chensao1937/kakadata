package com.qanvor.kaka.security;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.marketing.entity.Coupon;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.mapper.OrderMapper;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.product.mapper.ProductMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * 商户数据隔离作用域：ADMIN 不限制，MERCHANT 只能访问自己店铺下的数据。
 */
@Component
@RequiredArgsConstructor
public class MerchantScope {

    private final UserMapper userMapper;
    private final ProductMapper productMapper;
    private final OrderMapper orderMapper;

    public boolean isAdmin() {
        return "ADMIN".equals(UserContext.currentRole());
    }

    public boolean isMerchant() {
        return "MERCHANT".equals(UserContext.currentRole());
    }

    /**
     * ADMIN 返回 null（不限制）；MERCHANT 返回商户 ID。
     * 其他角色（如 BUYER）直接拒绝，避免历史“返回 null 放行”导致的越权。
     */
    public Long currentMerchantId() {
        if (!isAdmin() && !isMerchant()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权访问商户数据");
        }
        if (!isMerchant()) {
            return null;
        }
        Long userId = UserContext.currentUserId();
        User user = userId == null ? null : userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效");
        }
        return user.getMerchantId() != null ? user.getMerchantId() : user.getId();
    }

    /** ADMIN 返回 null（不限制）；MERCHANT 返回自己名下商品 ID，可能为空。 */
    public List<Long> currentProductIds() {
        Long merchantId = currentMerchantId();
        if (merchantId == null) {
            return null;
        }
        return productMapper.selectListByQuery(QueryWrapper.create()
                        .where(Product::getDeleted).eq(false)
                        .and(Product::getMerchantId).eq(merchantId))
                .stream().map(Product::getId).toList();
    }

    /** ADMIN 返回 null（不限制）；MERCHANT 返回自己名下订单 ID，可能为空。 */
    public List<Long> currentOrderIds() {
        List<Long> productIds = currentProductIds();
        if (productIds == null) {
            return null;
        }
        if (productIds.isEmpty()) {
            return List.of();
        }
        return orderMapper.selectListByQuery(QueryWrapper.create()
                        .where(Order::getDeleted).eq(false)
                        .and(Order::getProductId).in(productIds))
                .stream().map(Order::getId).toList();
    }

    public void ensureProductOwned(Long productId) {
        Long merchantId = currentMerchantId();
        if (merchantId == null) {
            return;
        }
        Product product = productId == null ? null : productMapper.selectOneById(productId);
        if (product == null || !merchantId.equals(product.getMerchantId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该商品");
        }
    }

    public void ensureOrderOwned(Order order) {
        Long merchantId = currentMerchantId();
        if (merchantId == null) {
            return;
        }
        Product product = order == null || order.getProductId() == null
                ? null : productMapper.selectOneById(order.getProductId());
        if (product == null || !merchantId.equals(product.getMerchantId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该订单");
        }
    }

    public void ensureOrderIdOwned(Long orderId) {
        Long merchantId = currentMerchantId();
        if (merchantId == null) {
            return;
        }
        Order order = orderId == null ? null : orderMapper.selectOneById(orderId);
        ensureOrderOwned(order);
    }

    public void ensureCouponOwned(Coupon coupon) {
        Long merchantId = currentMerchantId();
        if (merchantId == null) {
            return;
        }
        if (coupon == null || !merchantId.equals(coupon.getMerchantId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "无权操作该优惠码");
        }
    }
}
