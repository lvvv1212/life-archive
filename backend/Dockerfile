# ====== Stage 1: 编译（用 Maven + JDK 22 在容器内编译源码）======
FROM maven:3.9-eclipse-temurin-22 AS builder

WORKDIR /build

# Maven 镜像源：默认阿里云（国内加速）；海外环境（如 GitHub Actions）传 --build-arg MAVEN_MIRROR=central 用中央仓库
ARG MAVEN_MIRROR=aliyun

RUN mkdir -p /root/.m2 && \
    if [ "$MAVEN_MIRROR" = "aliyun" ]; then \
      printf '%s\n' \
      '<settings>' \
      '  <mirrors>' \
      '    <mirror>' \
      '      <id>aliyun-public</id>' \
      '      <name>Aliyun Maven</name>' \
      '      <url>https://maven.aliyun.com/repository/public</url>' \
      '      <mirrorOf>central</mirrorOf>' \
      '    </mirror>' \
      '  </mirrors>' \
      '</settings>' \
      > /root/.m2/settings.xml; \
    fi

# 先拷 pom.xml 下载依赖（利用 Docker 层缓存，改代码不用重下依赖）
COPY pom.xml .
RUN mvn dependency:go-offline -B

# 拷贝源码并编译
COPY src ./src
RUN mvn package -DskipTests -B

# ====== Stage 2: 运行（轻量 JRE 镜像）======
FROM eclipse-temurin:22-jre

WORKDIR /app
RUN mkdir -p upload

COPY --from=builder /build/target/life-archive-1.0.0-SNAPSHOT.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
