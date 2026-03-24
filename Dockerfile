# --- Build stage ---
FROM eclipse-temurin:21-jdk AS build

WORKDIR /app

# Copy wrapper and config
COPY mvnw .
COPY .mvn .mvn
COPY pom.xml .

# Cache dependencies
RUN ./mvnw dependency:go-offline -B

# Build fat JAR
COPY src ./src
RUN ./mvnw package -DskipTests -B

# --- Runtime stage ---
FROM eclipse-temurin:21-jre-alpine

RUN addgroup -S appgroup && adduser -S appuser -G appgroup

WORKDIR /app

COPY --from=build /app/target/throttle-network-1.0-SNAPSHOT.jar app.jar

RUN chown -R appuser:appgroup /app

USER appuser

EXPOSE 8080 9090

ENTRYPOINT ["java", "-jar", "app.jar"]
