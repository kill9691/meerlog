'use strict';

const inventory = require('./inventory');

function checkout(sku, quantity) {
  return inventory.reserveAll([{ sku, quantity }]);
}

function checkoutSoldOut() {
  return checkout('MEER-HOODIE', 1);
}

function dispatch(sku) {
  return inventory.lookupWarehouse(sku);
}

module.exports = { checkoutSoldOut, dispatch };
