# --- Stage 1: build ---
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app

# Resolve dependencies in their own layer so code changes do not re-download them.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline || true

COPY src ./src
RUN mvn -B -q clean package -DskipTests

# --- Stage 2: runtime ---
FROM eclipse-temurin:17-jre-jammy
WORKDIR /app

RUN useradd --system --no-create-home tradewise
COPY --from=build /app/target/*.jar app.jar
USER tradewise

EXPOSE 8085

ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
