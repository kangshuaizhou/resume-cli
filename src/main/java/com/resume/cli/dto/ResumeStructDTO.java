package com.resume.cli.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.ArrayList;
import java.util.List;

/**
 * 简历结构化抽取结果，严格对应 JSON Schema。
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ResumeStructDTO {

    @NotBlank(message = "name 不能为空")
    private String name;

    private String phone;

    private String email;

    private String city;

    @Valid
    @NotNull
    @Builder.Default
    private List<EducationItem> education = new ArrayList<>();

    @Valid
    @NotNull
    @Builder.Default
    private List<ExperienceItem> experience = new ArrayList<>();

    @NotNull
    @Builder.Default
    private List<String> skills = new ArrayList<>();

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class EducationItem {
        private String school;
        private String major;
        private String degree;
        private String graduationTime;
    }

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ExperienceItem {
        private String company;
        private String title;
        private String startTime;
        private String endTime;
        private String description;
    }
}
