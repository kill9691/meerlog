'use strict';

const orders = require('./orders');
const log = require('./log').forModule('routes');

function ok(req, res) {
  const order = orders.placeOrder('WELCOME');
  log.info('주문 완료 order placed', order);
  send(res, 200, 'ok');
}

function error(req, res) {
  try {
    orders.placeOrderWithExpiredCoupon();
    send(res, 200, 'ok');
  } catch (err) {
    log.error('주문 처리 실패 order failed', err, { path: req.url });
    send(res, 500, 'error');
  }
}

function boom(req, res) {
  send(res, 500, 'boom');
  orders.shipOrder(7);
}

function notFound(req, res) {
  log.warn('없는 주소 not found', { path: req.url });
  send(res, 404, 'not found');
}

function send(res, status, body) {
  res.writeHead(status, { 'Content-Type': 'text/plain; charset=utf-8' });
  res.end(`${body}\n`);
}

const ROUTES = { '/ok': ok, '/error': error, '/boom': boom };

function handle(req, res) {
  const path = new URL(req.url, 'http://localhost').pathname;
  const route = ROUTES[path] || notFound;
  route(req, res);
}

module.exports = { handle };
