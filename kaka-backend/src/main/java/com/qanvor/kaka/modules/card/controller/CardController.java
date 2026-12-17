package com.qanvor.kaka.modules.card.controller;

import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.card.entity.CardBatch;
import com.qanvor.kaka.modules.card.entity.CardSecret;
import com.qanvor.kaka.modules.card.service.CardService;
import com.qanvor.kaka.security.RequireRole;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/cards")
@RequiredArgsConstructor
public class CardController {

    private final CardService cardService;

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/import")
    public Result<CardBatch> importCards(@RequestBody Map<String, Object> body) {
        Long productId = Long.valueOf(String.valueOf(body.get("productId")));
        String content = String.valueOf(body.get("content"));
        String remark = body.get("remark") == null ? null : String.valueOf(body.get("remark"));
        return Result.ok(cardService.importCards(productId, content, remark));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/batches")
    public Result<PageResult<CardBatch>> batches(@RequestParam(required = false) Long productId,
                                                 @RequestParam(defaultValue = "1") long page,
                                                 @RequestParam(defaultValue = "20") long size) {
        return Result.ok(cardService.batchList(productId, page, size));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping
    public Result<PageResult<CardSecret>> cards(@RequestParam(required = false) Long productId,
                                                @RequestParam(required = false) Long batchId,
                                                @RequestParam(required = false) String status,
                                                @RequestParam(defaultValue = "1") long page,
                                                @RequestParam(defaultValue = "20") long size) {
        return Result.ok(cardService.cardList(productId, batchId, status, page, size));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/{id}/recycle")
    public Result<Void> recycle(@PathVariable Long id) {
        cardService.recycle(id);
        return Result.ok();
    }
}
