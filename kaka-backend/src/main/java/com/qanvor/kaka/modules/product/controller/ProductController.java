package com.qanvor.kaka.modules.product.controller;

import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.product.dto.ProductSaveRequest;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.product.service.ProductService;
import com.qanvor.kaka.security.RequireRole;
import jakarta.validation.Valid;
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
import org.springframework.web.multipart.MultipartFile;

import java.util.LinkedHashMap;
import java.util.Map;

@RestController
@RequestMapping("/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductService productService;

    /** 前台公开商品列表 */
    @GetMapping("/public")
    public Result<PageResult<ProductService.PublicProductView>> publicList(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size,
                                                 @RequestParam(required = false) Long categoryId,
                                                 @RequestParam(required = false) String keyword) {
        return Result.ok(productService.pagePublic(page, size, categoryId, keyword));
    }

    /** 公开详情：ON_SHELF + APPROVED 过滤，DTO 剔除 packageUrl/externalLink。 */
    @GetMapping("/public/{id}")
    public Result<ProductService.PublicProductView> publicDetail(@PathVariable Long id) {
        return Result.ok(productService.getPublic(id));
    }

    /** 管理端 / 商户商品列表 */
    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/admin")
    public Result<PageResult<Product>> adminList(@RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size,
                                                 @RequestParam(required = false) Long merchantId,
                                                 @RequestParam(required = false) Long categoryId,
                                                 @RequestParam(required = false) String keyword,
                                                 @RequestParam(required = false) String auditStatus) {
        return Result.ok(productService.pageAdmin(page, size, merchantId, categoryId, keyword, auditStatus));
    }

    /** 数字产品 / 应用软件私有压缩包上传 */
    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin/package/upload")
    public Result<Map<String, String>> uploadPackage(@RequestParam Long categoryId,
                                                     @RequestParam("file") MultipartFile file) {
        Map<String, String> data = new LinkedHashMap<>();
        data.put("url", productService.uploadPackage(categoryId, file));
        return Result.ok(data);
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin")
    public Result<Product> create(@Valid @RequestBody ProductSaveRequest req) {
        return Result.ok(productService.create(req));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PutMapping("/admin")
    public Result<Product> update(@Valid @RequestBody ProductSaveRequest req) {
        return Result.ok(productService.update(req));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin/{id}/status")
    public Result<Void> changeStatus(@PathVariable Long id, @RequestBody Map<String, String> body) {
        productService.changeStatus(id, body.get("status"));
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @PostMapping("/admin/{id}/audit")
    public Result<Void> audit(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        boolean approve = Boolean.TRUE.equals(body.get("approve"));
        productService.audit(id, approve, (String) body.get("reason"));
        return Result.ok();
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @DeleteMapping("/admin/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        productService.delete(id);
        return Result.ok();
    }
}
