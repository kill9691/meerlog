FROM gradle:9.9.3-jdk25-resolute@sha256:eac075c62b05b8129307dace8bdfd5da4e7c9c87ef0fc896324ef1608bab8742 AS build
WORKDIR /src
ENV GRADLE_RETRY_OPTS="-Dorg.gradle.internal.network.retry.max.attempts=6 -Dorg.gradle.internal.network.retry.initial.backOff=2000"
COPY build.gradle ./
RUN gradle help --write-verification-metadata sha256 --no-daemon -q $GRADLE_RETRY_OPTS \
  && rm -rf gradle
COPY src ./src
RUN gradle bootJar --no-daemon -q $GRADLE_RETRY_OPTS

FROM eclipse-temurin:25.0.5.1_2-jre-resolute@sha256:1e7c7628a7039379d9c207e91f9532e13cfae43482c2f5c82b6efc901a0d853f
ENV LOG_DIR=/logs STATE_DIR=/state
COPY --from=build /src/build/libs/collector.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
