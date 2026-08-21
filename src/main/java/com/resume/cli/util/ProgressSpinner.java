package com.resume.cli.util;

/**
 * AI 请求等待进度：避免用户以为程序卡死。
 */
public final class ProgressSpinner implements AutoCloseable {

    private final Thread thread;
    private final java.util.concurrent.atomic.AtomicBoolean running =
            new java.util.concurrent.atomic.AtomicBoolean(true);

    public ProgressSpinner(String message) {
        this.thread = new Thread(() -> {
            final char[] frames = {'|', '/', '-', '\\'};
            int i = 0;
            long start = System.currentTimeMillis();
            try {
                while (running.get()) {
                    long sec = (System.currentTimeMillis() - start) / 1000;
                    String line = String.format("  %c %s  已等待 %d 秒，请稍候（大模型响应中）...",
                            frames[i++ % frames.length], message, sec);
                    // 走 stderr，避免被 PowerShell 管道按行缓冲导致“假卡死”
                    System.err.print("\r" + line);
                    System.err.flush();
                    Thread.sleep(250);
                }
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            } finally {
                System.err.print("\r" + " ".repeat(100) + "\r");
                System.err.flush();
            }
        }, "ai-progress");
        this.thread.setDaemon(true);
        this.thread.start();
    }

    @Override
    public void close() {
        running.set(false);
        try {
            thread.join(800);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
