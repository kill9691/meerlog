'use strict';

const fs = require('node:fs');
const path = require('node:path');
const pino = require('pino');
const winston = require('winston');

const LOG_DIR = process.env.LOG_DIR || '/logs';
const PINO_FILE = path.join(LOG_DIR, 'node-pino', 'app.log');
const WINSTON_FILE = path.join(LOG_DIR, 'node-winston', 'app.log');

fs.mkdirSync(path.dirname(PINO_FILE), { recursive: true });
fs.mkdirSync(path.dirname(WINSTON_FILE), { recursive: true });

const pinoLogger = pino(
  { name: 'node-pino', level: 'debug' },
  pino.destination({ dest: PINO_FILE, sync: true }),
);

const winstonLogger = winston.createLogger({
  level: 'debug',
  defaultMeta: { service: 'node-winston' },
  format: winston.format.combine(
    winston.format.errors({ stack: true }),
    winston.format.timestamp(),
    winston.format.json(),
  ),
  transports: [new winston.transports.File({ filename: WINSTON_FILE })],
});

function forModule(moduleName) {
  const pinoChild = pinoLogger.child({ module: moduleName });
  const winstonChild = winstonLogger.child({ module: moduleName });
  return {
    debug(message, fields = {}) {
      pinoChild.debug(fields, message);
      winstonChild.debug(message, fields);
    },
    info(message, fields = {}) {
      pinoChild.info(fields, message);
      winstonChild.info(message, fields);
    },
    warn(message, fields = {}) {
      pinoChild.warn(fields, message);
      winstonChild.warn(message, fields);
    },
    error(message, err, fields = {}) {
      pinoChild.error({ ...fields, err }, message);
      winstonChild.error(message, err);
    },
    fatal(message, err) {
      pinoChild.fatal({ err }, message);
      winstonChild.error(message, err);
    },
  };
}

module.exports = { forModule };
