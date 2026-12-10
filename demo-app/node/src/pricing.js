'use strict';

const { format } = require('winston');

const EXPIRED_COUPON = 'XMAS-2025';
const COUPON_RATE = 0.1;

const sumItems = format((order) => {
  order.total = order.items.reduce((sum, item) => sum + item.price * item.quantity, 0);
  return order;
});

const applyCoupon = format((order) => {
  if (order.coupon === EXPIRED_COUPON) {
    throw new RangeError(`Coupon expired: ${order.coupon}`);
  }
  if (order.coupon) {
    order.total = Math.round(order.total * (1 - COUPON_RATE));
  }
  return order;
});

const pipeline = format.combine(sumItems(), applyCoupon());

function price(order) {
  return pipeline.transform({ ...order });
}

module.exports = { price, EXPIRED_COUPON };
