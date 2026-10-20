package com.example.memoryassistant.service;

public class AiQuotaExceededException extends RuntimeException {
    public AiQuotaExceededException() { super("本月免费次数已用完，请加购 AI 次数"); }
}
