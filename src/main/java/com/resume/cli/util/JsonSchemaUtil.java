package com.resume.cli.util;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.DeserializationFeature;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.resume.cli.exception.AiApiFailException;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import org.springframework.stereotype.Component;

import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * JSON Schema 强校验 + AI 常见格式错误自动修复。
 */
@Component
public class JsonSchemaUtil {

    private static final Pattern JSON_BLOCK = Pattern.compile("(?s)```(?:json)?\\s*(\\{.*?})\\s*```");
    private static final Pattern RAW_OBJECT = Pattern.compile("(?s)(\\{.*})");

    private final ObjectMapper mapper;
    private final ObjectMapper snakeMapper;
    private final Validator validator;

    public JsonSchemaUtil(Validator validator) {
        this.validator = validator;
        this.mapper = new ObjectMapper()
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
        this.snakeMapper = new ObjectMapper()
                .setPropertyNamingStrategy(PropertyNamingStrategies.SNAKE_CASE)
                .configure(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES, false);
    }

    public ObjectMapper getMapper() {
        return mapper;
    }

    /**
     * 从 AI 原始输出中提取 JSON 字符串，并做常见格式修复。
     */
    public String extractAndRepairJson(String raw) {
        if (raw == null || raw.isBlank()) {
            throw AiApiFailException.format("AI 返回内容为空");
        }
        String text = raw.trim();
        Matcher block = JSON_BLOCK.matcher(text);
        if (block.find()) {
            text = block.group(1);
        } else {
            Matcher obj = RAW_OBJECT.matcher(text);
            if (obj.find()) {
                text = obj.group(1);
            }
        }
        // 常见修复：中文引号、尾逗号、单引号
        text = text
                .replace('“', '"')
                .replace('”', '"')
                .replace('‘', '\'')
                .replace('’', '\'')
                .replaceAll(",\\s*}", "}")
                .replaceAll(",\\s*]", "]");
        // 尝试解析确认合法
        try {
            mapper.readTree(text);
            return text;
        } catch (JsonProcessingException e) {
            throw AiApiFailException.format("JSON 解析失败: " + e.getOriginalMessage());
        }
    }

    public <T> T parseAndValidate(String json, Class<T> type) {
        try {
            T bean;
            try {
                bean = snakeMapper.readValue(json, type);
            } catch (Exception first) {
                bean = mapper.readValue(json, type);
            }
            normalizeResumeLists(bean);
            validate(bean);
            return bean;
        } catch (AiApiFailException e) {
            throw e;
        } catch (Exception e) {
            throw AiApiFailException.format("反序列化失败: " + e.getMessage());
        }
    }

    private void normalizeResumeLists(Object bean) {
        if (bean instanceof com.resume.cli.dto.ResumeStructDTO dto) {
            if (dto.getEducation() == null) {
                dto.setEducation(new java.util.ArrayList<>());
            }
            if (dto.getExperience() == null) {
                dto.setExperience(new java.util.ArrayList<>());
            }
            if (dto.getProjects() == null) {
                dto.setProjects(new java.util.ArrayList<>());
            }
            if (dto.getSkills() == null) {
                dto.setSkills(new java.util.ArrayList<>());
            }
        }
        if (bean instanceof com.resume.cli.dto.ScoreResultDTO score) {
            if (score.getInterviewQuestions() == null) {
                score.setInterviewQuestions(new java.util.ArrayList<>());
            }
            if (score.getMatchedSkills() == null) {
                score.setMatchedSkills(new java.util.ArrayList<>());
            }
            if (score.getMissingSkills() == null) {
                score.setMissingSkills(new java.util.ArrayList<>());
            }
            if (score.getEvidence() == null) {
                score.setEvidence(new java.util.ArrayList<>());
            }
            if (score.getSchemaVersion() == null || score.getSchemaVersion().isBlank()) {
                score.setSchemaVersion("2.0");
            }
        }
    }

    public <T> void validate(T bean) {
        Set<ConstraintViolation<T>> violations = validator.validate(bean);
        if (!violations.isEmpty()) {
            String msg = violations.stream()
                    .map(v -> v.getPropertyPath() + " " + v.getMessage())
                    .collect(Collectors.joining("; "));
            throw AiApiFailException.format("字段校验失败: " + msg);
        }
    }

    public String toPrettyJson(Object obj) {
        try {
            return snakeMapper.writerWithDefaultPrettyPrinter().writeValueAsString(obj);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("JSON 序列化失败", e);
        }
    }

    public JsonNode readTree(String json) throws JsonProcessingException {
        return mapper.readTree(json);
    }
}
