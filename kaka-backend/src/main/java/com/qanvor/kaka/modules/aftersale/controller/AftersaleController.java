package com.qanvor.kaka.modules.aftersale.controller;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.Result;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.aftersale.dto.AftersaleReplyRequest;
import com.qanvor.kaka.modules.aftersale.dto.CreateAftersaleTicketRequest;
import com.qanvor.kaka.modules.aftersale.entity.AftersaleTicket;
import com.qanvor.kaka.modules.aftersale.mapper.AftersaleTicketMapper;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.mapper.OrderMapper;
import com.qanvor.kaka.security.MerchantScope;
import com.qanvor.kaka.security.RequireRole;
import com.qanvor.kaka.security.UserContext;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

@RestController
@RequestMapping("/tickets")
@RequiredArgsConstructor
public class AftersaleController {

    private static final Set<String> ALLOWED_TYPES = Set.of("REFUND", "REISSUE", "OTHER");

    private final AftersaleTicketMapper ticketMapper;
    private final OrderMapper orderMapper;
    private final MerchantScope merchantScope;

    /** R-13：CreateDTO 白名单 + 订单归属校验，服务端强制生成系统字段。 */
    @PostMapping
    public Result<AftersaleTicket> create(@Valid @RequestBody CreateAftersaleTicketRequest req) {
        String type = req.getType() == null ? "" : req.getType().trim().toUpperCase(java.util.Locale.ROOT);
        if (!ALLOWED_TYPES.contains(type)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "工单类型非法");
        }
        Order order = orderMapper.selectOneById(req.getOrderId());
        if (order == null || Boolean.TRUE.equals(order.getDeleted())) {
            throw new BusinessException(ResultCode.NOT_FOUND, "关联订单不存在");
        }
        Long currentUserId = UserContext.currentUserId();
        if (currentUserId != null) {
            if (!currentUserId.equals(order.getBuyerUserId())) {
                throw new BusinessException(ResultCode.FORBIDDEN, "无权为该订单提交售后工单");
            }
        } else {
            // 游客订单：必须提供与下单时一致的联系方式，且订单不能绑定注册买家
            if (order.getBuyerUserId() != null || order.getGuestContact() == null
                    || req.getContact() == null
                    || !order.getGuestContact().equals(req.getContact().trim())) {
                throw new BusinessException(ResultCode.FORBIDDEN, "游客订单联系方式不匹配");
            }
        }

        AftersaleTicket ticket = new AftersaleTicket();
        ticket.setUserId(currentUserId);
        ticket.setOrderId(req.getOrderId());
        ticket.setType(type);
        ticket.setReason(req.getReason());
        ticket.setImages(req.getImages());
        ticket.setStatus("PENDING");
        // reply / handleTime 不接受客户端输入，创建时保持为空
        ticket.setReply(null);
        ticket.setHandleTime(null);
        ticket.setCreateTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticket.setDeleted(false);
        ticketMapper.insert(ticket);
        ticket.setTicketNo("TK" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd"))
                + String.format("%04d", ticket.getId()));
        ticketMapper.update(ticket);
        return Result.ok(ticket);
    }

    @GetMapping("/my")
    public Result<PageResult<AftersaleTicket>> my(@RequestParam(defaultValue = "1") long page,
                                                  @RequestParam(defaultValue = "20") long size) {
        Page<AftersaleTicket> p = ticketMapper.paginate(Page.of(page, size),
                QueryWrapper.create().where(AftersaleTicket::getDeleted).eq(false)
                        .and(AftersaleTicket::getUserId).eq(UserContext.currentUserId())
                        .orderBy(AftersaleTicket::getCreateTime).desc());
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @GetMapping("/admin")
    public Result<PageResult<AftersaleTicket>> admin(@RequestParam(defaultValue = "1") long page,
                                                     @RequestParam(defaultValue = "20") long size,
                                                     @RequestParam(required = false) String status,
                                                     @RequestParam(required = false) String ticketNo,
                                                     @RequestParam(required = false) String orderNo,
                                                     @RequestParam(required = false) String type,
                                                     @RequestParam(required = false) String reason) {
        QueryWrapper qw = QueryWrapper.create().where(AftersaleTicket::getDeleted).eq(false);
        List<Long> scopedOrderIds = merchantScope.currentOrderIds();
        if (scopedOrderIds != null) {
            if (scopedOrderIds.isEmpty()) {
                return Result.ok(new PageResult<>(List.of(), 0, page, size));
            }
            qw.and(AftersaleTicket::getOrderId).in(scopedOrderIds);
        }
        if (status != null && !status.isBlank()) {
            qw.and(AftersaleTicket::getStatus).eq(status);
        }
        if (ticketNo != null && !ticketNo.isBlank()) {
            qw.and(AftersaleTicket::getTicketNo).like(ticketNo.trim());
        }
        if (type != null && !type.isBlank()) {
            qw.and(AftersaleTicket::getType).eq(type);
        }
        if (reason != null && !reason.isBlank()) {
            qw.and(AftersaleTicket::getReason).like(reason.trim());
        }
        if (orderNo != null && !orderNo.isBlank()) {
            List<Long> orderIds = orderMapper.selectListByQuery(
                    QueryWrapper.create().where(Order::getOrderNo).like(orderNo.trim()))
                    .stream().map(Order::getId).toList();
            if (orderIds.isEmpty()) {
                return Result.ok(new PageResult<>(List.of(), 0, page, size));
            }
            qw.and(AftersaleTicket::getOrderId).in(orderIds);
        }
        qw.orderBy(AftersaleTicket::getCreateTime).desc();
        Page<AftersaleTicket> p = ticketMapper.paginate(Page.of(page, size), qw);
        List<Long> orderIds = p.getRecords().stream()
                .map(AftersaleTicket::getOrderId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (!orderIds.isEmpty()) {
            Map<Long, String> orderNoMap = new HashMap<>();
            orderMapper.selectListByQuery(QueryWrapper.create().where(Order::getId).in(orderIds))
                    .forEach(o -> orderNoMap.put(o.getId(), o.getOrderNo()));
            p.getRecords().forEach(t -> t.setOrderNo(orderNoMap.get(t.getOrderId())));
        }
        return Result.ok(new PageResult<>(p.getRecords(), p.getTotalRow(), page, size));
    }

    @RequireRole({"ADMIN", "MERCHANT"})
    @PostMapping("/admin/{id}/reply")
    public Result<Void> reply(@PathVariable Long id, @Valid @RequestBody AftersaleReplyRequest req) {
        AftersaleTicket ticket = ticketMapper.selectOneById(id);
        if (ticket == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "工单不存在");
        }
        merchantScope.ensureOrderIdOwned(ticket.getOrderId());
        ticket.setReply(req.getReply());
        ticket.setStatus(Boolean.TRUE.equals(req.getResolved()) ? "RESOLVED" : "PROCESSING");
        ticket.setHandleTime(LocalDateTime.now());
        ticket.setUpdateTime(LocalDateTime.now());
        ticketMapper.update(ticket);
        return Result.ok();
    }
}
