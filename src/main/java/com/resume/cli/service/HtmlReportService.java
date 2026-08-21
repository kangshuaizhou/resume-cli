package com.resume.cli.service;

import com.resume.cli.dto.CompareResultDTO;
import com.resume.cli.dto.RankResultDTO;
import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;

/**
 * 生成自包含 HTML 报告（score / rank / compare），便于演示与转发。
 */
@Service
public class HtmlReportService {

    private final RadarChartService radarChartService;

    public HtmlReportService(RadarChartService radarChartService) {
        this.radarChartService = radarChartService;
    }

    public String renderScore(String pdfPath, String jdPath, ResumeStructDTO resume, ScoreResultDTO score) {
        String title = escape(resume.getName() == null ? "候选人" : resume.getName()) + " · JD 匹配报告";
        StringBuilder body = new StringBuilder();
        body.append(kpiRow(score));
        body.append("<section><h2>结论</h2><p>").append(escape(score.getComment())).append("</p></section>");
        body.append(skillsSection(score));
        body.append(evidenceSection(score));
        body.append(questionsSection(score));
        body.append("<section><h2>元数据</h2><ul>");
        body.append("<li>简历: ").append(escape(pdfPath)).append("</li>");
        body.append("<li>JD: ").append(escape(jdPath)).append("</li>");
        body.append("<li>模式: ").append(escape(score.getScoringMode())).append("</li>");
        body.append("<li>Schema: ").append(escape(score.getSchemaVersion())).append("</li>");
        body.append("</ul></section>");
        return wrap(title, body.toString());
    }

    public String renderRank(RankResultDTO rank) {
        String title = "简历批量排名报告";
        StringBuilder body = new StringBuilder();
        body.append("<section><h2>概览</h2><p>共 ")
                .append(rank.getCandidateCount())
                .append(" 份简历，JD：")
                .append(escape(rank.getJdPath()))
                .append("</p></section>");
        body.append("<section><h2>排名表</h2><table><thead><tr>")
                .append("<th>#</th><th>姓名</th><th>总分</th><th>技能</th><th>经验</th><th>学历</th><th>置信度</th><th>命中/缺失</th><th>文件</th>")
                .append("</tr></thead><tbody>");
        int i = 1;
        for (RankResultDTO.RankItem item : rank.getRankings()) {
            ScoreResultDTO s = item.getScore();
            body.append("<tr>")
                    .append("<td>").append(i++).append("</td>")
                    .append("<td>").append(escape(item.getName())).append("</td>")
                    .append("<td><strong>").append(s.getOverallScore()).append("</strong></td>")
                    .append("<td>").append(s.getSkillScore()).append("</td>")
                    .append("<td>").append(s.getExperienceScore()).append("</td>")
                    .append("<td>").append(s.getEducationScore()).append("</td>")
                    .append("<td>").append(s.getConfidence() == null ? "-" : s.getConfidence()).append("</td>")
                    .append("<td>").append(nz(s.getMatchedSkills()).size()).append(" / ")
                    .append(nz(s.getMissingSkills()).size()).append("</td>")
                    .append("<td>").append(escape(item.getPdfPath())).append("</td>")
                    .append("</tr>");
        }
        body.append("</tbody></table></section>");
        return wrap(title, body.toString());
    }

    public String renderCompare(CompareResultDTO compare) {
        String title = escape(compare.getCandidateName() == null ? "候选人" : compare.getCandidateName())
                + " · 多 JD 雷达对比";
        StringBuilder body = new StringBuilder();
        body.append("<section><h2>推荐</h2><p>最匹配岗位：<strong>")
                .append(escape(compare.getRecommendedJd()))
                .append("</strong>（总分 ")
                .append(compare.getRecommendedScore())
                .append("）</p></section>");
        body.append("<section class=\"radar\">").append(radarChartService.renderSvg(compare)).append("</section>");
        body.append("<section><h2>分项对比</h2><table><thead><tr>")
                .append("<th>JD</th><th>总分</th><th>技能</th><th>经验</th><th>学历</th><th>置信度</th><th>缺失技能</th>")
                .append("</tr></thead><tbody>");
        for (CompareResultDTO.JdScoreItem item : nz(compare.getItems())) {
            ScoreResultDTO s = item.getScore();
            body.append("<tr>")
                    .append("<td>").append(escape(item.getJdTitle())).append("</td>")
                    .append("<td><strong>").append(s.getOverallScore()).append("</strong></td>")
                    .append("<td>").append(s.getSkillScore()).append("</td>")
                    .append("<td>").append(s.getExperienceScore()).append("</td>")
                    .append("<td>").append(s.getEducationScore()).append("</td>")
                    .append("<td>").append(s.getConfidence() == null ? "-" : s.getConfidence()).append("</td>")
                    .append("<td>").append(escape(String.join(", ", nz(s.getMissingSkills())))).append("</td>")
                    .append("</tr>");
        }
        body.append("</tbody></table></section>");
        body.append("<section><h2>元数据</h2><ul><li>简历: ")
                .append(escape(compare.getResumePath())).append("</li></ul></section>");
        return wrap(title, body.toString());
    }

    private String kpiRow(ScoreResultDTO score) {
        return """
                <section class="kpis">
                  <div class="kpi"><div class="n">%d</div><div class="l">总分</div></div>
                  <div class="kpi"><div class="n">%d</div><div class="l">技能</div></div>
                  <div class="kpi"><div class="n">%d</div><div class="l">经验</div></div>
                  <div class="kpi"><div class="n">%d</div><div class="l">学历</div></div>
                  <div class="kpi"><div class="n">%s</div><div class="l">置信度</div></div>
                </section>
                """.formatted(
                score.getOverallScore(),
                score.getSkillScore(),
                score.getExperienceScore(),
                score.getEducationScore(),
                score.getConfidence() == null ? "-" : String.format(Locale.ROOT, "%.2f", score.getConfidence())
        );
    }

    private String skillsSection(ScoreResultDTO score) {
        return "<section><h2>技能缺口</h2><p><strong>命中：</strong>"
                + escape(String.join(", ", nz(score.getMatchedSkills())))
                + "</p><p><strong>缺失：</strong>"
                + escape(String.join(", ", nz(score.getMissingSkills())))
                + "</p></section>";
    }

    private String evidenceSection(ScoreResultDTO score) {
        StringBuilder sb = new StringBuilder("<section><h2>证据链</h2><ul>");
        for (ScoreResultDTO.EvidenceItem e : nz(score.getEvidence())) {
            sb.append("<li><span class=\"tag\">").append(escape(e.getDimension())).append("</span> ")
                    .append(escape(e.getClaim()))
                    .append("<blockquote>").append(escape(e.getQuote())).append("</blockquote></li>");
        }
        sb.append("</ul></section>");
        return sb.toString();
    }

    private String questionsSection(ScoreResultDTO score) {
        String items = nz(score.getInterviewQuestions()).stream()
                .map(q -> "<li>" + escape(q) + "</li>")
                .collect(Collectors.joining());
        return "<section><h2>建议面试题</h2><ol>" + items + "</ol></section>";
    }

    private String wrap(String title, String body) {
        return """
                <!DOCTYPE html>
                <html lang="zh-CN">
                <head>
                  <meta charset="UTF-8"/>
                  <meta name="viewport" content="width=device-width, initial-scale=1"/>
                  <title>%s</title>
                  <style>
                    :root { --bg:#f6f1e8; --ink:#1c1917; --accent:#0f766e; --card:#fffdf8; --line:#e7e0d4; }
                    body { margin:0; font-family:"Segoe UI","PingFang SC","Microsoft YaHei",sans-serif;
                           background:radial-gradient(1200px 600px at 10%% -10%%,#d9f3ef,transparent),var(--bg); color:var(--ink); }
                    main { max-width:920px; margin:40px auto; padding:28px; background:var(--card);
                           border:1px solid var(--line); border-radius:18px; box-shadow:0 12px 40px rgba(28,25,23,.06); }
                    h1 { margin:0 0 8px; font-size:28px; letter-spacing:.02em; }
                    h2 { margin:28px 0 12px; font-size:18px; color:var(--accent); }
                    .sub { color:#78716c; margin-bottom:24px; }
                    .kpis { display:grid; grid-template-columns:repeat(5,1fr); gap:12px; }
                    .kpi { background:#f0fdfa; border:1px solid #99f6e4; border-radius:14px; padding:14px; text-align:center; }
                    .kpi .n { font-size:28px; font-weight:700; }
                    .kpi .l { font-size:12px; color:#57534e; margin-top:4px; }
                    table { width:100%%; border-collapse:collapse; }
                    th,td { border-bottom:1px solid var(--line); padding:10px 8px; text-align:left; font-size:14px; }
                    th { color:#57534e; font-weight:600; }
                    blockquote { margin:6px 0 0; padding:8px 12px; background:#fafaf9; border-left:3px solid var(--accent); color:#44403c; }
                    .tag { display:inline-block; background:#ccfbf1; color:#115e59; border-radius:999px; padding:2px 8px; font-size:12px; margin-right:6px; }
                    .radar { display:flex; justify-content:center; margin:12px 0 8px; }
                    @media (max-width:720px){ .kpis{grid-template-columns:repeat(2,1fr);} main{margin:16px; padding:18px;} }
                  </style>
                </head>
                <body><main>
                  <h1>%s</h1>
                  <p class="sub">resume-cli hybrid score report</p>
                  %s
                </main></body></html>
                """.formatted(title, title, body);
    }

    private static String escape(String s) {
        if (s == null) return "";
        return s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;");
    }

    private static <T> List<T> nz(List<T> list) {
        return list == null ? List.of() : list;
    }
}
