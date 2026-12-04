#!/bin/bash

if [ -z "$DB_URL" ]; then
  POSTGRES_USER=monitor POSTGRES_PASSWORD=monitor POSTGRES_DB=monitor docker-entrypoint.sh postgres &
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
