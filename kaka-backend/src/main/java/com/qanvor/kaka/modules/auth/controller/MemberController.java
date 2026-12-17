package com.qanvor.kaka.modules.auth.controller;

import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.common.util.PiiUtil;
import com.qanvor.kaka.modules.auth.dto.AdminMemberCreateRequest;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.MemberStatsMapper;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.mapper.OrderMapper;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.audit.AuditLog;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 管理端会员（BUYER 角色）列表与统计。
 * 会员范围以 t_user.role = BUYER 且未删除为准，消费数据来自 t_order。
 */
@RestController
@RequestMapping("/members/admin")
@RequiredArgsConstructor
public class MemberController {

    /** 计入销售额的订单状态，退款中/已退款不计入销售额 */
    private static final Set<String> SALES_STATUSES = Set.of("TO_SHIP", "SHIPPED", "COMPLETED");

    private final UserMapper userMapper;
    private final OrderMapper orderMapper;
    private final MemberStatsMapper memberStatsMapper;
    private final PasswordEncoder passwordEncoder;

    @AuditLog(action = "PII_QUERY", target = "MEMBER_LIST", detail = "查询会员列表（脱敏）")
    @RequireRole({"ADMIN"})
    @GetMapping("/list")
    public Result<PageResult<Map<String, Object>>> list(@RequestParam(defaultValue = "1") long page,
                                                        @RequestParam(defaultValue = "20") long size,
                                                        @RequestParam(required = false) String keyword,
                                                        @RequestParam(required = false) String status) {
        long pageNo = Math.max(page, 1);
        long pageSize = Math.max(size, 1);
        String kw = keyword == null ? "" : keyword.trim().toLowerCase(Locale.ROOT);

        List<User> filtered = buyers().stream()
                .filter(user -> status == null || status.isBlank() || status.equals(user.getStatus()))
                .filter(user -> matches(user, kw))
                .sorted(Comparator.comparing(User::getCreateTime,
                        Comparator.nullsLast(Comparator.reverseOrder())))
                .toList();

        int from = (int) Math.min((pageNo - 1) * pageSize, filtered.size());
        int to = (int) Math.min(from + pageSize, filtered.size());
        List<User> slice = filtered.subList(from, to);

        Map<Long, List<Order>> ordersByUser = orders().stream()
                .filter(order -> order.getBuyerUserId() != null)
                .collect(Collectors.groupingBy(Order::getBuyerUserId));

        List<Map<String, Object>> rows = slice.stream().map(user -> {
            List<Order> userOrders = ordersByUser.getOrDefault(user.getId(), List.of());
            BigDecimal spend = userOrders.stream()
                    .filter(order -> SALES_STATUSES.contains(order.getStatus()))
                    .map(this::orderAmount)
                    .reduce(BigDecimal.ZERO, BigDecimal::add);
            LocalDateTime lastOrderTime = userOrders.stream()
                    .map(Order::getCreateTime)
                    .filter(Objects::nonNull)
                    .max(LocalDateTime::compareTo)
                    .orElse(null);

            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", user.getId());
            row.put("account", user.getAccount());
            row.put("nickname", user.getNickname());
            row.put("phone", PiiUtil.maskPhone(user.getPhone()));
            row.put("email", PiiUtil.maskEmail(user.getEmail()));
            row.put("status", user.getStatus());
            row.put("orderCount", userOrders.size());
            row.put("totalSpend", spend.setScale(2, RoundingMode.HALF_UP));
            row.put("lastOrderTime", lastOrderTime);
            row.put("createTime", user.getCreateTime());
            return row;
        }).toList();

        return Result.ok(new PageResult<>(rows, filtered.size(), pageNo, pageSize));
    }

    @AuditLog(action = "MEMBER_CREATE", target = "MEMBER", detail = "管理员新增会员")
    @RequireRole({"ADMIN"})
    @PostMapping("/create")
    public Result<Map<String, Object>> create(@Valid @RequestBody AdminMemberCreateRequest req) {
        String account = req.getAccount() == null ? "" : req.getAccount().trim().toLowerCase(Locale.ROOT);
        if (account.isEmpty()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "账号不能为空");
        }
        Long exists = userMapper.selectCountByQuery(QueryWrapper.create()
                .where(User::getAccount).eq(account));
        if (exists != null && exists > 0) {
            throw new BusinessException(ResultCode.CONFLICT, "账号已存在");
        }
        String status = req.getStatus() == null || req.getStatus().isBlank()
                ? "ENABLE" : req.getStatus().trim().toUpperCase(Locale.ROOT);
        if (!"ENABLE".equals(status) && !"DISABLE".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 ENABLE 或 DISABLE");
        }
        LocalDateTime now = LocalDateTime.now();
        User user = new User();
        user.setAccount(account);
        user.setPasswordHash(passwordEncoder.encode(req.getPassword()));
        user.setNickname(req.getNickname() == null || req.getNickname().isBlank()
                ? null : req.getNickname().trim());
        user.setPhone(req.getPhone() == null || req.getPhone().isBlank()
                ? null : req.getPhone().trim());
        user.setEmail(req.getEmail() == null || req.getEmail().isBlank()
                ? null : req.getEmail().trim());
        user.setRole("BUYER");
        user.setStatus(status);
        user.setTokenVersion(0);
        user.setCreateTime(now);
        user.setUpdateTime(now);
        user.setDeleted(false);
        userMapper.insert(user);

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("id", user.getId());
        data.put("account", user.getAccount());
        data.put("nickname", user.getNickname());
        data.put("status", user.getStatus());
        return Result.ok(data);
    }

    @AuditLog(action = "MEMBER_STATUS", target = "MEMBER", detail = "管理员修改会员状态")
    @RequireRole({"ADMIN"})
    @PostMapping("/{id}/status")
    public Result<Void> updateStatus(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        Object rawStatus = body == null ? null : body.get("status");
        String status = rawStatus == null ? "" : String.valueOf(rawStatus).trim().toUpperCase(Locale.ROOT);
        if (!"ENABLE".equals(status) && !"DISABLE".equals(status)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "状态只能为 ENABLE 或 DISABLE");
        }
        User user = userMapper.selectOneByQuery(QueryWrapper.create()
                .where(User::getId).eq(id)
                .and(User::getRole).eq("BUYER")
                .and(User::getDeleted).eq(false));
        if (user == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "会员不存在");
        }
        if ("DISABLE".equals(status)) {
            user.setTokenVersion((user.getTokenVersion() == null ? 0 : user.getTokenVersion()) + 1);
        }
        user.setStatus(status);
        user.setUpdateTime(LocalDateTime.now());
        userMapper.update(user);
        return Result.ok();
    }

    @RequireRole({"ADMIN"})
    @GetMapping("/stats")
    public Result<Map<String, Object>> stats() {
        LocalDateTime monthStart = LocalDate.now().withDayOfMonth(1).atStartOfDay();
        Map<String, Object> members = memberStatsMapper.memberSummary(monthStart);
        Map<String, Object> orders = memberStatsMapper.orderSummary();

        long totalMembers = longValue(members.get("totalMembers"));
        long enabledMembers = longValue(members.get("enabledMembers"));
        long totalOrders = longValue(orders.get("totalOrders"));
        long paidOrders = longValue(orders.get("paidOrders"));
        long completedOrders = longValue(orders.get("completedOrders"));
        BigDecimal totalSales = decimalValue(orders.get("totalSales")).setScale(2, RoundingMode.HALF_UP);
        BigDecimal conversionRate = totalOrders == 0
                ? BigDecimal.ZERO
                : BigDecimal.valueOf(paidOrders)
                        .multiply(BigDecimal.valueOf(100))
                        .divide(BigDecimal.valueOf(totalOrders), 1, RoundingMode.HALF_UP);

        List<Map<String, Object>> topMembers = memberStatsMapper.topMembers().stream()
                .map(row -> {
                    Map<String, Object> item = new LinkedHashMap<>();
                    item.put("account", textValue(row.get("account")));
                    item.put("nickname", textValue(row.get("nickname")));
                    item.put("orderCount", longValue(row.get("orderCount")));
                    item.put("totalSpend", decimalValue(row.get("totalSpend")).setScale(2, RoundingMode.HALF_UP));
                    return item;
                })
                .toList();

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("totalMembers", totalMembers);
        result.put("enabledMembers", enabledMembers);
        result.put("disabledMembers", totalMembers - enabledMembers);
        result.put("newMembersThisMonth", longValue(members.get("newMembersThisMonth")));
        result.put("totalOrders", totalOrders);
        result.put("paidOrders", paidOrders);
        result.put("completedOrders", completedOrders);
        result.put("conversionRate", conversionRate);
        result.put("totalSales", totalSales);
        result.put("statusDistribution", toDistribution(memberStatsMapper.statusDistribution()));
        result.put("channelDistribution", toDistribution(memberStatsMapper.channelDistribution()));
        result.put("topMembers", topMembers);
        return Result.ok(result);
    }

    private List<User> buyers() {
        return userMapper.selectListByQuery(QueryWrapper.create()
                .where(User::getRole).eq("BUYER")
                .and(User::getDeleted).eq(false));
    }

    private List<Order> orders() {
        return orderMapper.selectListByQuery(QueryWrapper.create()
                .where(Order::getDeleted).eq(false));
    }

    private boolean matches(User user, String keyword) {
        if (keyword == null || keyword.isBlank()) {
            return true;
        }
        return Stream.of(user.getAccount(), user.getNickname(), user.getPhone(), user.getEmail())
                .filter(Objects::nonNull)
                .anyMatch(value -> value.toLowerCase(Locale.ROOT).contains(keyword));
    }

    private BigDecimal orderAmount(Order order) {
        BigDecimal amount = order.getPayAmountCallback() != null
                ? order.getPayAmountCallback()
                : order.getPayAmount();
        return amount == null ? BigDecimal.ZERO : amount;
    }

    private Map<String, Long> toDistribution(List<Map<String, Object>> rows) {
        Map<String, Long> result = new LinkedHashMap<>();
        for (Map<String, Object> row : rows) {
            result.put(textValue(row.get("name")), longValue(row.get("value")));
        }
        return result;
    }

    private long longValue(Object value) {
        return value == null ? 0L : Long.parseLong(value.toString());
    }

    private BigDecimal decimalValue(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(value.toString());
    }

    private String textValue(Object value) {
        return value == null ? "" : value.toString();
    }
}
