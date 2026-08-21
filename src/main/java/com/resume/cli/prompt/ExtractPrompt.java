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
              "skills": ["string"]
            }
            规则：
            1. 缺失字段用空字符串或空数组；
            2. skills 去重并尽量标准化；
            3. experience 按时间倒序，尽量保留与岗位相关的项目描述；
            4. 只输出合法 JSON。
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
