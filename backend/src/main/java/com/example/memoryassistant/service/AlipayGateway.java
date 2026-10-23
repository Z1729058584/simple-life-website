package com.example.memoryassistant.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.net.URI;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.security.KeyFactory;
import java.security.Signature;
import java.security.spec.PKCS8EncodedKeySpec;
import java.security.spec.X509EncodedKeySpec;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Base64;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

@Component
public class AlipayGateway {
    private final ObjectMapper json;
    private final String appId;
    private final String privateKey;
    private final String publicKey;
    private final String sellerId;
    private final String notifyUrl;
    private final String returnUrl;
    private final String gatewayUrl;
    private final boolean commerceEnabled;

    public AlipayGateway(ObjectMapper json,
        @Value("${app.alipay.app-id:}") String appId,
        @Value("${app.alipay.merchant-private-key:}") String privateKey,
        @Value("${app.alipay.public-key:}") String publicKey,
        @Value("${app.alipay.seller-id:}") String sellerId,
        @Value("${app.alipay.notify-url:}") String notifyUrl,
        @Value("${app.alipay.return-url:}") String returnUrl,
        @Value("${app.alipay.gateway-url:https://openapi.alipay.com/gateway.do}") String gatewayUrl,
        @Value("${app.commerce.enabled:false}") boolean commerceEnabled) {
        this.json = json;
        this.appId = appId;
        this.privateKey = privateKey;
        this.publicKey = publicKey;
        this.sellerId = sellerId;
        this.notifyUrl = notifyUrl;
        this.returnUrl = returnUrl;
        this.gatewayUrl = gatewayUrl;
        this.commerceEnabled = commerceEnabled;
    }

    public boolean ready() {
        return commerceEnabled && checkoutReady();
    }

    private boolean verificationReady() {
        if (appId.isBlank() || publicKey.isBlank() || sellerId.isBlank()) return false;
        try {
            KeyFactory.getInstance("RSA").generatePublic(
                new X509EncodedKeySpec(Base64.getDecoder().decode(clean(publicKey))));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    private boolean checkoutReady() {
        if (!verificationReady() || privateKey.isBlank()) return false;
        if (!notifyUrl.startsWith("https://") || !returnUrl.startsWith("https://")) return false;
        try {
            URI gateway = URI.create(gatewayUrl);
            if (!"https".equals(gateway.getScheme())
                || !("openapi.alipay.com".equals(gateway.getHost()) || "openapi.alipaydev.com".equals(gateway.getHost()))) return false;
            KeyFactory rsa = KeyFactory.getInstance("RSA");
            rsa.generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(clean(privateKey))));
            return true;
        } catch (Exception ex) {
            return false;
        }
    }

    public String appId() { return appId; }
    public String sellerId() { return sellerId; }

    public String paymentUrl(String orderId, String subject, int amountCents) {
        if (!ready()) throw new IllegalStateException("支付宝商户配置或 HTTPS 回调尚未就绪");
        Map<String, String> params = new TreeMap<>();
        params.put("app_id", appId);
        params.put("method", "alipay.trade.page.pay");
        params.put("format", "JSON");
        params.put("charset", "utf-8");
        params.put("sign_type", "RSA2");
        params.put("timestamp", LocalDateTime.now(ZoneId.of("Asia/Shanghai")).format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")));
        params.put("version", "1.0");
        params.put("notify_url", notifyUrl);
        params.put("return_url", returnUrl);
        try {
            params.put("biz_content", json.writeValueAsString(Map.of(
                "out_trade_no", orderId,
                "product_code", "FAST_INSTANT_TRADE_PAY",
                "subject", subject,
                "total_amount", String.format(java.util.Locale.ROOT, "%.2f", amountCents / 100.0)
            )));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("无法生成支付订单", ex);
        }
        params.put("sign", sign(canonical(params, true)));
        return gatewayUrl + "?" + params.entrySet().stream()
            .map(e -> URLEncoder.encode(e.getKey(), StandardCharsets.UTF_8) + "="
                + URLEncoder.encode(e.getValue(), StandardCharsets.UTF_8))
            .collect(Collectors.joining("&"));
    }

    public boolean verify(Map<String, String> notification) {
        // An already-created order must still settle after new checkout is disabled.
        if (!verificationReady() || !"RSA2".equals(notification.get("sign_type"))) return false;
        String encoded = notification.get("sign");
        if (encoded == null || encoded.isBlank()) return false;
        try {
            byte[] key = Base64.getDecoder().decode(clean(publicKey));
            Signature verifier = Signature.getInstance("SHA256withRSA");
            verifier.initVerify(KeyFactory.getInstance("RSA").generatePublic(new X509EncodedKeySpec(key)));
            verifier.update(canonical(notification, false).getBytes(StandardCharsets.UTF_8));
            return verifier.verify(Base64.getDecoder().decode(encoded));
        } catch (Exception ex) {
            return false;
        }
    }

    private String sign(String body) {
        try {
            byte[] key = Base64.getDecoder().decode(clean(privateKey));
            Signature signer = Signature.getInstance("SHA256withRSA");
            signer.initSign(KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(key)));
            signer.update(body.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(signer.sign());
        } catch (Exception ex) {
            throw new IllegalStateException("支付宝商户签名配置无效", ex);
        }
    }

    private static String canonical(Map<String, String> params, boolean includeSignType) {
        Map<String, String> sorted = new TreeMap<>(params);
        sorted.remove("sign");
        if (!includeSignType) sorted.remove("sign_type");
        return sorted.entrySet().stream()
            .filter(e -> e.getValue() != null && !e.getValue().isEmpty())
            .map(e -> e.getKey() + "=" + e.getValue())
            .collect(Collectors.joining("&"));
    }

    private static String clean(String key) {
        return key.replaceAll("-----BEGIN [^-]+-----|-----END [^-]+-----|\\s", "");
    }
}
