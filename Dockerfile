# 基础镜像：用 JDK 17
FROM eclipse-temurin:17-jre

# 工作目录
WORKDIR /app

# 把打包好的 jar 复制进去
COPY target/*.jar app.jar

# 暴露端口
EXPOSE 28019

# 启动命令
ENTRYPOINT ["java", "-jar", "app.jar"]
