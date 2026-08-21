# resume-cli 2.0 · AI 简历解析与混合匹配 CLI

Java 17 + Spring Boot 3.2 + Picocli。  
不只是「把 PDF 丢给大模型」，而是：**可解释启发式基线 + LLM 语义判断 + 证据链 + 批量排名 + HTML 报告 + 本地可观测性**。

> 定位：高水平全栈笔试 / Demo。不是完整 ATS 生产系统。

---

## 项目简介

招聘场景下，快速理解简历并判断与 JD 的匹配度。核心能力：

| 命令 | 说明 |
|------|------|
| `parse` | PDF 文本解析（OCR / Vision 降级），支持目录批量 |
| `extract` | 清洗 → 结构化抽取（教育/经历/项目/年限/摘要） |
| `score` | **混合打分**：本地启发式 + LLM，输出缺口与证据链 |
| `rank` | 多份简历 vs 同一 JD，终端排行榜 + JSON/HTML/MD |
| `stats` | 本地 AI 耗时 / token / 缓存命中汇总 |

---

## 为什么比「套一层 ChatGPT」更强

1. **启发式打分（可复现）**：从 JD 抽技能词典，与简历 skills/经历/项目做覆盖率；估算年限与学历门槛。
2. **混合校准**：`overall = blend(llm, heuristic)`，技能命中/缺失以启发式为准，避免模型乱编技能清单。
3. **证据链**：每条评分附 `dimension + claim + quote`（简历原文摘录）。
4. **LLM 失败自动降级**：网络/Key 异常时仍可输出纯启发式结果。
5. **Prompt 注入启发式约束**：把本地分析结果喂给模型，减少幻觉。
6. **批量排名 + HTML 报告**：演示友好，适合发给面试官。
7. **指标 JSONL**：`stats` 看成本与缓存命中，体现工程可观测意识。

---

## 技术选型

| 层级 | 技术 |
|------|------|
| 语言 | Java 17 |
| 框架 | Spring Boot 3.2（非 Web CLI） |
| CLI | Picocli |
| PDF / OCR | PDFBox 3 + Tess4J / Vision |
| HTTP | JDK HttpClient（OpenAI 兼容多模型） |
| 校验 | Jakarta Validation + Jackson |
| 构建 | Maven / Makefile / Docker |

刻意**不**引入 Spring Cloud / WebFlux（CLI 用不上）。

---

## 已实现功能

- [x] parse / extract / score / rank / stats
- [x] PDF 异常分类 + `%PDF` 魔数校验
- [x] 结构化抽取含 experience / projects / years_of_experience
- [x] 混合打分 + matched/missing skills + evidence
- [x] JSON 修复重试、多模型故障转移、429 退避
- [x] `--mock` / `--output` / `--format json|html|md`
- [x] 打分缓存：SHA-256 精确命中、TTL、脱敏
- [x] 本地 metrics + `stats`
- [x] Dockerfile / Makefile / run.ps1
- [x] 单测 + 启发式测 + Mock 集成测

---

## 环境变量

```powershell
copy .env.example .env
```

| 变量 | 说明 |
|------|------|
| `ZHIPU_API_KEY` / `OPENAI_API_KEY` / `DEEPSEEK_API_KEY` / `DASHSCOPE_API_KEY` | 任一即可 |
| `RESUME_AI_PRIMARY` | `glm` / `openai` / `deepseek` / `qwen` |

`.env` 已 gitignore。不要把密钥写进仓库。

---

## 安装与运行

```bash
mvn -DskipTests package
java -jar target/resume-cli.jar --help
```

### Mock 全流程（无需 Key）

```bash
java -jar target/resume-cli.jar parse ./examples/sample.pdf --mock
java -jar target/resume-cli.jar extract ./examples/sample.pdf --mock -o ./examples/result.json
java -jar target/resume-cli.jar score ./examples/sample.pdf --jd ./examples/jd.txt --mock
java -jar target/resume-cli.jar score ./examples/sample.pdf --jd ./examples/jd.txt --mock -f html -o ./examples/score.html
java -jar target/resume-cli.jar rank ./examples --jd ./examples/jd.txt --mock
java -jar target/resume-cli.jar stats
```

Windows：`.\run.bat mock`

---

## CLI 说明

```
resume-cli parse   <pdf|dir> [--mock] [-o file]
resume-cli extract <pdf|dir> [--mock] [-o file]
resume-cli score   <pdf> --jd <jd.txt> [--mock] [-o file] [-f json|html|md]
resume-cli rank    <pdf|dir> --jd <jd.txt> [--mock] [-o file] [-f json|html|md]
resume-cli stats
```

---

## 示例输出（score v2）

```json
{
  "schema_version": "2.0",
  "scoring_mode": "hybrid",
  "overall_score": 81,
  "skill_score": 85,
  "experience_score": 80,
  "education_score": 75,
  "heuristic_score": 78,
  "llm_score": 82,
  "blend_alpha": 0.65,
  "confidence": 0.9,
  "matched_skills": ["java", "spring boot", "docker"],
  "missing_skills": ["kubernetes"],
  "evidence": [
    {
      "dimension": "skill",
      "claim": "技能覆盖率 10/16",
      "quote": "java, spring boot, ..."
    }
  ],
  "comment": "...",
  "interview_questions": ["..."]
}
```

---

## 工程结构

```
resume-cli/
├── command/     parse extract score rank stats
├── service/     PDF / Pipeline / Heuristic / HybridScore / HTML / Metrics
├── prompt/      Extract / Score（可注入启发式）
├── dto/         ResumeStruct / ScoreResult v2 / RankResult
└── util/        JSON 修复 / OutputSupport
```

---

## 测试

```bash
mvn test
```

---

## 已知问题或未完成内容

1. 非生产 ATS：无权限、无合规审计、无分布式限流。
2. 启发式词典无法覆盖全部技能别名；冷门技术依赖 LLM 语义补全。
3. `rank` 在 mock 下多文件会得到相同结构化结果（mock 数据单一），真实 Key 下才有区分度。
4. OCR 依赖本机 Tesseract 或 Vision API。
5. 演示视频与 GitHub 公开仓需自行完成推送/录制。

---

## License

MIT — 笔试 / 演示学习。
