package com.example.memoryassistant.service;

import com.example.memoryassistant.entity.*;
import com.example.memoryassistant.model.PetHomeDocument;
import com.example.memoryassistant.repository.*;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.*;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import static com.example.memoryassistant.entity.MemoryReviewEntity.Status.*;

/** Human review only: no keyword-based or model-based automatic approval. Public reads stay closed. */
@Service
public class MemoryReviewService {
    @jakarta.persistence.PersistenceContext private jakarta.persistence.EntityManager manager;
    public enum Category { SAFETY, SEXUAL_CONTENT, MINORS, VIOLENCE, HATE_HARASSMENT,
        PRIVACY, FRAUD_LINKS, COPYRIGHT, ILLEGAL_CONTENT }
    public static class Conflict extends RuntimeException {}
    private final MemoryReviewRepository reviews;
    private final MemoryReviewAuditRepository audit;
    private final PetHomeRepository homes;
    private final ObjectMapper json;
    private final AdminAccess admins;
    private final boolean enabled;
    public MemoryReviewService(MemoryReviewRepository reviews, MemoryReviewAuditRepository audit,
        PetHomeRepository homes, ObjectMapper json, AdminAccess admins,
        @Value("${app.moderation.enabled:false}") boolean enabled) {
        this.reviews = reviews; this.audit = audit; this.homes = homes;
        this.json = json; this.admins = admins; this.enabled = enabled;
    }
    public record Item(String id, String entryId, MemoryReviewEntity.Status status, Long version,
        Instant submittedAt, Instant reviewedAt, String reason) {}
    public record Listing(boolean reviewEnabled, boolean publicSharingEnabled, List<Category> categories,
        List<Item> items, int page, int totalPages) {}
    public record Audit(String action, String reason, String checklist, Instant at) {}
    public record Detail(Item review, PetHomeDocument.Entry content, List<Audit> history) {}
    private Item item(MemoryReviewEntity r) {
        return new Item(r.getId(), r.getEntryId(), r.getStatus(), r.getVersion(), r.getSubmittedAt(), r.getReviewedAt(), r.getReason());
    }
    private Pageable paging(int page, int size) {
        if (page < 0 || page > 10000 || size < 1 || size > 50) throw new IllegalArgumentException("分页参数无效");
        return PageRequest.of(page, size, Sort.by(Sort.Order.desc("submittedAt"), Sort.Order.asc("id")));
    }
    private Listing listing(Page<MemoryReviewEntity> rows) {
        return new Listing(enabled, false, List.of(Category.values()), rows.map(this::item).getContent(), rows.getNumber(), rows.getTotalPages());
    }
    public Listing mine(String owner, int page, int size) { return listing(reviews.findByUserId(owner, paging(page, size))); }
    public Listing queue(String admin, MemoryReviewEntity.Status status, int page, int size) {
        admins.require(admin);
        return listing(reviews.findByStatus(status, paging(page, size)));
    }
    private void requireEnabled() { if (!enabled) throw new AccessDeniedException("人工审核尚未启用；私密保存不受影响，公开分享仍关闭"); }
    private MemoryReviewEntity owned(String owner, String id) {
        return reviews.findById(id).filter(r -> owner.equals(r.getUserId()))
            .orElseThrow(() -> new AccessDeniedException("无法访问该审核记录"));
    }
    private PetHomeDocument document(PetHomeEntity h) {
        try { return json.readValue(h.getDocument(), PetHomeDocument.class); }
        catch (JsonProcessingException e) { throw new IllegalStateException("无法读取小家资料"); }
    }
    private PetHomeDocument.Entry entry(PetHomeDocument home, String id) {
        return home.entries().stream().filter(e -> e.id().equals(id)).findFirst().orElse(null);
    }
    private String encode(PetHomeDocument.Entry e) {
        try { return json.writeValueAsString(new PetHomeDocument.Entry(e.id(), e.title(), e.text(), e.photo(), false)); }
        catch (JsonProcessingException ex) { throw new IllegalArgumentException("回忆格式无效"); }
    }
    private String hash(PetHomeDocument.Entry e) {
        try { return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(encode(e).getBytes(StandardCharsets.UTF_8))); }
        catch (java.security.NoSuchAlgorithmException ex) { throw new IllegalStateException(ex); }
    }
    private void event(MemoryReviewEntity r, String actor, String action) {
        var e = new MemoryReviewAuditEntity(); e.setReviewId(r.getId()); e.setUserId(r.getUserId());
        e.setActorId(actor); e.setAction(action); e.setReason(r.getReason()); e.setChecklist(r.getChecklist()); audit.save(e);
    }
    @Transactional
    public Item submit(String owner, String entryId, Long homeVersion, boolean consent) {
        requireEnabled();
        if (!consent) throw new IllegalArgumentException("请明确同意将此条回忆交给管理员审核；其他私密内容不会提交");
        var h = homes.findById(owner).orElseThrow(Conflict::new);
        if (homeVersion == null || !Objects.equals(homeVersion, h.getVersion())) throw new Conflict();
        // Force a home version change at commit: competing saves/submissions cannot both commit stale input.
        manager.lock(h, jakarta.persistence.LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        var source = entry(document(h), entryId);
        if (source == null) throw new Conflict();
        String contentHash = hash(source);
        for (var existing : reviews.findByUserId(owner)) {
            expire(existing);
            if (entryId.equals(existing.getEntryId()) && contentHash.equals(existing.getContentHash())
                && (existing.getStatus() == PENDING || existing.getStatus() == APPROVED || existing.getStatus() == REJECTED)) return item(existing);
        }
        if (reviews.countByUserIdAndSubmittedAtAfter(owner, Instant.now().minus(1, ChronoUnit.DAYS)) >= 20)
            throw new IllegalArgumentException("24 小时内最多提交 20 次，请稍后重试");
        var r = new MemoryReviewEntity(); r.setUserId(owner); r.setEntryId(entryId);
        r.setContentHash(contentHash); r.setSnapshot(encode(source));
        reviews.saveAndFlush(r); event(r, owner, "SUBMITTED"); return item(r);
    }
    @Transactional
    public Item withdraw(String owner, String id, Long expectedVersion) {
        var r = owned(owner, id);
        if (!Objects.equals(expectedVersion, r.getVersion()) || expectedVersion == null) throw new Conflict();
        if (r.getStatus() != WITHDRAWN && r.getStatus() != STALE) {
            r.setStatus(WITHDRAWN); r.setSnapshot(null); reviews.saveAndFlush(r); event(r, owner, "WITHDRAWN");
        }
        return item(r);
    }
    private boolean current(MemoryReviewEntity r) {
        return homes.findById(r.getUserId()).map(this::document).map(h -> entry(h, r.getEntryId()))
            .map(e -> r.getContentHash().equals(hash(e))).orElse(false);
    }
    @Transactional
    public Detail detail(String admin, String id) {
        admins.require(admin); requireEnabled();
        var r = reviews.findById(id).orElseThrow(() -> new AccessDeniedException("审核记录不可访问"));
        expire(r);
        if (!current(r)) stale(r);
        PetHomeDocument.Entry content = null;
        if (r.getSnapshot() != null) {
            try { content = json.readValue(r.getSnapshot(), PetHomeDocument.Entry.class); }
            catch (JsonProcessingException e) { throw new IllegalStateException("审核快照格式无效"); }
        }
        event(r, admin, "VIEWED");
        return new Detail(item(r), content, audit.findByReviewIdOrderByCreatedAtDesc(id, PageRequest.of(0, 50)).stream()
            .map(e -> new Audit(e.getAction(), e.getReason(), e.getChecklist(), e.getCreatedAt())).toList());
    }
    @Transactional
    public Item decide(String admin, String id, Long expectedVersion, boolean approve, Set<Category> checked, Category reason) {
        admins.require(admin); requireEnabled();
        var r = reviews.findById(id).orElseThrow(() -> new AccessDeniedException("审核记录不可访问"));
        if (expectedVersion == null || !Objects.equals(expectedVersion, r.getVersion()) || r.getStatus() != PENDING
            || r.getSubmittedAt().isBefore(Instant.now().minus(30, ChronoUnit.DAYS)) || !current(r)) throw new Conflict();
        manager.lock(homes.findById(r.getUserId()).orElseThrow(Conflict::new), jakarta.persistence.LockModeType.OPTIMISTIC_FORCE_INCREMENT);
        if (admin.equals(r.getUserId())) throw new AccessDeniedException("不能审核自己的回忆");
        if (checked == null || (approve && !checked.containsAll(EnumSet.allOf(Category.class)))
            || (!approve && (reason == null || !checked.contains(reason)))) throw new IllegalArgumentException("请完成审核清单；退回时须勾选对应风险并选择原因");
        if (approve && reason != null) throw new IllegalArgumentException("通过时不能同时填写退回原因");
        if (!audit.existsByReviewIdAndActorIdAndAction(id, admin, "VIEWED"))
            throw new AccessDeniedException("请先打开该条明确提交的内容，再进行人工审核");
        r.setChecklist(checked.stream().map(Enum::name).sorted().collect(java.util.stream.Collectors.joining(",")));
        r.setReason(reason == null ? null : reason.name()); r.setReviewedAt(Instant.now()); r.setStatus(approve ? APPROVED : REJECTED);
        reviews.saveAndFlush(r); event(r, admin, approve ? "APPROVED" : "REJECTED"); return item(r);
    }
    private void stale(MemoryReviewEntity r) {
        if (r.getStatus() == WITHDRAWN || r.getStatus() == STALE || r.getStatus() == EXPIRED) return;
        r.setStatus(STALE); r.setSnapshot(null); reviews.saveAndFlush(r); event(r, r.getUserId(), "CONTENT_CHANGED");
    }
    /** Called in the same transaction as all browser/desktop writes; no review content in application logs. */
    public void invalidateChanged(String owner, PetHomeDocument document) {
        for (var r : reviews.findByUserId(owner)) {
            var e = entry(document, r.getEntryId());
            if (e == null || !r.getContentHash().equals(hash(e))) stale(r);
        }
    }
    private void expire(MemoryReviewEntity r) {
        if (r.getSnapshot() != null && r.getSubmittedAt().isBefore(Instant.now().minus(30, ChronoUnit.DAYS))) {
            r.setStatus(EXPIRED); r.setSnapshot(null); reviews.saveAndFlush(r); event(r, r.getUserId(), "EXPIRED");
        }
    }
    @org.springframework.scheduling.annotation.Scheduled(initialDelay = 3600000, fixedDelay = 3600000)
    @Transactional
    public void purgeExpired() {
        if (!enabled) return;
        var batch = PageRequest.of(0, 1000);
        reviews.findBySubmittedAtBeforeAndSnapshotIsNotNull(Instant.now().minus(30, ChronoUnit.DAYS), batch).forEach(this::expire);
        for (var r : reviews.findBySubmittedAtBefore(Instant.now().minus(90, ChronoUnit.DAYS), batch)) {
            audit.deleteByReviewId(r.getId()); reviews.delete(r);
        }
    }
}
