package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.CommerceOrderEntity;
import com.example.memoryassistant.entity.AiCreditWalletEntity;
import com.example.memoryassistant.entity.SkinEntitlementEntity;
import com.example.memoryassistant.entity.UserEntity;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.CommerceOrderRepository;
import com.example.memoryassistant.repository.SkinEntitlementRepository;
import com.example.memoryassistant.repository.UserRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.net.URI;
import java.net.URLDecoder;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.Signature;
import java.time.LocalDateTime;
import java.util.Base64;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

class CommerceServiceTest {
    private CommerceOrderRepository orders;
    private SkinEntitlementRepository skins;
    private AiCreditWalletRepository wallets;
    private DeepSeekClient deepSeek;
    private PetClaimService claims;
    private UserRepository users;
    private PlatformAiAccess aiAccess;
    private KeyPair keys;
    private AlipayGateway gateway;
    private CommerceService commerce;

    @BeforeEach void setup() throws Exception {
        orders = mock(CommerceOrderRepository.class);
        skins = mock(SkinEntitlementRepository.class);
        wallets = mock(AiCreditWalletRepository.class);
        deepSeek = mock(DeepSeekClient.class);
        when(deepSeek.hasCapacity()).thenReturn(true);
        claims = mock(PetClaimService.class);
        users = mock(UserRepository.class);
        when(users.existsById("owner")).thenReturn(true);
        aiAccess = mock(PlatformAiAccess.class);
        when(aiAccess.allowed(anyString())).thenReturn(true);
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        keys = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        gateway = new AlipayGateway(new ObjectMapper(), "test-app",
            Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded()),
            Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()), "2088000000000000",
            "https://simplelifesimplelove.net.cn/api/commerce/alipay/notify",
            "https://simplelifesimplelove.net.cn/home.html", "https://openapi.alipaydev.com/gateway.do", true);
        commerce = new CommerceService(orders, skins, wallets, gateway, deepSeek, claims, users, aiAccess, "*");
    }

    @Test void catalogAndCheckoutUseFixedPrices() {
        when(orders.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        var checkout = commerce.createOrder("owner", CommerceService.SKIN);
        assertTrue(checkout.paymentUrl().startsWith("https://openapi.alipaydev.com/gateway.do?"));
        verify(orders).saveAndFlush(argThat(order -> order.getAmountCents() == 1000
            && order.getProductId().equals(CommerceService.SKIN)));
        assertThrows(IllegalArgumentException.class, () -> commerce.createOrder("owner", "unknown"));
        when(skins.existsById("owner")).thenReturn(true);
        assertThrows(IllegalArgumentException.class, () -> commerce.createOrder("owner", CommerceService.SKIN));
    }

    @Test void aiTopUpRequiresConfiguredPlatformAiOnTheServer() {
        assertFalse(commerce.aiStatus("owner").available());
        assertEquals(20, commerce.aiStatus("owner").freeRemaining());
        assertFalse(commerce.aiStatus("owner").paymentAvailable());
        assertThrows(IllegalArgumentException.class, () -> commerce.createOrder("owner", CommerceService.AI_100));
        verify(orders, never()).saveAndFlush(any());

        when(deepSeek.isAvailable()).thenReturn(true);
        assertTrue(commerce.aiStatus("owner").paymentAvailable());
        when(orders.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        assertTrue(commerce.createOrder("owner", CommerceService.AI_100).paymentUrl()
            .contains("openapi.alipaydev.com"));
        verify(orders).saveAndFlush(argThat(order -> order.getProductId().equals(CommerceService.AI_100)
            && order.getAmountCents() == 1000));
        when(deepSeek.hasCapacity()).thenReturn(false);
        assertFalse(commerce.aiStatus("owner").available());
        assertFalse(commerce.aiStatus("owner").paymentAvailable());
        assertEquals("平台 AI 今日调用额度已用完，暂不能购买次数",
            assertThrows(IllegalArgumentException.class,
                () -> commerce.createOrder("owner", CommerceService.AI_100)).getMessage());
    }

    @Test void expandedMonthlyAllowancePreservesExistingUsageAndPaidCredits() {
        AiCreditWalletEntity wallet = CommerceService.newWallet("owner");
        wallet.setFreeUsed(2); wallet.setPaidCredits(94);
        when(wallets.findById("owner")).thenReturn(Optional.of(wallet));

        var status = commerce.status("owner");
        assertEquals(20, status.monthlyFreeTotal());
        assertEquals(18, status.freeRemaining());
        assertEquals(94, status.paidCredits());
        assertEquals(2, wallet.getFreeUsed());
        assertTrue(status.products().stream().filter(p -> p.id().equals(CommerceService.AI_100))
            .findFirst().orElseThrow().description().contains("20 次免费额度"));
    }

    @Test void aiTopUpCanCreateAnotherOrderAfterEarlierPurchase() {
        when(deepSeek.isAvailable()).thenReturn(true);
        when(orders.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        AiCreditWalletEntity wallet = CommerceService.newWallet("owner");
        wallet.setPaidCredits(99);
        when(wallets.findById("owner")).thenReturn(Optional.of(wallet));

        var first = commerce.createOrder("owner", CommerceService.AI_100);
        var second = commerce.createOrder("owner", CommerceService.AI_100);
        assertNotEquals(first.orderId(), second.orderId());
        verify(orders, times(2)).saveAndFlush(argThat(order ->
            order.getProductId().equals(CommerceService.AI_100) && order.getAmountCents() == 1000));
    }

    @Test void aiCheckoutDoesNotAppearForAccountsWithoutAiAccess() {
        when(deepSeek.isAvailable()).thenReturn(true);
        when(aiAccess.allowed("owner")).thenReturn(false);
        assertTrue(commerce.status("owner").paymentAvailable());
        assertFalse(commerce.status("owner").aiPaymentAvailable());
        assertThrows(IllegalArgumentException.class,
            () -> commerce.createOrder("owner", CommerceService.AI_100));
    }

    @Test void checkoutSignatureMatchesGatewayRequestParameters() throws Exception {
        when(orders.saveAndFlush(any())).thenAnswer(call -> call.getArgument(0));
        String rawQuery = URI.create(commerce.createOrder("owner", CommerceService.SKIN).paymentUrl()).getRawQuery();
        Map<String, String> params = new TreeMap<>();
        for (String part : rawQuery.split("&")) {
            String[] entry = part.split("=", 2);
            params.put(URLDecoder.decode(entry[0], StandardCharsets.UTF_8),
                URLDecoder.decode(entry[1], StandardCharsets.UTF_8));
        }
        String encoded = params.remove("sign");
        assertEquals("RSA2", params.get("sign_type"));
        String body = params.entrySet().stream().map(e -> e.getKey() + "=" + e.getValue())
            .collect(Collectors.joining("&"));
        Signature verifier = Signature.getInstance("SHA256withRSA");
        verifier.initVerify(keys.getPublic());
        verifier.update(body.getBytes(StandardCharsets.UTF_8));
        assertTrue(verifier.verify(Base64.getDecoder().decode(encoded)));
    }

    @Test void realCheckoutCanBeLimitedToOneAccount() {
        CommerceService closed = new CommerceService(orders, skins, wallets, gateway, deepSeek, claims, users, aiAccess, "");
        assertFalse(closed.status("owner").paymentAvailable());
        assertThrows(IllegalArgumentException.class, () -> closed.createOrder("owner", CommerceService.SKIN));

        UserEntity owner = new UserEntity();
        owner.setEmail("test@example.com");
        when(users.findById("owner")).thenReturn(Optional.of(owner));
        CommerceService scoped = new CommerceService(orders, skins, wallets, gateway, deepSeek, claims,
            users, aiAccess, "TEST@example.com");
        assertTrue(scoped.status("owner").paymentAvailable());
        assertFalse(scoped.status("another-user").paymentAvailable());
        assertThrows(IllegalArgumentException.class,
            () -> scoped.createOrder("another-user", CommerceService.SKIN));
    }

    @Test void publicCheckoutStillRequiresAnExistingAccount() {
        when(users.existsById("another-user")).thenReturn(true);
        assertTrue(commerce.status("owner").paymentAvailable());
        assertTrue(commerce.status("another-user").paymentAvailable());
        assertFalse(commerce.status("deleted-user").paymentAvailable());
        assertThrows(IllegalArgumentException.class,
            () -> commerce.createOrder("deleted-user", CommerceService.SKIN));
    }

    @Test void acceptanceCanIncludeTwoRegisteredAccountsWithoutOpeningEveryAccount() {
        UserEntity owner = new UserEntity(); owner.setEmail("first@example.com");
        UserEntity second = new UserEntity(); second.setEmail("second@example.com");
        UserEntity unrelated = new UserEntity(); unrelated.setEmail("other@example.com");
        when(users.findById("owner")).thenReturn(Optional.of(owner));
        when(users.findById("second")).thenReturn(Optional.of(second));
        when(users.findById("unrelated")).thenReturn(Optional.of(unrelated));
        CommerceService scoped = new CommerceService(orders, skins, wallets, gateway, deepSeek, claims,
            users, aiAccess, " FIRST@example.com , SECOND@example.com ");
        assertTrue(scoped.status("owner").paymentAvailable());
        assertTrue(scoped.status("second").paymentAvailable());
        assertFalse(scoped.status("unrelated").paymentAvailable());
    }

    @Test void malformedMerchantKeysDoNotOpenCheckout() {
        String privateKey = Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded());
        String publicKey = Base64.getEncoder().encodeToString(keys.getPublic().getEncoded());
        String notifyUrl = "https://simplelifesimplelove.net.cn/api/commerce/alipay/notify";
        String returnUrl = "https://simplelifesimplelove.net.cn/home.html";
        String gatewayUrl = "https://openapi.alipay.com/gateway.do";
        assertFalse(new AlipayGateway(new ObjectMapper(), "test-app", "invalid", publicKey,
            "2088000000000000", notifyUrl, returnUrl, gatewayUrl, true).ready());
        assertFalse(new AlipayGateway(new ObjectMapper(), "test-app", privateKey, "invalid",
            "2088000000000000", notifyUrl, returnUrl, gatewayUrl, true).ready());
    }

    @Test void onlyVerifiedMatchingPaymentGrantsSkinOnce() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("owner"); order.setProductId(CommerceService.SKIN);
        order.setAmountCents(1000); order.setStatus("PENDING"); order.setCreatedAt(LocalDateTime.now());
        when(orders.findById("order-one")).thenReturn(Optional.of(order));
        Map<String, String> notice = notification("10.00");
        assertTrue(gateway.verify(notice));
        Map<String, String> tampered = new HashMap<>(notice); tampered.put("total_amount", "1.00");
        assertFalse(gateway.verify(tampered));
        assertFalse(commerce.acceptNotification(tampered));
        assertTrue(commerce.acceptNotification(notice));
        assertEquals("PAID", order.getStatus());
        verify(skins).saveAndFlush(argThat(skin -> skin.getUserId().equals("owner") && skin.getOrderId().equals("order-one")));
        assertTrue(commerce.acceptNotification(notice));
        verify(skins, times(1)).saveAndFlush(any(SkinEntitlementEntity.class));
    }

    @Test void signedWrongAmountNeverGrantsEntitlement() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("owner"); order.setProductId(CommerceService.SKIN);
        order.setAmountCents(1000); order.setStatus("PENDING");
        when(orders.findById("order-one")).thenReturn(Optional.of(order));
        assertFalse(commerce.acceptNotification(notification("9.99")));
        verify(skins, never()).saveAndFlush(any());
    }

    @Test void paidAiOrderAddsOneHundredCreditsOnlyOnce() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("owner"); order.setProductId(CommerceService.AI_100);
        order.setAmountCents(1000); order.setStatus("PENDING");
        when(orders.findById("order-one")).thenReturn(Optional.of(order));
        when(wallets.findById("owner")).thenReturn(Optional.empty());
        var saved = org.mockito.ArgumentCaptor.forClass(AiCreditWalletEntity.class);
        Map<String, String> notice = notification("10.00");
        assertTrue(commerce.acceptNotification(notice));
        verify(wallets).saveAndFlush(saved.capture());
        assertEquals(100, saved.getValue().getPaidCredits());
        assertTrue(commerce.acceptNotification(notice));
        verify(wallets, times(1)).saveAndFlush(any());
    }

    @Test void paidOrderCanSettleAfterNewCheckoutIsClosed() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("owner"); order.setProductId(CommerceService.AI_100);
        order.setAmountCents(1000); order.setStatus("PENDING");
        when(orders.findById("order-one")).thenReturn(Optional.of(order));
        when(wallets.findById("owner")).thenReturn(Optional.empty());
        AlipayGateway closedGateway = new AlipayGateway(new ObjectMapper(), "test-app",
            "",
            Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()), "2088000000000000",
            "", "", "not-a-payment-gateway", false);
        CommerceService closedCommerce = new CommerceService(orders, skins, wallets, closedGateway,
            deepSeek, claims, users, aiAccess, "*");

        assertFalse(closedGateway.ready());
        assertThrows(IllegalArgumentException.class,
            () -> closedCommerce.createOrder("owner", CommerceService.AI_100));
        assertTrue(closedCommerce.acceptNotification(notification("10.00")));
        assertEquals("PAID", order.getStatus());
        verify(wallets).saveAndFlush(argThat(wallet -> wallet.getPaidCredits() == 100));
    }

    @Test void latePaymentAfterAccountDeletionIsRetainedForRefundWithoutGrantingCredits() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("deleted-user"); order.setProductId(CommerceService.AI_100);
        order.setBuyerEmail("former-buyer@example.com");
        order.setAmountCents(1000); order.setStatus("PENDING");
        when(orders.findById("order-one")).thenReturn(Optional.of(order));

        Map<String, String> notice = notification("10.00");
        assertTrue(commerce.acceptNotification(notice));
        assertEquals("REFUND_DUE", order.getStatus());
        assertEquals("former-buyer@example.com", order.getBuyerEmail());
        assertTrue(commerce.acceptNotification(notice));
        verify(wallets, never()).saveAndFlush(any());
        verify(skins, never()).saveAndFlush(any());
    }

    @Test void secondSkinPaymentIsRecordedForRefundWithoutDuplicateEntitlement() throws Exception {
        CommerceOrderEntity order = new CommerceOrderEntity();
        order.setId("order-one"); order.setUserId("owner"); order.setProductId(CommerceService.SKIN);
        order.setAmountCents(1000); order.setStatus("PENDING");
        when(orders.findById("order-one")).thenReturn(Optional.of(order));
        when(skins.existsById("owner")).thenReturn(true);

        Map<String, String> notice = notification("10.00");
        assertTrue(commerce.acceptNotification(notice));
        assertEquals("REFUND_DUE", order.getStatus());
        assertTrue(commerce.acceptNotification(notice));
        verify(skins, never()).saveAndFlush(any());
    }

    private Map<String, String> notification(String amount) throws Exception {
        Map<String, String> params = new TreeMap<>();
        params.put("app_id", "test-app"); params.put("seller_id", "2088000000000000");
        params.put("out_trade_no", "order-one"); params.put("trade_no", "alipay-trade-one");
        params.put("total_amount", amount); params.put("trade_status", "TRADE_SUCCESS");
        params.put("sign_type", "RSA2");
        String body = params.entrySet().stream().filter(e -> !e.getKey().equals("sign_type"))
            .map(e -> e.getKey() + "=" + e.getValue()).collect(Collectors.joining("&"));
        Signature signature = Signature.getInstance("SHA256withRSA");
        signature.initSign(keys.getPrivate()); signature.update(body.getBytes(StandardCharsets.UTF_8));
        params.put("sign", Base64.getEncoder().encodeToString(signature.sign()));
        return params;
    }
}
