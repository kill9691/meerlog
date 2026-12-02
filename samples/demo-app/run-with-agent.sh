#!/usr/bin/env bash
# demo-app을 OTel Java Agent와 함께 실행한다. (Git Bash / Linux / macOS)
#   OTLP_ENDPOINT=http://host:4318 ./run-with-agent.sh
set -euo pipefail
cd "$(dirname "$0")"

AGENT=otel-agent.jar
if [ ! -f "$AGENT" ]; then
  echo "OTel Java Agent 다운로드..."
  curl -fsSL -o "$AGENT" \
    https://github.com/open-telemetry/opentelemetry-java-instrumentation/releases/latest/download/opentelemetry-javaagent.jar
fi

./gradlew -q bootJar

exec java -javaagent:"$AGENT" \
  -Dstdout.encoding=UTF-8 -Dstderr.encoding=UTF-8 \
  -Dotel.service.name=demo-app \
  -Dotel.exporter.otlp.protocol=http/protobuf \
  -Dotel.exporter.otlp.endpoint="${OTLP_ENDPOINT:-http://localhost:4318}" \
  -Dotel.logs.exporter=otlp \
  -Dotel.metrics.exporter=none \
  -Dotel.traces.exporter=none \
  -jar build/libs/demo-app.jar
