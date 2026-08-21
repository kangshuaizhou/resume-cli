package com.resume.cli.exception;

/**
 * 文件不存在异常。
 */
public class FileNotExistException extends ResumeCliException {

    public FileNotExistException(String path) {
        super("FILE_NOT_EXIST", "文件不存在: " + path);
    }
}
