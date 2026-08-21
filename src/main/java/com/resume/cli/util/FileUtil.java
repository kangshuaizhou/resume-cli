package com.resume.cli.util;

import com.resume.cli.exception.FileNotExistException;
import com.resume.cli.exception.InvalidPdfException;
import com.resume.cli.exception.ResumeCliException;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.stream.Stream;

/**
 * 文件读写与路径校验工具。
 */
@Component
public class FileUtil {

    public Path requireExistingFile(String path) {
        if (path == null || path.isBlank()) {
            throw new FileNotExistException("(空路径)");
        }
        Path p = Path.of(path).toAbsolutePath().normalize();
        if (!Files.exists(p) || !Files.isRegularFile(p)) {
            throw new FileNotExistException(p.toString());
        }
        return p;
    }

    public Path requirePdf(String path) {
        Path p = requireExistingFile(path);
        String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
        if (!name.endsWith(".pdf")) {
            throw InvalidPdfException.notPdf(p.toString());
        }
        if (!looksLikePdf(p)) {
            throw InvalidPdfException.unreadable(p.toString(), "文件头不是 %PDF");
        }
        return p;
    }

    /** 校验 PDF 魔数，避免仅改扩展名绕过。 */
    public boolean looksLikePdf(Path path) {
        try (var in = Files.newInputStream(path)) {
            byte[] header = in.readNBytes(8);
            if (header.length < 5) {
                return false;
            }
            String magic = new String(header, 0, Math.min(8, header.length), StandardCharsets.US_ASCII);
            return magic.startsWith("%PDF");
        } catch (IOException e) {
            return false;
        }
    }

    public String readText(String path) {
        Path p = requireExistingFile(path);
        try {
            String content = Files.readString(p, StandardCharsets.UTF_8);
            if (content == null || content.isBlank()) {
                throw new ResumeCliException("FILE_EMPTY", "文件内容为空: " + p);
            }
            return content;
        } catch (FileNotExistException e) {
            throw e;
        } catch (IOException e) {
            throw new FileNotExistException(p + "（读取失败: " + e.getMessage() + "）");
        }
    }

    public void writeText(String path, String content) {
        try {
            Path p = Path.of(path).toAbsolutePath().normalize();
            if (p.getParent() != null) {
                Files.createDirectories(p.getParent());
            }
            Files.writeString(p, content, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new IllegalStateException("写入文件失败: " + path + " - " + e.getMessage(), e);
        }
    }

    /**
     * 若传入目录，则批量收集其下所有 PDF；若为单文件则返回单元素列表。
     */
    public List<Path> resolvePdfTargets(String path) {
        Path p = Path.of(path).toAbsolutePath().normalize();
        if (!Files.exists(p)) {
            throw new FileNotExistException(p.toString());
        }
        List<Path> result = new ArrayList<>();
        if (Files.isDirectory(p)) {
            try (Stream<Path> stream = Files.list(p)) {
                stream.filter(f -> Files.isRegularFile(f)
                                && f.getFileName().toString().toLowerCase(Locale.ROOT).endsWith(".pdf"))
                        .sorted()
                        .forEach(result::add);
            } catch (IOException e) {
                throw new IllegalStateException("扫描目录失败: " + p, e);
            }
            if (result.isEmpty()) {
                throw new FileNotExistException(p + "（目录下无 PDF 文件）");
            }
            return result;
        }
        return List.of(requirePdf(path));
    }
}
