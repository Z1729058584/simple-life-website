package com.example.memoryassistant.controller;

import com.example.memoryassistant.model.ApiError;
import com.example.memoryassistant.service.GameSaveConflictException;
import com.example.memoryassistant.service.AiQuotaExceededException;
import com.example.memoryassistant.service.AiCapacityException;
import com.example.memoryassistant.service.AiProviderUnavailableException;
import com.example.memoryassistant.service.AiSearchNoResultsException;
import jakarta.validation.ConstraintViolationException;
import java.time.LocalDateTime;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiError> handleValidation(MethodArgumentNotValidException ex) {
        // 参数校验失败时只返回首个错误，避免前端提示过载。
        String message = ex.getBindingResult().getFieldErrors().stream().findFirst().map(FieldError::getDefaultMessage).orElse("Validation failed");
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(message, LocalDateTime.now()));
    }

    @ExceptionHandler({ IllegalArgumentException.class, ConstraintViolationException.class })
    public ResponseEntity<ApiError> handleIllegal(Exception ex) {
        return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(BadCredentialsException.class)
    public ResponseEntity<ApiError> handleCredentials(BadCredentialsException ex) {
        return ResponseEntity.status(HttpStatus.UNAUTHORIZED).body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(AiQuotaExceededException.class)
    public ResponseEntity<ApiError> handleQuota(AiQuotaExceededException ex) {
        return ResponseEntity.status(HttpStatus.PAYMENT_REQUIRED).body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(AiCapacityException.class)
    public ResponseEntity<ApiError> handleCapacity(AiCapacityException ex) {
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS).header("Retry-After", Long.toString(ex.retryAfterSeconds()))
            .body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(AiProviderUnavailableException.class)
    public ResponseEntity<ApiError> handleProviderUnavailable(AiProviderUnavailableException ex) {
        return ResponseEntity.status(HttpStatus.SERVICE_UNAVAILABLE)
            .body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(AiSearchNoResultsException.class)
    public ResponseEntity<ApiError> handleNoSearchResults(AiSearchNoResultsException ex) {
        return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
            .body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex) {
        return ResponseEntity.status(HttpStatus.FORBIDDEN).body(new ApiError(ex.getMessage(), LocalDateTime.now()));
    }

    @ExceptionHandler({ GameSaveConflictException.class, OptimisticLockingFailureException.class,
        com.example.memoryassistant.service.MemoryReviewService.Conflict.class })
    public ResponseEntity<ApiError> handleConflict(Exception ex) {
        return ResponseEntity.status(HttpStatus.CONFLICT).body(new ApiError(
            "云端数据已变化，请重新读取并比较后再保存", LocalDateTime.now()));
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiError> handleOther(Exception ex) {
        // 未预期异常统一收口为 500，避免内部堆栈泄漏到客户端。
        return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(new ApiError("Internal server error", LocalDateTime.now()));
    }
}
