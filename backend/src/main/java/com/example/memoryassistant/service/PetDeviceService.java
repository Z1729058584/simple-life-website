package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.PetDeviceEntity;
import com.example.memoryassistant.repository.PetDeviceRepository;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Set;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PetDeviceService {
    public static final String PET_HOME_SCOPE = "pet-home";
    public static final String GAME_SAVE_SCOPE = "game-save";
    public static final String ENTITLEMENTS_SCOPE = "entitlements";
    public static final String AI_CHAT_SCOPE = "ai-chat";
    public static final String UPDATES_SCOPE = "updates";
    private static final Set<String> ALLOWED_SCOPES = Set.of(PET_HOME_SCOPE, GAME_SAVE_SCOPE, ENTITLEMENTS_SCOPE, AI_CHAT_SCOPE, UPDATES_SCOPE);
    private final PetDeviceRepository devices;
    private final PetClaimService claims;
    private final AuthService auth;
    private final PlatformAiAccess aiAccess;
    private final SecureRandom random = new SecureRandom();

    public PetDeviceService(PetDeviceRepository devices, PetClaimService claims, AuthService auth,
        PlatformAiAccess aiAccess) {
        this.devices = devices;
        this.claims = claims;
        this.auth = auth;
        this.aiAccess = aiAccess;
    }

    public record Pairing(String code, String expiresAt) {}
    public record Activation(String token, String deviceId) {}
    public record Device(String id, String name, String pairedAt, List<String> scopes) {}

    @Transactional
    public Pairing createPairing(String userId) {
        return createPairing(userId, List.of(PET_HOME_SCOPE));
    }

    @Transactional
    public Pairing createPairing(String userId, List<String> requestedScopes) {
        requireClaim(userId);
        if (requestedScopes == null || requestedScopes.isEmpty() || requestedScopes.size() > ALLOWED_SCOPES.size()
            || requestedScopes.stream().anyMatch(java.util.Objects::isNull)
            || !ALLOWED_SCOPES.containsAll(requestedScopes) || Set.copyOf(requestedScopes).size() != requestedScopes.size()) {
            throw new IllegalArgumentException("设备权限范围无效");
        }
        String code = secret();
        LocalDateTime expiry = LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10);
        PetDeviceEntity device = new PetDeviceEntity();
        device.setUserId(userId);
        device.setPairingHash(hash(code));
        device.setPairingExpiresAt(expiry);
        device.setScopes(String.join(",", requestedScopes.stream().sorted().toList()));
        devices.saveAndFlush(device);
        return new Pairing(code, expiry.atOffset(ZoneOffset.UTC).toString());
    }

    @Transactional
    public Activation activate(String code, String name) {
        if (code == null || !code.matches("[A-Za-z0-9_-]{43}") || name == null
            || name.isBlank() || name.strip().length() > 60) {
            throw new IllegalArgumentException("配对信息无效");
        }
        PetDeviceEntity device = devices.findByPairingHash(hash(code))
            .orElseThrow(() -> new AccessDeniedException("配对码无效或已过期"));
        if (device.getPairedAt() != null || device.getRevokedAt() != null
            || !device.getPairingExpiresAt().isAfter(LocalDateTime.now(ZoneOffset.UTC))) {
            throw new AccessDeniedException("配对码无效或已过期");
        }
        requireClaim(device.getUserId());
        String token = secret();
        device.setTokenHash(hash(token));
        device.setName(name.strip());
        device.setPairedAt(LocalDateTime.now(ZoneOffset.UTC));
        devices.saveAndFlush(device);
        return new Activation(token, device.getId());
    }

    public String requireOwner(String token) {
        return requireOwner(token, PET_HOME_SCOPE);
    }

    public String requirePairedOwner(String token) {
        return requirePairedDevice(token).getUserId();
    }

    @Transactional
    public void authorizeAi(String token, String password) {
        PetDeviceEntity device = requirePairedDevice(token);
        auth.verifyCurrentPassword(device.getUserId(), password);
        grantAiScope(token, device);
    }

    @Transactional
    public void activateAi(String token, boolean consent) {
        if (!consent) throw new IllegalArgumentException("请先确认发送当前文字给平台 AI");
        PetDeviceEntity device = requirePairedDevice(token);
        if (!scopesOf(device).contains(ENTITLEMENTS_SCOPE)) {
            throw new AccessDeniedException("请先登录网站账号");
        }
        if (!aiAccess.allowed(device.getUserId())) {
            throw new AccessDeniedException("平台 AI 暂未向此账号开放");
        }
        grantAiScope(token, device);
    }

    public String requireAiStatusOwner(String token) {
        PetDeviceEntity device = requirePairedDevice(token);
        List<String> scopes = scopesOf(device);
        if (!scopes.contains(ENTITLEMENTS_SCOPE) && !scopes.contains(AI_CHAT_SCOPE)) {
            throw new AccessDeniedException("桌宠设备未获得账号权益查询权限");
        }
        return device.getUserId();
    }

    private void grantAiScope(String token, PetDeviceEntity device) {
        var scopes = new java.util.TreeSet<>(scopesOf(device));
        if (scopes.contains(AI_CHAT_SCOPE)) return;
        scopes.add(AI_CHAT_SCOPE);
        if (devices.authorizeAi(device.getId(), device.getVersion(), String.join(",", scopes)) != 1) {
            PetDeviceEntity current = requirePairedDevice(token);
            if (!scopesOf(current).contains(AI_CHAT_SCOPE)) {
                throw new AccessDeniedException("设备授权状态已变化，请重新登录后再试");
            }
        }
    }

    public String requireOwner(String token, String scope) {
        PetDeviceEntity device = requirePairedDevice(token);
        if (!scopesOf(device).contains(scope)) throw new AccessDeniedException("设备未获得此项同步权限");
        return device.getUserId();
    }

    public String requireReleaseOwner(String token) {
        PetDeviceEntity device = requirePairedDevice(token);
        List<String> scopes = scopesOf(device);
        if (!scopes.contains(UPDATES_SCOPE) && !scopes.contains(ENTITLEMENTS_SCOPE)) {
            throw new AccessDeniedException("桌宠设备未获得检查更新权限");
        }
        return device.getUserId();
    }

    private PetDeviceEntity requirePairedDevice(String token) {
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw new AccessDeniedException("桌宠设备未连接或授权已失效");
        }
        PetDeviceEntity device = devices.findByTokenHash(hash(token))
            .orElseThrow(() -> new AccessDeniedException("桌宠设备未连接或授权已失效"));
        if (device.getRevokedAt() != null || device.getPairedAt() == null) {
            throw new AccessDeniedException("桌宠设备未连接或授权已失效");
        }
        requireClaim(device.getUserId());
        return device;
    }

    public List<Device> list(String userId) {
        return devices.findByUserIdAndPairedAtIsNotNullAndRevokedAtIsNullOrderByPairedAtDesc(userId)
            .stream().map(d -> new Device(d.getId(), d.getName(),
                d.getPairedAt().atOffset(ZoneOffset.UTC).toString(), scopesOf(d))).toList();
    }

    @Transactional
    public void revoke(String userId, String deviceId) {
        if (devices.revokeOwned(userId, deviceId, LocalDateTime.now(ZoneOffset.UTC)) != 1) {
            throw new AccessDeniedException("设备不存在");
        }
    }

    private void requireClaim(String userId) {
        if (!claims.status(userId).claimed()) throw new AccessDeniedException("请先领取小强桌宠");
    }

    private List<String> scopesOf(PetDeviceEntity device) {
        return device.getScopes() == null ? List.of(PET_HOME_SCOPE) : List.of(device.getScopes().split(","));
    }

    private String secret() {
        byte[] bytes = new byte[32];
        random.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(value.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 unavailable", ex);
        }
    }
}
