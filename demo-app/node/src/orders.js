'use strict';

const { price, EXPIRED_COUPON } = require('./pricing');

const SAMPLE_ITEMS = [
  { sku: 'MEER-MUG', price: 12000, quantity: 2 },
  { sku: 'MEER-STICKER', price: 3000, quantity: 5 },
];

let nextOrderId = 1000;

function placeOrder(coupon) {
  nextOrderId += 1;
  const priced = price({ id: nextOrderId, items: SAMPLE_ITEMS, coupon });
  return { orderId: priced.id, total: priced.total };
}

function placeOrderWithExpiredCoupon() {
  return placeOrder(EXPIRED_COUPON);
}

function shipOrder(orderId) {
  const shipment = null;
  return shipment.trackingNumber + orderId;
}

module.exports = { placeOrder, placeOrderWithExpiredCoupon, shipOrder };
