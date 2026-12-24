import { enqueue, forget, queue, queueable, recall, remember, setQueue } from './offline';

const KEY = 'my365.tokens';
type Tokens = { accessToken: string; refreshToken: string };

const read = (): Tokens | null => {
  try { return JSON.parse(localStorage.getItem(KEY) ?? 'null'); } catch { return null; }
};
export const signedIn = () => !!read();
export const setTokens = (t: Tokens | null) => {
  if (t) localStorage.setItem(KEY, JSON.stringify(t)); else { localStorage.removeItem(KEY); forget(); }
  window.dispatchEvent(new Event('auth'));
};

let refreshing: Promise<boolean> | null = null;
function refresh() {
  refreshing ??= (async () => {
    const t = read();
    if (!t) return false;
    const r = await fetch('/api/auth/refresh', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: t.refreshToken }),
    });
    if (r.ok) setTokens(await r.json()); else if (r.status === 401) setTokens(null);
    return r.ok;
  })().finally(() => { refreshing = null; });
  return refreshing;
}

export class HttpError extends Error {
  constructor(message: string, public status: number) { super(message); }
}

export async function raw(path: string, init: RequestInit = {}, retry = true): Promise<Response> {
  const t = read();
  const headers = new Headers(init.headers);
  if (t) headers.set('Authorization', `Bearer ${t.accessToken}`);
  if (typeof init.body === 'string') headers.set('Content-Type', 'application/json');
  const r = await fetch('/api' + path, { ...init, headers });
  if (r.status === 401 && retry && t && (await refresh())) return raw(path, init, false);
  if (!r.ok) {
    const body = await r.json().catch(() => null);
    throw new HttpError(body?.error ?? `Request failed (${r.status})`, r.status);
  }
  return r;
}

/** fetch throws a TypeError only when the server cannot be reached. */
const offline = (e: unknown) => e instanceof TypeError;

export async function api<T = any>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const payload = body === undefined ? undefined : JSON.stringify(body);
  let text: string;
  try {
    text = await (await raw(path, { method, body: payload })).text();
    if (method === 'GET') remember(path, text);
  } catch (e) {
    if (!offline(e)) throw e;
    const saved = method === 'GET' ? recall(path) : null;
    if (saved !== null) text = saved;
    else if (method !== 'GET' && queueable(path)) { enqueue({ path, method, body: payload }); return { queued: true } as T; }
    else throw new Error('You are offline, and this needs a connection');
  }
  return (text ? JSON.parse(text) : undefined) as T;
}

let flushing = false;
/** Sends queued changes in order. A refused change is kept and shown; a lost connection stops the run. */
export async function flush(): Promise<number> {
  if (flushing) return 0;
  flushing = true;
  let sent = 0;
  try {
    for (const c of queue().filter((x) => !x.error)) {
      try {
        const r = await raw(c.path, { method: c.method, body: c.body, headers: { 'Idempotency-Key': c.id } });
        if (r.status === 425) break;
        sent++;
        setQueue(queue().filter((x) => x.id !== c.id));
      } catch (e) {
        if (e instanceof HttpError && e.status !== 425 && e.status !== 401 && e.status < 500) {
          setQueue(queue().map((x) => (x.id === c.id ? { ...x, error: e.message } : x)));
        } else break;
      }
    }
  } finally {
    flushing = false;
  }
  return sent;
}

export async function signOut() {
  const t = read();
  if (t) await api('/auth/logout', 'POST', { refreshToken: t.refreshToken }).catch(() => {});
  setTokens(null);
}

export async function download(path: string, fallback: string) {
  const r = await raw(path);
  const name = /filename="([^"]+)"/.exec(r.headers.get('Content-Disposition') ?? '')?.[1] ?? fallback;
  const a = document.createElement('a');
  a.href = URL.createObjectURL(await r.blob());
  a.download = name;
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 1000);
}
