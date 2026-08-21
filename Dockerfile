# 多阶段构建：JDK17 打包 + JRE 运行
FROM maven:3.9.6-eclipse-temurin-17 AS build
WORKDIR /app
COPY pom.xml .
COPY src ./src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/target/resume-cli.jar /app/resume-cli.jar
# 向量缓存目录
RUN mkdir -p /app/data/vector-cache
VOLUME ["/app/data"]
ENTRYPOINT ["java", "-jar", "/app/resume-cli.jar"]
CMD ["--help"]
