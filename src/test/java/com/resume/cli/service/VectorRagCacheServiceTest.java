package com.resume.cli.service;

import com.resume.cli.config.RagCacheConfig;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.util.LogUtil;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.mockito.Mockito;

import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

class VectorRagCacheServiceTest {

    @TempDir
    Path tempDir;

    private VectorRagCacheService cache;
    private MultiModelAiClient aiClient;

    @BeforeEach
    void setUp() {
        RagCacheConfig config = new RagCacheConfig();
        config.setEnabled(true);
        config.setIndexPath(tempDir.resolve("cache").toString());
        config.setTtlHours(72);
        config.setMaxEntries(50);
        config.setStorePii(false);

        aiClient = Mockito.mock(MultiModelAiClient.class);
        when(aiClient.embed(anyString())).thenReturn(new float[]{1f, 0f, 0f});

        cache = new VectorRagCacheService(config, aiClient, new LogUtil());
        cache.init();
    }

    @Test
    void exactFingerprintHit_andMiss() {
        ResumeStructDTO resume = ResumeStructDTO.builder()
                .name("张三")
                .phone("13800138000")
                .email("zhangsan@example.com")
                .skills(List.of("Java"))
                .build();
        ScoreResultDTO score = ScoreResultDTO.builder()
                .overallScore(80)
                .skillScore(80)
                .experienceScore(80)
                .educationScore(80)
                .comment("ok")
                .interviewQuestions(List.of("q1"))
                .build();

        String key = "resume||jd-a";
        cache.putScore(key, resume, score);
        assertEquals(80, cache.getScore(key).getOverallScore());
        assertNull(cache.getScore("resume||jd-b"));
    }

    @Test
    void redact_masksPhoneAndEmail() {
        assertEquals("138****8000", VectorRagCacheService.maskPhone("13800138000"));
        assertEquals("z***@example.com", VectorRagCacheService.maskEmail("zhangsan@example.com"));

        ResumeStructDTO redacted = VectorRagCacheService.redact(ResumeStructDTO.builder()
                .name("张三")
                .phone("13800138000")
                .email("zhangsan@example.com")
                .build());
        assertEquals("138****8000", redacted.getPhone());
        assertEquals("z***@example.com", redacted.getEmail());
    }
}
