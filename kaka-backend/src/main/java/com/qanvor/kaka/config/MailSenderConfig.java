package com.qanvor.kaka.config;

import jakarta.mail.internet.MimeMessage;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.mail.MailProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;

import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Properties;

@Slf4j
@Configuration
@EnableConfigurationProperties(MailProperties.class)
public class MailSenderConfig {

    @Bean
    public JavaMailSender javaMailSender(MailProperties mailProperties) {
        int port = mailProperties.getPort() > 0 ? mailProperties.getPort() : 25;
        String host = mailProperties.getHost() == null || mailProperties.getHost().isBlank()
                ? "localhost"
                : mailProperties.getHost();
        String username = mailProperties.getUsername();
        String password = mailProperties.getPassword();
        boolean hasCredentials = username != null && !username.isBlank()
                && password != null && !password.isBlank();

        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(host);
        sender.setPort(port);
        sender.setUsername(username);
        sender.setPassword(password);
        sender.setDefaultEncoding(mailProperties.getDefaultEncoding() == null
                ? "UTF-8"
                : mailProperties.getDefaultEncoding().name());

        Properties props = sender.getJavaMailProperties();
        props.putAll(mailProperties.getProperties());
        props.put("mail.transport.protocol", "smtp");
        props.put("mail.smtp.auth", hasCredentials ? "true" : "false");
        props.put("mail.smtp.connectiontimeout", "5000");
        props.put("mail.smtp.timeout", "5000");
        props.put("mail.smtp.writetimeout", "5000");
        props.put("mail.smtp.starttls.required", "false");

        // 465 使用 SSL；587/25 使用 STARTTLS；其他端口（如本地测试 SMTP）不启用加密
        if (port == 465) {
            props.put("mail.smtp.ssl.enable", "true");
            props.put("mail.smtp.starttls.enable", "false");
        } else if (port == 587 || port == 25) {
            props.put("mail.smtp.ssl.enable", "false");
            props.put("mail.smtp.starttls.enable", "true");
        } else {
            props.put("mail.smtp.ssl.enable", "false");
            props.put("mail.smtp.starttls.enable", "false");
        }

        log.info("SMTP 配置已加载（未配置 RESEND_API_KEY 时使用）：host={}, port={}, username={}, auth={}",
                host, port, username == null || username.isBlank() ? "(未配置)" : username, hasCredentials);
        return sender;
    }

    @Bean
    public RestClient resendRestClient(
            @Value("${kaka.mail.resend.base-url:https://api.resend.com}") String baseUrl,
            @Value("${kaka.mail.resend.api-key:}") String apiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(5));
        factory.setReadTimeout(Duration.ofSeconds(15));
        RestClient.Builder builder = RestClient.builder()
                .baseUrl(trimTrailingSlash(baseUrl))
                .requestFactory(factory);
        if (apiKey != null && !apiKey.isBlank()) {
            builder.defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey.trim());
        }
        return builder.build();
    }

    @Bean
    public MailGateway mailGateway(
            RestClient resendRestClient,
            JavaMailSender javaMailSender,
            @Value("${kaka.mail.resend.api-key:}") String apiKey,
            @Value("${kaka.mail.from:}") String mailFrom,
            @Value("${spring.mail.properties.from:}") String springMailFrom,
            @Value("${spring.mail.username:}") String mailUsername,
            @Value("${kaka.mail.order-notification-enabled:true}") boolean orderNotificationMailEnabled) {
        return new MailGateway(
                resendRestClient,
                javaMailSender,
                apiKey == null ? "" : apiKey.trim(),
                mailFrom == null ? "" : mailFrom.trim(),
                springMailFrom == null ? "" : springMailFrom.trim(),
                mailUsername == null ? "" : mailUsername.trim(),
                orderNotificationMailEnabled);
    }

    private static String trimTrailingSlash(String value) {
        String trimmed = value == null || value.isBlank() ? "https://api.resend.com" : value.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        return trimmed;
    }

    /**
     * 统一邮件发送网关：配置 RESEND_API_KEY 时走 Resend API，否则兼容原 SMTP。
     * 业务侧只依赖该网关，不再直接操作 JavaMailSender 或 MimeMessage。
     */
    @Slf4j
    public static class MailGateway {

        private final RestClient resend;
        private final JavaMailSender smtpSender;
        private final String apiKey;
        private final String from;
        private final String springMailFrom;
        private final String username;
        private final boolean orderNotificationMailEnabled;

        MailGateway(RestClient resend, JavaMailSender smtpSender,
                    String apiKey, String from, String springMailFrom, String username,
                    boolean orderNotificationMailEnabled) {
            this.resend = resend;
            this.smtpSender = smtpSender;
            this.apiKey = apiKey;
            this.from = from;
            this.springMailFrom = springMailFrom;
            this.username = username;
            this.orderNotificationMailEnabled = orderNotificationMailEnabled;
        }

        public boolean isOrderNotificationMailEnabled() {
            return orderNotificationMailEnabled;
        }

        public void sendText(String to, String subject, String text) {
            if (usesResend()) {
                Map<String, Object> body = baseBody(to, subject);
                body.put("text", text == null ? "" : text);
                sendByResend(to, body);
                return;
            }
            SimpleMailMessage message = new SimpleMailMessage();
            message.setFrom(requireFrom());
            message.setTo(to);
            message.setSubject(subject == null ? "" : subject);
            message.setText(text == null ? "" : text);
            smtpSender.send(message);
        }

        public void sendHtml(String to, String subject, String html) {
            if (usesResend()) {
                Map<String, Object> body = baseBody(to, subject);
                body.put("html", html == null ? "" : html);
                sendByResend(to, body);
                return;
            }
            try {
                MimeMessage mimeMessage = smtpSender.createMimeMessage();
                MimeMessageHelper helper = new MimeMessageHelper(mimeMessage, true, "UTF-8");
                helper.setFrom(requireFrom());
                helper.setTo(to);
                helper.setSubject(subject == null ? "" : subject);
                helper.setText(html == null ? "" : html, true);
                smtpSender.send(mimeMessage);
            } catch (MailSendException e) {
                throw e;
            } catch (Exception e) {
                throw new MailSendException("构造 HTML 邮件失败", e);
            }
        }

        private boolean usesResend() {
            return apiKey != null && !apiKey.isBlank();
        }

        private Map<String, Object> baseBody(String to, String subject) {
            Map<String, Object> body = new LinkedHashMap<>();
            body.put("from", requireFrom());
            body.put("to", List.of(to));
            body.put("subject", subject == null ? "" : subject);
            return body;
        }

        private void sendByResend(String to, Map<String, Object> body) {
            try {
                String response = resend.post()
                        .uri("/emails")
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(body)
                        .retrieve()
                        .body(String.class);
                log.info("Resend 邮件已提交，to={}, response={}", maskEmail(to), abbreviate(response));
            } catch (HttpStatusCodeException e) {
                throw new MailSendException("Resend API 返回 " + e.getStatusCode().value()
                        + "：" + abbreviate(e.getResponseBodyAsString()));
            } catch (Exception e) {
                throw new MailSendException("Resend API 调用失败：" + e.getMessage(), e);
            }
        }

        private String requireFrom() {
            if (from != null && !from.isBlank()) {
                return from;
            }
            if (springMailFrom != null && !springMailFrom.isBlank()) {
                return springMailFrom;
            }
            if (username != null && !username.isBlank()) {
                return username;
            }
            throw new MailSendException("发件地址未配置，请设置 MAIL_FROM 或 MAIL_USERNAME");
        }

        private static String maskEmail(String email) {
            if (email == null || email.isBlank()) {
                return "";
            }
            int at = email.indexOf('@');
            if (at <= 1) {
                return "***";
            }
            return email.substring(0, 1) + "***" + email.substring(at);
        }

        private static String abbreviate(String value) {
            if (value == null || value.isBlank()) {
                return "";
            }
            String compact = value.replaceAll("\\s+", " ");
            return compact.length() <= 300 ? compact : compact.substring(0, 300) + "...";
        }
    }
}
