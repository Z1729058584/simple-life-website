package com.example.memoryassistant.controller;

import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.CommerceService;
import java.util.Map;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/commerce")
public class CommerceController {
    private final CommerceService commerce;
    public CommerceController(CommerceService commerce) { this.commerce = commerce; }

    public record OrderRequest(String productId) {}

    @GetMapping
    public ResponseEntity<CommerceService.Status> status() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(commerce.status(CurrentUser.id()));
    }

    @PostMapping("/orders")
    public ResponseEntity<CommerceService.Checkout> checkout(@RequestBody OrderRequest request) {
        if (request == null) throw new IllegalArgumentException("请选择商品");
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(commerce.createOrder(CurrentUser.id(), request.productId()));
    }

    @GetMapping("/orders/{id}")
    public ResponseEntity<CommerceService.Order> order(@PathVariable String id) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(commerce.order(CurrentUser.id(), id));
    }

    @PostMapping(value = "/alipay/notify", produces = MediaType.TEXT_PLAIN_VALUE)
    public ResponseEntity<String> alipayNotify(@RequestParam Map<String, String> params) {
        try {
            return ResponseEntity.ok(commerce.acceptNotification(params) ? "success" : "failure");
        } catch (RuntimeException ex) {
            return ResponseEntity.ok("failure");
        }
    }
}
