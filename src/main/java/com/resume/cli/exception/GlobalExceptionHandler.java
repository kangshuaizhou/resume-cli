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
            printError(e.getCode(), e.getMessage());
            log.debug("业务异常详情", e);
            return 1;
        }
        Throwable root = t;
        while (root.getCause() != null && root.getCause() != root) {
            root = root.getCause();
        }
        if (root instanceof ResumeCliException e) {
            printError(e.getCode(), e.getMessage());
            log.debug("业务异常详情", e);
            return 1;
        }
        printError("UNEXPECTED", root.getMessage() == null ? root.getClass().getSimpleName() : root.getMessage());
        log.error("未预期异常", t);
        return 2;
    }

    /** 终端红色错误框，演示时一眼可见 */
    private void printError(String code, String message) {
        try {
            org.fusesource.jansi.AnsiConsole.systemInstall();
        } catch (Throwable ignored) {
        }
        String red = "\u001B[31m";
        String bold = "\u001B[1m";
        String reset = "\u001B[0m";
        System.err.println();
        System.err.println(red + bold + "+--------------------------------------------------------------------+" + reset);
        System.err.println(red + bold + "|  [错误] [" + code + "]" + reset);
        System.err.println(red + "|  " + message + reset);
        System.err.println(red + bold + "+--------------------------------------------------------------------+" + reset);
        System.err.println();
    }
}
