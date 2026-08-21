package com.resume.cli.service;

import com.resume.cli.dto.ResumeStructDTO;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class AnonymizeServiceTest {

    private final AnonymizeService service = new AnonymizeService();

    @Test
    void anonymize_masksPii_andAliasesOrgs() {
        ResumeStructDTO src = ResumeStructDTO.builder()
                .name("张三")
                .phone("13800138000")
                .email("zhangsan@example.com")
                .city("杭州市西湖区")
                .summary("联系我 13800138000 或 mail@x.com")
                .skills(List.of("Java", "Spring Boot"))
                .education(List.of(ResumeStructDTO.EducationItem.builder()
                        .school("浙江大学").major("CS").degree("本科").build()))
                .experience(List.of(ResumeStructDTO.ExperienceItem.builder()
                        .company("示例科技有限公司")
                        .title("后端")
                        .description("电话13800138000完成项目")
                        .build()))
                .build();

        ResumeStructDTO anon = service.anonymize(src);
        assertTrue(anon.getName().startsWith("Candidate-"));
        assertFalse(anon.getName().contains("张三"));
        assertEquals("138****8000", anon.getPhone());
        assertTrue(anon.getEmail().contains("***"));
        assertEquals(List.of("Java", "Spring Boot"), anon.getSkills());
        assertTrue(anon.getExperience().get(0).getCompany().startsWith("Company-"));
        assertTrue(anon.getEducation().get(0).getSchool().startsWith("University-"));
        assertTrue(anon.getExperience().get(0).getDescription().contains("***PHONE***"));
        assertTrue(anon.getSummary().contains("***PHONE***") || anon.getSummary().contains("***EMAIL***"));
    }
}
