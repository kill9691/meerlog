'use strict';

const orders = require('./orders');
const log = require('./log').forModule('auto');

const INTERVAL_MILLIS = 10_000;
const MAX_LOGS_PER_INTERVAL = 3;

function logOne(percent) {
  if (percent < 5) {
    try {
      orders.placeOrderWithExpiredCoupon();
    } catch (err) {
      log.error('주문 처리 실패 order failed', err);
    }
  } else if (percent < 20) {
    log.warn(`응답이 느립니다 slow response: ${1000 + percent * 10}ms`);
  } else if (percent < 45) {
    log.debug(`캐시 조회 cache lookup: key=${percent}`);
  } else {
    log.info(`주문 조회 완료 order loaded: ${percent}`);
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
