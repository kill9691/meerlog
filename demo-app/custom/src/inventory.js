'use strict';

const STOCK = new Map([
  ['MEER-MUG', 3],
  ['MEER-HOODIE', 0],
]);

function reserve(sku, quantity) {
  const available = STOCK.get(sku);
  if (available < quantity) {
    throw new Error(`Out of stock: ${sku} (requested ${quantity}, available ${available})`);
  }
  STOCK.set(sku, available - quantity);
  return available - quantity;
}

function reserveAll(lines) {
  return lines.map((line) => reserve(line.sku, line.quantity));
}

function lookupWarehouse(sku) {
  const warehouses = {};
  return warehouses[sku].address;
}

module.exports = { reserveAll, lookupWarehouse };
