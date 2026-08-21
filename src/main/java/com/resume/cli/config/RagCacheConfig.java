package com.resume.cli.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "resume.rag")
public class RagCacheConfig {
    private boolean enabled = true;
    private String indexPath = "./data/vector-cache";
    /** 精确指纹命中；相似度仅作辅助日志，不作为打分命中条件 */
    private double similarityThreshold = 0.98;
    /** 缓存条目 TTL（小时），超时自动淘汰 */
    private int ttlHours = 72;
    /** 最大条目数，超出按最旧淘汰 */
    private int maxEntries = 200;
    /** 落盘是否保留原始手机/邮箱；默认脱敏 */
    private boolean storePii = false;
}
