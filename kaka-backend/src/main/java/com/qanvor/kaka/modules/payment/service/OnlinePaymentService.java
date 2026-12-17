package com.qanvor.kaka.modules.payment.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.mybatisflex.core.query.QueryWrapper;
import com.qanvor.kaka.common.BusinessException;
import com.qanvor.kaka.common.ResultCode;
import com.qanvor.kaka.modules.channel.entity.PaymentChannel;
import com.qanvor.kaka.modules.channel.mapper.PaymentChannelMapper;
import com.qanvor.kaka.modules.order.entity.Order;
import com.qanvor.kaka.modules.order.service.OrderService;
import com.qanvor.kaka.modules.product.entity.Product;
import com.qanvor.kaka.modules.product.mapper.ProductMapper;
import com.qanvor.kaka.modules.system.service.SystemConfigService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * 在线支付统一入口：微信、支付宝、PayPal 由平台支付通道配置驱动。
 * gatewayUrl 未配置或指向 /api/pay/mock 时使用本地测试网关；
 * 生产只需在管理端填入真实网关地址和 App ID / 商户号 / AppKey，无需改代码。
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OnlinePaymentService {

    private static final Set<String> SUPPORTED_TYPES = Set.of("WECHAT", "ALIPAY", "PAYPAL");
    private static final String MOCK_GATEWAY_HINT = "/api/pay/mock";
    private static final long SIGN_TTL_MS = 5 * 60 * 1000L;
    private static final String DEFAULT_APP_KEY_PLACEHOLDER = "__APP_KEY_REQUIRED__";
    private static final Set<String> LEGACY_DEFAULT_APP_KEYS = Set.of(
            "test-alipay-app-key", "test-wechat-app-key", "test-paypal-app-key", "test-app-key");
    private static final String NOTIFY_DEDUPE_PREFIX = "kaka:pay-notify:";

    private final PaymentChannelMapper channelMapper;
    private final OrderService orderService;
    private final ObjectMapper objectMapper;
    private final StringRedisTemplate redisTemplate;
    private final JdbcTemplate jdbcTemplate;
    private final SystemConfigService systemConfigService;
    private final ProductMapper productMapper;

    @Value("${kaka.payment.notify-base-url:http://127.0.0.1:8080/api}")
    private String notifyBaseUrl;

    @Value("${kaka.site.base-url:http://127.0.0.1:5173}")
    private String siteBaseUrl;

    /** 测试收银台默认关闭；仅在本地/测试环境显式开启并注入真实 AppKey 后可用。 */
    @Value("${kaka.payment.mock-enabled:false}")
    private boolean mockEnabled;

    @Value("${kaka.payment.notify-dedupe-hours:24}")
    private long notifyDedupeHours;

    /** 前台可选在线支付渠道：只返回平台启用且当前支持的类型。 */
    public List<PaymentChannel> availableChannels() {
        if (!systemConfigService.isOnlinePaymentEnabled()) {
            return List.of();
        }
        List<PaymentChannel> channels = channelMapper.selectListByQuery(
                QueryWrapper.create().where(PaymentChannel::getDeleted).eq(false)
                        .and(PaymentChannel::getStatus).eq("ENABLE")
                        .orderBy(PaymentChannel::getSort).asc())
                .stream()
                .filter(channel -> channel.getType() != null
                        && SUPPORTED_TYPES.contains(channel.getType().toUpperCase(Locale.ROOT)))
                .collect(Collectors.toList());
        channels.forEach(channel -> channel.setAppKey(null));
        return channels;
    }

    /** 创建在线支付单，返回可用于跳转的支付地址。 */
    public Map<String, Object> createPayment(Long orderId, String channelCode) {
        if (!systemConfigService.isOnlinePaymentEnabled()) {
            throw new BusinessException(ResultCode.FORBIDDEN, "在线支付已关闭，请使用线下转账");
        }
        Order order = orderService.requirePayableOrder(orderId);
        PaymentChannel channel = findChannel(channelCode, true);
        String tradeNo = "OP" + Instant.now().toEpochMilli()
                + UUID.randomUUID().toString().replace("-", "").substring(0, 6);

        Map<String, String> params = new LinkedHashMap<>();
        params.put("channel", channel.getCode());
        params.put("orderNo", order.getOrderNo());
        params.put("amount", order.getPayAmount().setScale(2, RoundingMode.HALF_UP).toPlainString());
        params.put("tradeNo", tradeNo);
        params.put("appId", nullToEmpty(channel.getAppId()));
        params.put("merchantNo", nullToEmpty(channel.getMerchantNo()));
        params.put("notifyUrl", normalizeBaseUrl(notifyBaseUrl) + "/pay/notify/" + channel.getCode());
        params.put("returnUrl", normalizeBaseUrl(siteBaseUrl) + "/order/" + orderId);
        params.put("timestamp", String.valueOf(Instant.now().toEpochMilli()));
        params.put("nonce", UUID.randomUUID().toString().replace("-", ""));
        if (systemConfigService.isFundPoolEnabled()) {
            params.put("settlementMode", "PLATFORM_FUND_POOL");
        } else {
            Product product = productMapper.selectOneById(order.getProductId());
            params.put("settlementMode", "DIRECT_SELLER");
            params.put("sellerUserId", product == null || product.getMerchantId() == null
                    ? "" : String.valueOf(product.getMerchantId()));
        }
        String sign = sign(params, channel.getAppKey());
        params.put("sign", sign);

        orderService.markOnlinePayment(orderId, channel.getCode(), tradeNo);

        String payUrl;
        if ("MOCK".equals(resolveMode(channel))) {
            payUrl = buildMockCheckoutUrl(params, sign);
        } else {
            payUrl = requestGateway(channel, params);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("payUrl", payUrl);
        data.put("channelCode", channel.getCode());
        data.put("channelName", channel.getName());
        data.put("orderNo", order.getOrderNo());
        data.put("tradeNo", tradeNo);
        data.put("amount", params.get("amount"));
        data.put("mode", resolveMode(channel));
        return data;
    }

    /**
     * 支付网关异步回调：必须使用 ENABLE 通道 + 验签 + Redis SETNX 去重，
     * 金额/交易号由服务端支付单（OrderService.payCallback）严格核对，全链路记录回调流水。
     */
    public void handleNotify(String channelCode, Map<String, Object> body) {
        Map<String, String> params = toStringMap(body);
        String orderNo = params.get("orderNo");
        String tradeNo = params.get("tradeNo");
        String nonce = params.get("nonce");
        String sign = params.remove("sign");
        PaymentChannel channel = null;
        try {
            channel = findChannel(channelCode, true);
            if (sign == null || sign.isBlank() || !verify(params, sign, channel.getAppKey())) {
                rejectCallback("签名校验失败或 AppKey 为默认值");
            }
            if (!"SUCCESS".equalsIgnoreCase(nullToEmpty(params.get("status")))) {
                rejectCallback("回调状态非成功");
            }
            if (tradeNo == null || tradeNo.isBlank()) {
                rejectCallback("交易号为空");
            }

            BigDecimal amount = null;
            try {
                amount = new BigDecimal(params.get("amount"));
            } catch (Exception e) {
                rejectCallback("金额格式不正确");
            }

            String dedupeKey = NOTIFY_DEDUPE_PREFIX + channel.getCode() + ":"
                    + tradeNo + ":" + nullToEmpty(nonce);
            Boolean first = Boolean.FALSE;
            try {
                first = redisTemplate.opsForValue().setIfAbsent(dedupeKey, "1",
                        Duration.ofHours(Math.max(1, notifyDedupeHours)));
            } catch (Exception e) {
                log.error("[PAY-ALERT] 支付回调去重服务不可用，拒绝处理以避免重放，channel={}, tradeNo={}",
                        channel.getCode(), tradeNo, e);
                rejectCallback("去重服务不可用");
            }
            if (!Boolean.TRUE.equals(first)) {
                recordCallback(channel.getCode(), tradeNo, nonce, orderNo, amount, "DUPLICATE",
                        "channel+tradeNo+nonce 重复，已忽略");
                log.info("支付回调重复通知已忽略，channel={}, tradeNo={}, orderNo={}",
                        channel.getCode(), tradeNo, orderNo);
                return;
            }

            orderService.payCallback(orderNo, "ONLINE_" + channel.getCode(), tradeNo, amount);
            recordCallback(channel.getCode(), tradeNo, nonce, orderNo, amount, "SUCCESS", null);
        } catch (BusinessException e) {
            if (channel != null) {
                recordCallback(channel.getCode(), tradeNo, nonce, orderNo, null, "REJECTED", e.getMessage());
            }
            throw e;
        }
    }

    /** 统一拒绝分支：抛出业务异常，由 handleNotify 的 catch 统一落流水。 */
    private void rejectCallback(String reason) {
        throw new BusinessException(ResultCode.BAD_REQUEST, "支付回调校验失败：" + reason);
    }

    /** 回调流水落库；审计写入失败必须告警，但不能阻断支付主链路。 */
    private void recordCallback(String channel, String tradeNo, String nonce, String orderNo,
                                BigDecimal amount, String result, String detail) {
        try {
            jdbcTemplate.update("INSERT INTO t_payment_callback_log "
                            + "(channel, trade_no, nonce, order_no, amount, result, detail, create_time, update_time, deleted) "
                            + "VALUES (?, ?, ?, ?, ?, ?, ?, NOW(), NOW(), 0)",
                    channel, tradeNo, nonce, orderNo, amount, result,
                    detail == null || detail.length() <= 500 ? detail : detail.substring(0, 500));
        } catch (Exception e) {
            log.error("[PAY-ALERT] 支付回调流水写入失败，channel={}, tradeNo={}, result={}",
                    channel, tradeNo, result, e);
        }
    }

    /** 本地测试网关收银台页面（默认关闭，需显式开启且注入真实 AppKey）。 */
    public String mockCheckoutHtml(String token, String sign) {
        if (!mockEnabled) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "测试支付收银台未启用");
        }
        Map<String, String> params = decodeToken(token, sign);
        PaymentChannel channel = findChannel(params.get("channel"), false);
        String html = "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>测试支付收银台</title>"
                + "<style>body{font-family:Arial,sans-serif;background:#f5f7fa;padding:40px;color:#1f2937}"
                + ".card{max-width:480px;margin:auto;padding:28px;background:#fff;border-radius:12px;box-shadow:0 8px 24px rgba(0,0,0,.08)}"
                + "h1{font-size:20px;margin:0 0 20px}.row{padding:10px 0;border-bottom:1px solid #eee;display:flex;justify-content:space-between}"
                + "button{margin-top:24px;width:100%;padding:12px;border:0;border-radius:8px;background:#4f46e5;color:#fff;font-size:16px;cursor:pointer}"
                + ".tip{font-size:12px;color:#6b7280;margin-top:12px}</style></head><body><div class=\"card\">"
                + "<h1>测试支付收银台 - " + esc(channel.getName()) + "</h1>"
                + "<div class=\"row\"><span>订单号</span><strong>" + esc(params.get("orderNo")) + "</strong></div>"
                + "<div class=\"row\"><span>交易号</span><strong>" + esc(params.get("tradeNo")) + "</strong></div>"
                + "<div class=\"row\"><span>金额</span><strong>¥" + esc(params.get("amount")) + "</strong></div>"
                + "<form method=\"post\" action=\"" + esc(normalizeBaseUrl(notifyBaseUrl) + "/pay/mock/confirm") + "\">"
                + "<input type=\"hidden\" name=\"token\" value=\"" + esc(token) + "\">"
                + "<input type=\"hidden\" name=\"sign\" value=\"" + esc(sign) + "\">"
                + "<button type=\"submit\">确认支付</button></form>"
                + "<p class=\"tip\">这是平台测试数据网关，不会产生真实扣款。</p></div></body></html>";
        return html;
    }

    /** 本地测试网关确认支付：默认关闭，仅测试环境可用，仍走订单支付成功链路。 */
    public String mockConfirm(String token, String sign) {
        if (!mockEnabled) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "测试支付收银台未启用");
        }
        Map<String, String> params = decodeToken(token, sign);
        orderService.payCallback(params.get("orderNo"), "ONLINE_" + params.get("channel"),
                params.get("tradeNo"), new BigDecimal(params.get("amount")));
        String returnUrl = params.get("returnUrl");
        return "<!doctype html><html lang=\"zh-CN\"><head><meta charset=\"utf-8\">"
                + "<meta http-equiv=\"refresh\" content=\"1;url=" + esc(returnUrl) + "\">"
                + "<title>支付完成</title></head><body style=\"font-family:Arial,sans-serif;padding:40px\">"
                + "<h2>支付成功，正在返回订单详情...</h2>"
                + "<p><a href=\"" + esc(returnUrl) + "\">立即返回</a></p></body></html>";
    }

    private PaymentChannel findChannel(String code, boolean requireEnabled) {
        if (code == null || code.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "请选择支付方式");
        }
        QueryWrapper qw = QueryWrapper.create().where(PaymentChannel::getCode).eq(code.trim())
                .and(PaymentChannel::getDeleted).eq(false);
        if (requireEnabled) {
            qw.and(PaymentChannel::getStatus).eq("ENABLE");
        }
        PaymentChannel channel = channelMapper.selectOneByQuery(qw);
        if (channel == null) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付通道不存在或未启用");
        }
        if (channel.getType() == null || !SUPPORTED_TYPES.contains(channel.getType().toUpperCase(Locale.ROOT))) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "该支付通道暂不支持在线支付");
        }
        // R-07：SQL 中 AppKey 为占位符，生产必须通过管理端/环境变量注入真实密钥。
        if (isDefaultAppKey(channel.getAppKey())) {
            throw new BusinessException(ResultCode.BAD_REQUEST,
                    "支付通道 AppKey 未配置或仍为默认值，生产环境必须注入真实 AppKey");
        }
        return channel;
    }

    private boolean isDefaultAppKey(String appKey) {
        if (appKey == null || appKey.isBlank()) {
            return true;
        }
        String value = appKey.trim();
        String lower = value.toLowerCase(Locale.ROOT);
        return DEFAULT_APP_KEY_PLACEHOLDER.equals(value)
                || LEGACY_DEFAULT_APP_KEYS.contains(lower)
                || lower.contains("please-change")
                || lower.contains("placeholder");
    }

    private String resolveMode(PaymentChannel channel) {
        String gateway = nullToEmpty(channel.getGatewayUrl()).trim();
        try {
            if (channel.getConfigJson() != null && !channel.getConfigJson().isBlank()) {
                JsonNode node = objectMapper.readTree(channel.getConfigJson());
                String mode = node.path("mode").asText("").trim().toUpperCase(Locale.ROOT);
                if ("MOCK".equals(mode) || "GATEWAY".equals(mode)) {
                    return mode;
                }
            }
        } catch (IOException e) {
            log.warn("支付通道扩展配置解析失败，按网关地址判断模式，code={}", channel.getCode(), e);
        }
        return gateway.isEmpty() || gateway.startsWith(MOCK_GATEWAY_HINT) ? "MOCK" : "GATEWAY";
    }

    private String requestGateway(PaymentChannel channel, Map<String, String> params) {
        String form = params.entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey()))
                .map(entry -> encode(entry.getKey()) + "=" + encode(nullToEmpty(entry.getValue())))
                .collect(Collectors.joining("&"));
        HttpRequest request = HttpRequest.newBuilder(URI.create(channel.getGatewayUrl().trim()))
                .header("Content-Type", "application/x-www-form-urlencoded; charset=UTF-8")
                .POST(HttpRequest.BodyPublishers.ofString(form, StandardCharsets.UTF_8))
                .build();
        try {
            HttpResponse<String> response = HttpClient.newHttpClient()
                    .send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
            if (response.statusCode() < 200 || response.statusCode() >= 300) {
                throw new BusinessException("支付网关返回异常状态：" + response.statusCode());
            }
            JsonNode node = objectMapper.readTree(response.body());
            for (String key : new String[]{"payUrl", "checkoutUrl", "qrCodeUrl", "url"}) {
                String value = node.path(key).asText("");
                if (!value.isBlank()) {
                    return value;
                }
            }
            throw new BusinessException("支付网关未返回支付地址");
        } catch (IOException e) {
            throw new BusinessException("请求支付网关失败：" + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new BusinessException("请求支付网关被中断");
        }
    }

    private String buildMockCheckoutUrl(Map<String, String> params, String sign) {
        Map<String, String> unsigned = new LinkedHashMap<>(params);
        unsigned.remove("sign");
        try {
            String token = Base64.getUrlEncoder().withoutPadding()
                    .encodeToString(objectMapper.writeValueAsBytes(unsigned));
            return normalizeBaseUrl(notifyBaseUrl) + "/pay/mock/checkout?token=" + encode(token)
                    + "&sign=" + encode(sign);
        } catch (IOException e) {
            throw new BusinessException("生成测试支付地址失败：" + e.getMessage());
        }
    }

    private Map<String, String> decodeToken(String token, String sign) {
        if (token == null || token.isBlank() || sign == null || sign.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付参数不完整");
        }
        try {
            String padded = token;
            while (padded.length() % 4 != 0) {
                padded += "=";
            }
            byte[] json = Base64.getUrlDecoder().decode(padded);
            JsonNode node = objectMapper.readTree(json);
            Map<String, String> params = new LinkedHashMap<>();
            node.fields().forEachRemaining(entry -> params.put(entry.getKey(), entry.getValue().asText("")));
            PaymentChannel channel = findChannel(params.get("channel"), false);
            if (!verify(params, sign, channel.getAppKey())) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "测试支付参数签名无效");
            }
            return params;
        } catch (IllegalArgumentException | IOException e) {
            log.warn("测试支付参数解析失败", e);
            throw new BusinessException(ResultCode.BAD_REQUEST, "测试支付参数格式不正确");
        }
    }

    private String sign(Map<String, String> params, String appKey) {
        if (appKey == null || appKey.isBlank()) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付通道未配置 AppKey");
        }
        try {
            Mac mac = Mac.getInstance("HmacSHA256");
            mac.init(new SecretKeySpec(appKey.getBytes(StandardCharsets.UTF_8), "HmacSHA256"));
            byte[] digest = mac.doFinal(canonical(params).getBytes(StandardCharsets.UTF_8));
            return Base64.getUrlEncoder().withoutPadding().encodeToString(digest);
        } catch (Exception e) {
            throw new BusinessException("支付签名计算失败");
        }
    }

    private boolean verify(Map<String, String> params, String sign, String appKey) {
        String timestamp = params.get("timestamp");
        try {
            long delta = Math.abs(System.currentTimeMillis() - Long.parseLong(timestamp));
            if (delta > SIGN_TTL_MS) {
                throw new BusinessException(ResultCode.BAD_REQUEST, "支付回调已过期");
            }
        } catch (NumberFormatException e) {
            throw new BusinessException(ResultCode.BAD_REQUEST, "支付回调时间戳无效");
        }
        String expected = sign(params, appKey);
        return MessageDigest.isEqual(expected.getBytes(StandardCharsets.UTF_8),
                sign.getBytes(StandardCharsets.UTF_8));
    }

    private String canonical(Map<String, String> params) {
        return params.entrySet().stream()
                .filter(entry -> !"sign".equals(entry.getKey()))
                .sorted(Map.Entry.comparingByKey())
                .map(entry -> entry.getKey() + "=" + nullToEmpty(entry.getValue()))
                .collect(Collectors.joining("&"));
    }

    private Map<String, String> toStringMap(Map<String, Object> body) {
        Map<String, String> result = new LinkedHashMap<>();
        if (body != null) {
            body.forEach((key, value) -> result.put(key, value == null ? "" : String.valueOf(value)));
        }
        return result;
    }

    private String normalizeBaseUrl(String value) {
        String base = nullToEmpty(value).trim();
        while (base.endsWith("/")) {
            base = base.substring(0, base.length() - 1);
        }
        return base;
    }

    private String encode(String value) {
        return URLEncoder.encode(nullToEmpty(value), StandardCharsets.UTF_8);
    }

    private String esc(String value) {
        return nullToEmpty(value).replace("&", "&amp;").replace("<", "&lt;")
                .replace(">", "&gt;").replace("\"", "&quot;").replace("'", "&#39;");
    }

    private String nullToEmpty(String value) {
        return value == null ? "" : value;
    }
}
