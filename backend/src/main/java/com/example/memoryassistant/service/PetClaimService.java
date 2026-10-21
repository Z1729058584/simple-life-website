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
import java.nio.file.attribute.FileTime;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PetClaimService {
    private final PetClaimRepository claims;
    private final Algorithm algorithm;
    private final JWTVerifier downloadVerifier;
    private final String issuer;
    private final Path archive;
    private final String releaseVersion;
    private final String releaseSha256;
    private final String releaseNotes;
    private volatile ReleaseCache releaseCache;

    public PetClaimService(PetClaimRepository claims, AppProperties properties) {
        this.claims = claims;
        this.algorithm = Algorithm.HMAC256(properties.getJwtSecret());
        this.issuer = properties.getAppName();
        this.downloadVerifier = JWT.require(algorithm).withIssuer(issuer)
            .withClaim("purpose", "pet-download").build();
        this.archive = Path.of(properties.getPetDownloadFile()).toAbsolutePath().normalize();
        this.releaseVersion = properties.getPetReleaseVersion();
        this.releaseSha256 = properties.getPetReleaseSha256();
        this.releaseNotes = properties.getPetReleaseNotes();
    }

    public record ClaimStatus(boolean claimed, String claimedAt) {}
    public record DownloadTicket(String url) {}
    public record Release(String version, String fileName, long bytes, String sha256, String notes) {}
    private record ReleaseCache(long bytes, FileTime modified, Release release) {}

    public Release release() {
        requireArchive();
        if (releaseVersion == null || !releaseVersion.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
            || releaseSha256 == null || !releaseSha256.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalStateException("桌宠版本信息未正确配置");
        }
        try {
            long bytes = Files.size(archive);
            FileTime modified = Files.getLastModifiedTime(archive);
            ReleaseCache cached = releaseCache;
            if (cached != null && cached.bytes() == bytes && cached.modified().equals(modified)) return cached.release();
            synchronized (this) {
                cached = releaseCache;
                if (cached != null && cached.bytes() == bytes && cached.modified().equals(modified)) return cached.release();
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (DigestInputStream input = new DigestInputStream(Files.newInputStream(archive), digest)) {
                    input.transferTo(java.io.OutputStream.nullOutputStream());
                }
                String actual = HexFormat.of().formatHex(digest.digest());
                if (!actual.equalsIgnoreCase(releaseSha256)) throw new IllegalStateException("桌宠安装包校验失败，暂停发布");
                if (Files.size(archive) != bytes || !Files.getLastModifiedTime(archive).equals(modified))
                    throw new IllegalStateException("桌宠安装包在校验期间发生变化，请重试");
                Release verified = new Release(releaseVersion, fileName(), bytes, actual, releaseNotes);
                releaseCache = new ReleaseCache(bytes, modified, verified);
                return verified;
            }
        } catch (java.io.IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("桌宠安装包暂不可用", ex);
        }
    }

    public String fileName() {
        return archive.getFileName().toString();
    }

    public boolean isZip() {
        return fileName().toLowerCase(java.util.Locale.ROOT).endsWith(".zip");
    }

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
        Release release = release();
        Instant now = Instant.now();
        String value = JWT.create().withIssuer(issuer).withSubject(userId)
            .withClaim("purpose", "pet-download")
            .withClaim("releaseSha256", release.sha256())
            .withIssuedAt(now).withExpiresAt(now.plus(15, ChronoUnit.MINUTES))
            .sign(algorithm);
        return new DownloadTicket("/api/pets/download?ticket=" + value);
    }

    public Path download(String ticket) {
        String userId;
        String ticketSha256;
        try {
            var verified = downloadVerifier.verify(ticket);
            userId = verified.getSubject();
            ticketSha256 = verified.getClaim("releaseSha256").asString();
        } catch (JWTVerificationException | IllegalArgumentException ex) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        if (userId == null || userId.isBlank() || ticketSha256 == null) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        requireClaim(userId);
        if (!ticketSha256.equals(release().sha256())) {
            throw new AccessDeniedException("桌宠版本已更新，请重新获取下载链接");
        }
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
