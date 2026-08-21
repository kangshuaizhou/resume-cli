package com.resume.cli.service;

import com.resume.cli.util.JsonSchemaUtil;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class JsonSchemaUtilTest {

    private JsonSchemaUtil util;

    @BeforeEach
    void setUp() {
        Validator validator = Validation.buildDefaultValidatorFactory().getValidator();
        util = new JsonSchemaUtil(validator);
    }

    @Test
    void extractAndRepair_removesMarkdownFence() {
        String raw = """
                ```json
                {"name":"张三","phone":"1","email":"a@b.com","city":"杭州","education":[],"experience":[],"skills":["Java"]}
                ```
                """;
        String json = util.extractAndRepairJson(raw);
        assertTrue(json.startsWith("{"));
        assertFalse(json.contains("```"));
    }

    @Test
    void parseAndValidate_resumeStruct() {
        String json = """
                {
                  "name": "李四",
                  "phone": "139",
                  "email": "li@example.com",
                  "city": "上海",
                  "education": [],
                  "experience": [],
                  "skills": ["Go"]
                }
                """;
        var dto = util.parseAndValidate(json, com.resume.cli.dto.ResumeStructDTO.class);
        assertEquals("李四", dto.getName());
        assertEquals(1, dto.getSkills().size());
    }

    @Test
    void parseAndValidate_withExperience() {
        String json = """
                {
                  "name": "王五",
                  "phone": "137",
                  "email": "w@example.com",
                  "city": "北京",
                  "education": [],
                  "experience": [
                    {
                      "company": "Acme",
                      "title": "工程师",
                      "start_time": "2022-01",
                      "end_time": "至今",
                      "description": "后端开发"
                    }
                  ],
                  "skills": ["Java"]
                }
                """;
        var dto = util.parseAndValidate(json, com.resume.cli.dto.ResumeStructDTO.class);
        assertEquals(1, dto.getExperience().size());
        assertEquals("Acme", dto.getExperience().get(0).getCompany());
    }
}
