#!/bin/bash

# SERVER_URL이 있으면 이 이미지를 수집기로 실행 (이미지 하나만 반입하는 오프라인 설치용)
if [ -n "$SERVER_URL" ]; then
  export LOG_DIR="${LOG_DIR:-/logs}" STATE_DIR="${STATE_DIR:-/state}"
  exec java -jar /usr/share/nginx/html/downloads/collector.jar
fi

if [ -z "$DB_URL" ]; then
  # 내장 DB는 이 컨테이너 안에서만 쓴다
  POSTGRES_USER=monitor POSTGRES_PASSWORD=monitor POSTGRES_DB=monitor \
    docker-entrypoint.sh postgres -c listen_addresses=localhost &
  postgres=$!
fi
gosu www-data java -jar /app.jar &
server=$!
nginx -g 'daemon off;' &
nginx=$!

exit_code=1
trap 'exit_code=0' TERM INT
wait -n

kill -TERM "$nginx" "$server" 2>/dev/null
wait "$nginx" "$server"
if [ -n "$postgres" ]; then
  kill -INT "$postgres" 2>/dev/null
  wait "$postgres"
fi
exit "$exit_code"
