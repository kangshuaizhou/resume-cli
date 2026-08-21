# 演示视频分镜脚本（约 4–5 分钟）

目标：按官方评分权重，优先证明 **三命令可用 + AI 集成 + 能快速跑起来**。  
加分项只留最后 30–40 秒。

录制建议：Windows Terminal / PowerShell，字体放大到 16–18，先执行 `chcp 65001`。

---

## 0. 开场（20 秒）— 对应 README 10%

**画面：** 打开仓库根目录 + README 顶部。

**口播：**
> 这是 resume-cli，一个 AI 简历解析命令行工具。技术栈是 Java 17、Spring Boot、Picocli。  
> 核心三个命令：parse、extract、score。下面用 mock 模式完整演示，不依赖 API Key。

**操作：**
```powershell
cd D:\CLI\resume-cli
java -jar target\resume-cli.jar --help
```

---

## 1. 安装与运行（40 秒）— 对应 README 10%

**口播：**
> 环境需要 JDK 17 和 Maven。打包后得到可执行 jar。  
> 也提供了 run.bat 一键演示。真实调用时把 Key 放进 .env，不要写进代码。

**操作：**
```powershell
java -version
mvn -DskipTests package
# 若已有 jar，可跳过打包，直接：
dir target\resume-cli.jar
```

可选快切：展示 `.env.example`（不要展示真实 Key）。

---

## 2. parse（45 秒）— 对应 CLI 25% + PDF 15%

**口播：**
> parse 读取本地 PDF 并提取文本。对文件不存在、非 PDF、损坏 PDF、空文本都有中文错误提示。

**操作 A（成功）：**
```powershell
java -jar target\resume-cli.jar parse .\examples\sample.pdf
```
停 2 秒，滚动展示抽出的文本。

**操作 B（边界，二选一即可）：**
```powershell
java -jar target\resume-cli.jar parse .\examples\jd.txt
# 预期：INVALID_PDF / 不是 PDF
```

**口播收尾：**
> 扫描件还可以走 OCR 或多模态识别；文本版 PDF 直接 PDFBox 提取。

---

## 3. extract（60 秒）— 对应 CLI 25% + AI 25%

**口播：**
> extract 会调用 AI 做结构化抽取，输出严格 JSON，并做字段校验。  
> 演示用 --mock，流程与真实调用一致：清洗 → 抽取 → Schema 校验。

**操作：**
```powershell
java -jar target\resume-cli.jar extract .\examples\sample.pdf --mock
```

**镜头重点（用鼠标指一下）：**
- `name` / `phone` / `email` / `city`
- `education[]`
- `skills[]`
- （可提一句）还扩展了 `experience` / `projects`，方便后面打经验分

**口播：**
> AI 若返回不合法 JSON，会自动修复重试；校验失败会给出清晰错误，而不是堆栈糊一屏。

---

## 4. score（70 秒）— 对应 CLI 25% + AI 25%（本片最重要）

**口播：**
> score 输入简历和 JD，输出 0–100 分、评语和面试题。  
> 我们不是裸调大模型：先做本地启发式技能匹配，再和 LLM 结果混合，并给出证据链。

**操作：**
```powershell
java -jar target\resume-cli.jar score .\examples\sample.pdf --jd .\examples\jd.txt --mock
```

**镜头重点：**
- `overall_score` / `skill_score` / `experience_score` / `education_score`
- `comment`
- `interview_questions`
- 指一下 `matched_skills` / `missing_skills` / `evidence`（加分，但很加分）

可选再录 10 秒 HTML：
```powershell
java -jar target\resume-cli.jar score .\examples\sample.pdf --jd .\examples\jd.txt --mock -f html -o .\examples\score.html
# 浏览器打开 score.html 闪一下报告页
```

---

## 5. 项目结构（35 秒）— 对应工程质量 25%

**画面：** IDE / 资源管理器展示目录。

**口播（对着目录说）：**
> - `command`：Picocli 命令  
> - `service`：PDF、抽取、混合打分、缓存  
> - `prompt`：提示词集中管理  
> - `dto`：JSON Schema 对应的校验模型  
> - `exception`：业务错误码，终端友好输出  
> - 测试：单测 + WireMock 契约测试，验证 AI HTTP 与故障转移

可快切 `mvn test` 最后一行 `BUILD SUCCESS`（可选，15 秒）。

---

## 6. 加分项快闪（30–40 秒）— 不要超时

**口播：**
> 额外做了批量排名、多 JD 雷达对比、去标识化导出。时间关系只展示一个。

**任选一个：**
```powershell
# 推荐：雷达对比，画面好看
java -jar target\resume-cli.jar compare .\examples\sample.pdf --jd .\examples\jd.txt --jd .\examples\jd-backend.txt --mock -f html -o .\examples\compare.html
```
打开 `compare.html` 展示雷达图 5 秒。

---

## 7. 收尾（15 秒）

**口播：**
> 总结：三命令可运行；AI 输出可校验可修复；工程分层清晰；README 和 mock 模式保证面试官零配置能复现。  
> 仓库地址是 ……（读出 GitHub URL）。我是 ……，联系方式 ……。

---

## 时间分配（总计约 4:30）

| 段落 | 时长 | 对应评分 |
|------|------|----------|
| 开场 + 安装 | 1:00 | README 10% |
| parse | 0:45 | CLI + PDF |
| extract | 1:00 | CLI + AI |
| score | 1:10 | CLI + AI（核心） |
| 结构 + 加分 + 收尾 | 0:55 | 工程质量 + 印象分 |

---

## 录制避坑

1. **优先 mock**：保证一次过；若有 Key，可另加 20 秒真实 `extract`（可选，非必须）。
2. **不要念全部加分项清单**，评分表只考三个命令。
3. **不要展示 `.env` 真 Key**、不要打开个人简历 PDF。
4. 命令失败就停，重录该段；不要现场 debug 超过 15 秒。
5. 视频标题建议：`resume-cli 演示 - parse/extract/score`

---

## 一键预热（开录前先跑一遍）

```powershell
cd D:\CLI\resume-cli
chcp 65001
mvn -DskipTests package
java -jar target\resume-cli.jar parse .\examples\sample.pdf --mock
java -jar target\resume-cli.jar extract .\examples\sample.pdf --mock
java -jar target\resume-cli.jar score .\examples\sample.pdf --jd .\examples\jd.txt --mock
```
