import '@testing-library/jest-dom/vitest';
import { cleanup } from '@testing-library/react';
import { afterEach, vi } from 'vitest';

function createMemoryStorage() {
  let store = new Map();
  return {
    get length() {
      return store.size;
    },
    clear() {
      store = new Map();
    },
    getItem(key) {
      return store.has(String(key)) ? store.get(String(key)) : null;
    },
    key(index) {
      return Array.from(store.keys())[index] ?? null;
    },
    removeItem(key) {
      store.delete(String(key));
    },
    setItem(key, value) {
      store.set(String(key), String(value));
    },
  };
}

// Node 25+ defines globalThis.localStorage as an unconfigured getter returning undefined,
// which prevents Vitest 2 from copying jsdom's Storage onto globalThis.
if (typeof globalThis.localStorage === 'undefined') {
  const storage =
    typeof window !== 'undefined' && window.localStorage
      ? window.localStorage
      : createMemoryStorage();
  Object.defineProperty(globalThis, 'localStorage', {
    value: storage,
    configurable: true,
    writable: true,
  });
}

if (!globalThis.URL.createObjectURL) {
  globalThis.URL.createObjectURL = vi.fn(() => 'blob:mock-image-url');
}
if (!globalThis.URL.revokeObjectURL) {
  globalThis.URL.revokeObjectURL = vi.fn();
}

window.alert = vi.fn();

afterEach(() => {
  cleanup();
  localStorage.clear();
  vi.clearAllMocks();
});
