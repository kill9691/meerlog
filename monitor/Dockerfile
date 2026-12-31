ARG COLLECTOR_IMAGE=meerlog-collector

FROM ${COLLECTOR_IMAGE} AS collector

FROM eclipse-temurin:25.0.5.1_2-jre-resolute@sha256:1e7c7628a7039379d9c207e91f9532e13cfae43482c2f5c82b6efc901a0d853f AS jre

FROM nginx:1.30.8-trixie@sha256:755983e0e0e568e4c86297cc91485d7a6f9fb73e42d8a19cdba3eac9e8b8cfc9 AS nginx

FROM node:26.14.0-alpine3.24@sha256:0b8e30cad39525bc7475b098af04fae90f37a981945a51bc129288087ec9129f AS ui
WORKDIR /ui
COPY ui/package.json ui/package-lock.json ./
RUN npm ci --no-fund --no-audit
COPY ui ./
RUN npm run build

FROM gradle:9.9.3-jdk25-resolute@sha256:eac075c62b05b8129307dace8bdfd5da4e7c9c87ef0fc896324ef1608bab8742 AS server
WORKDIR /src
ENV GRADLE_RETRY_OPTS="-Dorg.gradle.internal.network.retry.max.attempts=6 -Dorg.gradle.internal.network.retry.initial.backOff=2000"
COPY server/build.gradle ./
RUN gradle help --write-verification-metadata sha256 --no-daemon -q $GRADLE_RETRY_OPTS \
  && rm -rf gradle
COPY server/src ./src
RUN gradle bootJar --no-daemon -q $GRADLE_RETRY_OPTS

FROM nginx AS downloads
WORKDIR /downloads
RUN curl -fsSL --retry 5 --retry-all-errors -o jre-linux-x64.tar.gz https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jre_x64_linux_hotspot_25.0.5.1_2.tar.gz \
  && echo "2edef9e4f81ec5ee426d023336d4cfbd7b4644e99884e7a73a6a867b70b17acf  jre-linux-x64.tar.gz" | sha256sum -c
RUN curl -fsSL --retry 5 --retry-all-errors -o jre-windows-x64.zip https://github.com/adoptium/temurin25-binaries/releases/download/jdk-25.0.5.1%2B2/OpenJDK25U-jre_x64_windows_hotspot_25.0.5.1_2.zip \
  && echo "3260a1b9899f30ac80d737daafc053042c525249f52d066101fbf81d78d73f25  jre-windows-x64.zip" | sha256sum -c
COPY --from=collector /app.jar collector.jar
RUN chmod 644 *

FROM postgres:18.7-trixie@sha256:64c8b0d31e4ab6ea665e8426ea406a94bf52de3c05b3a4a8bf713704eefa9328
ARG COLLECTOR_IMAGE
ENV JAVA_HOME=/opt/java/openjdk SERVER_ADDRESS=127.0.0.1 COLLECTOR_IMAGE=${COLLECTOR_IMAGE}
ENV PATH=$JAVA_HOME/bin:$PATH
COPY --from=jre /opt/java/openjdk /opt/java/openjdk
COPY --from=nginx /usr/sbin/nginx /usr/sbin/nginx
COPY --from=nginx /etc/nginx/mime.types /etc/nginx/mime.types
COPY nginx.conf http-server.conf app-locations.conf security-headers.conf /etc/nginx/
RUN mkdir -p /var/cache/nginx /var/log/nginx /etc/nginx/tls.d && nginx -t && java -version
COPY start.sh /start.sh
COPY --from=downloads /downloads /usr/share/nginx/html/downloads
COPY --from=ui /ui/dist /usr/share/nginx/html
COPY --from=server /src/build/libs/server.jar /app.jar
EXPOSE 80
ENTRYPOINT ["bash", "/start.sh"]
