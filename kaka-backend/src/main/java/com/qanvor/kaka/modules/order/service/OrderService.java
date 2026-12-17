package com.qanvor.kaka.modules.order.service;

import com.mybatisflex.core.paginate.Page;
import com.mybatisflex.core.query.QueryWrapper;
import com.mybatisflex.core.update.UpdateChain;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.PageResult;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.config.FileStorageProperties;
import com.qanvor.kaka.config.MailSenderConfig.MailGateway;
import com.qanvor.kaka.modules.auth.entity.User;
import com.qanvor.kaka.modules.auth.mapper.UserMapper;
import com.qanvor.kaka.modules.card.service.CardService;
import com.qanvor.kaka.modules.coin.service.CoinService;
import com.qanvor.kaka.modules.order.dto.CreateOrderRequest;
import com.qanvor.kaka.modules.order.dto.GuestOrderView;
import com.qanvor.kaka.modules.order.dto.OfflineConfirmInfoView;
import com.qanvor.kaka.modules.order.dto.OfflinePayConfirmRequest;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.entity.OrderItem;
import com.qanvor.kaka.modules.order.mapper.OrderItemMapper;
import com.qanvor.kaka.modules.order.mapper.OrderMapper;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.shop.entity.ShopApplication;
import com.qanvor.kaka.modules.shop.mapper.ShopApplicationMapper;
import com.qanvor.kaka.modules.product.mapper.ProductMapper;
import com.qanvor.kaka.modules.product.service.ProductService;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import com.qanvor.kaka.modules.template.entity.NoticeTemplate;
import com.qanvor.kaka.modules.template.mapper.NoticeTemplateMapper;
import com.qanvor.kaka.security.MerchantScope;
import com.qanvor.kaka.security.UserContext;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.jdbc.support.KeyHolder;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.security.SecureRandom;
import java.sql.PreparedStatement;
import java.sql.Statement;
import java.sql.Timestamp;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private static final String GUEST_RATE_PREFIX = "kaka:guest-fail:";
    private static final String OFFLINE_TOKEN_PREFIX = "kaka:offline-token:";
    private static final String SELLER_REMIND_PREFIX = "kaka:order:seller-remind:";
    private static final Duration SELLER_REMIND_INTERVAL = Duration.ofMinutes(5);

    private final OrderMapper orderMapper;
    private final OrderItemMapper itemMapper;
    private final ProductMapper productMapper;
    private final ProductService productService;
    private final ShopApplicationMapper shopApplicationMapper;
    private final UserMapper userMapper;
    private final NoticeTemplateMapper noticeTemplateMapper;
    private final CardService cardService;
    private final CoinService coinService;
    private final SystemConfigService systemConfigService;
    private final MerchantScope merchantScope;
    private final FileStorageProperties fileStorageProperties;
    private final StringRedisTemplate redisTemplate;
    private final MailOutboxService mailOutboxService;
    private final MailGateway mailGateway;
    private final SecureRandom secureRandom = new SecureRandom();

    /** Redis 不可用时的进程内降级计数器，重启即失效，仅用于单机兜底。 */
    private final ConcurrentHashMap<String, AtomicInteger> memoryFailures = new ConcurrentHashMap<>();

    @Value("${kaka.order.unpaid-timeout-minutes:30}")
    private long unpaidTimeoutMinutes;

    @Value("${kaka.site.base-url:http://127.0.0.1:5173}")
    private String siteBaseUrl;

    @Value("${kaka.mail.app-name:KakaData}")
    private String appName;

    @Value("${kaka.order.offline-token-ttl-hours:24}")
    private long offlineTokenTtlHours;

    @Value("${kaka.order.guest-query-max-failures:5}")
    private int guestQueryMaxFailures;

    @Value("${kaka.order.guest-query-window-minutes:15}")
    private long guestQueryWindowMinutes;

    @Transactional
    public Order create(CreateOrderRequest req, boolean guest) {
        boolean coinPayment = systemConfigService.isCoinPayEnabled();
        if (coinPayment && (guest || UserContext.currentUserId() == null)) {
            throw new BusinessException(ResultCode.UNAUTHORIZED, "请登录后使用卡币支付");
        }
        if (guest && (req.getContact() == null || req.getContact().isBlank())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "游客下单必须填写联系方式");
        }
        String rateKey = guest ? guestRateKey(req.getContact()) : null;
        if (guest) {
            assertGuestAllowed(rateKey);
        }
        try {
            Product product = productMapper.selectOneById(req.getProductId());
            if (product == null || !"ON_SHELF".equals(product.getStatus()) || !"APPROVED".equals(product.getAuditStatus())) {
                throw new BusinessException(ResultCode.NOT_FOUND, "商品已下架或未通过审核");
            }
            Long currentUserId = UserContext.currentUserId();
            if (!guest && currentUserId != null) {
                User current = userMapper.selectOneById(currentUserId);
                Long currentMerchantId = current == null ? null
                        : (current.getMerchantId() != null ? current.getMerchantId() : current.getId());
                if (currentUserId.equals(product.getMerchantId())
                        || (currentMerchantId != null && currentMerchantId.equals(product.getMerchantId()))) {
                    throw new BusinessException(ResultCode.BAD_REQUEST, "不能购买自己发布的商品");
                }
            }
            int quantity = req.getQuantity() == null || req.getQuantity() < 1 ? 1 : req.getQuantity();
            if ("AUTO".equals(product.getDeliverType()) && product.getStock() < quantity) {
                throw new BusinessException(ResultCode.CONFLICT, "商品库存不足");
            }

            BigDecimal unitPrice = product.getPrice();
            BigDecimal total = unitPrice.multiply(BigDecimal.valueOf(quantity));
            BigDecimal discount = BigDecimal.ZERO; // 优惠码模块一期占位
            BigDecimal payAmount = total.subtract(discount);

            Order order = new Order();
            order.setOrderNo(generateOrderNo());
            order.setPaymentCode(generatePaymentCode());
            order.setPayConfirmToken(generateOfflineToken());
            Long userId = UserContext.currentUserId();
            if (!guest && userId != null) {
                order.setBuyerUserId(userId);
            } else {
                order.setGuestId(UUID.randomUUID().toString().replace("-", ""));
            }
            order.setGuestContact(req.getContact());
            order.setProductId(product.getId());
            order.setProductName(product.getName());
            order.setDownloadUrl(product.getPackageUrl() == null || product.getPackageUrl().isBlank()
                    ? null : product.getPackageUrl());
            order.setDeliverType(product.getDeliverType());
            order.setQuantity(quantity);
            order.setUnitPrice(unitPrice);
            order.setPayAmount(payAmount);
            order.setDiscountAmount(discount);
            order.setCouponCode(req.getCouponCode());
            order.setStatus("PENDING_PAY");
            order.setMailStatus("NONE");
            order.setRemark(req.getRemark());
            order.setExpireTime(LocalDateTime.now().plusMinutes(unpaidTimeoutMinutes));
            order.setCreateTime(LocalDateTime.now());
            order.setUpdateTime(LocalDateTime.now());
            order.setDeleted(false);
            orderMapper.insert(order);
            putOfflineToken(order.getPayConfirmToken(), order.getOrderNo());
            if (coinPayment) {
                coinService.debitForOrder(userId, order.getId(), order.getOrderNo(), payAmount);
                fulfillPaidOrder(order, "COIN", "COIN-" + order.getOrderNo(), payAmount);
            }
            if (guest) {
                recordGuestSuccess(rateKey);
            }
            return order;
        } catch (RuntimeException e) {
            if (guest) {
                recordGuestFailure(rateKey);
            }
            throw e;
        }
    }

    /**
     * 内部支付成功入口（仅由已验签的在线回调/测试网关内部调用）。
     * R-05/R-06：金额严格等值、交易号核对、条件更新 + affected rows 保证唯一发货。
     */
    @Transactional
    public void payCallback(String orderNo, String channel, String tradeNo, BigDecimal callbackAmount) {
        if (orderNo == null || orderNo.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单号不能为空");
        }
        Order order = orderMapper.selectOneByQuery(
                QueryWrapper.create().where(Order::getOrderNo).eq(orderNo.trim()));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        fulfillPaidOrder(order, channel, tradeNo, callbackAmount);
    }

    /** 支付成功后的统一发货处理，在线回调与卖家线下确认共用。 */
    private void fulfillPaidOrder(Order order, String channel, String tradeNo, BigDecimal callbackAmount) {
        validatePaymentResult(order, channel, tradeNo, callbackAmount);

        LocalDateTime now = LocalDateTime.now();
        boolean advanced = UpdateChain.of(orderMapper)
                .set(Order::getStatus, "TO_SHIP")
                .set(Order::getPayChannel, channel)
                .set(Order::getTradeNo, tradeNo)
                .set(Order::getPayAmountCallback, callbackAmount)
                .set(Order::getPayTime, now)
                .set(Order::getUpdateTime, now)
                .where(Order::getId).eq(order.getId())
                .and(Order::getStatus).in("PENDING_PAY", "WAIT_SELLER_CONFIRM")
                .update();
        if (!advanced) {
            Order current = orderMapper.selectOneById(order.getId());
            if (current != null && isPaidOrLater(current.getStatus())) {
                // 并发重放 / 网关重试：状态已推进，不再发货
                return;
            }
            throw new BusinessException(ResultCode.CONFLICT, "订单状态冲突，支付确认未生效");
        }

        order.setStatus("TO_SHIP");
        order.setPayChannel(channel);
        order.setTradeNo(tradeNo);
        order.setPayAmountCallback(callbackAmount);
        order.setPayTime(now);
        order.setUpdateTime(now);

        Product product = productMapper.selectOneById(order.getProductId());
        String deliveryContent = packageDeliveryContent(order, product);
        if (deliveryContent == null && product != null && "AUTO".equals(product.getDeliverType())) {
            List<String> cards = cardService.allocate(product.getId(), order.getId(), order.getQuantity());
            deliveryContent = String.join("\n", cards);
        }
        if (deliveryContent != null) {
            completeOrderWithDelivery(order, product, deliveryContent);
        }
    }

    /** 金额必须严格等值且非空；在线支付单交易号/通道必须与回调一致。 */
    private void validatePaymentResult(Order order, String channel, String tradeNo, BigDecimal callbackAmount) {
        if (callbackAmount == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "回调金额不能为空");
        }
        if (order.getPayAmount() == null || callbackAmount.compareTo(order.getPayAmount()) != 0) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付金额与订单金额不一致");
        }
        boolean online = channel != null && channel.startsWith("ONLINE_");
        if (online) {
            if (order.getTradeNo() == null || !order.getTradeNo().equals(tradeNo)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "交易号与服务端支付单不一致");
            }
            if (order.getPayChannel() == null || !order.getPayChannel().equals(channel)) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "支付通道与服务端支付单不一致");
            }
        }
    }

    private boolean isPaidOrLater(String status) {
        return "TO_SHIP".equals(status) || "SHIPPED".equals(status) || "COMPLETED".equals(status)
                || "REFUNDING".equals(status) || "REFUNDED".equals(status);
    }

    @Transactional
    public void markOfflinePaid(Long orderId) {
        Order order = requireOrderVisible(orderId);
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单状态不可提交线下付款");
        }
        if (!"WECHAT".equals(order.getPayChannel()) && !"ALIPAY".equals(order.getPayChannel())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请先选择微信或支付宝支付方式");
        }
        order.setStatus("WAIT_SELLER_CONFIRM");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
        putOfflineToken(order.getPayConfirmToken(), order.getOrderNo());
        sendSellerConfirmMail(order, false);
        markSellerReminded(order.getId());
    }

    /** 买家催商家确认收款：同订单 5 分钟内仅允许一次，Redis 不可用时拒绝发送。 */
    public void remindSeller(Long orderId) {
        Order order = requireOrderVisible(orderId);
        if (!"WAIT_SELLER_CONFIRM".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单状态无需催商家");
        }
        String key = sellerRemindKey(order.getId());
        Boolean acquired;
        try {
            acquired = redisTemplate.opsForValue().setIfAbsent(key, "1", SELLER_REMIND_INTERVAL);
        } catch (Exception e) {
            log.warn("催商家限流检查失败，订单={}", order.getOrderNo(), e);
            throw new BusinessException(ResultCode.SYSTEM_ERROR, "操作过于频繁，请稍后再试");
        }
        if (!Boolean.TRUE.equals(acquired)) {
            throw new BusinessException(ResultCode.CONFLICT, "操作过于频繁，5 分钟内仅可催商家一次");
        }
        sendSellerConfirmMail(order, true);
    }

    /** R-19：POST 查询专用，返回信息不含支付码原文、令牌、联系方式。 */
    public OfflineConfirmInfoView offlineConfirmInfo(String paymentCode, String token) {
        Order order = findOfflineConfirmOrder(paymentCode, token, false);
        OfflineConfirmInfoView view = new OfflineConfirmInfoView();
        view.setOrderNo(order.getOrderNo());
        view.setProductName(order.getProductName());
        view.setPayAmount(order.getPayAmount());
        view.setPayChannel(order.getPayChannel());
        view.setStatus(order.getStatus());
        return view;
    }

    /** 旧 GET 接口兼容返回：仅脱敏提示，敏感信息一律不返回。 */
    public Map<String, Object> deprecatedOfflineConfirmInfo(String code, String token) {
        Order order = findOfflineConfirmOrder(code, token, false);
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("deprecated", true);
        info.put("message", "该 GET 接口已废弃且不再返回敏感信息，请改用 POST /orders/offline/info");
        info.put("orderNo", maskOrderNo(order.getOrderNo()));
        info.put("status", order.getStatus());
        return info;
    }

    @Transactional
    public void confirmOfflinePayment(OfflinePayConfirmRequest req) {
        Order order = findOfflineConfirmOrder(req.getPaymentCode(), req.getToken(), false);
        if (!"WAIT_SELLER_CONFIRM".equals(order.getStatus())) {
            if (isPaidOrLater(order.getStatus())) {
                return;
            }
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单状态不允许支付确认");
        }
        consumeOfflineToken(order);
        String channel = "ALIPAY".equals(order.getPayChannel()) ? "OFFLINE_ALIPAY" : "OFFLINE_WECHAT";
        fulfillPaidOrder(order, channel, "OFFLINE-" + order.getOrderNo(), order.getPayAmount());
    }

    /** R-15：管理员确认线下收款，统一走 fulfillPaidOrder，必须提供交易凭证。 */
    @Transactional
    public void adminConfirmPaid(Long orderId, String voucher, String tradeNo) {
        if (!merchantScope.isAdmin()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "仅管理员可确认线下收款");
        }
        if (voucher == null || voucher.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "确认收款必须上传交易凭证");
        }
        Order order = requireOrder(orderId);
        boolean wasWaitingConfirm = "WAIT_SELLER_CONFIRM".equals(order.getStatus());
        order.setPayVoucher(voucher.trim());
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
        String channel = "ALIPAY".equals(order.getPayChannel()) ? "OFFLINE_ALIPAY" : "OFFLINE_WECHAT";
        String effectiveTradeNo = tradeNo == null || tradeNo.isBlank()
                ? "OFFLINE-" + order.getOrderNo() : tradeNo.trim();
        fulfillPaidOrder(order, channel, effectiveTradeNo, order.getPayAmount());
        if (wasWaitingConfirm) {
            sendBuyerPaidMail(order);
        }
    }

    /** 管理端重发交付邮件：仅订单已有交付信息且买家绑定注册邮箱时发送。 */
    public void resendDeliveryMail(Long orderId) {
        Order order = requireOrder(orderId);
        if (order.getDeliveredContent() == null || order.getDeliveredContent().isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单暂无交付信息，无法重发邮件");
        }
        if (order.getBuyerUserId() == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单未绑定注册买家，无法发送邮件");
        }
        User buyer = userMapper.selectOneById(order.getBuyerUserId());
        if (buyer == null || buyer.getEmail() == null || buyer.getEmail().isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "买家未配置邮箱，无法发送邮件");
        }
        sendBuyerCardMail(order, order.getDeliveredContent());
    }

    @Transactional
    public void manualShip(Long orderId, String content) {
        Order order = requireOrder(orderId);
        if (!"TO_SHIP".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单状态不可发货");
        }
        String packageUrl = order.getDownloadUrl();
        if (packageUrl == null || packageUrl.isBlank()) {
            Product product = productMapper.selectOneById(order.getProductId());
            packageUrl = product == null ? null : product.getPackageUrl();
        }
        String deliveredContent = content;
        if (packageUrl != null && !packageUrl.isBlank()) {
            String text = "下载地址：" + packageUrl;
            if (deliveredContent == null || deliveredContent.isBlank()) {
                deliveredContent = text;
            } else if (!deliveredContent.contains(packageUrl)) {
                deliveredContent = deliveredContent + "\n" + text;
            }
        }
        order.setDeliveredContent(deliveredContent);
        order.setStatus("SHIPPED");
        order.setDeliverTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
        if (packageUrl != null && !packageUrl.isBlank()) {
            sendBuyerCardMail(order, deliveredContent);
        }
    }

    public PageResult<Order> myOrders(long pageNum, long pageSize, String status) {
        Long userId = UserContext.currentUserId();
        QueryWrapper qw = QueryWrapper.create().where(Order::getDeleted).eq(false);
        if (userId != null) {
            qw.and(Order::getBuyerUserId).eq(userId);
        }
        if (status != null && !status.isBlank()) {
            qw.and(Order::getStatus).eq(status);
        }
        qw.orderBy(Order::getCreateTime).desc();
        Page<Order> page = orderMapper.paginate(Page.of(pageNum, pageSize), qw);
        return new PageResult<>(page.getRecords(), page.getTotalRow(), pageNum, pageSize);
    }

    /** R-04：游客找回返回专用 DTO，不泄露交付内容/支付码/下载地址/买家身份。 */
    public GuestOrderView guestQuery(String orderNo, String contact) {
        String rateKey = guestRateKey(contact);
        assertGuestAllowed(rateKey);
        Order order = orderNo == null || contact == null ? null : orderMapper.selectOneByQuery(
                QueryWrapper.create()
                        .where(Order::getOrderNo).eq(orderNo.trim())
                        .and(Order::getGuestContact).eq(contact.trim()));
        if (order == null || order.getBuyerUserId() != null) {
            recordGuestFailure(rateKey);
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在或联系方式不匹配");
        }
        recordGuestSuccess(rateKey);
        GuestOrderView view = new GuestOrderView();
        view.setOrderNo(order.getOrderNo());
        view.setProductName(order.getProductName());
        view.setDeliverType(order.getDeliverType());
        view.setQuantity(order.getQuantity());
        view.setPayAmount(order.getPayAmount());
        view.setStatus(order.getStatus());
        view.setPayTime(order.getPayTime());
        view.setDeliverTime(order.getDeliverTime());
        view.setCreateTime(order.getCreateTime());
        view.setExpireTime(order.getExpireTime());
        return view;
    }

    private LocalDateTime parseTimeFilter(String value) {
        if (value == null || value.isBlank()) {
            return null;
        }
        try {
            return LocalDateTime.parse(value.trim().replace(' ', 'T'), DateTimeFormatter.ISO_LOCAL_DATE_TIME);
        } catch (Exception e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "时间格式不正确");
        }
    }

    public PageResult<Order> adminList(long pageNum, long pageSize, String status, Long merchantId,
                                       String orderNo, String productName, String payChannel,
                                       String startTime, String endTime) {
        QueryWrapper qw = QueryWrapper.create().where(Order::getDeleted).eq(false);
        if (status != null && !status.isBlank()) {
            qw.and(Order::getStatus).eq(status);
        }
        if (orderNo != null && !orderNo.isBlank()) {
            qw.and(Order::getOrderNo).like(orderNo.trim());
        }
        if (productName != null && !productName.isBlank()) {
            qw.and(Order::getProductName).like(productName.trim());
        }
        if (payChannel != null && !payChannel.isBlank()) {
            qw.and(Order::getPayChannel).eq(payChannel);
        }
        LocalDateTime start = parseTimeFilter(startTime);
        if (start != null) {
            qw.and(Order::getCreateTime).ge(start);
        }
        LocalDateTime end = parseTimeFilter(endTime);
        if (end != null) {
            qw.and(Order::getCreateTime).le(end);
        }
        List<Long> scopedProductIds = merchantScope.currentProductIds();
        if (scopedProductIds != null) {
            if (scopedProductIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, pageNum, pageSize);
            }
            qw.and(Order::getProductId).in(scopedProductIds);
        } else if (merchantId != null) {
            List<Long> productIds = productMapper.selectListByQuery(
                            QueryWrapper.create().where(Product::getMerchantId).eq(merchantId))
                    .stream().map(Product::getId).collect(Collectors.toList());
            if (productIds.isEmpty()) {
                return new PageResult<>(List.of(), 0, pageNum, pageSize);
            }
            qw.and(Order::getProductId).in(productIds);
        }
        qw.orderBy(Order::getCreateTime).desc();
        Page<Order> page = orderMapper.paginate(Page.of(pageNum, pageSize), qw);
        return new PageResult<>(page.getRecords(), page.getTotalRow(), pageNum, pageSize);
    }

    public Order detail(Long orderId) {
        Order order = requireOrderVisible(orderId);
        order.setRefundable(isRefundableOrder(order));
        return order;
    }

    /** 订单对应店铺配置的收款码，仅订单买家/本店商家/管理员可见。 */
    public Map<String, Object> paymentQrCodes(Long orderId) {
        Order order = requireOrderVisible(orderId);
        Product product = productMapper.selectOneById(order.getProductId());
        Map<String, Object> result = new HashMap<>();
        result.put("shopName", null);
        result.put("wechatQr", null);
        result.put("alipayQr", null);
        if (product == null || product.getMerchantId() == null) {
            return result;
        }
        ShopApplication application = shopApplicationMapper.selectOneByQuery(QueryWrapper.create()
                .where(ShopApplication::getDeleted).eq(false)
                .and(ShopApplication::getUserId).eq(product.getMerchantId())
                .and(ShopApplication::getStatus).eq("APPROVED")
                .orderBy(ShopApplication::getCreateTime).desc());
        if (application != null) {
            result.put("shopName", application.getShopName());
            result.put("wechatQr", application.getWechatQr());
            result.put("alipayQr", application.getAlipayQr());
        }
        return result;
    }

    @Transactional
    public void selectOfflinePayChannel(Long orderId, String payChannel) {
        Order order = requireOrderVisible(orderId);
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单不可选择支付方式");
        }
        String channel = normalizeOfflineChannel(payChannel);
        order.setPayChannel(channel);
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
    }

    /** 在线支付：只有订单买家在待支付状态时可发起。 */
    public Order requirePayableOrder(Long orderId) {
        Order order = requireOrderVisible(orderId);
        Long userId = UserContext.currentUserId();
        if (userId == null || !userId.equals(order.getBuyerUserId())) {
            throw new BusinessException(ResultCode.FORBIDDEN, "只有订单买家可以发起支付");
        }
        if (!"PENDING_PAY".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单不可发起在线支付");
        }
        return order;
    }

    /** 记录在线支付渠道与商户交易号，订单状态仍保持待支付直到回调成功。 */
    @Transactional
    public void markOnlinePayment(Long orderId, String channelCode, String tradeNo) {
        Order order = requirePayableOrder(orderId);
        boolean updated = UpdateChain.of(orderMapper)
                .set(Order::getPayChannel, "ONLINE_" + channelCode)
                .set(Order::getTradeNo, tradeNo)
                .set(Order::getUpdateTime, LocalDateTime.now())
                .where(Order::getId).eq(orderId)
                .and(Order::getStatus).eq("PENDING_PAY")
                .update();
        if (!updated) {
            throw new BusinessException(ResultCode.CONFLICT, "订单状态已变化，请刷新后重试");
        }
    }

    @Transactional
    public void applyRefund(Long orderId) {
        Order order = requireOrderVisible(orderId);
        if (isNonRefundableOrder(order)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该商品已交付，不支持退款");
        }
        if (!hasRefundableStatus(order)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "当前订单状态不可申请退款");
        }
        order.setPreRefundStatus(order.getStatus());
        order.setStatus("REFUNDING");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
    }

    @Transactional
    public void auditRefund(Long orderId, boolean approve) {
        Order order = requireOrder(orderId);
        if (!"REFUNDING".equals(order.getStatus())) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "订单不在退款审核中");
        }
        if (approve && isNonRefundableOrder(order)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该商品已交付，不支持退款");
        }
        if (approve) {
            // R-08：卡密只能作废/回收，绝不回到 UNSOLD；refreshStock 同步库存
            cardService.markRefundRecoveredByOrder(orderId);
            if ("COIN".equals(order.getPayChannel()) && order.getBuyerUserId() != null) {
                coinService.refundForOrder(order.getBuyerUserId(), order.getId(),
                        order.getOrderNo(), order.getPayAmount());
            }
            order.setStatus("REFUNDED");
        } else {
            String restore = order.getPreRefundStatus();
            order.setStatus(restore == null || restore.isBlank() ? "SHIPPED" : restore);
        }
        order.setPreRefundStatus(null);
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
    }

    /** 此前已实现的数字产品/应用软件退款拒绝逻辑保留，并扩展为所有 AUTO/已交付订单。 */
    private boolean isDigitalProduct(Order order) {
        Product product = productMapper.selectOneById(order.getProductId());
        return product != null && productService.isPackageCategory(product.getCategoryId());
    }

    private boolean isNonRefundableOrder(Order order) {
        if (isDigitalProduct(order)) {
            return true;
        }
        if ("AUTO".equals(order.getDeliverType())) {
            return true;
        }
        if (order.getId() != null && cardService.hasDeliveredCards(order.getId())) {
            return true;
        }
        return hasPackageDelivery(order);
    }

    private boolean hasPackageDelivery(Order order) {
        if (order.getDownloadUrl() != null && !order.getDownloadUrl().isBlank()) {
            return true;
        }
        Product product = productMapper.selectOneById(order.getProductId());
        if (product != null && product.getPackageUrl() != null && !product.getPackageUrl().isBlank()) {
            return true;
        }
        return order.getDeliveredContent() != null && order.getDeliveredContent().contains("下载地址：");
    }

    private boolean hasRefundableStatus(Order order) {
        return "SHIPPED".equals(order.getStatus()) || "COMPLETED".equals(order.getStatus())
                || "TO_SHIP".equals(order.getStatus());
    }

    private boolean isRefundableOrder(Order order) {
        return hasRefundableStatus(order) && !isNonRefundableOrder(order);
    }

    /** R-20：WAIT_SELLER_CONFIRM 同样纳入超时关闭。 */
    @Transactional
    public int closeTimeoutOrders() {
        List<Order> timeout = orderMapper.selectListByQuery(QueryWrapper.create()
                .where(Order::getStatus).in("PENDING_PAY", "WAIT_SELLER_CONFIRM")
                .and(Order::getExpireTime).lt(LocalDateTime.now()));
        int closed = 0;
        for (Order order : timeout) {
            boolean updated = UpdateChain.of(orderMapper)
                    .set(Order::getStatus, "CLOSED")
                    .set(Order::getUpdateTime, LocalDateTime.now())
                    .where(Order::getId).eq(order.getId())
                    .and(Order::getStatus).in("PENDING_PAY", "WAIT_SELLER_CONFIRM")
                    .update();
            if (updated) {
                deleteOfflineToken(order.getPayConfirmToken());
                closed++;
            }
        }
        return closed;
    }

    /** 店铺管理操作：仅订单所属商家或管理员可操作。 */
    private Order requireOrder(Long orderId) {
        Order order = requireExistingOrder(orderId);
        merchantScope.ensureOrderOwned(order);
        return order;
    }

    /** 买家查看/退款：订单购买人可访问，商家查看本店订单也保持兼容。 */
    private Order requireOrderVisible(Long orderId) {
        Order order = requireExistingOrder(orderId);
        ensureOrderVisible(order);
        return order;
    }

    private Order requireExistingOrder(Long orderId) {
        Order order = orderMapper.selectOneById(orderId);
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }

    private void ensureOrderVisible(Order order) {
        if (merchantScope.isAdmin()) {
            return;
        }
        Long userId = UserContext.currentUserId();
        if (userId != null && userId.equals(order.getBuyerUserId())) {
            return;
        }
        if (merchantScope.isMerchant()) {
            merchantScope.ensureOrderOwned(order);
            return;
        }
        throw new BusinessException(ResultCode.FORBIDDEN, "无权查看该订单");
    }

    /** 已支付订单的买家才能下载该商品的私有压缩包。 */
    public Path purchasedPackagePath(Long productId) {
        Long userId = UserContext.currentUserId();
        if (userId == null) {
            throw new BusinessException(ResultCode.FORBIDDEN, "请先登录后再下载");
        }
        List<Order> orders = orderMapper.selectListByQuery(QueryWrapper.create()
                .where(Order::getDeleted).eq(false)
                .and(Order::getBuyerUserId).eq(userId)
                .and(Order::getProductId).eq(productId)
                .and(Order::getStatus).in("TO_SHIP", "SHIPPED", "COMPLETED")
                .orderBy(Order::getCreateTime).desc());
        if (orders.isEmpty()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "购买并支付后才能下载该压缩包");
        }
        for (Order order : orders) {
            Path path = resolvePackagePath(order.getDownloadUrl());
            if (path != null && Files.isRegularFile(path)) {
                return path;
            }
        }
        Product product = productMapper.selectOneById(productId);
        Path fallback = resolvePackagePath(product == null ? null : product.getPackageUrl());
        if (fallback != null && Files.isRegularFile(fallback)) {
            return fallback;
        }
        throw new BusinessException(ResultCode.NOT_FOUND, "下载地址不存在或已失效");
    }

    private Path resolvePackagePath(String packageUrl) {
        if (packageUrl == null || packageUrl.isBlank()) {
            return null;
        }
        String prefix = fileStorageProperties.normalizedPackageUrlPrefix() + "/";
        String value = packageUrl.trim();
        if (!value.startsWith(prefix)) {
            return null;
        }
        String relative = value.substring(prefix.length());
        if (relative.isBlank() || relative.contains("..")) {
            return null;
        }
        Path root = packageRoot();
        Path target = root.resolve(relative).normalize();
        return target.startsWith(root) ? target : null;
    }

    private Path packageRoot() {
        String configured = fileStorageProperties.getPackageStoragePath();
        if (configured == null || configured.isBlank()) {
            configured = "./private-packages";
        }
        return Paths.get(configured).toAbsolutePath().normalize();
    }

    private String packageDeliveryContent(Order order, Product product) {
        String packageUrl = order.getDownloadUrl();
        if (packageUrl == null || packageUrl.isBlank()) {
            packageUrl = product == null ? null : product.getPackageUrl();
        }
        if (packageUrl == null || packageUrl.isBlank()) {
            return null;
        }
        String base = siteBaseUrl == null ? "" : siteBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String text = "下载地址：" + packageUrl;
        if (!base.isEmpty() && order.getId() != null) {
            text += "\n订单详情（登录后下载）：" + base + "/order/" + order.getId();
        }
        return text;
    }

    private void completeOrderWithDelivery(Order order, Product product, String content) {
        order.setDeliveredContent(content);
        order.setStatus("COMPLETED");
        order.setDeliverTime(LocalDateTime.now());
        order.setFinishTime(LocalDateTime.now());
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);

        OrderItem existing = itemMapper.selectOneByQuery(QueryWrapper.create()
                .where(OrderItem::getOrderId).eq(order.getId()));
        OrderItem item = existing == null ? new OrderItem() : existing;
        item.setOrderId(order.getId());
        item.setProductId(product == null ? order.getProductId() : product.getId());
        item.setDeliverContent(content);
        item.setQuantity(order.getQuantity());
        item.setUpdateTime(LocalDateTime.now());
        if (existing == null) {
            item.setCreateTime(LocalDateTime.now());
            item.setDeleted(false);
            itemMapper.insert(item);
        } else {
            itemMapper.update(item);
        }

        if (product != null) {
            product.setSalesCount(product.getSalesCount() == null ? order.getQuantity()
                    : product.getSalesCount() + order.getQuantity());
            productMapper.update(product);
        }
        sendBuyerCardMail(order, content);
    }

    private String normalizeOfflineChannel(String payChannel) {
        if (payChannel == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择支付方式");
        }
        String channel = payChannel.trim().toUpperCase(Locale.ROOT);
        if (!"WECHAT".equals(channel) && !"ALIPAY".equals(channel)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付方式仅支持微信或支付宝");
        }
        return channel;
    }

    /**
     * R-19：令牌必须在 Redis 中存在且在有效期内，确认成功后 getAndDelete + 订单令牌置空，
     * 保证一次性使用；Redis 不可用时不放行，避免绕过 TTL。
     */
    private Order findOfflineConfirmOrder(String paymentCode, String token, boolean consume) {
        if (paymentCode == null || paymentCode.isBlank() || token == null || token.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付码或确认令牌不能为空");
        }
        String key = offlineTokenKey(token.trim());
        Boolean valid;
        try {
            valid = redisTemplate.hasKey(key);
        } catch (Exception e) {
            log.warn("确认令牌校验失败（Redis 不可用），token={}", maskToken(token), e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "确认服务暂不可用，请稍后重试");
        }
        if (!Boolean.TRUE.equals(valid)) {
            throw new BusinessException(ResultCode.NOT_FOUND, "支付确认链接无效或已过期");
        }
        Order order = orderMapper.selectOneByQuery(QueryWrapper.create()
                .where(Order::getPaymentCode).eq(paymentCode.trim())
                .and(Order::getPayConfirmToken).eq(token.trim()));
        if (order == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "支付确认链接无效或已失效");
        }
        if (consume) {
            consumeOfflineToken(order);
        }
        return order;
    }

    private void consumeOfflineToken(Order order) {
        String token = order.getPayConfirmToken();
        if (token == null || token.isBlank()) {
            throw new BusinessException(ResultCode.NOT_FOUND, "支付确认链接已被使用");
        }
        String consumed;
        try {
            consumed = redisTemplate.opsForValue().getAndDelete(offlineTokenKey(token));
        } catch (Exception e) {
            log.warn("确认令牌消费失败（Redis 不可用），token={}", maskToken(token), e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "确认服务暂不可用，请稍后重试");
        }
        if (consumed == null) {
            throw new BusinessException(ResultCode.NOT_FOUND, "支付确认链接无效或已过期");
        }
        boolean updated = UpdateChain.of(orderMapper)
                .set(Order::getPayConfirmToken, null)
                .where(Order::getId).eq(order.getId())
                .and(Order::getPayConfirmToken).eq(token)
                .update();
        if (!updated) {
            throw new BusinessException(ResultCode.CONFLICT, "支付确认链接已被使用");
        }
    }

    private void putOfflineToken(String token, String orderNo) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            redisTemplate.opsForValue().set(offlineTokenKey(token), orderNo,
                    Duration.ofHours(Math.max(1, offlineTokenTtlHours)));
        } catch (Exception e) {
            log.warn("支付确认令牌写入 Redis 失败，订单={}，请检查 Redis 配置", orderNo, e);
            throw new BusinessException(ResultCode.BUSINESS_ERROR, "确认服务暂不可用，请稍后重试");
        }
    }

    private void deleteOfflineToken(String token) {
        if (token == null || token.isBlank()) {
            return;
        }
        try {
            redisTemplate.delete(offlineTokenKey(token));
        } catch (Exception e) {
            log.warn("支付确认令牌清理失败，token={}", maskToken(token), e);
        }
    }

    private String offlineTokenKey(String token) {
        return OFFLINE_TOKEN_PREFIX + token;
    }

    private String maskToken(String token) {
        if (token == null || token.length() <= 6) {
            return "***";
        }
        return token.substring(0, 3) + "***" + token.substring(token.length() - 3);
    }

    private String maskOrderNo(String orderNo) {
        if (orderNo == null || orderNo.length() <= 8) {
            return "****";
        }
        return orderNo.substring(0, 4) + "****" + orderNo.substring(orderNo.length() - 4);
    }

    /** R-04 限流机制：Redis INCR + TTL 滑动窗口（默认 15 分钟最多 5 次失败），
     * 成功即删除计数器；Redis 异常时降级为进程内 ConcurrentHashMap 计数，重启清零。 */
    private String guestRateKey(String contact) {
        HttpServletRequest request = RequestContextHolder.getRequestAttributes() == null
                ? null : ((ServletRequestAttributes) RequestContextHolder.getRequestAttributes()).getRequest();
        // 只使用 TCP 对端地址，不信任客户端可伪造的 X-Forwarded-For；
        // 再叠加联系方式，避免反向代理场景下所有游客共用一个计数器。
        String ip = request == null || request.getRemoteAddr() == null ? "unknown" : request.getRemoteAddr();
        String normalizedContact = contact == null ? "" : contact.trim().toLowerCase(Locale.ROOT);
        return GUEST_RATE_PREFIX + ip + ":" + normalizedContact;
    }

    private void assertGuestAllowed(String key) {
        int failures;
        try {
            String value = redisTemplate.opsForValue().get(key);
            failures = value == null ? 0 : Integer.parseInt(value);
        } catch (Exception e) {
            AtomicInteger counter = memoryFailures.get(key);
            failures = counter == null ? 0 : counter.get();
        }
        if (failures >= Math.max(1, guestQueryMaxFailures)) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "尝试次数过多，请 15 分钟后再试");
        }
    }

    private void recordGuestFailure(String key) {
        try {
            Long count = redisTemplate.opsForValue().increment(key);
            if (count != null && count == 1L) {
                redisTemplate.expire(key, Duration.ofMinutes(Math.max(1, guestQueryWindowMinutes)));
            }
        } catch (Exception e) {
            memoryFailures.computeIfAbsent(key, k -> new AtomicInteger()).incrementAndGet();
        }
    }

    private void recordGuestSuccess(String key) {
        try {
            redisTemplate.delete(key);
        } catch (Exception e) {
            log.debug("Redis 清理游客计数器失败，使用内存兜底", e);
        }
        memoryFailures.remove(key);
    }

    /** R-25：订单邮件通过 outbox 落库后发送，失败进入重试队列，订单状态与通知状态分离。 */
    private void markMailPending(Order order) {
        order.setMailStatus("PENDING");
        order.setUpdateTime(LocalDateTime.now());
        orderMapper.update(order);
    }

    private void sendBuyerPaidMail(Order order) {
        if (!mailGateway.isOrderNotificationMailEnabled()) {
            return;
        }
        if (order.getBuyerUserId() == null) {
            return;
        }
        User buyer = userMapper.selectOneById(order.getBuyerUserId());
        if (buyer == null || buyer.getEmail() == null || buyer.getEmail().isBlank()) {
            return;
        }
        NoticeTemplate template = loadEnabledNoticeTemplate("ORDER_PAY_CONFIRMED_EMAIL");
        if (template == null || template.getContent() == null || template.getContent().isBlank()) {
            log.warn("订单支付确认邮件模板未配置，跳过发送，订单={}", order.getOrderNo());
            return;
        }
        Map<String, Object> vars = new HashMap<>();
        vars.put("appName", applicationName());
        vars.put("orderNo", nullToEmpty(order.getOrderNo()));
        vars.put("productName", nullToEmpty(order.getProductName()));
        vars.put("quantity", order.getQuantity() == null ? "" : order.getQuantity());
        vars.put("payAmount", order.getPayAmount() == null ? "" : order.getPayAmount());
        vars.put("payChannel", payChannelMailText(order.getPayChannel()));
        vars.put("paymentCode", nullToEmpty(order.getPaymentCode()));
        vars.put("payTime", formatDateTime(order.getPayTime()));
        vars.put("deliverType", deliverTypeText(order.getDeliverType()));
        vars.put("deliveredContent", deliveredContentForMail(order));
        String subject = renderTemplate(
                template.getTitle() == null || template.getTitle().isBlank()
                        ? "${appName}订单支付完成通知" : template.getTitle(), vars);
        String content = renderTemplate(template.getContent(), vars);
        mailOutboxService.enqueue("ORDER_PAY_CONFIRMED_EMAIL", order.getId(),
                buyer.getEmail(), subject, content, true);
    }

    private String renderTemplate(String template, Map<String, Object> vars) {
        if (template == null) {
            return "";
        }
        String result = template;
        for (Map.Entry<String, Object> entry : vars.entrySet()) {
            result = result.replace("${" + entry.getKey() + "}",
                    escapeHtmlValue(entry.getValue() == null ? "" : String.valueOf(entry.getValue())));
        }
        return result;
    }

    private NoticeTemplate loadEnabledNoticeTemplate(String code) {
        return noticeTemplateMapper.selectOneByQuery(QueryWrapper.create()
                .where(NoticeTemplate::getCode).eq(code)
                .and(NoticeTemplate::getDeleted).eq(false)
                .and(NoticeTemplate::getStatus).eq("ENABLE"));
    }

    private String formatDateTime(LocalDateTime value) {
        return value == null ? "" : value.format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss"));
    }

    private String escapeHtmlValue(String value) {
        if (value == null) {
            return "";
        }
        return value.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;")
                .replace("\"", "&quot;")
                .replace("'", "&#39;")
                .replace("\r\n", "\n")
                .replace("\r", "\n")
                .replace("\n", "<br/>");
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }

    private String payChannelMailText(String channel) {
        if (channel == null || channel.isBlank()) {
            return "—";
        }
        if ("WECHAT".equals(channel) || "OFFLINE_WECHAT".equals(channel)) {
            return "微信支付（线下）";
        }
        if ("ALIPAY".equals(channel) || "OFFLINE_ALIPAY".equals(channel)) {
            return "支付宝（线下）";
        }
        if ("ONLINE_WECHAT".equals(channel)) {
            return "微信支付（在线）";
        }
        if ("ONLINE_ALIPAY".equals(channel)) {
            return "支付宝（在线）";
        }
        if ("ONLINE_PAYPAL".equals(channel)) {
            return "PayPal（在线）";
        }
        if ("COIN".equals(channel)) {
            return "卡币支付";
        }
        return channel;
    }

    private String deliverTypeText(String deliverType) {
        if ("AUTO".equals(deliverType)) {
            return "自动发货";
        }
        if ("MANUAL".equals(deliverType)) {
            return "人工发货";
        }
        return deliverType == null || deliverType.isBlank() ? "—" : deliverType;
    }

    private String deliveredContentForMail(Order order) {
        String content = order.getDeliveredContent();
        if (content != null && !content.isBlank()) {
            return content;
        }
        return "AUTO".equals(order.getDeliverType())
                ? "自动发货，交付信息将在发货后同步。"
                : "人工发货，请等待卖家发货。";
    }

    private void sendSellerConfirmMail(Order order, boolean reminder) {
        if (!mailGateway.isOrderNotificationMailEnabled()) {
            return;
        }
        Product product = productMapper.selectOneById(order.getProductId());
        User seller = product == null ? null : userMapper.selectOneById(product.getMerchantId());
        if (seller == null || seller.getEmail() == null || seller.getEmail().isBlank()) {
            return;
        }
        String base = siteBaseUrl == null ? "" : siteBaseUrl.trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        String link = base + "/pay-confirm?code=" + order.getPaymentCode()
                + "&token=" + order.getPayConfirmToken();
        String channelText = "ALIPAY".equals(order.getPayChannel()) ? "支付宝" : "微信";
        String subject = applicationName()
                + (reminder ? " 支付确认提醒 - " : " 订单支付确认 - ") + order.getOrderNo();
        String content = (reminder ? "买家提醒您确认一笔线下付款，请点击下方链接确认收款：\n"
                : "您有一笔订单已完成线下付款，请点击链接确认收款：\n")
                + link + "\n\n订单号：" + order.getOrderNo()
                + "\n商品：" + order.getProductName()
                + "\n支付方式：" + channelText
                + "\n支付码：" + order.getPaymentCode()
                + "\n金额：¥" + order.getPayAmount()
                + "\n\n如非本人操作，请忽略此邮件。";
        mailOutboxService.enqueue("ORDER_PAY_CONFIRM_LINK", order.getId(),
                seller.getEmail(), subject, content, false);
    }

    private void markSellerReminded(Long orderId) {
        try {
            redisTemplate.opsForValue().setIfAbsent(
                    sellerRemindKey(orderId), "1", SELLER_REMIND_INTERVAL);
        } catch (Exception e) {
            log.warn("写入催商家限流标记失败，订单={}", orderId, e);
        }
    }

    private String sellerRemindKey(Long orderId) {
        return SELLER_REMIND_PREFIX + orderId;
    }

    private void sendBuyerCardMail(Order order, String content) {
        if (!mailGateway.isOrderNotificationMailEnabled()) {
            return;
        }
        if (content == null || content.isBlank() || order.getBuyerUserId() == null) {
            return;
        }
        User buyer = userMapper.selectOneById(order.getBuyerUserId());
        if (buyer == null || buyer.getEmail() == null || buyer.getEmail().isBlank()) {
            return;
        }
        NoticeTemplate template = loadEnabledNoticeTemplate("ORDER_CARD_DELIVERED_EMAIL");
        if (template == null || template.getContent() == null || template.getContent().isBlank()) {
            log.warn("订单交付邮件模板未配置，跳过发送，订单={}", order.getOrderNo());
            return;
        }
        Map<String, Object> vars = new HashMap<>();
        vars.put("appName", applicationName());
        vars.put("orderNo", nullToEmpty(order.getOrderNo()));
        vars.put("createTime", formatDateTime(order.getCreateTime()));
        vars.put("productName", nullToEmpty(order.getProductName()));
        vars.put("quantity", order.getQuantity() == null ? "" : order.getQuantity());
        vars.put("unitPrice", order.getUnitPrice() == null ? "" : order.getUnitPrice());
        vars.put("payAmount", order.getPayAmount() == null ? "" : order.getPayAmount());
        vars.put("payChannel", payChannelMailText(order.getPayChannel()));
        vars.put("paymentCode", nullToEmpty(order.getPaymentCode()));
        vars.put("payTime", formatDateTime(order.getPayTime()));
        vars.put("deliverType", deliverTypeText(order.getDeliverType()));
        vars.put("deliveredContent", content);
        String subject = renderTemplate(
                template.getTitle() == null || template.getTitle().isBlank()
                        ? "${appName}订单交付通知" : template.getTitle(), vars);
        String html = renderTemplate(template.getContent(), vars);

        markMailPending(order);
        mailOutboxService.enqueue("ORDER_CARD_DELIVERED_EMAIL", order.getId(),
                buyer.getEmail(), subject, html, true);
    }

    private String applicationName() {
        return appName == null || appName.isBlank() ? "KakaData" : appName.trim();
    }

    /** R-04：16 字节 SecureRandom 熵（128 bit），Base64URL 编码，不依赖 Math.random。 */
    private String generateOrderNo() {
        byte[] entropy = new byte[16];
        while (true) {
            secureRandom.nextBytes(entropy);
            String orderNo = "O" + Base64.getUrlEncoder().withoutPadding().encodeToString(entropy);
            Long count = orderMapper.selectCountByQuery(QueryWrapper.create()
                    .where(Order::getOrderNo).eq(orderNo));
            if (count == null || count == 0) {
                return orderNo;
            }
        }
    }

    private String generateOfflineToken() {
        byte[] bytes = new byte[32];
        secureRandom.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String generatePaymentCode() {
        while (true) {
            String code = String.format("%06d", secureRandom.nextInt(1_000_000));
            Long count = orderMapper.selectCountByQuery(QueryWrapper.create()
                    .where(Order::getPaymentCode).eq(code)
                    .and(Order::getStatus).in("PENDING_PAY", "WAIT_SELLER_CONFIRM"));
            if (count == null || count == 0) {
                return code;
            }
        }
    }
}

/**
 * R-25：邮件 outbox 服务。
 * 与 OrderService 同文件声明，避免新增职责文件；作为独立 Spring Bean 由容器扫描注册。
 * enqueue 只负责落库，实际发送由定时任务在业务事务外执行，避免 SMTP I/O 和邮件状态回写持有订单行锁。
 * 发送失败写入 FAILED + next_retry_time 进入重试队列并 log.error 告警，绝不静默吞掉。
 */
@Slf4j
@Component
class MailOutboxService {

    private final JdbcTemplate jdbcTemplate;
    private final MailGateway mailGateway;

    @Value("${kaka.mail.outbox.max-retries:5}")
    private int maxRetries = 5;

    @Value("${kaka.mail.outbox.retry-minutes:5}")
    private long retryMinutes = 5;

    MailOutboxService(JdbcTemplate jdbcTemplate, MailGateway mailGateway) {
        this.jdbcTemplate = jdbcTemplate;
        this.mailGateway = mailGateway;
    }

    void enqueue(String bizType, Long orderId,
                 String to, String subject, String content, boolean html) {
        if (!mailGateway.isOrderNotificationMailEnabled()) {
            log.info("订单通知邮件已配置关闭，跳过入队，bizType={}, orderId={}", bizType, orderId);
            return;
        }
        KeyHolder keyHolder = new GeneratedKeyHolder();
        jdbcTemplate.update(connection -> {
            PreparedStatement ps = connection.prepareStatement(
                    "INSERT INTO t_mail_outbox (biz_type, order_id, recipient, subject, content, "
                            + "status, retry_count, next_retry_time, create_time, update_time, deleted) "
                            + "VALUES (?, ?, ?, ?, ?, 'PENDING', 0, NOW(), NOW(), NOW(), 0)",
                    Statement.RETURN_GENERATED_KEYS);
            ps.setString(1, bizType);
            ps.setObject(2, orderId);
            ps.setString(3, to);
            ps.setString(4, subject);
            ps.setString(5, content);
            return ps;
        }, keyHolder);
        Number key = keyHolder.getKey();
        if (key == null) {
            log.error("[MAIL-ALERT] 邮件 outbox 写入后未取得主键，bizType={}, orderId={}", bizType, orderId);
            return;
        }
        log.info("邮件已写入 outbox，等待后台发送，outboxId={}, bizType={}, orderId={}",
                key.longValue(), bizType, orderId);
    }

    private void deliver(Long id, String bizType, Long orderId, boolean trackOrderMailStatus,
                         String to, String subject, String content, boolean html, int retryCount) {
        if (!mailGateway.isOrderNotificationMailEnabled()) {
            log.debug("订单通知邮件已关闭，跳过投递，outboxId={}, bizType={}, orderId={}",
                    id, bizType, orderId);
            return;
        }
        try {
            if (html) {
                mailGateway.sendHtml(to, subject, content);
            } else {
                mailGateway.sendText(to, subject, content);
            }
            jdbcTemplate.update("UPDATE t_mail_outbox SET status='SENT', last_error=NULL, update_time=NOW() "
                    + "WHERE id=?", id);
            updateOrderMailStatus(id, orderId, "SENT", trackOrderMailStatus);
            log.info("邮件发送成功，outboxId={}，bizType={}，orderId={}", id, bizType, orderId);
        } catch (Exception e) {
            handleFailure(id, bizType, orderId, trackOrderMailStatus, to, subject, content, html, retryCount, e);
        }
    }

    private void handleFailure(Long id, String bizType, Long orderId, boolean trackOrderMailStatus,
                               String to, String subject, String content, boolean html,
                               int retryCount, Exception error) {
        int nextRetry = retryCount + 1;
        String status = nextRetry >= Math.max(1, maxRetries) ? "DEAD" : "FAILED";
        String errorMessage = error == null ? "" : String.valueOf(error);
        if (errorMessage.length() > 500) {
            errorMessage = errorMessage.substring(0, 500);
        }
        jdbcTemplate.update("UPDATE t_mail_outbox SET status=?, retry_count=?, next_retry_time=?, "
                        + "last_error=?, update_time=NOW() WHERE id=?",
                status, nextRetry, Timestamp.valueOf(LocalDateTime.now().plusMinutes(Math.max(1, retryMinutes))),
                errorMessage, id);
        updateOrderMailStatus(id, orderId, status, trackOrderMailStatus);
        log.error("[MAIL-ALERT] 邮件发送失败，进入重试队列：outboxId={}, bizType={}, orderId={}, to={}, "
                + "attempt={}, status={}, error={}", id, bizType, orderId, to, nextRetry, status, errorMessage);
    }

    /**
     * 订单邮件状态是通知状态，outbox 才是投递事实来源。这里失败只告警，
     * 不能让订单状态回写异常影响投递结果或阻塞业务事务。
     */
    private void updateOrderMailStatus(Long outboxId, Long orderId, String status, boolean trackOrderMailStatus) {
        if (!trackOrderMailStatus || orderId == null) {
            return;
        }
        try {
            jdbcTemplate.update("UPDATE t_order SET mail_status=?, update_time=NOW() WHERE id=?", status, orderId);
        } catch (Exception e) {
            log.error("[MAIL-ALERT] 更新订单邮件状态失败，outboxId={}, orderId={}, mailStatus={}",
                    outboxId, orderId, status, e);
        }
    }

    /** 每分钟重试到期队列，批量 20 条；通过状态抢占避免并发重复发送。 */
    @Scheduled(fixedDelay = 60_000)
    public void retryOutbox() {
        List<Map<String, Object>> rows;
        try {
            rows = jdbcTemplate.queryForList(
                    "SELECT id, biz_type, order_id, recipient, subject, content, retry_count "
                            + "FROM t_mail_outbox WHERE deleted=0 AND status IN ('PENDING','FAILED') "
                            + "AND next_retry_time<=NOW() ORDER BY id LIMIT 20");
        } catch (Exception e) {
            log.error("[MAIL-ALERT] 邮件重试队列读取失败，请检查 t_mail_outbox 表", e);
            return;
        }
        for (Map<String, Object> row : rows) {
            Long id = ((Number) row.get("id")).longValue();
            try {
                int claimed = jdbcTemplate.update(
                        "UPDATE t_mail_outbox SET status='SENDING', update_time=NOW() "
                                + "WHERE id=? AND status IN ('PENDING','FAILED')", id);
                if (claimed != 1) {
                    continue;
                }
                Number orderId = (Number) row.get("order_id");
                deliver(id, String.valueOf(row.get("biz_type")),
                        orderId == null ? null : orderId.longValue(),
                        "ORDER_CARD_DELIVERED_EMAIL".equals(row.get("biz_type"))
                                || "ORDER_PAY_CONFIRMED_EMAIL".equals(row.get("biz_type")),
                        String.valueOf(row.get("recipient")),
                        String.valueOf(row.get("subject")),
                        String.valueOf(row.get("content")),
                        !"ORDER_PAY_CONFIRM_LINK".equals(row.get("biz_type")),
                        ((Number) row.get("retry_count")).intValue());
            } catch (Exception e) {
                log.error("[MAIL-ALERT] 邮件 outbox 处理异常，outboxId={}, bizType={}, orderId={}",
                        id, row.get("biz_type"), row.get("order_id"), e);
            }
        }
    }
}
