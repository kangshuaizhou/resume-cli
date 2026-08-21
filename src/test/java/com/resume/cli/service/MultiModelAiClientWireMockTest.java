package com.resume.cli.service;

import com.resume.cli.config.AiModelConfig;
import com.resume.cli.util.LogUtil;
import com.github.tomakehurst.wiremock.WireMockServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.util.List;

import static com.github.tomakehurst.wiremock.client.WireMock.*;
import static com.github.tomakehurst.wiremock.core.WireMockConfiguration.wireMockConfig;
import static org.junit.jupiter.api.Assertions.*;

/**
 * AI HTTP 契约测试：用 WireMock 模拟 OpenAI 兼容接口，验证调用与故障转移。
 */
class MultiModelAiClientWireMockTest {

    private WireMockServer server;
    private MetricsService metricsService;

    @BeforeEach
    void setUp() {
        server = new WireMockServer(wireMockConfig().dynamicPort());
        server.start();
        configureFor("localhost", server.port());
        metricsService = Mockito.mock(MetricsService.class);
    }

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop();
        }
    }

    @Test
    void chat_success_parsesContentAndUsage() {
        stubFor(post(urlEqualTo("/v1/chat/completions"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {
                                  "choices": [{"message": {"content": "{\\"name\\":\\"Alice\\"}"}}],
                                  "usage": {"prompt_tokens": 11, "completion_tokens": 7}
                                }
                                """)));

        MultiModelAiClient client = newClient("openai-only");
        var resp = client.chat("system", "user", "extract");
        assertTrue(resp.content().contains("Alice"));
        assertEquals(11, resp.promptTokens());
        assertEquals(7, resp.completionTokens());
        verify(postRequestedFor(urlEqualTo("/v1/chat/completions"))
                .withHeader("Authorization", equalTo("Bearer test-key")));
    }

    @Test
    void chat_failover_whenPrimaryFails() {
        // primary openai -> 500
        stubFor(post(urlEqualTo("/v1/chat/completions"))
                .willReturn(aResponse().withStatus(500).withBody("boom")));
        // deepseek path
        stubFor(post(urlEqualTo("/deepseek/chat/completions"))
                .willReturn(aResponse()
                        .withHeader("Content-Type", "application/json")
                        .withBody("""
                                {"choices":[{"message":{"content":"failover-ok"}}],"usage":{}}
                                """)));

        AiModelConfig config = baseConfig();
        config.setPrimary("openai");
        config.setFailover(List.of("openai", "deepseek"));
        config.setHttpRetries(0);
        config.getOpenai().setBaseUrl("http://localhost:" + server.port() + "/v1");
        config.getOpenai().setApiKey("k1");
        config.getOpenai().setChatModel("gpt-x");
        config.getDeepseek().setBaseUrl("http://localhost:" + server.port() + "/deepseek");
        config.getDeepseek().setApiKey("k2");
        config.getDeepseek().setChatModel("deepseek-x");

        MultiModelAiClient client = new MultiModelAiClient(config, new LogUtil(), metricsService);
        var resp = client.chat("s", "u", "score");
        assertEquals("failover-ok", resp.content());
        assertEquals("deepseek", resp.provider());
    }

    private MultiModelAiClient newClient(String mode) {
        AiModelConfig config = baseConfig();
        config.setPrimary("openai");
        config.setFailover(List.of("openai"));
        config.setHttpRetries(0);
        config.getOpenai().setApiKey("test-key");
        config.getOpenai().setBaseUrl("http://localhost:" + server.port() + "/v1");
        config.getOpenai().setChatModel("gpt-test");
        config.getOpenai().setVisionModel("gpt-test");
        config.getOpenai().setEmbeddingModel("emb-test");
        return new MultiModelAiClient(config, new LogUtil(), metricsService);
    }

    private AiModelConfig baseConfig() {
        AiModelConfig config = new AiModelConfig();
        config.setTimeoutSeconds(10);
        config.setHttpRetryBaseMs(10);
        return config;
    }
}
