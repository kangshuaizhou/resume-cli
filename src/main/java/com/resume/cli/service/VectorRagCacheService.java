package com.resume.cli.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.resume.cli.config.RagCacheConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.util.LogUtil;
import jakarta.annotation.PostConstruct;
import org.springframework.stereotype.Service;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;

/**
 * 本地打分缓存：默认按内容指纹精确命中，避免相似度误命中；
 * 落盘默认脱敏手机号/邮箱，并支持 TTL 与容量上限。
 */
@Service
public class VectorRagCacheService {

    private final RagCacheConfig config;
    private final MultiModelAiClient aiClient;
    private final LogUtil logUtil;
    private final ObjectMapper mapper = new ObjectMapper();

    private final List<CacheEntry> entries = new ArrayList<>();
    private Path storeFile;

    public VectorRagCacheService(RagCacheConfig config, MultiModelAiClient aiClient, LogUtil logUtil) {
        this.config = config;
        this.aiClient = aiClient;
        this.logUtil = logUtil;
    }

    @PostConstruct
    public void init() {
        if (!config.isEnabled()) {
            return;
        }
        try {
            Path dir = Path.of(config.getIndexPath()).toAbsolutePath().normalize();
            Files.createDirectories(dir);
            storeFile = dir.resolve("score-cache.json");
            // 兼容旧文件名
            Path legacy = dir.resolve("faiss-like-index.json");
            if (!Files.exists(storeFile) && Files.exists(legacy)) {
                Files.move(legacy, storeFile);
            }
            load();
            evictExpired();
            logUtil.info("打分缓存已加载，条目数=" + entries.size() + ", path=" + storeFile);
        } catch (Exception e) {
            logUtil.warn("打分缓存初始化失败: " + e.getMessage());
        }
    }

    public synchronized ScoreResultDTO getScore(String keyText) {
        if (!config.isEnabled() || entries.isEmpty()) {
            return null;
        }
        evictExpired();
        String fingerprint = sha256(keyText);
        for (CacheEntry e : entries) {
            if (fingerprint.equals(e.fingerprint()) && e.scoreResult() != null) {
                logUtil.step("缓存", "精确指纹命中，跳过 AI 打分");
                return e.scoreResult();
            }
        }
        return null;
    }

    public synchronized void putScore(String keyText, ResumeStructDTO resume, ScoreResultDTO score) {
        if (!config.isEnabled()) {
            return;
        }
        try {
            evictExpired();
            String fingerprint = sha256(keyText);
            float[] vector = aiClient.embed(keyText);
            ResumeStructDTO storedResume = config.isStorePii() ? resume : redact(resume);
            CacheEntry entry = new CacheEntry(
                    UUID.randomUUID().toString(),
                    fingerprint,
                    Instant.now().toEpochMilli(),
                    vector,
                    storedResume,
                    score
            );
            entries.removeIf(e -> fingerprint.equals(e.fingerprint()));
            entries.add(entry);
            trimToMax();
            persist();
            logUtil.step("缓存", "已写入打分缓存，当前条目=" + entries.size());
        } catch (Exception e) {
            logUtil.warn("写入打分缓存失败: " + e.getMessage());
        }
    }

    public synchronized void putResume(ResumeStructDTO resume) {
        if (!config.isEnabled() || resume == null) {
            return;
        }
        try {
            evictExpired();
            ResumeStructDTO stored = config.isStorePii() ? resume : redact(resume);
            String text = stored.getName() + " "
                    + String.join(" ", stored.getSkills() == null ? List.of() : stored.getSkills());
            String fingerprint = sha256(text);
            float[] vector = aiClient.embed(text);
            entries.removeIf(e -> fingerprint.equals(e.fingerprint()) && e.scoreResult() == null);
            entries.add(new CacheEntry(
                    UUID.randomUUID().toString(),
                    fingerprint,
                    Instant.now().toEpochMilli(),
                    vector,
                    stored,
                    null
            ));
            trimToMax();
            persist();
        } catch (Exception e) {
            logUtil.warn("缓存简历向量失败: " + e.getMessage());
        }
    }

    private void evictExpired() {
        long ttlMs = Math.max(1, config.getTtlHours()) * 3_600_000L;
        long cutoff = Instant.now().toEpochMilli() - ttlMs;
        int before = entries.size();
        entries.removeIf(e -> e.createdAtMs() > 0 && e.createdAtMs() < cutoff);
        if (entries.size() != before) {
            try {
                persist();
            } catch (IOException ignored) {
                // ignore
            }
        }
    }

    private void trimToMax() {
        int max = Math.max(1, config.getMaxEntries());
        if (entries.size() <= max) {
            return;
        }
        entries.sort(Comparator.comparingLong(CacheEntry::createdAtMs));
        while (entries.size() > max) {
            entries.remove(0);
        }
    }

    private void load() throws IOException {
        if (storeFile == null || !Files.exists(storeFile)) {
            return;
        }
        CacheStore store = mapper.readValue(storeFile.toFile(), CacheStore.class);
        if (store != null && store.entries != null) {
            entries.clear();
            entries.addAll(store.entries);
        }
    }

    private void persist() throws IOException {
        if (storeFile == null) {
            return;
        }
        CacheStore store = new CacheStore();
        store.entries = new ArrayList<>(entries);
        mapper.writerWithDefaultPrettyPrinter().writeValue(storeFile.toFile(), store);
    }

    static ResumeStructDTO redact(ResumeStructDTO src) {
        if (src == null) {
            return null;
        }
        ResumeStructDTO copy = ResumeStructDTO.builder()
                .name(src.getName())
                .phone(maskPhone(src.getPhone()))
                .email(maskEmail(src.getEmail()))
                .city(src.getCity())
                .education(src.getEducation() == null ? List.of() : new ArrayList<>(src.getEducation()))
                .experience(src.getExperience() == null ? List.of() : new ArrayList<>(src.getExperience()))
                .skills(src.getSkills() == null ? List.of() : new ArrayList<>(src.getSkills()))
                .build();
        return copy;
    }

    static String maskPhone(String phone) {
        if (phone == null || phone.isBlank()) {
            return phone;
        }
        String digits = phone.replaceAll("\\D", "");
        if (digits.length() < 7) {
            return "***";
        }
        return digits.substring(0, 3) + "****" + digits.substring(digits.length() - 4);
    }

    static String maskEmail(String email) {
        if (email == null || email.isBlank() || !email.contains("@")) {
            return email == null || email.isBlank() ? email : "***";
        }
        int at = email.indexOf('@');
        String local = email.substring(0, at);
        String domain = email.substring(at);
        if (local.length() <= 1) {
            return "*" + domain;
        }
        return local.charAt(0) + "***" + domain;
    }

    static String sha256(String text) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] digest = md.digest((text == null ? "" : text).getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception e) {
            return Integer.toHexString((text == null ? "" : text).hashCode());
        }
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CacheEntry(String id, String fingerprint, long createdAtMs, float[] vector,
                             ResumeStructDTO resume, ScoreResultDTO scoreResult) {
        /** 兼容旧缓存：无 fingerprint 字段时用 keyHash */
        public CacheEntry {
            if (fingerprint == null) {
                fingerprint = "";
            }
        }
    }

    public static class CacheStore {
        public List<CacheEntry> entries = new ArrayList<>();
    }
}
