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

    /**
     * 终端评分看板（彩色）：演示时一眼看到综合分、维度条、命中/缺口与评语。
     */
    public static void printTerminalScore(ResumeStructDTO resume, ScoreResultDTO score) {
        if (score == null) {
            return;
        }
        enableAnsiIfPossible();
        String name = resume != null ? nullTo(resume.getName(), "候选人") : "候选人";
        int overall = score.getOverallScore() == null ? 0 : score.getOverallScore();
        int skill = score.getSkillScore() == null ? 0 : score.getSkillScore();
        int exp = score.getExperienceScore() == null ? 0 : score.getExperienceScore();
        int edu = score.getEducationScore() == null ? 0 : score.getEducationScore();

        System.out.println();
        line(CYAN, "+====================================================================+");
        System.out.println(CYAN + "|  " + RESET + BOLD + padRight(truncate(name, 18), 18) + RESET
                + CYAN + "                 综合分  " + RESET
                + scoreColor(overall) + BOLD + String.format("%3d", overall) + RESET
                + CYAN + " / 100          |" + RESET);
        line(CYAN, "+====================================================================+");
        printDim("技能", skill);
        printDim("经验", exp);
        printDim("学历", edu);
        line(CYAN, "+--------------------------------------------------------------------+");
        if (score.getConfidence() != null) {
            String conf = String.format("%.0f%%", score.getConfidence() * 100);
            String mode = score.getScoringMode() == null ? "-" : score.getScoringMode();
            System.out.println(CYAN + "|  " + RESET + "置信度 " + GREEN + padRight(conf, 8) + RESET
                    + "  模式 " + YELLOW + padRight(mode, 12) + RESET
                    + CYAN + "                                 |" + RESET);
            line(CYAN, "+--------------------------------------------------------------------+");
        }
        System.out.println(CYAN + "|  " + RESET + GREEN + BOLD + "[命中] " + RESET + GREEN
                + padRight(joinLimit(score.getMatchedSkills(), 54), 58) + RESET + CYAN + " |" + RESET);
        System.out.println(CYAN + "|  " + RESET + YELLOW + BOLD + "[待补] " + RESET + YELLOW
                + padRight(joinLimit(score.getMissingSkills(), 54), 58) + RESET + CYAN + " |" + RESET);
        line(CYAN, "+--------------------------------------------------------------------+");
        if (score.getComment() != null && !score.getComment().isBlank()) {
            System.out.println(CYAN + "|  " + RESET + MAGENTA + BOLD + "评语" + RESET
                    + CYAN + "                                                              |" + RESET);
            for (String w : wrap(score.getComment(), 64)) {
                System.out.println(CYAN + "|  " + RESET + padRight(w, 66) + CYAN + " |" + RESET);
            }
        }
        if (score.getInterviewQuestions() != null && !score.getInterviewQuestions().isEmpty()) {
            line(CYAN, "+--------------------------------------------------------------------+");
            System.out.println(CYAN + "|  " + RESET + MAGENTA + BOLD + "面试题（节选）" + RESET
                    + CYAN + "                                                    |" + RESET);
            int n = Math.min(3, score.getInterviewQuestions().size());
            for (int i = 0; i < n; i++) {
                String q = (i + 1) + ". " + score.getInterviewQuestions().get(i);
                for (String w : wrap(q, 64)) {
                    System.out.println(CYAN + "|  " + RESET + padRight(w, 66) + CYAN + " |" + RESET);
                }
            }
        }
        line(CYAN, "+====================================================================+");
        System.out.println();
    }

    private static void printDim(String label, int score) {
        System.out.println(CYAN + "|  " + RESET + label + "  "
                + scoreColor(score) + String.format("%3d", score) + RESET
                + "  " + colorBar(score, 40) + CYAN + "  |" + RESET);
    }

    private static void line(String color, String text) {
        System.out.println(color + text + RESET);
    }

    private static String scoreColor(int score) {
        if (score >= 80) {
            return BRIGHT_GREEN;
        }
        if (score >= 60) {
            return YELLOW;
        }
        return RED;
    }

    private static String colorBar(int score, int width) {
        int filled = Math.max(0, Math.min(width, (int) Math.round(score / 100.0 * width)));
        return scoreColor(score) + "[" + "#".repeat(filled) + DIM + "-".repeat(width - filled)
                + scoreColor(score) + "]" + RESET;
    }

    // ANSI（Windows Terminal / 新版控制台可用）
    private static final String RESET = "\u001B[0m";
    private static final String BOLD = "\u001B[1m";
    private static final String DIM = "\u001B[2m";
    private static final String CYAN = "\u001B[36m";
    private static final String GREEN = "\u001B[32m";
    private static final String BRIGHT_GREEN = "\u001B[92m";
    private static final String YELLOW = "\u001B[33m";
    private static final String MAGENTA = "\u001B[35m";
    private static final String RED = "\u001B[31m";
    private static boolean ansiReady;

    private static void enableAnsiIfPossible() {
        if (ansiReady) {
            return;
        }
        ansiReady = true;
        try {
            org.fusesource.jansi.AnsiConsole.systemInstall();
        } catch (Throwable ignored) {
            // 部分环境已支持原生 ANSI
        }
    }

    public static void printTerminalRank(RankResultDTO rank) {
        enableAnsiIfPossible();
        System.out.println();
        System.out.println(CYAN + BOLD + "批量排名 / Rankings（" + rank.getCandidateCount() + " 人）" + RESET
                + " vs " + rank.getJdPath());
        System.out.println(CYAN + "--------------------------------------------------------------------------" + RESET);
        System.out.printf("%-4s %-10s %6s %6s %6s %6s  %s%n", "#", "姓名", "总分", "技能", "经验", "学历", "文件");
        System.out.println(CYAN + "--------------------------------------------------------------------------" + RESET);
        for (var item : rank.getRankings()) {
            var s = item.getScore();
            int o = s.getOverallScore() == null ? 0 : s.getOverallScore();
            System.out.printf("%-4d %-10s %s%6d%s %6d %6d %6d  %s%n",
                    item.getRank(),
                    truncate(item.getName(), 10),
                    scoreColor(o), o, RESET,
                    s.getSkillScore(),
                    s.getExperienceScore(),
                    s.getEducationScore(),
                    item.getPdfPath());
        }
        System.out.println(CYAN + "--------------------------------------------------------------------------" + RESET);
    }

    private static String bar(int score, int width) {
        int filled = Math.max(0, Math.min(width, (int) Math.round(score / 100.0 * width)));
        return "[" + "#".repeat(filled) + "-".repeat(width - filled) + "]";
    }

    private static String joinLimit(java.util.List<String> list, int maxLen) {
        String s = join(list);
        return truncate(s, maxLen);
    }

    private static String padRight(String s, int n) {
        if (s == null) {
            s = "";
        }
        if (s.length() >= n) {
            return s.substring(0, n);
        }
        return s + " ".repeat(n - s.length());
    }

    private static java.util.List<String> wrap(String text, int width) {
        java.util.List<String> lines = new java.util.ArrayList<>();
        if (text == null || text.isBlank()) {
            return lines;
        }
        String t = text.trim();
        while (t.length() > width) {
            lines.add(t.substring(0, width));
            t = t.substring(width);
        }
        if (!t.isEmpty()) {
            lines.add(t);
        }
        return lines;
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
