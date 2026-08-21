package com.resume.cli.service;

import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * 可解释的本地启发式打分：技能覆盖、年限、学历关键词。
 * 与 LLM 混合后形成「可审计」总分，而不是纯黑盒。
 */
@Service
public class HeuristicScoreService {

    private static final List<String> TECH_LEXICON = List.of(
            "java", "python", "golang", "go", "javascript", "typescript", "node", "react", "vue",
            "spring", "spring boot", "spring cloud", "mybatis", "redis", "kafka", "rabbitmq",
            "docker", "kubernetes", "k8s", "linux", "git", "maven", "gradle",
            "openai", "llm", "gpt", "rag", "embedding", "vector", "faiss", "prompt",
            "pdf", "ocr", "tesseract", "cli", "picocli", "microservice", "微服务",
            "mysql", "postgresql", "mongodb", "elasticsearch", "nginx",
            "大模型", "多模态", "向量检索", "结构化抽取"
    );

    private static final Pattern YEAR_HINT = Pattern.compile("(\\d+(?:\\.\\d+)?)\\s*年");

    public HeuristicBreakdown analyze(ResumeStructDTO resume, String jdText) {
        String jd = jdText == null ? "" : jdText;
        Set<String> required = extractRequiredSkills(jd);
        Set<String> possessed = extractPossessedSkills(resume);

        List<String> matched = required.stream()
                .filter(r -> possessed.stream().anyMatch(p -> skillEquals(p, r)))
                .sorted()
                .collect(Collectors.toCollection(ArrayList::new));
        List<String> missing = required.stream()
                .filter(r -> matched.stream().noneMatch(m -> skillEquals(m, r)))
                .sorted()
                .collect(Collectors.toCollection(ArrayList::new));

        double coverage = required.isEmpty() ? 0.55 : (double) matched.size() / required.size();
        int skillScore = clamp((int) Math.round(coverage * 100));

        double years = resolveYears(resume);
        int experienceScore = scoreYears(years, jd);
        int educationScore = scoreEducation(resume, jd);

        // 默认权重：偏技能岗
        double sw = 0.45, ew = 0.35, edw = 0.20;
        if (jd.contains("应届") || jd.toLowerCase(Locale.ROOT).contains("intern")) {
            sw = 0.35;
            ew = 0.20;
            edw = 0.45;
        } else if (jd.contains("架构") || jd.contains("专家") || jd.contains("资深")) {
            sw = 0.35;
            ew = 0.50;
            edw = 0.15;
        }

        int overall = clamp((int) Math.round(skillScore * sw + experienceScore * ew + educationScore * edw));
        double confidence = Math.min(1.0, 0.35 + coverage * 0.45 + (required.isEmpty() ? 0 : 0.1)
                + (resume.getExperience() != null && !resume.getExperience().isEmpty() ? 0.1 : 0));

        List<ScoreResultDTO.EvidenceItem> evidence = new ArrayList<>();
        evidence.add(ScoreResultDTO.EvidenceItem.builder()
                .dimension("skill")
                .claim("技能覆盖率 " + matched.size() + "/" + Math.max(required.size(), 1)
                        + "（启发式词典 + JD 关键词）")
                .quote(matched.isEmpty() ? "无命中技能" : String.join(", ", matched))
                .build());
        evidence.add(ScoreResultDTO.EvidenceItem.builder()
                .dimension("experience")
                .claim("估算工作年限约 " + String.format(Locale.ROOT, "%.1f", years) + " 年")
                .quote(firstExperienceQuote(resume))
                .build());
        evidence.add(ScoreResultDTO.EvidenceItem.builder()
                .dimension("education")
                .claim("学历启发式得分 " + educationScore)
                .quote(firstEducationQuote(resume))
                .build());

        return new HeuristicBreakdown(
                overall, skillScore, experienceScore, educationScore,
                sw, ew, edw, confidence, years,
                matched, missing, evidence, required.size()
        );
    }

    public Set<String> extractRequiredSkills(String jd) {
        String lower = jd.toLowerCase(Locale.ROOT);
        Set<String> found = new LinkedHashSet<>();
        for (String tech : TECH_LEXICON) {
            if (containsSkill(lower, jd, tech)) {
                found.add(canonicalize(tech));
            }
        }
        // 额外捕获形如 Java17 / SpringBoot 的粘连写法
        Matcher m = Pattern.compile("(?i)\\b([A-Za-z][A-Za-z0-9.+#]{1,24})\\b").matcher(jd);
        while (m.find()) {
            String token = m.group(1).toLowerCase(Locale.ROOT);
            for (String tech : TECH_LEXICON) {
                String t = tech.replace(" ", "");
                if (token.contains(t) || t.contains(token)) {
                    if (token.length() >= 2) {
                        found.add(canonicalize(tech));
                    }
                }
            }
        }
        return found;
    }

    private Set<String> extractPossessedSkills(ResumeStructDTO resume) {
        Set<String> set = new LinkedHashSet<>();
        if (resume.getSkills() != null) {
            resume.getSkills().forEach(s -> set.add(canonicalize(s)));
        }
        String blob = buildResumeBlob(resume).toLowerCase(Locale.ROOT);
        for (String tech : TECH_LEXICON) {
            if (containsSkill(blob, buildResumeBlob(resume), tech)) {
                set.add(canonicalize(tech));
            }
        }
        return set;
    }

    private static String buildResumeBlob(ResumeStructDTO resume) {
        StringBuilder sb = new StringBuilder();
        if (resume.getSummary() != null) sb.append(resume.getSummary()).append(' ');
        if (resume.getSkills() != null) sb.append(String.join(" ", resume.getSkills())).append(' ');
        if (resume.getExperience() != null) {
            for (var e : resume.getExperience()) {
                if (e.getTitle() != null) sb.append(e.getTitle()).append(' ');
                if (e.getDescription() != null) sb.append(e.getDescription()).append(' ');
            }
        }
        if (resume.getProjects() != null) {
            for (var p : resume.getProjects()) {
                if (p.getDescription() != null) sb.append(p.getDescription()).append(' ');
                if (p.getTechStack() != null) sb.append(String.join(" ", p.getTechStack())).append(' ');
            }
        }
        return sb.toString();
    }

    private static boolean containsSkill(String lowerHaystack, String original, String skill) {
        String s = skill.toLowerCase(Locale.ROOT);
        if (s.length() <= 2) {
            return Pattern.compile("(?i)(?<!\\w)" + Pattern.quote(s) + "(?!\\w)").matcher(original).find();
        }
        return lowerHaystack.contains(s) || lowerHaystack.contains(s.replace(" ", ""));
    }

    private static boolean skillEquals(String a, String b) {
        return canonicalize(a).equals(canonicalize(b));
    }

    private static String canonicalize(String s) {
        if (s == null) return "";
        String x = s.trim().toLowerCase(Locale.ROOT)
                .replace("springboot", "spring boot")
                .replace("springcloud", "spring cloud")
                .replace("postgresql", "postgresql")
                .replaceAll("\\s+", " ");
        if (x.equals("k8s")) return "kubernetes";
        if (x.equals("golang")) return "go";
        if (x.equals("js")) return "javascript";
        if (x.equals("ts")) return "typescript";
        return x;
    }

    private double resolveYears(ResumeStructDTO resume) {
        if (resume.getYearsOfExperience() != null && resume.getYearsOfExperience() > 0) {
            return resume.getYearsOfExperience();
        }
        if (resume.getExperience() == null || resume.getExperience().isEmpty()) {
            return 0;
        }
        long months = 0;
        for (var e : resume.getExperience()) {
            months += estimateMonths(e.getStartTime(), e.getEndTime());
        }
        if (months > 0) {
            return months / 12.0;
        }
        String blob = buildResumeBlob(resume);
        Matcher m = YEAR_HINT.matcher(blob);
        double best = 0;
        while (m.find()) {
            best = Math.max(best, Double.parseDouble(m.group(1)));
        }
        return best;
    }

    private long estimateMonths(String start, String end) {
        YearMonth s = parseYearMonth(start);
        YearMonth e = parseYearMonth(end);
        if (s == null) return 0;
        if (e == null) e = YearMonth.from(LocalDate.now());
        if (e.isBefore(s)) return 0;
        return ChronoUnit.MONTHS.between(s, e) + 1;
    }

    private YearMonth parseYearMonth(String raw) {
        if (raw == null || raw.isBlank()) return null;
        String t = raw.trim();
        if (t.contains("今") || t.equalsIgnoreCase("present") || t.equalsIgnoreCase("now")) {
            return YearMonth.from(LocalDate.now());
        }
        t = t.replace("年", "-").replace("月", "").replace("/", "-").replace(".", "-");
        Matcher m = Pattern.compile("(20\\d{2}|19\\d{2})(?:\\D(\\d{1,2}))?").matcher(t);
        if (m.find()) {
            int y = Integer.parseInt(m.group(1));
            int mon = m.group(2) == null ? 1 : Integer.parseInt(m.group(2));
            mon = Math.max(1, Math.min(12, mon));
            return YearMonth.of(y, mon);
        }
        try {
            return YearMonth.parse(t, DateTimeFormatter.ofPattern("yyyy-M"));
        } catch (Exception ignored) {
            return null;
        }
    }

    private int scoreYears(double years, String jd) {
        int required = 0;
        Matcher m = Pattern.compile("(\\d+)\\s*年以上").matcher(jd);
        if (m.find()) {
            required = Integer.parseInt(m.group(1));
        } else if (jd.contains("资深") || jd.contains("专家")) {
            required = 5;
        } else if (jd.contains("初中级") || jd.contains("应届")) {
            required = 0;
        } else {
            required = 2;
        }
        if (required <= 0) {
            return clamp((int) Math.round(Math.min(years, 5) / 5.0 * 100));
        }
        double ratio = years / required;
        if (ratio >= 1.2) return 95;
        if (ratio >= 1.0) return 88;
        if (ratio >= 0.8) return 75;
        if (ratio >= 0.5) return 60;
        return 40;
    }

    private int scoreEducation(ResumeStructDTO resume, String jd) {
        String deg = "";
        if (resume.getEducation() != null) {
            deg = resume.getEducation().stream()
                    .map(ResumeStructDTO.EducationItem::getDegree)
                    .filter(d -> d != null && !d.isBlank())
                    .max(Comparator.comparingInt(HeuristicScoreService::degreeRank))
                    .orElse("");
        }
        int rank = degreeRank(deg);
        boolean needMaster = jd.contains("硕士") || jd.toLowerCase(Locale.ROOT).contains("master");
        boolean needBachelor = jd.contains("本科") || jd.contains("学士") || jd.toLowerCase(Locale.ROOT).contains("bachelor");
        if (needMaster) {
            return rank >= 3 ? 90 : rank >= 2 ? 70 : 45;
        }
        if (needBachelor) {
            return rank >= 2 ? 88 : rank >= 1 ? 65 : 50;
        }
        return rank >= 2 ? 85 : rank >= 1 ? 70 : 60;
    }

    private static int degreeRank(String degree) {
        if (degree == null) return 0;
        String d = degree.toLowerCase(Locale.ROOT);
        if (d.contains("博") || d.contains("phd")) return 4;
        if (d.contains("硕") || d.contains("master")) return 3;
        if (d.contains("本") || d.contains("学士") || d.contains("bachelor")) return 2;
        if (d.contains("专") || d.contains("大专")) return 1;
        return 0;
    }

    private static String firstExperienceQuote(ResumeStructDTO resume) {
        if (resume.getExperience() == null || resume.getExperience().isEmpty()) {
            return "无工作经历字段";
        }
        var e = resume.getExperience().get(0);
        return Arrays.asList(e.getCompany(), e.getTitle(), e.getStartTime(), e.getEndTime()).stream()
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" · "));
    }

    private static String firstEducationQuote(ResumeStructDTO resume) {
        if (resume.getEducation() == null || resume.getEducation().isEmpty()) {
            return "无教育经历字段";
        }
        var e = resume.getEducation().get(0);
        return Arrays.asList(e.getSchool(), e.getMajor(), e.getDegree()).stream()
                .filter(s -> s != null && !s.isBlank())
                .collect(Collectors.joining(" · "));
    }

    private static int clamp(int v) {
        return Math.max(0, Math.min(100, v));
    }

    public record HeuristicBreakdown(
            int overallScore,
            int skillScore,
            int experienceScore,
            int educationScore,
            double skillWeight,
            double experienceWeight,
            double educationWeight,
            double confidence,
            double yearsOfExperience,
            List<String> matchedSkills,
            List<String> missingSkills,
            List<ScoreResultDTO.EvidenceItem> evidence,
            int requiredSkillCount
    ) {
    }
}
