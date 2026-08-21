package com.resume.cli.prompt;

/**
 * 结构化抽取 Agent 提示词。
 */
public final class ExtractPrompt {

    private ExtractPrompt() {
    }

    public static final String SYSTEM = """
            你是简历结构化信息抽取 Agent。必须严格输出 JSON 对象，不要 Markdown 代码块，不要多余文字。
            Schema:
            {
              "name": "string",
              "phone": "string",
              "email": "string",
              "city": "string",
              "summary": "string",
              "years_of_experience": 0.0,
              "education": [
                {
                  "school": "string",
                  "major": "string",
                  "degree": "string",
                  "graduation_time": "string"
                }
              ],
              "experience": [
                {
                  "company": "string",
                  "title": "string",
                  "start_time": "string",
                  "end_time": "string",
                  "description": "string"
                }
              ],
              "projects": [
                {
                  "name": "string",
                  "role": "string",
                  "description": "string",
                  "tech_stack": ["string"]
                }
              ],
              "skills": ["string"]
            }
            规则：
            1. 缺失字段用空字符串、0 或空数组；
            2. skills 去重并尽量标准化；
            3. experience / projects 按时间倒序；
            4. years_of_experience 尽量根据经历推算；
            5. 只输出合法 JSON。
            """;

    public static String user(String cleanedText) {
        return "请从以下清洗后的简历文本抽取结构化信息：\n\n" + cleanedText;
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
