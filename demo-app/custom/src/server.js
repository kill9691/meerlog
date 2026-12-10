'use strict';

const http = require('node:http');
const orders = require('./orders');
const autoLog = require('./autoLog');
const { placeholderLine, nginxLine } = require('./writers');

const PORT = Number(process.env.PORT || 8085);
const UPSTREAM = 'http://127.0.0.1:9000';

function request(req) {
  return `client: ${req.socket.remoteAddress}, server: localhost, request: "${req.method} ${req.url} HTTP/${req.httpVersion}", host: "${req.headers.host}"`;
}

function ok(req, res) {
  placeholderLine('info', 'http', `Request ${req.method} ${req.url} 200`);
  nginxLine('notice', `"${req.method} ${req.url}" 200 ok, ${request(req)}`);
  send(res, 200, 'ok');
}

function error(req, res) {
  try {
    orders.checkoutSoldOut();
    send(res, 200, 'ok');
  } catch (err) {
    placeholderLine('error', 'orders', 'Order failed', err);
    nginxLine(
      'error',
      `connect() failed (111: Connection refused) while connecting to upstream, ${request(req)}, upstream: "${UPSTREAM}${req.url}"`,
    );
    send(res, 500, 'error');
  }
}

function boom(req, res) {
  send(res, 500, 'boom');
  orders.dispatch('MEER-MUG');
}

function notFound(req, res) {
  placeholderLine('warn', 'http', `Not found ${req.url}`);
  nginxLine('error', `open() "/usr/share/nginx/html${req.url}" failed (2: No such file or directory), ${request(req)}`);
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

process.on('uncaughtException', (err) => {
  placeholderLine('fatal', 'process', 'Uncaught exception', err);
  nginxLine('crit', `worker uncaught exception: ${err.message}`);
});

http.createServer(handle).listen(PORT, () => {
  placeholderLine('info', 'server', `demo custom started on port ${PORT}`);
  nginxLine('notice', `start worker process ${process.pid}`);
});

if (process.env.DEMO_AUTO_LOG === 'true') {
  autoLog.start();
}
