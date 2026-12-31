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
  # HTTPS를 켜면 HTTP(80)는 같은 호스트 수집기의 로그 전송·하트비트와 설치 파일 다운로드만 받는다.
  # 로그인·화면·관리 API는 HTTPS로만 받아, 비밀번호와 관리자 세션이 HTTP로 흐르지 않게 한다.
  # (컨테이너에서는 출발지 IP로 같은 PC를 가릴 수 없으므로, 다른 PC 차단은 compose에서
  #  HTTP를 127.0.0.1에만 공개해 처리한다. 이 제한은 그와 별개의 2차 방어선이다.)
  cat > /etc/nginx/http-server.conf <<'HTTPCONF'
server {
    listen 80;
    root /usr/share/nginx/html;

    # 같은 호스트 수집기의 로그 전송·하트비트만 HTTP로 허용 (토큰 인증, 비밀번호 아님)
    location = /api/logs {
        include security-headers.conf;
        proxy_pass http://127.0.0.1:8082/logs;
        proxy_set_header Host $host;
        proxy_connect_timeout 3s;
        client_max_body_size 20m;
    }
    location = /api/collectors/heartbeat {
        include security-headers.conf;
        proxy_pass http://127.0.0.1:8082/collectors/heartbeat;
        proxy_set_header Host $host;
        proxy_connect_timeout 3s;
        client_max_body_size 20m;
    }

    # 오프라인 설치 파일(수집기 jar·JRE)은 HTTP로 받을 수 있어야 한다
    location /downloads/ {
        include security-headers.conf;
        add_header Cache-Control no-cache;
        try_files $uri =404;
    }

    # 그 외 API(로그인·계정·세션·관리)는 HTTP로 받지 않는다
    location /api/ {
        return 403;
    }

    # 화면은 HTTPS로 올려보낸다 (로그인 전에 HTTPS로 전환)
    location / {
        return 308 https://$host$request_uri;
    }
}
HTTPCONF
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
