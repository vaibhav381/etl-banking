FROM eclipse-temurin:22-jdk AS build

WORKDIR /workspace

# Copy project files
COPY . .

# Make Gradle Wrapper executable
RUN chmod +x gradlew

# Build executable Spring Boot JAR
RUN ./gradlew bootJar --no-daemon

# Runtime stage
# Keep a full JDK in this local diagnostics lab image so jcmd, jstack,
# jmap and jfr are available inside the SLAM container.
FROM eclipse-temurin:22-jdk

WORKDIR /app

# Copy packaged JAR from build stage
COPY --from=build /workspace/build/libs/*.jar app.jar

EXPOSE 8101

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
