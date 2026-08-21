package com.resume.cli.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

import java.util.ArrayList;
import java.util.List;

/**
 * 多模型路由配置：OpenAI / DeepSeek / 通义千问 / 智谱 GLM。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "resume.ai")
public class AiModelConfig {

    /** openai | deepseek | qwen | glm */
    private String primary = "glm";
    private List<String> failover = new ArrayList<>(List.of("glm", "deepseek", "qwen", "openai"));
    private int jsonRepairRetries = 2;
    private int timeoutSeconds = 90;
    /** 单模型 HTTP 429/5xx 最大重试次数（指数退避） */
    private int httpRetries = 2;
    private int httpRetryBaseMs = 800;

    private Provider openai = new Provider();
    private Provider deepseek = new Provider();
    private Provider qwen = new Provider();
    private Provider glm = new Provider();

    @Data
    public static class Provider {
        private String apiKey = "";
        private String baseUrl = "";
        private String chatModel = "";
        private String visionModel = "";
        private String embeddingModel = "";
    }

    public Provider resolve(String name) {
        return switch (name.toLowerCase()) {
            case "deepseek" -> deepseek;
            case "qwen" -> qwen;
            case "glm", "zhipu", "zhiyu" -> glm;
            default -> openai;
        };
    }

    public List<String> routeOrder() {
        List<String> order = new ArrayList<>();
        if (primary != null && !primary.isBlank()) {
            order.add(primary.toLowerCase());
        }
        for (String f : failover) {
            String n = f.toLowerCase();
            if (!order.contains(n)) {
                order.add(n);
            }
        }
        return order;
    }
}
