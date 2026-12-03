FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace

COPY gradlew build.gradle.kts settings.gradle.kts ./
COPY gradle/ gradle/
COPY app/ app/
COPY articles/ articles/
COPY catalog/ catalog/
COPY users/ users/

RUN sh ./gradlew --no-daemon :app:bootJar && cp app/build/libs/app-*.jar /workspace/app.jar

FROM eclipse-temurin:17-jre
WORKDIR /app

COPY --from=build /workspace/app.jar app.jar

USER 10001:10001
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
