package com.example.memoryassistant.service;

import com.auth0.jwt.JWT;
import com.auth0.jwt.algorithms.Algorithm;
import com.auth0.jwt.exceptions.JWTVerificationException;
import com.auth0.jwt.interfaces.JWTVerifier;
import com.example.memoryassistant.config.AppProperties;
import com.example.memoryassistant.entity.PetClaimEntity;
import com.example.memoryassistant.repository.PetClaimRepository;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PetClaimService {
    public static final String ARCHIVE_NAME = "XiaoQiangPet-v2.12.15-windows-x64.zip";
    private final PetClaimRepository claims;
    private final Algorithm algorithm;
    private final JWTVerifier downloadVerifier;
    private final String issuer;
    private final Path archive;

    public PetClaimService(PetClaimRepository claims, AppProperties properties) {
        this.claims = claims;
        this.algorithm = Algorithm.HMAC256(properties.getJwtSecret());
        this.issuer = properties.getAppName();
        this.downloadVerifier = JWT.require(algorithm).withIssuer(issuer)
            .withClaim("purpose", "pet-download").build();
        this.archive = Path.of(properties.getPetDownloadFile()).toAbsolutePath().normalize();
    }

    public record ClaimStatus(boolean claimed, String claimedAt) {}
    public record DownloadTicket(String url) {}

    public ClaimStatus status(String userId) {
        return claims.findById(userId).map(this::statusOf).orElse(new ClaimStatus(false, null));
    }

    @Transactional
    public ClaimStatus claim(String userId) {
        return claims.findById(userId).map(this::statusOf).orElseGet(() -> {
            PetClaimEntity entity = new PetClaimEntity();
            entity.setUserId(userId);
            entity.setClaimedAt(LocalDateTime.now(ZoneOffset.UTC));
            return statusOf(claims.saveAndFlush(entity));
        });
    }

    public DownloadTicket ticket(String userId) {
        requireClaim(userId);
        requireArchive();
        Instant now = Instant.now();
        String value = JWT.create().withIssuer(issuer).withSubject(userId)
            .withClaim("purpose", "pet-download")
            .withIssuedAt(now).withExpiresAt(now.plus(15, ChronoUnit.MINUTES))
            .sign(algorithm);
        return new DownloadTicket("/api/pets/download?ticket=" + value);
    }

    public Path download(String ticket) {
        String userId;
        try {
            userId = downloadVerifier.verify(ticket).getSubject();
        } catch (JWTVerificationException | IllegalArgumentException ex) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        if (userId == null || userId.isBlank()) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        requireClaim(userId);
        requireArchive();
        return archive;
    }

    private void requireClaim(String userId) {
        if (!claims.existsById(userId)) {
            throw new AccessDeniedException("请先登录并领取小强桌宠");
        }
    }

    private void requireArchive() {
        if (!Files.isRegularFile(archive) || !Files.isReadable(archive)) {
            throw new IllegalStateException("桌宠安装包暂不可用");
        }
    }

    private ClaimStatus statusOf(PetClaimEntity entity) {
        return new ClaimStatus(true, entity.getClaimedAt().atOffset(ZoneOffset.UTC).toString());
    }
}
