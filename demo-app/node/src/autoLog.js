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
      log.error('Order failed', err);
    }
  } else if (percent < 20) {
    log.warn(`Slow response: ${1000 + percent * 10}ms`);
  } else if (percent < 45) {
    log.debug(`Cache lookup: key=${percent}`);
  } else {
    log.info(`Order loaded: ${percent}`);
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
