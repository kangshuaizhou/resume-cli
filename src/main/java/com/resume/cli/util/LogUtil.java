package com.resume.cli.util;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 完整链路日志：AI 调用耗时、token、重试次数、模型名称。
 */
@Component
public class LogUtil {

    private static final Logger log = LoggerFactory.getLogger("com.resume.cli.trace");

    public void step(String step, String message) {
        log.info("[STEP] {} | {}", step, message);
        System.out.println("→ " + step + ": " + message);
    }

    public void aiCall(String model, String purpose, long costMs, Integer promptTokens, Integer completionTokens, int retry) {
        String tokens = (promptTokens == null && completionTokens == null)
                ? "n/a"
                : "prompt=" + nullToZero(promptTokens) + ", completion=" + nullToZero(completionTokens);
        log.info("[AI] model={} purpose={} costMs={} tokens=[{}] retry={}",
                model, purpose, costMs, tokens, retry);
        System.out.printf("→ AI调用: model=%s, purpose=%s, 耗时=%dms, tokens=[%s], 重试=%d%n",
                model, purpose, costMs, tokens, retry);
    }

    public void warn(String message) {
        log.warn(message);
        System.err.println("⚠ " + message);
    }

    public void info(String message) {
        log.info(message);
    }

    private int nullToZero(Integer v) {
        return v == null ? 0 : v;
    }
}
