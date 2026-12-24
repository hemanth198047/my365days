/** Saved copies of what was read, and a queue of changes made without a connection. Cleared on sign-out. */
const CACHE = 'my365.cache:';
const QUEUE = 'my365.queue';

export interface Change { id: string; path: string; method: string; body?: string; error?: string }

/** Changes that are safe to send later. Sign-in, uploads, AI and account actions are never queued. */
const QUEUEABLE = [/^\/days\/[\d-]+\/progress$/, /^\/tasks(\/|$)/, /^\/daily\//, /^\/modules\/records\//, /^\/family\/items(\/|$)/, /^\/finance\/entries$/];
const NOT_CACHED = [/^\/account\//, /^\/ai\/context/];

export const queueable = (path: string) => QUEUEABLE.some((r) => r.test(path));

export function remember(path: string, text: string) {
  if (NOT_CACHED.some((r) => r.test(path)) || text.length > 300_000) return;
  try { localStorage.setItem(CACHE + path, text); } catch { /* storage full or blocked: work without the copy */ }
}
export function recall(path: string): string | null {
  try { return localStorage.getItem(CACHE + path); } catch { return null; }
}

export function queue(): Change[] {
  try { return JSON.parse(localStorage.getItem(QUEUE) ?? '[]'); } catch { return []; }
}
export function setQueue(changes: Change[]) {
  localStorage.setItem(QUEUE, JSON.stringify(changes));
  window.dispatchEvent(new Event('queue'));
}
export const enqueue = (c: Omit<Change, 'id'>) => setQueue([...queue(), { ...c, id: crypto.randomUUID() }]);

export function forget() {
  try {
    Object.keys(localStorage).filter((k) => k.startsWith(CACHE) || k === QUEUE).forEach((k) => localStorage.removeItem(k));
  } catch { /* nothing stored */ }
}
