import { createElement, Fragment, type ReactNode, useSyncExternalStore } from 'react';
import { en } from './messages/en';
import { ko } from './messages/ko';
import type { Message, MessageKey, Translation } from './messages/types';

const MESSAGES: Record<string, Translation> = { en, ko };
const DEFAULT_LANGUAGE = 'en';
const STORAGE_KEY = 'language';
const PLACEHOLDER = /\{(\w+)\}/g;
const PLACEHOLDER_SPLITTER = /\{(\w+)\}/;

export type Language = keyof typeof MESSAGES;
export type Values = Record<string, string | number>;

const listeners = new Set<() => void>();
let current = detectLanguage();
applyToDocument();

export const LANGUAGES = Object.entries(MESSAGES).map(([code, messages]) => ({
  code,
  name: pick(messages['language.name']),
}));

export function getLanguage() {
  return current;
}

export function setLanguage(language: string) {
  if (!isLanguage(language) || language === current) {
    return;
  }
  current = language;
  storeLanguage(language);
  applyToDocument();
  listeners.forEach((listener) => listener());
}

export function useLanguage() {
  return useSyncExternalStore(subscribe, getLanguage);
}

export function t(key: MessageKey, values: Values = {}) {
  return pick(MESSAGES[current][key], values.count).replace(PLACEHOLDER, (placeholder, name) =>
    formatValue(values[name], placeholder),
  );
}

export function tOrEmpty(key: MessageKey | '') {
  if (key === '') {
    return '';
  }
  return t(key);
}

export function tNodes(key: MessageKey, nodes: Record<string, ReactNode>, count?: number) {
  const parts = pick(MESSAGES[current][key], count).split(PLACEHOLDER_SPLITTER);
  const children = parts.map((part, index) => {
    if (index % 2 === 1) {
      return nodes[part];
    }
    return part;
  });
  return createElement(Fragment, null, ...children);
}

function subscribe(listener: () => void) {
  listeners.add(listener);
  return () => listeners.delete(listener);
}

function isLanguage(value: unknown): value is Language {
  return typeof value === 'string' && Object.hasOwn(MESSAGES, value);
}

function detectLanguage(): Language {
  const stored = readStoredLanguage();
  if (isLanguage(stored)) {
    return stored;
  }
  const preferred = readBrowserLanguages()
    .map((tag) => tag.split('-')[0].toLowerCase())
    .find(isLanguage);
  return preferred ?? DEFAULT_LANGUAGE;
}

function readStoredLanguage() {
  try {
    return localStorage.getItem(STORAGE_KEY);
  } catch {
    return null;
  }
}

function storeLanguage(language: Language) {
  try {
    localStorage.setItem(STORAGE_KEY, language);
  } catch {
    return;
  }
}

function readBrowserLanguages(): readonly string[] {
  return globalThis.navigator?.languages ?? [];
}

function applyToDocument() {
  if (typeof document === 'undefined') {
    return;
  }
  document.documentElement.lang = current;
  document.title = t('app.name');
}

function pick(message: Message, count?: string | number) {
  if (typeof message === 'string') {
    return message;
  }
  if (typeof count === 'number') {
    return message[new Intl.PluralRules(current).select(count)] ?? message.other;
  }
  return message.other;
}

function formatValue(value: string | number | undefined, placeholder: string) {
  if (typeof value === 'number') {
    return value.toLocaleString(current);
  }
  return value ?? placeholder;
}
