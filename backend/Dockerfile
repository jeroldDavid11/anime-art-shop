# ---------- Build: Maven + JDK 21 compiles the app into one .jar ----------
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
# Download libraries first (cached until pom.xml changes)
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src ./src
RUN mvn -q -B package -DskipTests

# ---------- Run: small Java 21 runtime ----------
FROM eclipse-temurin:21-jre
WORKDIR /app
# Fonts for the watermark text on previews
RUN apt-get update \
 && apt-get install -y --no-install-recommends fontconfig fonts-dejavu-core \
 && rm -rf /var/lib/apt/lists/* \
 && useradd --system --uid 10001 --create-home shop \
 && mkdir -p /app/storage && chown -R shop:shop /app
COPY --from=build /src/target/app.jar /app/app.jar
USER shop
ENV STORAGE_DIR=/app/storage \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -Djava.awt.headless=true"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=5s --start-period=40s --retries=10 \
  CMD bash -c 'exec 3<>/dev/tcp/127.0.0.1/8080 && printf "GET /api/config HTTP/1.0\r\n\r\n" >&3 && grep -q "200" <&3'
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
