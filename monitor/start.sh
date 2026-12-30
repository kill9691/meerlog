#!/bin/bash

# SERVER_URL이 있으면 이 이미지를 수집기로 실행 (이미지 하나만 반입하는 오프라인 설치용)
if [ -n "$SERVER_URL" ]; then
  export LOG_DIR="${LOG_DIR:-/logs}"
  exec java -jar /usr/share/nginx/html/downloads/collector.jar
fi

if [ -z "$DB_URL" ]; then
  POSTGRES_USER=monitor POSTGRES_PASSWORD=monitor POSTGRES_DB=monitor docker-entrypoint.sh postgres &
  postgres=$!
fi
gosu www-data java -jar /app.jar &
server=$!

# 내장 HTTPS. MEERLOG_TLS=on이면 443 server 블록을 켠다. 기본은 HTTP만 쓴다.
# 인증서는 TLS_DIR에 cert.pem/key.pem을 넣어두면 그대로 쓰고, 없으면 자체 서명으로 만든다.
# TLS_DIR은 데이터 볼륨 안이라 재시작해도 자체 서명 인증서가 유지된다.
if [ "$MEERLOG_TLS" = "on" ] || [ "$MEERLOG_TLS" = "1" ]; then
  TLS_DIR="${MEERLOG_TLS_DIR:-/var/lib/postgresql/meerlog-tls}"
  mkdir -p "$TLS_DIR"
  if [ ! -s "$TLS_DIR/cert.pem" ] || [ ! -s "$TLS_DIR/key.pem" ]; then
    openssl req -x509 -newkey rsa:2048 -nodes -days 3650 \
      -keyout "$TLS_DIR/key.pem" -out "$TLS_DIR/cert.pem" \
      -subj "/CN=${MEERLOG_TLS_CN:-meerlog}" \
      -addext "subjectAltName=DNS:${MEERLOG_TLS_CN:-meerlog},DNS:localhost"
    chmod 600 "$TLS_DIR/key.pem"
  fi
  cat > /etc/nginx/tls.d/tls.conf <<TLSCONF
server {
    listen 443 ssl;
    http2 on;
    ssl_certificate     $TLS_DIR/cert.pem;
    ssl_certificate_key $TLS_DIR/key.pem;
    ssl_protocols TLSv1.2 TLSv1.3;
    include app-locations.conf;
}
TLSCONF
fi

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
