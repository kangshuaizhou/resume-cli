# 演示视频口播逐字稿（可直接念）

总时长约 **4 分 30 秒**。  
括号里是操作提示，不用念出来。  
遇到 “……” 表示稍作停顿。

---

## 【开场｜约 20 秒】

大家好，这是我的笔试项目 **resume-cli**。  
它是一个 AI 简历解析命令行工具，用来读取 PDF 简历、抽取结构化信息，并按岗位描述做匹配评分。  

技术栈是 **Java 17、Spring Boot 和 Picocli**。  
核心命令有三个：`parse`、`extract`、`score`。  
下面我用 **mock 模式**完整演示，不依赖 API Key，方便复现。

（打开终端，执行：`java -jar target\resume-cli.jar --help`）

这里可以看到帮助信息和全部子命令。

---

## 【安装与运行｜约 40 秒】

运行环境需要 **JDK 17** 和 **Maven**。  

（执行：`java -version`）

我先打包项目：

（执行：`mvn -DskipTests package`，若 jar 已存在可跳过，直接 `dir target\resume-cli.jar`）

打包完成后，产物是 `target\resume-cli.jar`，之后都用这个 jar 运行。  
真实调用大模型时，把 API Key 写在本地 `.env` 里，不会提交到仓库。  
没有 Key 也可以用 `--mock` 完整走通流程。

---

## 【parse 演示｜约 45 秒】

先看第一个命令：`parse`。  
它负责读取本地 PDF，并提取文本内容。

（执行：`java -jar target\resume-cli.jar parse .\examples\sample.pdf`）

……可以看到，简历正文已经被提取出来了，包括姓名、电话、技能等信息。  

我对异常情况也做了处理，比如文件不存在、不是 PDF、PDF 损坏、文本为空，都会给出清晰的中文错误提示，而不是直接抛长堆栈。  

（可选，执行：`java -jar target\resume-cli.jar parse .\examples\jd.txt`）

比如传入一个 txt 文件，会提示这不是合法 PDF。  
如果是扫描件，还可以走 OCR 或多模态识别；普通文本 PDF 则直接用 PDFBox 提取。

---

## 【extract 演示｜约 60 秒】

第二个命令是 `extract`。  
它会基于简历文本，调用 AI 抽取结构化 JSON。  

演示里我加上 `--mock`，流程和真实调用一致：先清洗文本，再结构化抽取，最后做字段校验。

（执行：`java -jar target\resume-cli.jar extract .\examples\sample.pdf --mock`）

……输出是标准 JSON。  
这里有姓名、电话、邮箱、城市；  
教育经历在 `education` 数组里；  
技能在 `skills` 数组里。  

另外我还扩展了工作经历和项目字段，方便后面做经验匹配。  

在 AI 集成方面，我要求模型必须返回 JSON；  
如果格式不合法，会自动修复并重试；  
如果字段校验失败，也会给出明确错误信息。  

---

## 【score 演示｜约 70 秒｜重点】

第三个命令是 `score`，也是最核心的一环。  
输入一份简历，再加一份岗位 JD，输出 0 到 100 的匹配分数、评语，以及面试题。

（执行：`java -jar target\resume-cli.jar score .\examples\sample.pdf --jd .\examples\jd.txt --mock`）

……可以看到结果里有：  
`overall_score` 总分，  
以及技能、经验、学历三个维度分；  
还有中文 `comment` 评语，  
和 `interview_questions` 面试题列表。  

这里我想强调一点：我不是简单把简历丢给大模型。  
本地会先做 **启发式技能匹配**，计算命中和缺失技能；  
再和 LLM 结果做 **混合校准**；  
并且输出 `evidence` 证据链，把结论和简历原文对应起来。  
这样分数更可解释，也更稳。

（可选）我也可以导出 HTML 报告：

（执行：`java -jar target\resume-cli.jar score .\examples\sample.pdf --jd .\examples\jd.txt --mock -f html -o .\examples\score.html`，然后打开浏览器闪一下）

面试官可以直接打开报告查看。

---

## 【项目结构｜约 35 秒】

简单看一下工程结构。  

（切到 IDE / 文件夹）

- `command` 目录是 Picocli 命令入口；  
- `service` 里是 PDF 解析、抽取、混合打分这些核心逻辑；  
- `prompt` 集中管理提示词；  
- `dto` 对应 JSON Schema，并用 Validation 做字段校验；  
- `exception` 做了错误分类，终端输出友好。  

测试方面，除了基础单测，还有 **WireMock 契约测试**，用来验证 AI HTTP 调用成功，以及主模型失败后的故障转移。  

（可选：快切 `mvn test` 最后出现 BUILD SUCCESS）

---

## 【加分项快闪｜约 30 秒】

在完成核心三命令之外，我还做了一些增强。  
比如批量排名、多 JD 雷达图对比、简历去标识化。  
时间关系，我展示一个对比报告。

（执行：`java -jar target\resume-cli.jar compare .\examples\sample.pdf --jd .\examples\jd.txt --jd .\examples\jd-backend.txt --mock -f html -o .\examples\compare.html`，打开 HTML）

这是同一份简历对两个岗位的雷达图对比，可以更直观地看匹配差异。

---

## 【收尾｜约 15 秒】

总结一下：  
第一，`parse`、`extract`、`score` 三个核心命令可运行；  
第二，AI 输出有 JSON 校验、修复重试和错误处理；  
第三，项目分层清晰，配置和异常处理比较完整；  
第四，README 和 mock 模式能让面试官快速复现。  

仓库地址是：________________（填写你的 GitHub 地址）。  
我是 ________________，联系方式是 ________________。  
谢谢老师观看。

---

## 备用短句（卡壳时用）

- “我先用 mock 把主流程跑通，真实 Key 的路径是一样的。”  
- “这块重点是工程闭环，不只是调一次模型。”  
- “异常我都归到业务错误码了，方便排查。”  
- “加分项我后面补充，先保证评分标准里的三命令。”

---

## 录制时别念出来的注意事项

1. 不要打开 `.env` 真 Key。  
2. 不要展示个人真实简历。  
3. 某条命令失败就停，重录该段。  
4. 语速偏慢一点，JSON 输出时停 2–3 秒让镜头看清字段。
