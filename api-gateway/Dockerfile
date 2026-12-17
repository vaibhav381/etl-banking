FROM gradle:8.14-jdk22 AS build
WORKDIR /workspace

COPY settings.gradle build.gradle ./
COPY src ./src

RUN gradle bootJar --no-daemon

FROM eclipse-temurin:22-jre
WORKDIR /app

COPY --from=build /workspace/build/libs/*.jar app.jar

EXPOSE 8085

ENTRYPOINT ["java", "-jar", "/app/app.jar"]
