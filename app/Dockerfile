FROM eclipse-temurin:17-jdk AS build
WORKDIR /workspace
COPY . .
RUN --mount=type=cache,id=it-articles-lab3-gradle,target=/root/.gradle,sharing=locked \
    sh ./gradlew --no-daemon :app:bootJar && cp app/build/libs/app-*.jar /workspace/service.jar

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/service.jar service.jar
USER 10001:10001
EXPOSE 8080
HEALTHCHECK --interval=3s --timeout=3s --retries=30 CMD ["bash", "-ec", "exec 3<>/dev/tcp/127.0.0.1/8080"]
ENTRYPOINT ["java", "-jar", "service.jar"]
