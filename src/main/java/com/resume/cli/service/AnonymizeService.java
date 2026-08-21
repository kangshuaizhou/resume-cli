package com.resume.cli.service;

import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.service.VectorRagCacheService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;

/**
 * 简历去标识化：保留技能/能力信号，移除或替换可识别个人信息。
 */
@Service
public class AnonymizeService {

    public ResumeStructDTO anonymize(ResumeStructDTO src) {
        if (src == null) {
            return null;
        }
        String token = shortToken(src.getName(), src.getEmail(), src.getPhone());
        Map<String, String> companyMap = new LinkedHashMap<>();
        AtomicInteger companySeq = new AtomicInteger(1);
        Map<String, String> schoolMap = new LinkedHashMap<>();
        AtomicInteger schoolSeq = new AtomicInteger(1);

        List<ResumeStructDTO.ExperienceItem> experiences = new ArrayList<>();
        if (src.getExperience() != null) {
            for (var e : src.getExperience()) {
                experiences.add(ResumeStructDTO.ExperienceItem.builder()
                        .company(alias(companyMap, companySeq, e.getCompany(), "Company"))
                        .title(e.getTitle())
                        .startTime(e.getStartTime())
                        .endTime(e.getEndTime())
                        .description(scrubPii(e.getDescription()))
                        .build());
            }
        }

        List<ResumeStructDTO.EducationItem> education = new ArrayList<>();
        if (src.getEducation() != null) {
            for (var e : src.getEducation()) {
                education.add(ResumeStructDTO.EducationItem.builder()
                        .school(alias(schoolMap, schoolSeq, e.getSchool(), "University"))
                        .major(e.getMajor())
                        .degree(e.getDegree())
                        .graduationTime(e.getGraduationTime())
                        .build());
            }
        }

        List<ResumeStructDTO.ProjectItem> projects = new ArrayList<>();
        if (src.getProjects() != null) {
            for (var p : src.getProjects()) {
                projects.add(ResumeStructDTO.ProjectItem.builder()
                        .name(p.getName() == null ? null : "Project-" + Math.abs(p.getName().hashCode() % 1000))
                        .role(p.getRole())
                        .description(scrubPii(p.getDescription()))
                        .techStack(p.getTechStack() == null ? List.of() : new ArrayList<>(p.getTechStack()))
                        .build());
            }
        }

        return ResumeStructDTO.builder()
                .name("Candidate-" + token)
                .phone(VectorRagCacheService.maskPhone(src.getPhone()))
                .email(VectorRagCacheService.maskEmail(src.getEmail()))
                .city(generalizeCity(src.getCity()))
                .summary(scrubPii(src.getSummary()))
                .yearsOfExperience(src.getYearsOfExperience())
                .education(education)
                .experience(experiences)
                .projects(projects)
                .skills(src.getSkills() == null ? List.of() : new ArrayList<>(src.getSkills()))
                .build();
    }

    private static String alias(Map<String, String> map, AtomicInteger seq, String raw, String prefix) {
        if (raw == null || raw.isBlank()) {
            return prefix + "-" + seq.getAndIncrement();
        }
        return map.computeIfAbsent(raw.trim().toLowerCase(Locale.ROOT),
                k -> prefix + "-" + seq.getAndIncrement());
    }

    private static String generalizeCity(String city) {
        if (city == null || city.isBlank()) {
            return city;
        }
        // 保留到市级粒度即可，去掉区县细节
        String c = city.trim();
        if (c.length() <= 2) {
            return c;
        }
        if (c.endsWith("市") || c.endsWith("省")) {
            return c.substring(0, Math.min(c.length(), 3));
        }
        return c.substring(0, Math.min(2, c.length())) + "**";
    }

    private static String scrubPii(String text) {
        if (text == null || text.isBlank()) {
            return text;
        }
        String t = text;
        t = t.replaceAll("1[3-9]\\d{9}", "***PHONE***");
        t = t.replaceAll("[A-Za-z0-9._%+-]+@[A-Za-z0-9.-]+\\.[A-Za-z]{2,}", "***EMAIL***");
        t = t.replaceAll("\\d{15,18}[0-9Xx]", "***ID***");
        return t;
    }

    private static String shortToken(String... parts) {
        try {
            StringBuilder sb = new StringBuilder();
            for (String p : parts) {
                if (p != null) sb.append(p);
            }
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(sb.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(dig).substring(0, 6).toUpperCase(Locale.ROOT);
        } catch (Exception e) {
            return "ANON";
        }
    }
}
