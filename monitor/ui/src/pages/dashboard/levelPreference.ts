const STORAGE_KEY = 'dashboard.hiddenLevels';
const DEFAULT_HIDDEN = ['INFO', 'DEBUG'];

function isStringList(value: unknown): value is string[] {
  return Array.isArray(value) && value.every((item) => typeof item === 'string');
}

export function readHiddenLevels() {
  try {
    const stored = localStorage.getItem(STORAGE_KEY);
    if (stored === null) {
      return DEFAULT_HIDDEN;
    }
    const parsed: unknown = JSON.parse(stored);
    if (isStringList(parsed)) {
      return parsed;
    }
    return DEFAULT_HIDDEN;
  } catch {
    return DEFAULT_HIDDEN;
  }
}

export function storeHiddenLevels(levels: string[]) {
  try {
    localStorage.setItem(STORAGE_KEY, JSON.stringify(levels));
  } catch {
    return;
  }
}
