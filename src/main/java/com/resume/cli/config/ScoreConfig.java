package com.resume.cli.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * 混合打分配置：本地启发式 + LLM，避免纯黑盒打分。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "resume.score")
public class ScoreConfig {
    /** LLM 权重，启发式权重 = 1 - llmBlendAlpha */
    private double llmBlendAlpha = 0.65;
    /** 是否把启发式结果注入 Prompt，约束模型胡编 */
    private boolean injectHeuristicHints = true;
    /** 是否在总分上做混合校准 */
    private boolean blendOverall = true;
}
