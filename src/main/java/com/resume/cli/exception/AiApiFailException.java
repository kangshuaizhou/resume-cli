package com.resume.cli.exception;

/**
 * AI API 调用失败 / 返回格式异常。
 */
public class AiApiFailException extends ResumeCliException {

    public AiApiFailException(String message) {
        super("AI_API_FAIL", message);
    }

    public static AiApiFailException network(String model, String detail) {
        return new AiApiFailException("AI 网络异常 [" + model + "]: " + detail);
    }

    public static AiApiFailException format(String detail) {
        return new AiApiFailException("AI 返回格式异常: " + detail);
    }

    public static AiApiFailException allFailed(String detail) {
        return new AiApiFailException("所有备用模型均调用失败: " + detail);
    }
}
