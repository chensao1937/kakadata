package com.qanvor.kaka.modules.consent.service;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.consent.dto.ConsentRequest;
import com.qanvor.kaka.modules.consent.entity.Consent;
import com.qanvor.kaka.modules.consent.mapper.ConsentMapper;
import com.qanvor.kaka.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ConsentService {

    private final ConsentMapper consentMapper;
    private final UserMapper userMapper;

    /** 记录一次同意/拒绝；已登录使用 UserContext，未登录用 identifier 关联邮箱。 */
    @Transactional
    public void record(ConsentRequest req) {
        Long userId = UserContext.currentUserId();
        String identifier = req.getIdentifier() == null ? null : req.getIdentifier().trim().toLowerCase(Locale.ROOT);
        if (userId == null && (identifier == null || identifier.isBlank())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请先登录或提供账号标识");
        }
        if (userId == null) {
            User user = userMapper.selectOneByQuery(QueryWrapper.create()
                    .where(User::getEmail).eq(identifier)
                    .and(User::getDeleted).eq(false));
            if (user != null) {
                userId = user.getId();
            }
        }
        Consent consent = new Consent();
        consent.setUserId(userId);
        consent.setIdentifier(userId == null ? identifier : null);
        consent.setPolicyVersion(req.getPolicyVersion().trim());
        consent.setScene(req.getScene().trim().toUpperCase(Locale.ROOT));
        consent.setAgreed(req.getAgreed() == null || req.getAgreed());
        consent.setConsentTime(LocalDateTime.now());
        consent.setCreateTime(LocalDateTime.now());
        consent.setUpdateTime(LocalDateTime.now());
        consent.setDeleted(false);
        consentMapper.insert(consent);
    }
}
