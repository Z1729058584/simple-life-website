package com.example.memoryassistant.config;

import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.List;

@Getter
@Setter
@ConfigurationProperties(prefix = "app")
public class AppProperties {
    private String appName = "memory-assistant-java";
    private String ollamaBaseUrl = "http://127.0.0.1:11434";
    private String deepseekBaseUrl = "https://api.deepseek.com";
    private String deepseekApiKey = "";
    private String deepseekModel = "deepseek-flash";
    private int deepseekMaxOutputTokens = 512;
    private int aiDailyProviderAttempts = 20;
    private int aiAccountMaxConcurrent = 1;
    private int aiAccountRequestsPerMinute = 4;
    private List<String> allowedOrigins = List.of("http://localhost:5173", "http://127.0.0.1:5173", "http://127.0.0.1:4174");
    private int recentTurnsLimit = 6;
    private int memoryLimit = 5;
    private boolean memoryDecayEnabled = true;
    private int memoryDecayIntervalDays = 30;
    private double memoryDecayFactor = 0.08;
    private double lowConfidenceThreshold = 0.35;
    private int expiringSoonDays = 7;
    private int ongoingTaskTtlDays = 45;
    private String jwtSecret = "local-development-secret-change-before-deploying";
    private int jwtExpirationDays = 30;
    private String petDownloadFile = ".local-downloads/XiaoQiangPet-v2.12.15-windows-x64.zip";
    private String petWebsiteDownloadFile = "";
    private String petReleaseVersion = "2.12.15";
    private String petReleaseSha256 = "cd33aef4c0d30d596042f535266e2b12cc8b106fb94ba1d914621f0bc6dc5878";
    private String petWebsiteReleaseSha256 = "";
    private String petReleaseNotes = "经典小强桌宠预览版。更新前请先退出正在运行的旧版。";
}
