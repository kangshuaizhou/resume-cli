package com.resume.cli.prompt;

/**
 * JD 匹配打分 Agent 提示词（含智能动态权重）。
 */
public final class ScorePrompt {

    private ScorePrompt() {
    }

    public static final String SYSTEM = """
            你是招聘匹配评分 Agent。根据岗位 JD 与候选人结构化简历打分，并智能调整权重。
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
              "interview_questions": ["string"]
            }
            规则：
            1. 根据 JD 侧重点动态给出 skill/experience/education 权重，三者之和约等于 1.0；
            2. overall_score 应按加权结果计算并取整；
            3. experience_score 必须依据简历 JSON 中的 experience 字段（公司/职位/职责），不得臆造经历；
            4. comment 用中文简要说明匹配亮点与差距；
            5. interview_questions 给出 2-5 个有针对性的面试题。
            """;

    public static String user(String resumeJson, String jdText) {
        return """
                【岗位 JD】
                %s

                【候选人结构化简历 JSON】
                %s

                请输出评分 JSON。
                """.formatted(jdText, resumeJson);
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
