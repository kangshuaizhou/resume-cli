package com.resume.cli.util;

import com.resume.cli.dto.CompareResultDTO;
import com.resume.cli.dto.RankResultDTO;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.service.HtmlReportService;

/**
 * 统一 JSON / HTML 输出。
 */
public final class OutputSupport {

    private OutputSupport() {
    }

    public static String resolveFormat(String formatOpt, String outputPath) {
        if (formatOpt != null && !formatOpt.isBlank()) {
            return formatOpt.trim().toLowerCase();
        }
        if (outputPath != null) {
            String p = outputPath.toLowerCase();
            if (p.endsWith(".html") || p.endsWith(".htm")) {
                return "html";
            }
            if (p.endsWith(".md") || p.endsWith(".markdown")) {
                return "md";
            }
        }
        return "json";
    }

    public static String renderScore(String format,
                                     JsonSchemaUtil json,
                                     HtmlReportService html,
                                     String pdfPath,
                                     String jdPath,
                                     ResumeStructDTO resume,
                                     ScoreResultDTO score) {
        return switch (format) {
            case "html" -> html.renderScore(pdfPath, jdPath, resume, score);
            case "md" -> toMarkdownScore(resume, score);
            default -> json.toPrettyJson(score);
        };
    }

    public static String renderRank(String format,
                                    JsonSchemaUtil json,
                                    HtmlReportService html,
                                    RankResultDTO rank) {
        return switch (format) {
            case "html" -> html.renderRank(rank);
            case "md" -> toMarkdownRank(rank);
            default -> json.toPrettyJson(rank);
        };
    }

    public static String renderCompare(String format,
                                       JsonSchemaUtil json,
                                       HtmlReportService html,
                                       CompareResultDTO compare) {
        return switch (format) {
            case "html" -> html.renderCompare(compare);
            case "md" -> toMarkdownCompare(compare);
            default -> json.toPrettyJson(compare);
        };
    }

    public static String toMarkdownCompare(CompareResultDTO compare) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 多 JD 雷达对比\n\n");
        sb.append("- 候选人: ").append(compare.getCandidateName()).append('\n');
        sb.append("- 推荐岗位: **").append(compare.getRecommendedJd())
                .append("**（").append(compare.getRecommendedScore()).append("）\n\n");
        sb.append("| JD | 总分 | 技能 | 经验 | 学历 | 置信度 |\n|---|---|---|---|---|---|\n");
        for (var item : compare.getItems()) {
            var s = item.getScore();
            sb.append("| ").append(item.getJdTitle())
                    .append(" | ").append(s.getOverallScore())
                    .append(" | ").append(s.getSkillScore())
                    .append(" | ").append(s.getExperienceScore())
                    .append(" | ").append(s.getEducationScore())
                    .append(" | ").append(s.getConfidence())
                    .append(" |\n");
        }
        return sb.toString();
    }

    public static String toMarkdownScore(ResumeStructDTO resume, ScoreResultDTO score) {
        StringBuilder sb = new StringBuilder();
        sb.append("# ").append(nullTo(resume.getName(), "候选人")).append(" · JD 匹配报告\n\n");
        sb.append("- 总分: **").append(score.getOverallScore()).append("**\n");
        sb.append("- 技能/经验/学历: ")
                .append(score.getSkillScore()).append(" / ")
                .append(score.getExperienceScore()).append(" / ")
                .append(score.getEducationScore()).append('\n');
        sb.append("- 模式: ").append(score.getScoringMode())
                .append(" | 置信度: ").append(score.getConfidence()).append("\n\n");
        sb.append("## 结论\n").append(score.getComment()).append("\n\n");
        sb.append("## 命中技能\n").append(join(score.getMatchedSkills())).append("\n\n");
        sb.append("## 缺失技能\n").append(join(score.getMissingSkills())).append("\n\n");
        sb.append("## 证据\n");
        if (score.getEvidence() != null) {
            for (var e : score.getEvidence()) {
                sb.append("- **").append(e.getDimension()).append("**: ")
                        .append(e.getClaim()).append(" — `").append(e.getQuote()).append("`\n");
            }
        }
        sb.append("\n## 面试题\n");
        if (score.getInterviewQuestions() != null) {
            for (String q : score.getInterviewQuestions()) {
                sb.append("1. ").append(q).append('\n');
            }
        }
        return sb.toString();
    }

    public static String toMarkdownRank(RankResultDTO rank) {
        StringBuilder sb = new StringBuilder();
        sb.append("# 简历批量排名\n\n");
        sb.append("JD: ").append(rank.getJdPath())
                .append(" | 候选人: ").append(rank.getCandidateCount()).append("\n\n");
        sb.append("| # | 姓名 | 总分 | 技能 | 经验 | 学历 | 文件 |\n");
        sb.append("|---|---|---|---|---|---|---|\n");
        for (var item : rank.getRankings()) {
            var s = item.getScore();
            sb.append("| ").append(item.getRank())
                    .append(" | ").append(item.getName())
                    .append(" | ").append(s.getOverallScore())
                    .append(" | ").append(s.getSkillScore())
                    .append(" | ").append(s.getExperienceScore())
                    .append(" | ").append(s.getEducationScore())
                    .append(" | ").append(item.getPdfPath())
                    .append(" |\n");
        }
        return sb.toString();
    }

    public static void printTerminalRank(RankResultDTO rank) {
        System.out.println();
        System.out.printf("批量排名 / Rankings（%d 人） vs %s%n", rank.getCandidateCount(), rank.getJdPath());
        System.out.println("--------------------------------------------------------------------------");
        System.out.printf("%-4s %-10s %6s %6s %6s %6s  %s%n", "#", "姓名", "总分", "技能", "经验", "学历", "文件");
        System.out.println("--------------------------------------------------------------------------");
        for (var item : rank.getRankings()) {
            var s = item.getScore();
            System.out.printf("%-4d %-10s %6d %6d %6d %6d  %s%n",
                    item.getRank(),
                    truncate(item.getName(), 10),
                    s.getOverallScore(),
                    s.getSkillScore(),
                    s.getExperienceScore(),
                    s.getEducationScore(),
                    item.getPdfPath());
        }
        System.out.println("--------------------------------------------------------------------------");
    }

    private static String join(java.util.List<String> list) {
        if (list == null || list.isEmpty()) return "（无）";
        return String.join(", ", list);
    }

    private static String nullTo(String v, String d) {
        return v == null || v.isBlank() ? d : v;
    }

    private static String truncate(String s, int n) {
        if (s == null) return "";
        return s.length() <= n ? s : s.substring(0, n - 1) + "…";
    }
}
