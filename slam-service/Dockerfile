FROM eclipse-temurin:22-jdk AS build

WORKDIR /workspace

# Copy project files
COPY . .

# Make Gradle Wrapper executable
RUN chmod +x gradlew

# Build executable Spring Boot JAR
RUN ./gradlew bootJar --no-daemon

# Runtime stage
FROM eclipse-temurin:22-jre

WORKDIR /app

# Copy packaged JAR from build stage
COPY --from=build /workspace/build/libs/*.jar app.jar

EXPOSE 8101

ENTRYPOINT ["java", "-jar", "/app/app.jar"]