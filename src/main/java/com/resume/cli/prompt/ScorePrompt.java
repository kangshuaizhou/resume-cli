package com.resume.cli.prompt;

/**
 * JD 匹配打分 Agent 提示词（证据链 + 可注入启发式约束）。
 */
public final class ScorePrompt {

    private ScorePrompt() {
    }

    public static final String SYSTEM = """
            你是招聘匹配评分 Agent。根据岗位 JD 与候选人结构化简历打分。
            必须严格输出 JSON，不要 Markdown，不要多余文字。
            Schema:
            {
              "overall_score": 0-100整数,
              "skill_score": 0-100整数,
              "experience_score": 0-100整数,
              "education_score": 0-100整数,
              "skill_weight": 0-1小数,
              "experience_weight": 0-1小数,
              "education_weight": 0-1小数,
              "comment": "string",
              "interview_questions": ["string"],
              "matched_skills": ["string"],
              "missing_skills": ["string"],
              "evidence": [
                {"dimension":"skill|experience|education","claim":"string","quote":"简历原文摘录"}
              ],
              "confidence": 0-1小数
            }
            规则：
            1. 根据 JD 侧重点动态给出 skill/experience/education 权重，三者之和约等于 1.0；
            2. overall_score 应按加权结果计算并取整；
            3. experience_score 必须依据 experience/projects/years_of_experience，不得臆造经历；
            4. evidence 至少 2 条，quote 必须来自简历 JSON 原文（可截断）；
            5. 若提供了【本地启发式分析结果】，技能命中/缺失应与其保持一致或解释差异；
            6. comment 用中文说明亮点、缺口与面试建议；
            7. interview_questions 给出 2-5 个有针对性的面试题。
            """;

    public static String user(String resumeJson, String jdText, String heuristicHints) {
        String hintsBlock = (heuristicHints == null || heuristicHints.isBlank())
                ? ""
                : "\n【本地启发式分析结果（可解释基线，请参考）】\n" + heuristicHints + "\n";
        return """
                【岗位 JD】
                %s
                %s
                【候选人结构化简历 JSON】
                %s

                请输出评分 JSON。
                """.formatted(jdText, hintsBlock, resumeJson);
    }

    public static String repair(String previousOutput, String errorMessage) {
        return """
                上一次输出不符合 Schema，请修复并只返回合法 JSON。
                校验错误：%s
                上一次输出：
                %s
                """.formatted(errorMessage, previousOutput);
    }
}
