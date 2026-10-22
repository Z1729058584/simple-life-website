package com.example.memoryassistant.service;

public class AiCapacityException extends RuntimeException {
    private final long retryAfterSeconds;
    public AiCapacityException(String message) { this(message, 60); }
    public AiCapacityException(String message, long retryAfterSeconds) {
        super(message); this.retryAfterSeconds = Math.max(1, retryAfterSeconds);
    }
    public long retryAfterSeconds() { return retryAfterSeconds; }
}
