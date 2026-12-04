FROM node:26-alpine AS ui
WORKDIR /ui
COPY ui/package.json ui/package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY ui ./
RUN npm run build

FROM eclipse-temurin:25-jdk AS source
WORKDIR /src
COPY . .

FROM source AS server-build
RUN sh ./gradlew :server:bootJar --no-daemon -q

FROM source AS collector-build
RUN sh ./gradlew :collector:bootJar --no-daemon -q

FROM nginx:1.30-alpine AS web
ENV NGINX_ENTRYPOINT_LOCAL_RESOLVERS=1
COPY deploy/nginx.conf.template /etc/nginx/templates/default.conf.template
COPY --from=ui /ui/dist /usr/share/nginx/html

FROM eclipse-temurin:25-jre AS collector
COPY --from=collector-build /src/collector/build/libs/collector.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]

FROM eclipse-temurin:25-jre AS server
COPY --from=server-build /src/server/build/libs/server.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
