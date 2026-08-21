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
 * 简历结构化抽取结果（v2：增加摘要/项目/年限）。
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

    /** 一句话职业摘要 */
    private String summary;

    /** 推算或声明的工作年限 */
    private Double yearsOfExperience;

    @Valid
    @NotNull
    @Builder.Default
    private List<EducationItem> education = new ArrayList<>();

    @Valid
    @NotNull
    @Builder.Default
    private List<ExperienceItem> experience = new ArrayList<>();

    @Valid
    @NotNull
    @Builder.Default
    private List<ProjectItem> projects = new ArrayList<>();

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

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class ProjectItem {
        private String name;
        private String role;
        private String description;
        private List<String> techStack;
    }
}
