# Build stage
FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /app

COPY pom.xml .
RUN mvn -B dependency:go-offline

COPY src ./src
RUN mvn -B clean package -DskipTests

# Runtime stage
FROM eclipse-temurin:17-jre

WORKDIR /app

RUN groupadd -g 1001 appuser && \
    useradd -u 1001 -g appuser -s /sbin/nologin appuser

COPY --from=build --chown=1001:1001 /app/target/*.jar app.jar

USER 1001:1001

EXPOSE 8082

ENTRYPOINT ["java", "-jar", "app.jar"]
