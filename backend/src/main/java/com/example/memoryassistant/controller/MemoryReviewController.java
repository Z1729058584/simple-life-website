package com.example.memoryassistant.controller;

import com.example.memoryassistant.entity.MemoryReviewEntity;
import com.example.memoryassistant.security.CurrentUser;
import com.example.memoryassistant.service.MemoryReviewService;
import com.example.memoryassistant.service.MemoryReviewService.Category;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.Set;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class MemoryReviewController {
    private final MemoryReviewService reviews;
    @ModelAttribute
    public void noStore(jakarta.servlet.http.HttpServletResponse response) { response.setHeader("Cache-Control", "no-store"); }
    public MemoryReviewController(MemoryReviewService reviews) { this.reviews = reviews; }
    public record Submission(@NotNull @PositiveOrZero Long homeVersion, @AssertTrue boolean consent) {}
    public record Version(@NotNull @PositiveOrZero Long version) {}
    public record Decision(@NotNull @PositiveOrZero Long version, @NotNull Boolean approve,
        @NotNull Set<@NotNull Category> checked, Category reason) {}
    private <T> ResponseEntity<T> ok(T body) { return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(body); }
    @GetMapping("/api/pet-home/reviews")
    public ResponseEntity<?> mine(@RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return ok(reviews.mine(CurrentUser.id(), page, size));
    }
    @PostMapping("/api/pet-home/entries/{entryId}/review")
    public ResponseEntity<?> submit(@PathVariable String entryId, @Valid @RequestBody Submission data) {
        return ok(reviews.submit(CurrentUser.id(), entryId, data.homeVersion(), data.consent()));
    }
    @PostMapping("/api/pet-home/reviews/{id}/withdraw")
    public ResponseEntity<?> withdraw(@PathVariable String id, @Valid @RequestBody Version data) {
        return ok(reviews.withdraw(CurrentUser.id(), id, data.version()));
    }
    @GetMapping("/api/admin/memory-reviews")
    public ResponseEntity<?> queue(@RequestParam(defaultValue="PENDING") MemoryReviewEntity.Status status,
        @RequestParam(defaultValue="0") int page, @RequestParam(defaultValue="20") int size) {
        return ok(reviews.queue(CurrentUser.id(), status, page, size));
    }
    @GetMapping("/api/admin/memory-reviews/{id}")
    public ResponseEntity<?> detail(@PathVariable String id) { return ok(reviews.detail(CurrentUser.id(), id)); }
    @PostMapping("/api/admin/memory-reviews/{id}/decision")
    public ResponseEntity<?> decide(@PathVariable String id, @Valid @RequestBody Decision data) {
        return ok(reviews.decide(CurrentUser.id(), id, data.version(), data.approve(), data.checked(), data.reason()));
    }
    @ExceptionHandler({org.springframework.web.method.annotation.MethodArgumentTypeMismatchException.class,
        org.springframework.http.converter.HttpMessageNotReadableException.class})
    public ResponseEntity<?> invalid() { return ResponseEntity.badRequest().cacheControl(CacheControl.noStore()).body(java.util.Map.of("message", "审核状态或分页参数无效")); }
    @ExceptionHandler({org.springframework.dao.DataAccessException.class,
        org.springframework.transaction.TransactionSystemException.class})
    public ResponseEntity<?> storageConflict(Exception error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause()) {
            if (cause instanceof java.sql.SQLException sql && ((sql.getErrorCode() & 255) == 5 || (sql.getErrorCode() & 255) == 6))
                return ResponseEntity.status(409).cacheControl(CacheControl.noStore())
                    .body(java.util.Map.of("message", "记录正在被其他请求处理，请刷新后再决定；不会自动重复提交"));
        }
        if (error instanceof org.springframework.dao.OptimisticLockingFailureException)
            return ResponseEntity.status(409).cacheControl(CacheControl.noStore()).body(java.util.Map.of("message", "记录已变化，请刷新后再决定"));
        return ResponseEntity.internalServerError().cacheControl(CacheControl.noStore()).body(java.util.Map.of("message", "审核存储暂不可用"));
    }
}
