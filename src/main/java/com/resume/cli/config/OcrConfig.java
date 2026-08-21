package com.resume.cli.config;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

@Data
@Configuration
@ConfigurationProperties(prefix = "resume.ocr")
public class OcrConfig {
    private boolean enabled = true;
    private int emptyTextThreshold = 50;
    private String language = "chi_sim+eng";
}
