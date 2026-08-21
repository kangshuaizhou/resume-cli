package com.resume.cli.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.resume.cli.util.LogUtil;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.LongSummaryStatistics;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 本地可观测性：将 AI / 打分事件追加写入 JSONL，供 stats 命令汇总。
 */
@Service
public class MetricsService {

    private final LogUtil logUtil;
    private final ObjectMapper mapper = new ObjectMapper();
    private Path metricsFile;

    public MetricsService(LogUtil logUtil) {
        this.logUtil = logUtil;
    }

    @PostConstruct
    public void init() {
        try {
            Path dir = Path.of("./data/metrics").toAbsolutePath().normalize();
            Files.createDirectories(dir);
            metricsFile = dir.resolve("runs.jsonl");
        } catch (Exception e) {
            logUtil.warn("指标目录初始化失败: " + e.getMessage());
        }
    }

    public void recordAiCall(String model, String purpose, long costMs,
                             Integer promptTokens, Integer completionTokens, boolean success) {
        Map<String, Object> row = base("ai_call");
        row.put("model", model);
        row.put("purpose", purpose);
        row.put("cost_ms", costMs);
        row.put("prompt_tokens", promptTokens);
        row.put("completion_tokens", completionTokens);
        row.put("success", success);
        append(row);
    }

    public void recordScore(String mode, Integer overall, long costMs, boolean cacheHit) {
        Map<String, Object> row = base("score");
        row.put("mode", mode);
        row.put("overall_score", overall);
        row.put("cost_ms", costMs);
        row.put("cache_hit", cacheHit);
        append(row);
    }

    public String summarize() {
        List<Map<String, Object>> rows = readAll();
        if (rows.isEmpty()) {
            return "暂无指标数据。运行 score/rank/extract 后会写入 ./data/metrics/runs.jsonl";
        }
        long aiCalls = rows.stream().filter(r -> "ai_call".equals(r.get("type"))).count();
        long scores = rows.stream().filter(r -> "score".equals(r.get("type"))).count();
        long cacheHits = rows.stream().filter(r -> Boolean.TRUE.equals(r.get("cache_hit"))).count();
        LongSummaryStatistics aiLatency = rows.stream()
                .filter(r -> "ai_call".equals(r.get("type")) && r.get("cost_ms") instanceof Number)
                .mapToLong(r -> ((Number) r.get("cost_ms")).longValue())
                .summaryStatistics();
        long promptTokens = rows.stream()
                .filter(r -> r.get("prompt_tokens") instanceof Number)
                .mapToLong(r -> ((Number) r.get("prompt_tokens")).longValue())
                .sum();
        long completionTokens = rows.stream()
                .filter(r -> r.get("completion_tokens") instanceof Number)
                .mapToLong(r -> ((Number) r.get("completion_tokens")).longValue())
                .sum();

        Map<String, Long> byPurpose = rows.stream()
                .filter(r -> "ai_call".equals(r.get("type")) && r.get("purpose") != null)
                .collect(Collectors.groupingBy(r -> String.valueOf(r.get("purpose")), Collectors.counting()));

        StringBuilder sb = new StringBuilder();
        sb.append("=== resume-cli 本地指标 ===\n");
        sb.append("事件总数: ").append(rows.size()).append('\n');
        sb.append("AI 调用: ").append(aiCalls);
        if (aiLatency.getCount() > 0) {
            sb.append(" | 平均耗时 ").append((long) aiLatency.getAverage()).append("ms");
            sb.append(" | 最大 ").append(aiLatency.getMax()).append("ms");
        }
        sb.append('\n');
        sb.append("Token 合计: prompt=").append(promptTokens)
                .append(", completion=").append(completionTokens).append('\n');
        sb.append("打分次数: ").append(scores)
                .append(" | 缓存命中: ").append(cacheHits).append('\n');
        if (!byPurpose.isEmpty()) {
            sb.append("按用途:\n");
            byPurpose.entrySet().stream()
                    .sorted(Map.Entry.comparingByKey())
                    .forEach(e -> sb.append("  - ").append(e.getKey()).append(": ").append(e.getValue()).append('\n'));
        }
        sb.append("文件: ").append(metricsFile).append('\n');
        return sb.toString();
    }

    private Map<String, Object> base(String type) {
        Map<String, Object> row = new HashMap<>();
        row.put("ts", Instant.now().toString());
        row.put("type", type);
        return row;
    }

    private synchronized void append(Map<String, Object> row) {
        if (metricsFile == null) return;
        try {
            String line = mapper.writeValueAsString(row) + "\n";
            Files.writeString(metricsFile, line, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (Exception e) {
            logUtil.warn("写入指标失败: " + e.getMessage());
        }
    }

    @SuppressWarnings("unchecked")
    private List<Map<String, Object>> readAll() {
        List<Map<String, Object>> list = new ArrayList<>();
        if (metricsFile == null || !Files.exists(metricsFile)) {
            return list;
        }
        try {
            for (String line : Files.readAllLines(metricsFile)) {
                if (line.isBlank()) continue;
                list.add(mapper.readValue(line, Map.class));
            }
        } catch (Exception e) {
            logUtil.warn("读取指标失败: " + e.getMessage());
        }
        list.sort(Comparator.comparing(m -> String.valueOf(m.getOrDefault("ts", ""))));
        return list;
    }
}
