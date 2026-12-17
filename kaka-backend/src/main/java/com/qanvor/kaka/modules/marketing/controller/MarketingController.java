package com.qanvor.kaka.modules.marketing.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.marketing.entity.CommissionRecord;
import com.qanvor.kaka.modules.marketing.entity.Coupon;
import com.qanvor.kaka.modules.marketing.mapper.CommissionRecordMapper;
import com.qanvor.kaka.modules.marketing.mapper.CouponMapper;
import com.qanvor.kaka.security.MerchantScope;
import com.qanvor.kaka.security.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;

@RestController
@RequestMapping("/marketing")
@RequiredArgsConstructor
public class MarketingController {

    private final CouponMapper couponMapper;
    private final CommissionRecordMapper commissionMapper;
    private final MerchantScope merchantScope;

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/coupons")
    public Result<PageResult<Coupon>> coupons(@RequestParam(defaultValue = "1") long page,
                                            @RequestParam(defaultValue = "20") long size) {
        QueryWrapper qw = QueryWrapper.create().where(Coupon::getDeleted).eq(false);
        Long merchantId = merchantScope.currentMerchantId();
        if (merchantId != null) {
            qw.and(Coupon::getMerchantId).eq(merchantId);
        }
        qw.orderBy(Coupon::getCreateTime).desc();
        Page<Coupon> p = couponMapper.paginate(Page.of(page, size), qw);
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/coupons")
    public Result<Coupon> createCoupon(@RequestBody Coupon coupon) {
        Long merchantId = merchantScope.currentMerchantId();
        if (merchantId != null) {
            coupon.setMerchantId(merchantId);
        }
        coupon.setUsedCount(0);
        coupon.setCreateTime(LocalDateTime.now());
        coupon.setUpdateTime(LocalDateTime.now());
        coupon.setDeleted(false);
        couponMapper.insert(coupon);
        return Result.ok(coupon);
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PutMapping("/coupons")
    public Result<Coupon> updateCoupon(@RequestBody Coupon coupon) {
        Coupon existing = coupon.getId() == null ? null : couponMapper.selectOneById(coupon.getId());
        merchantScope.ensureCouponOwned(existing);
        if (existing != null) {
            coupon.setMerchantId(existing.getMerchantId());
        }
        coupon.setUpdateTime(LocalDateTime.now());
        couponMapper.update(coupon);
        return Result.ok(coupon);
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @DeleteMapping("/coupons/{id}")
    public Result<Void> deleteCoupon(@PathVariable Long id) {
        Coupon coupon = couponMapper.selectOneById(id);
        merchantScope.ensureCouponOwned(coupon);
        if (coupon != null) {
            coupon.setDeleted(true);
            coupon.setUpdateTime(LocalDateTime.now());
            couponMapper.update(coupon);
        }
        return Result.ok();
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/commissions")
    public Result<PageResult<CommissionRecord>> commissions(@RequestParam(defaultValue = "1") long page,
                                                          @RequestParam(defaultValue = "20") long size) {
        QueryWrapper qw = QueryWrapper.create().where(CommissionRecord::getDeleted).eq(false);
        List<Long> scopedOrderIds = merchantScope.currentOrderIds();
        if (scopedOrderIds != null) {
            if (scopedOrderIds.isEmpty()) {
                return Result.ok(new PageResult<>(List.of(), 0, page, size));
            }
            qw.and(CommissionRecord::getOrderId).in(scopedOrderIds);
        }
        qw.orderBy(CommissionRecord::getCreateTime).desc();
        Page<CommissionRecord> p = commissionMapper.paginate(Page.of(page, size), qw);
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }
}
