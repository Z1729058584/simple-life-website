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
    private final Artifact desktop;
    private final Artifact website;
    private final String releaseVersion;
    private final String releaseNotes;

    private static final class Artifact {
        private final Path path;
        private final String sha256;
        private volatile ReleaseCache cache;

        private Artifact(String path, String sha256) {
            this.path = Path.of(path).toAbsolutePath().normalize();
            this.sha256 = sha256;
        }
    }

    public PetClaimService(PetClaimRepository claims, AppProperties properties) {
        this.claims = claims;
        this.algorithm = Algorithm.HMAC256(properties.getJwtSecret());
        this.issuer = properties.getAppName();
        this.downloadVerifier = JWT.require(algorithm).withIssuer(issuer)
            .withClaim("purpose", "pet-download").build();
        this.desktop = new Artifact(properties.getPetDownloadFile(), properties.getPetReleaseSha256());
        String websiteFile = properties.getPetWebsiteDownloadFile();
        String websiteSha = properties.getPetWebsiteReleaseSha256();
        boolean hasWebsiteFile = websiteFile != null && !websiteFile.isBlank();
        boolean hasWebsiteSha = websiteSha != null && !websiteSha.isBlank();
        if (hasWebsiteFile != hasWebsiteSha) {
            throw new IllegalStateException("网站桌宠下载文件与校验值必须同时配置");
        }
        this.website = hasWebsiteFile ? new Artifact(websiteFile, websiteSha) : desktop;
        this.releaseVersion = properties.getPetReleaseVersion();
        this.releaseNotes = properties.getPetReleaseNotes();
    }

    public record ClaimStatus(boolean claimed, String claimedAt) {}
    public record DownloadTicket(String url) {}
    public record Release(String version, String fileName, long bytes, String sha256, String notes) {}
    private record ReleaseCache(long bytes, FileTime modified, Release release) {}

    public Release release() {
        return verify(desktop);
    }

    public Release websiteRelease() {
        return verify(website);
    }

    private Release verify(Artifact artifact) {
        requireArchive(artifact.path);
        if (releaseVersion == null || !releaseVersion.matches("[0-9]+\\.[0-9]+\\.[0-9]+")
            || artifact.sha256 == null || !artifact.sha256.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalStateException("桌宠版本信息未正确配置");
        }
        try {
            long bytes = Files.size(artifact.path);
            FileTime modified = Files.getLastModifiedTime(artifact.path);
            ReleaseCache cached = artifact.cache;
            if (cached != null && cached.bytes() == bytes && cached.modified().equals(modified)) return cached.release();
            synchronized (artifact) {
                cached = artifact.cache;
                if (cached != null && cached.bytes() == bytes && cached.modified().equals(modified)) return cached.release();
                MessageDigest digest = MessageDigest.getInstance("SHA-256");
                try (DigestInputStream input = new DigestInputStream(Files.newInputStream(artifact.path), digest)) {
                    input.transferTo(java.io.OutputStream.nullOutputStream());
                }
                String actual = HexFormat.of().formatHex(digest.digest());
                if (!actual.equalsIgnoreCase(artifact.sha256)) throw new IllegalStateException("桌宠安装包校验失败，暂停发布");
                if (Files.size(artifact.path) != bytes || !Files.getLastModifiedTime(artifact.path).equals(modified))
                    throw new IllegalStateException("桌宠安装包在校验期间发生变化，请重试");
                Release verified = new Release(releaseVersion, artifact.path.getFileName().toString(), bytes, actual, releaseNotes);
                artifact.cache = new ReleaseCache(bytes, modified, verified);
                return verified;
            }
        } catch (java.io.IOException | NoSuchAlgorithmException ex) {
            throw new IllegalStateException("桌宠安装包暂不可用", ex);
        }
    }

    public String fileName() {
        return desktop.path.getFileName().toString();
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
        return ticket(userId, "website", website);
    }

    public DownloadTicket desktopTicket(String userId) {
        return ticket(userId, "desktop", desktop);
    }

    private DownloadTicket ticket(String userId, String channel, Artifact artifact) {
        requireClaim(userId);
        Release release = verify(artifact);
        Instant now = Instant.now();
        String value = JWT.create().withIssuer(issuer).withSubject(userId)
            .withClaim("purpose", "pet-download")
            .withClaim("channel", channel)
            .withClaim("releaseSha256", release.sha256())
            .withIssuedAt(now).withExpiresAt(now.plus(15, ChronoUnit.MINUTES))
            .sign(algorithm);
        return new DownloadTicket("/api/pets/download?ticket=" + value);
    }

    public Path download(String ticket) {
        return downloadDetails(ticket).archive();
    }

    public record DownloadDetails(Path archive, String channel, String ticketFingerprint) {}

    public DownloadDetails downloadDetails(String ticket) {
        String userId;
        String ticketSha256;
        String channel;
        try {
            var verified = downloadVerifier.verify(ticket);
            userId = verified.getSubject();
            ticketSha256 = verified.getClaim("releaseSha256").asString();
            channel = verified.getClaim("channel").asString();
        } catch (JWTVerificationException | IllegalArgumentException ex) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        if (userId == null || userId.isBlank() || ticketSha256 == null) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        requireClaim(userId);
        Artifact artifact = "website".equals(channel) ? website : desktop;
        if (channel != null && !"website".equals(channel) && !"desktop".equals(channel)) {
            throw new AccessDeniedException("下载链接已失效，请返回领取页重试");
        }
        if (!ticketSha256.equals(verify(artifact).sha256())) {
            throw new AccessDeniedException("桌宠版本已更新，请重新获取下载链接");
        }
        try {
            String fingerprint = HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                .digest(ticket.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
            return new DownloadDetails(artifact.path, "website".equals(channel) ? "website" : "desktop", fingerprint);
        } catch (NoSuchAlgorithmException ex) { throw new IllegalStateException("Download fingerprint unavailable", ex); }
    }

    private void requireClaim(String userId) {
        if (!claims.existsById(userId)) {
            throw new AccessDeniedException("请先登录并领取小强桌宠");
        }
    }

    private void requireArchive(Path archive) {
        if (!Files.isRegularFile(archive) || !Files.isReadable(archive)) {
            throw new IllegalStateException("桌宠安装包暂不可用");
        }
    }

    private ClaimStatus statusOf(PetClaimEntity entity) {
        return new ClaimStatus(true, entity.getClaimedAt().atOffset(ZoneOffset.UTC).toString());
    }
}
