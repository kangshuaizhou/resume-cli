package com.resume.cli.service;

import com.resume.cli.util.FileUtil;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

class FileUtilTest {

    private final FileUtil fileUtil = new FileUtil();

    @TempDir
    Path tempDir;

    @Test
    void requirePdf_rejectsNonPdf() throws Exception {
        Path txt = tempDir.resolve("a.txt");
        Files.writeString(txt, "hello");
        var ex = assertThrows(com.resume.cli.exception.InvalidPdfException.class,
                () -> fileUtil.requirePdf(txt.toString()));
        assertTrue(ex.getMessage().contains("不是 PDF"));
    }

    @Test
    void resolvePdfTargets_batchFolder() throws Exception {
        Files.writeString(tempDir.resolve("a.pdf"), "%PDF-1.4 fake");
        Files.writeString(tempDir.resolve("b.pdf"), "%PDF-1.4 fake");
        Files.writeString(tempDir.resolve("c.txt"), "x");
        var list = fileUtil.resolvePdfTargets(tempDir.toString());
        assertEquals(2, list.size());
    }

    @Test
    void requirePdf_rejectsWrongMagic() throws Exception {
        Path fake = tempDir.resolve("fake.pdf");
        Files.writeString(fake, "not-pdf-content");
        var ex = assertThrows(com.resume.cli.exception.InvalidPdfException.class,
                () -> fileUtil.requirePdf(fake.toString()));
        assertTrue(ex.getMessage().contains("无法读取") || ex.getMessage().contains("%PDF"));
    }
}
