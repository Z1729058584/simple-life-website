package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.model.ChatRequest;
import com.example.memoryassistant.model.ChatResponse;
import com.example.memoryassistant.service.CommerceService;
import com.example.memoryassistant.service.MeteredChatService;
import com.example.memoryassistant.service.PetDeviceService;
import com.example.memoryassistant.service.PetHomeService;
import com.example.memoryassistant.service.PetClaimService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/desktop")
public class DesktopSyncController {
    private final PetDeviceService devices;
    private final PetHomeService homes;
    private final CommerceService commerce;
    private final MeteredChatService meteredChat;
    private final PetClaimService claims;
    public DesktopSyncController(PetDeviceService devices, PetHomeService homes, CommerceService commerce, MeteredChatService meteredChat, PetClaimService claims) {
        this.devices = devices;
        this.homes = homes;
        this.commerce = commerce;
        this.meteredChat = meteredChat;
        this.claims = claims;
    }

    public record PairRequest(@NotBlank String code, @NotBlank @Size(max = 60) String deviceName) {}
    public record Update(Long version, @Valid @NotNull PetHomeDocument home) {}
    public record AiAuthorization(@NotBlank @Size(min = 8, max = 72) String password) {
        @Override public String toString() { return "AiAuthorization[password=REDACTED]"; }
    }
    public record Authorized(boolean authorized) {}
    public record AiActivation(@NotNull Boolean consent) {}

    @PostMapping("/ai/authorize")
    public ResponseEntity<Authorized> authorizeAi(
        @RequestHeader(value = "X-Pet-Device-Token", required = false) String token,
        @Valid @RequestBody AiAuthorization request) {
        devices.authorizeAi(token, request.password());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Authorized(true));
    }

    @PostMapping("/ai/activate")
    public ResponseEntity<Authorized> activateAi(
        @RequestHeader(value = "X-Pet-Device-Token", required = false) String token,
        @Valid @RequestBody AiActivation request) {
        devices.activateAi(token, Boolean.TRUE.equals(request.consent()));
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(new Authorized(true));
    }

    @PostMapping("/pair")
    public ResponseEntity<PetDeviceService.Activation> pair(@Valid @RequestBody PairRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(devices.activate(request.code(), request.deviceName()));
    }

    @GetMapping("/pet-home")
    public PetHomeService.View read(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return homes.read(devices.requireOwner(token));
    }

    @GetMapping("/profile")
    public ResponseEntity<PetHomeService.Profile> profile(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(homes.profile(devices.requirePairedOwner(token)));
    }

    @PutMapping("/pet-home")
    public PetHomeService.View save(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token,
                                    @Valid @RequestBody Update request) {
        return homes.saveFromDesktop(devices.requireOwner(token), request.version(), request.home());
    }

    public record Entitlements(boolean orangeLonghairOwned) {}

    @GetMapping("/release")
    public ResponseEntity<PetClaimService.Release> release(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        devices.requireOwner(token, PetDeviceService.UPDATES_SCOPE);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(claims.release());
    }

    @PostMapping("/release-ticket")
    public ResponseEntity<PetClaimService.DownloadTicket> releaseTicket(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(claims.desktopTicket(devices.requireOwner(token, PetDeviceService.UPDATES_SCOPE)));
    }

    @GetMapping("/entitlements")
    public ResponseEntity<Entitlements> entitlements(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(new Entitlements(commerce.skinOwned(devices.requireOwner(token, PetDeviceService.ENTITLEMENTS_SCOPE))));
    }

    @GetMapping("/ai/status")
    public ResponseEntity<CommerceService.AiStatus> aiStatus(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(commerce.aiStatus(devices.requireAiStatusOwner(token)));
    }

    @PostMapping("/ai/chat")
    public ResponseEntity<ChatResponse> chat(@RequestHeader(value = "X-Pet-Device-Token", required = false) String token,
        @RequestHeader(value = "Idempotency-Key", required = false) String requestId,
        @RequestHeader(value = "x-ai-model", required = false) String model,
        @Valid @RequestBody ChatRequest request) {
        String owner = devices.requireOwner(token, PetDeviceService.AI_CHAT_SCOPE);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(meteredChat.chat(owner, request, model, requestId));
    }
}
