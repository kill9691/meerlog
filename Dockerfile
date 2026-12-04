FROM eclipse-temurin:25.0.5.1_2-jre-resolute@sha256:1e7c7628a7039379d9c207e91f9532e13cfae43482c2f5c82b6efc901a0d853f AS jre

FROM nginx:1.30.8-trixie@sha256:755983e0e0e568e4c86297cc91485d7a6f9fb73e42d8a19cdba3eac9e8b8cfc9 AS nginx

FROM node:26.14.0-alpine3.24@sha256:0b8e30cad39525bc7475b098af04fae90f37a981945a51bc129288087ec9129f AS ui
WORKDIR /ui
COPY ui/package.json ui/package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY ui ./
RUN npm run build

FROM eclipse-temurin:25.0.5.1_2-jdk-resolute@sha256:0b7981c0306dc94e3ecb33daa687a2c0f6f9b8f47b099c0b5f808e2cd84ebbd2 AS source
WORKDIR /src
COPY . .

FROM source AS server-build
RUN sh ./gradlew :server:bootJar --no-daemon -q

FROM source AS collector-build
RUN sh ./gradlew :collector:bootJar --no-daemon -q

FROM source AS demo-app-build
RUN sh ./gradlew :samples:demo-app:bootJar --no-daemon -q

FROM postgres:18.7-trixie@sha256:64c8b0d31e4ab6ea665e8426ea406a94bf52de3c05b3a4a8bf713704eefa9328 AS monitor
ENV JAVA_HOME=/opt/java/openjdk SERVER_ADDRESS=127.0.0.1
ENV PATH=$JAVA_HOME/bin:$PATH
COPY --from=jre /opt/java/openjdk /opt/java/openjdk
COPY --from=nginx /usr/sbin/nginx /usr/sbin/nginx
COPY --from=nginx /etc/nginx/mime.types /etc/nginx/mime.types
COPY deploy/nginx.conf /etc/nginx/nginx.conf
RUN mkdir -p /var/cache/nginx /var/log/nginx && nginx -t && java -version
COPY deploy/start.sh /start.sh
COPY --from=ui /ui/dist /usr/share/nginx/html
COPY --from=server-build /src/server/build/libs/server.jar /app.jar
EXPOSE 80
ENTRYPOINT ["bash", "/start.sh"]

FROM jre AS collector
ENV LOG_DIR=/logs
COPY --from=collector-build /src/collector/build/libs/collector.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]

FROM jre AS demo-app
COPY --from=demo-app-build /src/samples/demo-app/build/libs/demo-app.jar /app.jar
ENTRYPOINT ["java", "-jar", "/app.jar"]
