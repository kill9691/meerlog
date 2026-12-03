# 서버와 수집기가 함께 쓴다. MODULE=server 또는 MODULE=collector
FROM eclipse-temurin:25-jdk AS build
ARG MODULE
WORKDIR /src
COPY . .
RUN sh ./gradlew :${MODULE}:bootJar --no-daemon -q

FROM eclipse-temurin:25-jre
ARG MODULE
COPY --from=build /src/${MODULE}/build/libs/${MODULE}.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
