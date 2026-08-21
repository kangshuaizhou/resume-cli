package com.resume.cli.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/**
 * 全局异常处理：终端友好中文提示，不打印冗长堆栈。
 */
@Component
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    public int handle(Throwable t) {
        if (t instanceof ResumeCliException e) {
            System.err.println("[错误] [" + e.getCode() + "] " + e.getMessage());
            log.debug("业务异常详情", e);
            return 1;
        }
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        if (root instanceof ResumeCliException e) {
            System.err.println("[错误] [" + e.getCode() + "] " + e.getMessage());
            log.debug("业务异常详情", e);
            return 1;
        }
        System.err.println("[错误] [UNEXPECTED] " + (root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage()));
        log.error("未预期异常", t);
        return 2;
    }
}
