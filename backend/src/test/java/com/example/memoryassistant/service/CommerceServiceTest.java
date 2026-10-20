package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.CommerceOrderEntity;
import com.example.memoryassistant.entity.AiCreditWalletEntity;
import com.example.memoryassistant.entity.SkinEntitlementEntity;
import com.example.memoryassistant.repository.AiCreditWalletRepository;
import com.example.memoryassistant.repository.CommerceOrderRepository;
import com.example.memoryassistant.repository.SkinEntitlementRepository;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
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
    private KeyPair keys;
    private AlipayGateway gateway;
    private CommerceService commerce;

    @BeforeEach void setup() throws Exception {
        orders = mock(CommerceOrderRepository.class);
        skins = mock(SkinEntitlementRepository.class);
        wallets = mock(AiCreditWalletRepository.class);
        deepSeek = mock(DeepSeekClient.class);
        claims = mock(PetClaimService.class);
        when(claims.status("owner")).thenReturn(new PetClaimService.ClaimStatus(true, "now"));
        keys = KeyPairGenerator.getInstance("RSA").generateKeyPair();
        gateway = new AlipayGateway(new ObjectMapper(), "test-app",
            Base64.getEncoder().encodeToString(keys.getPrivate().getEncoded()),
            Base64.getEncoder().encodeToString(keys.getPublic().getEncoded()), "2088000000000000",
            "https://simplelifesimplelove.net.cn/api/commerce/alipay/notify",
            "https://simplelifesimplelove.net.cn/home.html", "https://openapi.alipaydev.com/gateway.do", true);
        commerce = new CommerceService(orders, skins, wallets, gateway, deepSeek, claims);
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
