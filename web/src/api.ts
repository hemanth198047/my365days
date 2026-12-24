const KEY = 'my365.tokens';
type Tokens = { accessToken: string; refreshToken: string };

const read = (): Tokens | null => {
  try { return JSON.parse(localStorage.getItem(KEY) ?? 'null'); } catch { return null; }
};
export const signedIn = () => !!read();
export const setTokens = (t: Tokens | null) => {
  if (t) localStorage.setItem(KEY, JSON.stringify(t)); else localStorage.removeItem(KEY);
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

export async function raw(path: string, init: RequestInit = {}, retry = true): Promise<Response> {
  const t = read();
  const headers = new Headers(init.headers);
  if (t) headers.set('Authorization', `Bearer ${t.accessToken}`);
  if (typeof init.body === 'string') headers.set('Content-Type', 'application/json');
  const r = await fetch('/api' + path, { ...init, headers });
  if (r.status === 401 && retry && t && (await refresh())) return raw(path, init, false);
  if (!r.ok) {
    const body = await r.json().catch(() => null);
    throw new Error(body?.error ?? `Request failed (${r.status})`);
  }
  return r;
}

export async function api<T = any>(path: string, method = 'GET', body?: unknown): Promise<T> {
  const r = await raw(path, { method, body: body === undefined ? undefined : JSON.stringify(body) });
  const text = await r.text();
  return (text ? JSON.parse(text) : undefined) as T;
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
