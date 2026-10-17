# Build stage: compiles inside Docker, so the server needs only Docker (works on x86 and ARM).
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn --batch-mode -q dependency:go-offline
COPY src ./src
RUN mvn --batch-mode -q package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S fincontrol && adduser -S fincontrol -G fincontrol
COPY --from=build /build/target/fincontrol-0.0.1-SNAPSHOT.jar app.jar
USER fincontrol
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=6 \
  CMD wget -q -O /dev/null http://127.0.0.1:8080/ || exit 1
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
