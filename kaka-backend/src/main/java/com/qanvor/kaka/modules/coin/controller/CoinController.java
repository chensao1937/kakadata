package com.qanvor.kaka.modules.coin.controller;

import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.coin.dto.CoinAccountView;
import com.qanvor.kaka.modules.coin.dto.CoinCodeGenerateRequest;
import com.qanvor.kaka.modules.coin.dto.CoinRedeemRequest;
import com.qanvor.kaka.modules.coin.entity.CoinProduct;
import com.qanvor.kaka.modules.coin.entity.CoinRedeemCode;
import com.qanvor.kaka.modules.coin.service.CoinService;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/coin")
@RequiredArgsConstructor
public class CoinController {

    private final CoinService coinService;

    /** 登录用户卡币账户：余额、累计兑换/消费与分页卡币流水。 */
    @GetMapping("/account")
    public Result<CoinAccountView> account(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "5") long size) {
        return Result.ok(coinService.account(UserContext.currentUserId(), page, size));
    }

    /** 输入兑换码直接增加卡币余额。 */
    @PostMapping("/redeem")
    public Result<Void> redeem(@RequestBody CoinRedeemRequest request) {
        coinService.redeem(UserContext.currentUserId(), request.getCode());
        return Result.ok();
    }

    /** 管理端卡币产品列表，左侧产品点击后筛选右侧兑换码。 */
    @RequireRole({"ADMIN"})
    @GetMapping("/admin/products")
    public Result<List<CoinProduct>> adminProducts() {
        return Result.ok(coinService.adminProducts());
    }

    /** 新增或编辑卡币产品；产品名称、封面、价格、备注与状态均可维护。 */
    @RequireRole({"ADMIN"})
    @PostMapping("/admin/products")
    public Result<CoinProduct> saveProduct(@RequestBody CoinProduct product) {
        return Result.ok(coinService.saveProduct(product));
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/admin/products/{id}/status")
    public Result<Void> updateProductStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        coinService.updateProductStatus(id, body.get("status") == null ? null : body.get("status").toString());
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/admin/redeem-codes")
    public Result<PageResult<CoinRedeemCode>> adminList(
            @RequestParam(defaultValue = "1") long page,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long productId,
            @RequestParam(required = false) Boolean redeemed) {
        return Result.ok(coinService.adminList(page, size, status, productId, redeemed));
    }

    /** 按卡币产品导出可上货兑换码，前端直接一行一个复制。 */
    @RequireRole({"ADMIN"})
    @GetMapping("/admin/redeem-codes/export")
    public Result<List<CoinRedeemCode>> exportCodes(
            @RequestParam Long productId,
            @RequestParam(required = false) String status) {
        return Result.ok(coinService.exportCodes(productId, status));
    }

    /** 批量生成兑换码，供链动小铺等外部渠道发放。 */
    @RequireRole({"ADMIN"})
    @PostMapping("/admin/redeem-codes")
    public Result<List<CoinRedeemCode>> generateCodes(@RequestBody CoinCodeGenerateRequest request) {
        return Result.ok(coinService.generateCodes(request));
    }

    @RequireRole({"ADMIN"})
    @PutMapping("/admin/redeem-codes/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        coinService.updateStatus(id, body.get("status") == null ? null : body.get("status").toString());
        return Result.ok();
    }
}
