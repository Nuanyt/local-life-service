# ============================================================
# 多阶段构建
#   阶段一用 maven 镜像把 jar 打出来，阶段二只把 jar 拷进 JRE 镜像。
#   这样最终镜像里没有 Maven、没有源码、也没有本地仓库（能小几百 MB）。
# ============================================================

# ---------- 阶段一：构建 ----------
FROM maven:3.8-openjdk-8 AS builder

WORKDIR /build

# 先只拷 pom 再下依赖：只要 pom 没改，这一层就能命中缓存，改代码不用重新拉依赖
COPY pom.xml .
COPY sky-common/pom.xml sky-common/
COPY sky-pojo/pom.xml sky-pojo/
COPY sky-server/pom.xml sky-server/
RUN mvn -B -q dependency:go-offline

# 再拷源码编译
COPY sky-common/src sky-common/src
COPY sky-pojo/src sky-pojo/src
COPY sky-server/src sky-server/src
RUN mvn -B -q -DskipTests clean package

# ---------- 阶段二：运行 ----------
FROM eclipse-temurin:8-jre

WORKDIR /app

# 容器默认是 UTC，不设时区的话报表按「天」统计会整体差 8 小时
ENV TZ=Asia/Shanghai
RUN ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone

# 非 root 运行：万一容器被攻破，影响面小得多
RUN useradd -r -u 1001 -m appuser

COPY --from=builder /build/sky-server/target/sky-server-1.0-SNAPSHOT.jar app.jar

# 本地图片存储目录（application-prod.yml 里的 LOCAL_FILE_BASE_DIR 默认指向这里）
RUN mkdir -p /data/uploads && chown -R appuser:appuser /app /data/uploads
USER appuser

EXPOSE 8080

# MaxRAMPercentage：容器内存有限时别让 JVM 按宿主机内存去要堆，容易直接被 OOMKilled
# Actuator 没接，健康检查靠容器的端口探测（见 docker-compose.yml）
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
