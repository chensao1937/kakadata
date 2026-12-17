package com.qanvor.kaka.modules.shop.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.common.util.AesUtil;
import com.qanvor.kaka.common.util.PiiUtil;
import com.qanvor.kaka.modules.auth.dto.ChinaIdCardValidator;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.shop.dto.AdminShopCreateRequest;
import com.qanvor.kaka.modules.shop.dto.ShopApplyRequest;
import com.qanvor.kaka.modules.shop.dto.ShopQrUpdateRequest;
import com.qanvor.kaka.modules.shop.entity.ShopApplication;
import com.qanvor.kaka.modules.shop.mapper.ShopApplicationMapper;
import com.qanvor.kaka.modules.system.entity.OperationLog;
import com.qanvor.kaka.modules.system.mapper.OperationLogMapper;
import com.qanvor.kaka.security.UserContext;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class ShopApplicationService {

    private final ShopApplicationMapper applicationMapper;
    private final UserMapper userMapper;
    private final OperationLogMapper operationLogMapper;

    public void apply(Long userId, ShopApplyRequest req) {
        User user = userMapper.selectOneById(userId);
        if (user == null) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "登录状态无效，请重新登录");
        }
        if (!"BUYER".equals(user.getRole())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "当前账号无需申请开铺");
        }
        ShopApplication latest = latest(userId);
        if (latest != null && !"REJECTED".equals(latest.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "已有开铺申请正在处理或已通过");
        }

        String shopName = req.getShopName() == null ? "" : req.getShopName().trim();
        if (shopName.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "店铺名称不能为空");
        }
        String realName = trimToNull(req.getRealName());
        if (realName == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "真实姓名不能为空");
        }
        String idCard = trimToNull(req.getIdCard());
        if (idCard == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "身份证号不能为空");
        }
        if (!ChinaIdCardValidator.isValid(idCard)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "身份证号格式或校验位不正确");
        }
        String contactPhone = trimToNull(req.getContactPhone());
        if (contactPhone != null && !contactPhone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "联系电话格式不正确");
        }

        LocalDateTime now = LocalDateTime.now();
        ShopApplication application = new ShopApplication();
        application.setUserId(userId);
        application.setShopName(shopName);
        application.setContactName(trimToNull(req.getContactName()));
        application.setContactPhone(contactPhone);
        application.setBusinessScope(trimToNull(req.getBusinessScope()));
        application.setRealName(AesUtil.encrypt(realName));
        application.setIdCard(AesUtil.encrypt(idCard));
        application.setRemark(trimToNull(req.getRemark()));
        application.setWechatQr(trimToNull(req.getWechatQr()));
        application.setAlipayQr(trimToNull(req.getAlipayQr()));
        application.setStatus("PENDING");
        application.setCreateTime(now);
        application.setUpdateTime(now);
        application.setDeleted(false);
        applicationMapper.insert(application);
    }

    /** 管理员直接新增店铺：绑定已有会员，写入已通过申请并升级为商户。 */
    @Transactional
    public void adminCreate(AdminShopCreateRequest req) {
        String account = req.getAccount() == null ? "" : req.getAccount().trim().toLowerCase(Locale.ROOT);
        User user = userMapper.selectOneByQuery(QueryWrapper.create()
                .where(User::getAccount).eq(account)
                .and(User::getDeleted).eq(false));
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "关联会员账号不存在");
        }
        if (!"BUYER".equals(user.getRole())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "该账号不是会员，无法新增店铺");
        }
        ShopApplication latest = latest(user.getId());
        if (latest != null && !"REJECTED".equals(latest.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该会员已有店铺申请或已开通店铺");
        }

        String shopName = trimToNull(req.getShopName());
        if (shopName == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "店铺名称不能为空");
        }
        String realName = trimToNull(req.getRealName());
        if (realName == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "真实姓名不能为空");
        }
        String idCard = trimToNull(req.getIdCard());
        if (idCard == null || !ChinaIdCardValidator.isValid(idCard)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "身份证号格式或校验位不正确");
        }
        String contactPhone = trimToNull(req.getContactPhone());
        if (contactPhone == null || !contactPhone.matches("^1[3-9]\\d{9}$")) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "联系电话格式不正确");
        }
        String contactName = trimToNull(req.getContactName());
        if (contactName == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "联系人不能为空");
        }
        String businessScope = trimToNull(req.getBusinessScope());
        if (businessScope == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "经营范围不能为空");
        }

        LocalDateTime now = LocalDateTime.now();
        ShopApplication application = new ShopApplication();
        application.setUserId(user.getId());
        application.setShopName(shopName);
        application.setContactName(contactName);
        application.setContactPhone(contactPhone);
        application.setBusinessScope(businessScope);
        application.setRealName(AesUtil.encrypt(realName));
        application.setIdCard(AesUtil.encrypt(idCard));
        application.setRemark(trimToNull(req.getRemark()));
        application.setWechatQr(trimToNull(req.getWechatQr()));
        application.setAlipayQr(trimToNull(req.getAlipayQr()));
        application.setStatus("APPROVED");
        application.setRejectReason(null);
        application.setAuditTime(now);
        application.setCreateTime(now);
        application.setUpdateTime(now);
        application.setDeleted(false);
        applicationMapper.insert(application);
        promoteToMerchant(user, application, now);
        writeAudit("SHOP_CREATE", "SHOP#" + application.getId(), "管理员新增店铺：" + shopName);
    }

    public ShopApplication myApplication(Long userId) {
        ShopApplication application = latest(userId);
        if (application != null) {
            application.setRealName(AesUtil.decryptOrNull(application.getRealName()));
            application.setIdCard(AesUtil.maskIdCard(application.getIdCard()));
        }
        return application;
    }

    @Transactional
    public void updateQrCodes(Long userId, ShopQrUpdateRequest req) {
        User user = userMapper.selectOneById(userId);
        if (user == null || !"MERCHANT".equals(user.getRole())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅商户可修改收款码");
        }
        ShopApplication application = latest(userId);
        if (application == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "店铺申请不存在");
        }
        if (!"APPROVED".equals(application.getStatus())) {
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "店铺尚未开通，暂不能修改收款码");
        }
        application.setWechatQr(trimToNull(req.getWechatQr()));
        application.setAlipayQr(trimToNull(req.getAlipayQr()));
        application.setUpdateTime(LocalDateTime.now());
        applicationMapper.update(application);
    }

    public PageResult<Map<String, Object>> adminList(long pageNum, long pageSize, String status, String keyword) {
        QueryWrapper qw = QueryWrapper.create().where(ShopApplication::getDeleted).eq(false);
        if (status != null && !status.isBlank()) {
            qw.and(ShopApplication::getStatus).eq(status.trim());
        }
        if (keyword != null && !keyword.isBlank()) {
            List<Long> userIds = findUserIdsByKeyword(keyword.trim());
            if (userIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, pageNum, pageSize);
            }
            qw.and(ShopApplication::getUserId).in(userIds);
        }
        qw.orderBy(ShopApplication::getCreateTime).desc();

        Page<ShopApplication> page = applicationMapper.paginate(Page.of(pageNum, pageSize), qw);
        List<Long> userIds = page.getRecords().stream()
                .map(ShopApplication::getUserId)
                .filter(id -> id != null)
                .distinct()
                .toList();
        Map<Long, User> users = userIds.isEmpty()
                ? Map.of()
                : userMapper.selectListByQuery(QueryWrapper.create().where(User::getId).in(userIds))
                        .stream()
                        .collect(Collectors.toMap(User::getId, Function.identity(), (a, b) -> a));

        List<Map<String, Object>> rows = page.getRecords().stream().map(a -> {
            User user = a.getUserId() == null ? null : users.get(a.getUserId());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", a.getId());
            row.put("userId", a.getUserId());
            row.put("userAccount", user == null ? "" : user.getAccount());
            row.put("userNickname", user == null ? "" : user.getNickname());
            row.put("userEmail", PiiUtil.maskEmail(user == null ? "" : user.getEmail()));
            row.put("shopName", a.getShopName());
            row.put("contactName", a.getContactName());
            row.put("contactPhone", PiiUtil.maskPhone(a.getContactPhone()));
            row.put("businessScope", a.getBusinessScope());
            row.put("remark", a.getRemark());
            row.put("wechatQr", a.getWechatQr());
            row.put("alipayQr", a.getAlipayQr());
            row.put("status", a.getStatus());
            row.put("rejectReason", a.getRejectReason());
            row.put("auditTime", a.getAuditTime());
            row.put("createTime", a.getCreateTime());
            return row;
        }).toList();
        writeAudit("PII_QUERY", "SHOP_APPLICATION_LIST", "查询开铺申请列表（脱敏）");
        return new PageResult<>(rows, page.getTotalRow(), pageNum, pageSize);
    }

    @Transactional
    public void audit(Long id, boolean approve, String rejectReason) {
        ShopApplication application = applicationMapper.selectOneById(id);
        if (application == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "开铺申请不存在");
        }
        if (!"PENDING".equals(application.getStatus())) {
            throw new BusinessException(ResultCode.CONFLICT, "该申请已处理");
        }

        LocalDateTime now = LocalDateTime.now();
        application.setAuditTime(now);
        application.setUpdateTime(now);
        if (approve) {
            application.setStatus("APPROVED");
            application.setRejectReason(null);
            User user = userMapper.selectOneById(application.getUserId());
            if (user == null) {
                throw new BusinessException(ResultCode.NOT_FOUND, "申请用户不存在");
            }
            promoteToMerchant(user, application, now);
        } else {
            String reason = rejectReason == null ? "" : rejectReason.trim();
            if (reason.isEmpty()) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "请填写拒绝原因");
            }
            application.setStatus("REJECTED");
            application.setRejectReason(reason);
        }
        applicationMapper.update(application);
        writeAudit("REALNAME_AUDIT", "APPLICATION#" + id, approve ? "实名/开铺审核通过" : "实名/开铺审核驳回");
    }

    /** 管理员开启/关闭店铺：同步用户角色，并记录操作原因。 */
    @Transactional
    public void updateStatus(Long id, boolean enabled, String reason) {
        ShopApplication application = applicationMapper.selectOneById(id);
        if (application == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "店铺申请不存在");
        }
        String current = application.getStatus();
        if (enabled && !"CLOSED".equals(current)) {
            throw new BusinessException(ResultCode.CONFLICT, "仅已关闭店铺可开启");
        }
        if (!enabled && !"APPROVED".equals(current)) {
            throw new BusinessException(ResultCode.CONFLICT, "仅营业中店铺可关闭");
        }
        String normalizedReason = trimToNull(reason);
        if (normalizedReason == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请填写操作原因");
        }
        if (normalizedReason.length() > 500) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "操作原因不能超过 500 字符");
        }

        LocalDateTime now = LocalDateTime.now();
        application.setStatus(enabled ? "APPROVED" : "CLOSED");
        application.setRejectReason(normalizedReason);
        application.setAuditTime(now);
        application.setUpdateTime(now);
        applicationMapper.update(application);

        User user = userMapper.selectOneById(application.getUserId());
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "店铺用户不存在");
        }
        if (enabled) {
            promoteToMerchant(user, application, now);
        } else {
            user.setRole("BUYER");
            user.setMerchantId(null);
            user.setUpdateTime(now);
            userMapper.update(user);
        }
        writeAudit("SHOP_STATUS", "SHOP#" + id,
                (enabled ? "开启店铺：" : "关闭店铺：") + normalizedReason);
    }

    private void promoteToMerchant(User user, ShopApplication application, LocalDateTime now) {
        user.setRole("MERCHANT");
        user.setMerchantId(user.getId());
        user.setPhone(trimToNull(application.getContactPhone()));
        String realName = AesUtil.decryptOrNull(application.getRealName());
        if (realName != null && !realName.isBlank()) {
            user.setRealName(realName);
        }
        if (user.getIdCard() == null || user.getIdCard().isBlank()) {
            user.setIdCard(application.getIdCard());
        }
        user.setUpdateTime(now);
        userMapper.update(user);
    }

    private void writeAudit(String action, String target, String detail) {
        try {
            OperationLog logEntry = new OperationLog();
            logEntry.setUserId(UserContext.currentUserId());
            logEntry.setAction(action);
            logEntry.setTarget(target);
            logEntry.setDetail(detail);
            logEntry.setCreateTime(LocalDateTime.now());
            logEntry.setUpdateTime(LocalDateTime.now());
            logEntry.setDeleted(false);
            operationLogMapper.insert(logEntry);
        } catch (Exception e) {
            // 审计写入失败不影响业务主流程
            org.slf4j.LoggerFactory.getLogger(ShopApplicationService.class)
                    .warn("审计日志写入失败，action={}", action, e);
        }
    }

    private ShopApplication latest(Long userId) {
        List<ShopApplication> applications = applicationMapper.selectListByQuery(
                QueryWrapper.create()
                        .where(ShopApplication::getDeleted).eq(false)
                        .and(ShopApplication::getUserId).eq(userId)
                        .orderBy(ShopApplication::getCreateTime).desc());
        return applications.isEmpty() ? null : applications.get(0);
    }

    private List<Long> findUserIdsByKeyword(String keyword) {
        Set<Long> ids = new LinkedHashSet<>();
        ids.addAll(userMapper.selectListByQuery(QueryWrapper.create().where(User::getAccount).like(keyword))
                .stream().map(User::getId).toList());
        ids.addAll(userMapper.selectListByQuery(QueryWrapper.create().where(User::getNickname).like(keyword))
                .stream().map(User::getId).toList());
        ids.addAll(userMapper.selectListByQuery(QueryWrapper.create().where(User::getEmail).like(keyword))
                .stream().map(User::getId).toList());
        ids.addAll(applicationMapper.selectListByQuery(
                        QueryWrapper.create().where(ShopApplication::getShopName).like(keyword))
                .stream().map(ShopApplication::getUserId).toList());
        return new ArrayList<>(ids);
    }

    private String trimToNull(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        return value.trim();
    }
}
