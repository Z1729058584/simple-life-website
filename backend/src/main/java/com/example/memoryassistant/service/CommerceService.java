package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.AiCreditWalletEntity;
import com.example.memoryassistant.entity.CommerceOrderEntity;
import com.example.memoryassistant.entity.SkinEntitlementEntity;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.CommerceOrderRepository;
import com.example.memoryassistant.repository.SkinEntitlementRepository;
import com.example.memoryassistant.repository.UserRepository;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.YearMonth;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class CommerceService {
    public static final String SKIN = "orange-longhair";
    public static final String AI_100 = "ai-100";
    public static final int PRICE_CENTS = 1000;
    public static final int MONTHLY_FREE = 20;

    private final CommerceOrderRepository orders;
    private final SkinEntitlementRepository skins;
    private final AiCreditWalletRepository wallets;
    private final AlipayGateway alipay;
    private final DeepSeekClient deepSeek;
    private final PlatformAiAccess aiAccess;
    private final PetClaimService claims;
    private final UserRepository users;
    private final String allowedEmail;

    public CommerceService(CommerceOrderRepository orders, SkinEntitlementRepository skins,
        AiCreditWalletRepository wallets, AlipayGateway alipay, DeepSeekClient deepSeek, PetClaimService claims,
        UserRepository users, PlatformAiAccess aiAccess, @Value("${app.commerce.allowed-email:}") String allowedEmail) {
        this.orders = orders;
        this.skins = skins;
        this.wallets = wallets;
        this.alipay = alipay;
        this.deepSeek = deepSeek;
        this.aiAccess = aiAccess;
        this.claims = claims;
        this.users = users;
        this.allowedEmail = allowedEmail.trim();
    }

    public record Product(String id, String name, int priceCents, String description) {}
    public record Order(String id, String productId, int amountCents, String status, String createdAt) {}
    public record Status(boolean skinOwned, int monthlyFreeTotal, int freeRemaining, int paidCredits,
                         boolean paymentAvailable, boolean aiAvailable, boolean aiPaymentAvailable,
                         List<Product> products, List<Order> orders) {}
    public record AiStatus(boolean available, int monthlyFreeTotal, int freeRemaining,
                           int paidCredits, boolean paymentAvailable) {}
    public record Checkout(String orderId, String paymentUrl) {}

    public Status status(String userId) {
        AiStatus ai = aiStatus(userId);
        return new Status(skins.existsById(userId), ai.monthlyFreeTotal(), ai.freeRemaining(),
            ai.paidCredits(), paymentAvailable(userId), ai.available(), ai.paymentAvailable(),
            List.of(new Product(SKIN, "橘绒长毛猫", PRICE_CENTS, "一次性购买，绑定网站账号"),
                new Product(AI_100, "AI 陪伴 100 次", PRICE_CENTS, "每月先享 " + MONTHLY_FREE + " 次免费额度；加购次数不按月清零")),
            orders.findTop10ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(o -> new Order(o.getId(), o.getProductId(), o.getAmountCents(), o.getStatus(),
                    o.getCreatedAt().atOffset(ZoneOffset.UTC).toString())).toList());
    }

    public AiStatus aiStatus(String userId) {
        String month = YearMonth.now(ZoneId.of("Asia/Shanghai")).toString();
        AiCreditWalletEntity wallet = wallets.findById(userId).orElse(null);
        int freeUsed = wallet != null && month.equals(wallet.getFreeMonth()) ? wallet.getFreeUsed() : 0;
        boolean available = deepSeek.isAvailable() && aiAccess.allowed(userId) && deepSeek.hasCapacity();
        return new AiStatus(available, MONTHLY_FREE, Math.max(0, MONTHLY_FREE - freeUsed),
            wallet == null ? 0 : wallet.getPaidCredits(),
            available && paymentAvailable(userId));
    }

    public boolean skinOwned(String userId) { return skins.existsById(userId); }

    @Transactional
    public Checkout createOrder(String userId, String productId) {
        if (!SKIN.equals(productId) && !AI_100.equals(productId)) throw new IllegalArgumentException("商品不存在");
        if (!paymentAvailable(userId)) throw new IllegalArgumentException(
            alipay.ready() ? "当前账号暂不可购买" : "支付服务暂不可用，请稍后再试");
        if (AI_100.equals(productId) && (!deepSeek.isAvailable() || !aiAccess.allowed(userId))) {
            throw new IllegalArgumentException("平台 AI 当前不可用，暂不能购买次数");
        }
        if (AI_100.equals(productId) && !deepSeek.hasCapacity()) {
            throw new IllegalArgumentException("平台 AI 今日调用额度已用完，暂不能购买次数");
        }
        if (SKIN.equals(productId) && !claims.status(userId).claimed()) throw new IllegalArgumentException("请先免费领取经典小强，再购买皮肤");
        if (SKIN.equals(productId) && skins.existsById(userId)) throw new IllegalArgumentException("该皮肤已归你所有，无需重复购买");
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId(UUID.randomUUID().toString());
        order.setUserId(userId);
        order.setProductId(productId);
        order.setAmountCents(PRICE_CENTS);
        order.setStatus("PENDING");
        order.setCreatedAt(LocalDateTime.now(ZoneOffset.UTC));
        String subject = SKIN.equals(productId) ? "橘绒长毛猫皮肤" : "AI 陪伴 100 次";
        String paymentUrl = alipay.paymentUrl(order.getId(), subject, order.getAmountCents());
        orders.saveAndFlush(order);
        return new Checkout(order.getId(), paymentUrl);
    }

    public Order order(String userId, String orderId) {
        CommerceOrderEntity order = orders.findById(orderId)
            .orElseThrow(() -> new AccessDeniedException("订单不存在"));
        if (!order.getUserId().equals(userId)) throw new AccessDeniedException("订单不存在");
        return new Order(order.getId(), order.getProductId(), order.getAmountCents(), order.getStatus(),
            order.getCreatedAt().atOffset(ZoneOffset.UTC).toString());
    }

    @Transactional
    public boolean acceptNotification(Map<String, String> params) {
        if (!alipay.verify(params)) return false;
        if (!alipay.appId().equals(params.get("app_id")) || !alipay.sellerId().equals(params.get("seller_id"))) return false;
        if (!List.of("TRADE_SUCCESS", "TRADE_FINISHED").contains(params.get("trade_status"))) return false;
        String orderId = params.get("out_trade_no");
        String tradeNo = params.get("trade_no");
        if (orderId == null || tradeNo == null || tradeNo.isBlank()) return false;
        CommerceOrderEntity order = orders.findById(orderId).orElse(null);
        if (order == null) return false;
        try {
            int cents = new BigDecimal(params.get("total_amount")).movePointRight(2).intValueExact();
            if (cents != order.getAmountCents()) return false;
        } catch (RuntimeException ex) {
            return false;
        }
        if (List.of("PAID", "REFUND_DUE", "REFUNDED").contains(order.getStatus()))
            return tradeNo.equals(order.getAlipayTradeNo());
        if (!"PENDING".equals(order.getStatus())) return false;

        // An open cashier can settle after the buyer deletes their account.
        // Preserve the receipt for manual refund; never restore deleted entitlements.
        boolean buyerExists = users.existsById(order.getUserId());
        boolean duplicateSkin = buyerExists && SKIN.equals(order.getProductId())
            && skins.existsById(order.getUserId());
        order.setStatus(buyerExists && !duplicateSkin ? "PAID" : "REFUND_DUE");
        order.setAlipayTradeNo(tradeNo);
        order.setPaidAt(LocalDateTime.now(ZoneOffset.UTC));
        orders.saveAndFlush(order);
        if (!buyerExists || duplicateSkin) return true;
        if (SKIN.equals(order.getProductId())) {
            SkinEntitlementEntity skin = new SkinEntitlementEntity();
            skin.setUserId(order.getUserId());
            skin.setOrderId(order.getId());
            skin.setGrantedAt(order.getPaidAt());
            skins.saveAndFlush(skin);
        } else if (AI_100.equals(order.getProductId())) {
            AiCreditWalletEntity wallet = wallets.findById(order.getUserId()).orElseGet(() -> newWallet(order.getUserId()));
            wallet.setPaidCredits(Math.addExact(wallet.getPaidCredits(), 100));
            wallets.saveAndFlush(wallet);
        } else {
            throw new IllegalStateException("未知付费商品");
        }
        return true;
    }

    public static AiCreditWalletEntity newWallet(String userId) {
        AiCreditWalletEntity wallet = new AiCreditWalletEntity();
        wallet.setUserId(userId);
        wallet.setFreeMonth(YearMonth.now(ZoneId.of("Asia/Shanghai")).toString());
        return wallet;
    }

    private boolean paymentAvailable(String userId) {
        if (!alipay.ready() || allowedEmail.isEmpty()) return false;
        if ("*".equals(allowedEmail)) return users.existsById(userId);
        return users.findById(userId)
            .map(user -> Arrays.stream(allowedEmail.split(","))
                .map(String::trim).anyMatch(email -> email.equalsIgnoreCase(user.getEmail())))
            .orElse(false);
    }
}
