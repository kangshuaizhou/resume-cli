package com.resume.cli.exception;

/**
 * CLI 业务异常基类，统一携带错误码。
 */
public class ResumeCliException extends RuntimeException {

    private final String code;

    public ResumeCliException(String code, String message) {
        super(message);
        this.code = code;
    }

    public String getCode() {
        return code;
    }
}
