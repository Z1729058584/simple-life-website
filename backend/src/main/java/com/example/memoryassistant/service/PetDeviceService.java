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
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PetDeviceService {
    private final PetDeviceRepository devices;
    private final PetClaimService claims;
    private final SecureRandom random = new SecureRandom();

    public PetDeviceService(PetDeviceRepository devices, PetClaimService claims) {
        this.devices = devices;
        this.claims = claims;
    }

    public record Pairing(String code, String expiresAt) {}
    public record Activation(String token, String deviceId) {}
    public record Device(String id, String name, String pairedAt) {}

    @Transactional
    public Pairing createPairing(String userId) {
        requireClaim(userId);
        String code = secret();
        LocalDateTime expiry = LocalDateTime.now(ZoneOffset.UTC).plusMinutes(10);
        PetDeviceEntity device = new PetDeviceEntity();
        device.setUserId(userId);
        device.setPairingHash(hash(code));
        device.setPairingExpiresAt(expiry);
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
        if (token == null || !token.matches("[A-Za-z0-9_-]{43}")) {
            throw new AccessDeniedException("桌宠设备未连接或授权已失效");
        }
        PetDeviceEntity device = devices.findByTokenHash(hash(token))
            .orElseThrow(() -> new AccessDeniedException("桌宠设备未连接或授权已失效"));
        if (device.getRevokedAt() != null || device.getPairedAt() == null) {
            throw new AccessDeniedException("桌宠设备未连接或授权已失效");
        }
        requireClaim(device.getUserId());
        return device.getUserId();
    }

    public List<Device> list(String userId) {
        return devices.findByUserIdAndPairedAtIsNotNullAndRevokedAtIsNullOrderByPairedAtDesc(userId)
            .stream().map(d -> new Device(d.getId(), d.getName(),
                d.getPairedAt().atOffset(ZoneOffset.UTC).toString())).toList();
    }

    @Transactional
    public void revoke(String userId, String deviceId) {
        PetDeviceEntity device = devices.findById(deviceId)
            .orElseThrow(() -> new AccessDeniedException("设备不存在"));
        if (!device.getUserId().equals(userId)) throw new AccessDeniedException("设备不存在");
        device.setRevokedAt(LocalDateTime.now(ZoneOffset.UTC));
        devices.saveAndFlush(device);
    }

    private void requireClaim(String userId) {
        if (!claims.status(userId).claimed()) throw new AccessDeniedException("请先领取小强桌宠");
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
