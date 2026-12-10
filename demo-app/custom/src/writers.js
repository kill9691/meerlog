'use strict';

const fs = require('node:fs');
const path = require('node:path');

const LOG_DIR = process.env.LOG_DIR || '/logs';
const PLACEHOLDER_FILE = path.join(LOG_DIR, 'custom-placeholder', 'app.log');
const REGEX_FILE = path.join(LOG_DIR, 'custom-regex', 'error.log');

const LEVEL_LETTERS = { debug: 'D', info: 'I', warn: 'W', error: 'E', fatal: 'F' };

fs.mkdirSync(path.dirname(PLACEHOLDER_FILE), { recursive: true });
fs.mkdirSync(path.dirname(REGEX_FILE), { recursive: true });

let nextConnection = 0;

function pad(value, width = 2) {
  return String(value).padStart(width, '0');
}

function localDateTime(now) {
  const date = `${now.getFullYear()}/${pad(now.getMonth() + 1)}/${pad(now.getDate())}`;
  const time = `${pad(now.getHours())}:${pad(now.getMinutes())}:${pad(now.getSeconds())}`;
  return `${date} ${time}`;
}

function placeholderLine(level, logger, message, err) {
  const now = new Date();
  const head = `${localDateTime(now)}.${pad(now.getMilliseconds(), 3)}`;
  let line = `${head} | ${LEVEL_LETTERS[level]} | ${logger} | ${message}\n`;
  if (err) {
    line += `${err.stack}\n`;
  }
  fs.appendFileSync(PLACEHOLDER_FILE, line);
}

function nginxLine(level, message) {
  nextConnection += 1;
  const pid = process.pid;
  const line = `${localDateTime(new Date())} [${level}] ${pid}#${pid}: *${nextConnection} ${message}\n`;
  fs.appendFileSync(REGEX_FILE, line);
}

module.exports = { placeholderLine, nginxLine };
