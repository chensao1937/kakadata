package com.qanvor.kaka.modules.consent.controller;

import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.modules.consent.dto.ConsentRequest;
import com.qanvor.kaka.modules.consent.service.ConsentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** 隐私政策/敏感信息单独同意记录；注册、实名等场景由前端调用。 */
@RestController
@RequestMapping("/consents")
@RequiredArgsConstructor
public class ConsentController {

    private final ConsentService consentService;

    @PostMapping
    public Result<Void> record(@Valid @RequestBody ConsentRequest req) {
        consentService.record(req);
        return Result.ok();
    }
}
