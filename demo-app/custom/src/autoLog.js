'use strict';

const orders = require('./orders');
const { placeholderLine, nginxLine } = require('./writers');

const INTERVAL_MILLIS = 10_000;
const MAX_LOGS_PER_INTERVAL = 3;

function logOne(percent) {
  if (percent < 5) {
    try {
      orders.checkoutSoldOut();
    } catch (err) {
      placeholderLine('error', 'orders', '주문 처리 실패 order failed', err);
    }
    nginxLine('error', 'upstream timed out (110: Connection timed out) while reading response header from upstream');
  } else if (percent < 20) {
    placeholderLine('warn', 'http', `응답이 느립니다 slow response: ${1000 + percent * 10}ms`);
    nginxLine('warn', 'an upstream response is buffered to a temporary file /var/cache/nginx/proxy_temp/1/00/0000000001');
  } else if (percent < 45) {
    placeholderLine('debug', 'cache', `캐시 조회 cache lookup: key=${percent}`);
  } else {
    placeholderLine('info', 'orders', `주문 조회 완료 order loaded: ${percent}`);
    nginxLine('notice', `signal process started, order ${percent}`);
  }
}

function logRandomly() {
  const count = Math.floor(Math.random() * (MAX_LOGS_PER_INTERVAL + 1));
  for (let i = 0; i < count; i += 1) {
    logOne(Math.floor(Math.random() * 100));
  }
}

function start() {
  setInterval(logRandomly, INTERVAL_MILLIS);
}

module.exports = { start };
