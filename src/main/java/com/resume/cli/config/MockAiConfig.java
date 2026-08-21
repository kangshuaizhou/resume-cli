package com.resume.cli.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Mock 离线模式配置。
 */
@Data
@Configuration
@ConfigurationProperties(prefix = "resume.mock")
public class MockAiConfig {

    private boolean enabled = false;
}
