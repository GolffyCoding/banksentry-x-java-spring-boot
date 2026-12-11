# ===== Build stage =====
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
# Pre-fetch deps for better caching
RUN mvn -B -q dependency:go-offline || true
COPY src ./src
RUN mvn -B -q clean package

# ===== Runtime stage =====
FROM eclipse-temurin:21-jre-jammy
WORKDIR /app
ENV JAVA_OPTS=""
ENV TZ=Asia/Bangkok
RUN apt-get update && apt-get install -y --no-install-recommends fonts-dejavu-extra tzdata \
    && rm -rf /var/lib/apt/lists/* \
    && ln -snf /usr/share/zoneinfo/$TZ /etc/localtime && echo $TZ > /etc/timezone
COPY --from=build /workspace/target/banksentryx-backend.jar /app/app.jar
RUN useradd --system --no-create-home --uid 10001 banksentry \
    && chown -R banksentry:banksentry /app
USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["sh","-c","java $JAVA_OPTS -jar /app/app.jar"]
