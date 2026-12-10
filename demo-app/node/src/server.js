'use strict';

const http = require('node:http');
const routes = require('./routes');
const autoLog = require('./autoLog');
const log = require('./log').forModule('server');

const PORT = Number(process.env.PORT || 8083);

process.on('uncaughtException', (err) => {
  log.fatal('처리 못 한 예외 uncaught exception', err);
});

http.createServer(routes.handle).listen(PORT, () => {
  log.info(`demo node started on port ${PORT}`);
});

if (process.env.DEMO_AUTO_LOG === 'true') {
  autoLog.start();
}
