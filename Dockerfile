# syntax=docker/dockerfile:1
#
# Runtime-only image: the private bycrafter parent BOM artifact is resolved
# from the local Maven cache / GitHub Packages while building on the host
# (the version published to GitHub Packages can lag behind what's used
# locally during active development), so building the jar inside an
# isolated container is not reliable here. Build the jar on the host
# first, then build the image:
#
#   ./mvnw -pl notification-manager-app -am package -DskipTests
#   docker compose build
#
FROM eclipse-temurin:25-jre-alpine
WORKDIR /app

RUN addgroup -S spring && adduser -S spring -G spring

COPY notification-manager-app/target/*.jar app.jar
RUN chown spring:spring app.jar

USER spring

EXPOSE 8095

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
