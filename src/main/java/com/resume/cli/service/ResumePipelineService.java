package com.resume.cli.service;

import com.resume.cli.dto.ResumeStructDTO;
import com.resume.cli.dto.ScoreResultDTO;
import com.resume.cli.util.LogUtil;
import org.springframework.stereotype.Service;

/**
 * 统一简历处理流水线，供 score / rank / extract 复用。
 */
@Service
public class ResumePipelineService {

    private final PdfParseService pdfParseService;
    private final TextCleanAgentService cleanAgentService;
    private final ResumeExtractAgentService extractAgentService;
    private final ResumeScoreAgentService scoreAgentService;
    private final VectorRagCacheService ragCacheService;
    private final LogUtil logUtil;

    public ResumePipelineService(PdfParseService pdfParseService,
                                 TextCleanAgentService cleanAgentService,
                                 ResumeExtractAgentService extractAgentService,
                                 ResumeScoreAgentService scoreAgentService,
                                 VectorRagCacheService ragCacheService,
                                 LogUtil logUtil) {
        this.pdfParseService = pdfParseService;
        this.cleanAgentService = cleanAgentService;
        this.extractAgentService = extractAgentService;
        this.scoreAgentService = scoreAgentService;
        this.ragCacheService = ragCacheService;
        this.logUtil = logUtil;
    }

    public ResumeStructDTO extractFromPdf(String pdfPath, boolean mock) {
        logUtil.step("流水线", "抽取 " + pdfPath);
        String raw = mock ? "mock-raw-resume" : pdfParseService.parse(pdfPath);
        String cleaned = cleanAgentService.clean(raw, mock);
        ResumeStructDTO dto = extractAgentService.extract(cleaned, mock);
        ragCacheService.putResume(dto);
        return dto;
    }

    public ScoreResultDTO scoreResume(ResumeStructDTO resume, String jdText, boolean mock) {
        return scoreAgentService.score(resume, jdText, mock);
    }

    public ScoreResultDTO scorePdf(String pdfPath, String jdText, boolean mock) {
        ResumeStructDTO resume = extractFromPdf(pdfPath, mock);
        return scoreAgentService.score(resume, jdText, mock);
    }
}
