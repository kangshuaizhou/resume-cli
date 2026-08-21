package com.resume.cli.service;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.resume.cli.config.AiModelConfig;
import com.resume.cli.exception.AiApiFailException;
import com.resume.cli.util.LogUtil;
import com.resume.cli.util.ProgressSpinner;
import org.springframework.stereotype.Service;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.List;

/**
 * 统一对接 OpenAI 兼容协议（OpenAI / DeepSeek / 通义千问 / 智谱GLM），支持故障自动转移。
 */
@Service
public class MultiModelAiClient {

    private final AiModelConfig config;
    private final LogUtil logUtil;
    private final MetricsService metricsService;
    private final ObjectMapper mapper = new ObjectMapper();
    private final HttpClient httpClient;

    public MultiModelAiClient(AiModelConfig config, LogUtil logUtil, MetricsService metricsService) {
        this.config = config;
        this.logUtil = logUtil;
        this.metricsService = metricsService;
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(15))
                .build();
    }

    public AiResponse chat(String system, String user, String purpose) {
        return chatWithVision(system, user, null, purpose);
    }

    public AiResponse chatWithVision(String system, String user, byte[] imagePngOrJpeg, String purpose) {
        List<String> errors = new ArrayList<>();
        for (String modelName : config.routeOrder()) {
            AiModelConfig.Provider provider = config.resolve(modelName);
            if (provider.getApiKey() == null || provider.getApiKey().isBlank()) {
                errors.add(modelName + ": API Key 未配置");
                continue;
            }
            try {
                return doChat(modelName, provider, system, user, imagePngOrJpeg, purpose, 0);
            } catch (Exception e) {
                String msg = e.getMessage() == null ? e.getClass().getSimpleName() : e.getMessage();
                errors.add(modelName + ": " + msg);
                logUtil.warn("模型 " + modelName + " 调用失败，尝试故障转移: " + msg);
            }
        }
        throw AiApiFailException.allFailed(String.join(" | ", errors));
    }

    public float[] embed(String text) {
        List<String> errors = new ArrayList<>();
        for (String modelName : config.routeOrder()) {
            AiModelConfig.Provider provider = config.resolve(modelName);
            if (provider.getApiKey() == null || provider.getApiKey().isBlank()) {
                errors.add(modelName + ": API Key 未配置");
                continue;
            }
            // DeepSeek 等可能无 embedding，失败则本地 hash 降级
            try {
                return doEmbed(modelName, provider, text);
            } catch (Exception e) {
                errors.add(modelName + ": " + e.getMessage());
            }
        }
        // Mock / 无 Key 场景静默降级，避免刷屏
        logUtil.info("Embedding API 不可用，使用本地哈希向量降级");
        return localHashEmbedding(text);
    }

    private AiResponse doChat(String modelName, AiModelConfig.Provider provider,
                              String system, String user, byte[] image,
                              String purpose, int retry) throws Exception {
        String model = image != null && image.length > 0
                ? provider.getVisionModel()
                : provider.getChatModel();

        ObjectNode body = mapper.createObjectNode();
        body.put("model", model);
        ArrayNode messages = body.putArray("messages");
        ObjectNode sys = messages.addObject();
        sys.put("role", "system");
        sys.put("content", system);

        ObjectNode usr = messages.addObject();
        usr.put("role", "user");
        if (image != null && image.length > 0) {
            ArrayNode content = usr.putArray("content");
            content.addObject().put("type", "text").put("text", user);
            String b64 = Base64.getEncoder().encodeToString(image);
            String mime = detectMime(image);
            ObjectNode img = content.addObject();
            img.put("type", "image_url");
            img.putObject("image_url").put("url", "data:" + mime + ";base64," + b64);
        } else {
            usr.put("content", user);
        }
        body.put("temperature", 0.2);
        // 控制输出长度，避免推理模型拖太久
        body.put("max_tokens", 4096);
        // 智谱 GLM-4.5/4.7 等默认开启深度思考，简历流水线关闭以提速
        if ("glm".equalsIgnoreCase(modelName) || "zhipu".equalsIgnoreCase(modelName)) {
            body.putObject("thinking").put("type", "disabled");
        }

        String url = trimSlash(provider.getBaseUrl()) + "/chat/completions";
        long start = System.currentTimeMillis();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(Math.max(config.getTimeoutSeconds(), 120)))
                .header("Authorization", "Bearer " + provider.getApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();

        HttpResponse<String> response;
        try (ProgressSpinner spinner = new ProgressSpinner(
                "调用 " + modelName + "/" + model + " [" + purpose + "]")) {
            response = sendWithRetry(request, modelName);
        }
        long cost = System.currentTimeMillis() - start;
        if (response.statusCode() >= 400) {
            throw AiApiFailException.network(modelName, "HTTP " + response.statusCode() + " " + truncate(response.body(), 300));
        }
        JsonNode root = mapper.readTree(response.body());
        JsonNode message = root.path("choices").path(0).path("message");
        String content = message.path("content").asText("");
        if (content == null || content.isBlank()) {
            // 少数情况下 content 为空，尝试兜底
            content = message.path("reasoning_content").asText("");
        }
        Integer promptTokens = root.path("usage").path("prompt_tokens").isMissingNode()
                ? null : root.path("usage").path("prompt_tokens").asInt();
        Integer completionTokens = root.path("usage").path("completion_tokens").isMissingNode()
                ? null : root.path("usage").path("completion_tokens").asInt();
        logUtil.aiCall(modelName + "/" + model, purpose, cost, promptTokens, completionTokens, retry);
        metricsService.recordAiCall(modelName + "/" + model, purpose, cost, promptTokens, completionTokens, true);
        return new AiResponse(modelName, model, content, promptTokens, completionTokens, cost);
    }

    private float[] doEmbed(String modelName, AiModelConfig.Provider provider, String text) throws Exception {
        ObjectNode body = mapper.createObjectNode();
        body.put("model", provider.getEmbeddingModel());
        body.put("input", text);
        String url = trimSlash(provider.getBaseUrl()) + "/embeddings";
        long start = System.currentTimeMillis();
        HttpRequest request = HttpRequest.newBuilder()
                .uri(URI.create(url))
                .timeout(Duration.ofSeconds(config.getTimeoutSeconds()))
                .header("Authorization", "Bearer " + provider.getApiKey())
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString(), StandardCharsets.UTF_8))
                .build();
        HttpResponse<String> response = sendWithRetry(request, modelName);
        long cost = System.currentTimeMillis() - start;
        if (response.statusCode() >= 400) {
            throw new IllegalStateException("HTTP " + response.statusCode());
        }
        JsonNode data = mapper.readTree(response.body()).path("data").path(0).path("embedding");
        if (!data.isArray() || data.isEmpty()) {
            throw new IllegalStateException("embedding 为空");
        }
        float[] vec = new float[data.size()];
        for (int i = 0; i < data.size(); i++) {
            vec[i] = (float) data.get(i).asDouble();
        }
        logUtil.aiCall(modelName + "/" + provider.getEmbeddingModel(), "embedding", cost, null, null, 0);
        return vec;
    }

    /** 本地哈希向量降级，保证 RAG 在无 embedding API 时仍可工作。 */
    public float[] localHashEmbedding(String text) {
        float[] vec = new float[64];
        if (text == null) {
            return vec;
        }
        String[] tokens = text.toLowerCase().split("[\\s\\p{Punct}]+");
        for (String t : tokens) {
            if (t.isBlank()) continue;
            int h = t.hashCode();
            int idx = Math.floorMod(h, vec.length);
            vec[idx] += 1.0f;
            vec[Math.floorMod(h * 31, vec.length)] += 0.5f;
        }
        normalize(vec);
        return vec;
    }

    private static void normalize(float[] v) {
        double sum = 0;
        for (float x : v) sum += x * x;
        double norm = Math.sqrt(sum);
        if (norm < 1e-9) return;
        for (int i = 0; i < v.length; i++) v[i] /= (float) norm;
    }

    private HttpResponse<String> sendWithRetry(HttpRequest request, String modelName) throws Exception {
        int max = Math.max(0, config.getHttpRetries());
        Exception last = null;
        for (int attempt = 0; attempt <= max; attempt++) {
            try {
                HttpResponse<String> response = httpClient.send(request, HttpResponse.BodyHandlers.ofString(StandardCharsets.UTF_8));
                int code = response.statusCode();
                if ((code == 429 || code >= 500) && attempt < max) {
                    long sleepMs = (long) config.getHttpRetryBaseMs() * (1L << attempt);
                    logUtil.warn("模型 " + modelName + " HTTP " + code + "，" + sleepMs + "ms 后重试 #" + (attempt + 1));
                    Thread.sleep(sleepMs);
                    continue;
                }
                return response;
            } catch (InterruptedException ie) {
                Thread.currentThread().interrupt();
                throw ie;
            } catch (Exception e) {
                last = e;
                if (attempt >= max) {
                    throw e;
                }
                long sleepMs = (long) config.getHttpRetryBaseMs() * (1L << attempt);
                logUtil.warn("模型 " + modelName + " 网络异常，" + sleepMs + "ms 后重试 #" + (attempt + 1) + ": " + e.getMessage());
                Thread.sleep(sleepMs);
            }
        }
        throw last == null ? new IllegalStateException("HTTP 重试失败") : last;
    }

    private static String trimSlash(String url) {
        if (url == null) return "";
        return url.endsWith("/") ? url.substring(0, url.length() - 1) : url;
    }

    private static String truncate(String s, int max) {
        if (s == null) return "";
        return s.length() <= max ? s : s.substring(0, max) + "...";
    }

    private static String detectMime(byte[] image) {
        if (image.length >= 8 && image[0] == (byte) 0x89 && image[1] == 0x50) {
            return "image/png";
        }
        return "image/jpeg";
    }

    public record AiResponse(String provider, String model, String content,
                             Integer promptTokens, Integer completionTokens, long costMs) {
    }
}
