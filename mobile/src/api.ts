import { keepToken, savedToken } from './push';
import { clearAll, loadSession, queue, recall, remember, saveSession, Session, setQueue } from './store';

let session: Session | null = null;
let onSignedOut = () => {};

export async function restore(signedOut: () => void) {
  onSignedOut = signedOut;
  session = await loadSession();
  return !!session;
}

/** Plain http is accepted only for a development server on the local network. */
export function checkServer(url: string): string {
  const clean = url.trim().replace(/\/+$/, '');
  if (/^https:\/\/\S+$/.test(clean) || /^http:\/\/(localhost|10\.|192\.168\.|172\.(1[6-9]|2\d|3[01])\.)[\w.]*(:\d+)?$/.test(clean)) return clean;
  throw new Error('Use an https:// address (http is allowed only on your local network)');
}

export async function signIn(server: string, email: string, password: string) {
  const base = checkServer(server);
  const r = await fetch(base + '/api/auth/login', {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email, password }),
  });
  const body = await r.json().catch(() => null);
  if (!r.ok) throw new Error(body?.error ?? `Sign-in failed (${r.status})`);
  session = { server: base, accessToken: body.accessToken, refreshToken: body.refreshToken };
  await saveSession(session);
}

export async function register(server: string, email: string, password: string, displayName: string) {
  const base = checkServer(server);
  const r = await fetch(base + '/api/auth/register', {
    method: 'POST', headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify({ email, password, displayName, timezone: Intl.DateTimeFormat().resolvedOptions().timeZone }),
  });
  if (!r.ok) throw new Error(await errorText(r));
  const body = await r.json();
  session = { server: base, accessToken: body.accessToken, refreshToken: body.refreshToken };
  await saveSession(session);
}

export async function forgot(server: string, email: string) {
  const r = await fetch(checkServer(server) + '/api/auth/forgot', {
    method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ email }),
  });
  if (!r.ok) throw new Error(await errorText(r));
}

export async function signOut() {
  if (session) {
    // Stop this device receiving the account's notifications.
    const address = await savedToken();
    // No retry: a refused token leads back here through refresh(), which would then wait on itself.
    if (address) await send('/notifications/targets/remove', 'POST', JSON.stringify({ kind: 'EXPO', address }), undefined, false).catch(() => {});
    await keepToken(null);
    await fetch(session.server + '/api/auth/logout', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: session.refreshToken }),
    }).catch(() => {});
  }
  session = null;
  await clearAll();
  onSignedOut();
}

let refreshing: Promise<boolean> | null = null;
function refresh() {
  refreshing ??= (async () => {
    if (!session) return false;
    const r = await fetch(session.server + '/api/auth/refresh', {
      method: 'POST', headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ refreshToken: session.refreshToken }),
    });
    if (r.ok) {
      const t = await r.json();
      session = { server: session.server, accessToken: t.accessToken, refreshToken: t.refreshToken };
      await saveSession(session);
    } else if (r.status === 401) await signOut();
    return r.ok;
  })().finally(() => { refreshing = null; });
  return refreshing;
}

async function send(path: string, method: string, body?: string, key?: string, retry = true): Promise<Response> {
  if (!session) throw new Error('Signed out');
  const headers: Record<string, string> = { Authorization: `Bearer ${session.accessToken}` };
  if (body) headers['Content-Type'] = 'application/json';
  if (key) headers['Idempotency-Key'] = key;
  const r = await fetch(session.server + '/api' + path, { method, headers, body });
  if (r.status === 401 && retry && (await refresh())) return send(path, method, body, key, false);
  return r;
}

const errorText = async (r: Response) => (await r.json().catch(() => null))?.error ?? `Request failed (${r.status})`;
const newKey = () => `${Date.now().toString(36)}-${Math.random().toString(36).slice(2, 12)}`;

export async function get<T>(path: string): Promise<{ data: T; saved: boolean }> {
  let r: Response;
  try {
    r = await send(path, 'GET');
  } catch (e) {
    const copy = await recall(path);
    if (copy !== null) return { data: JSON.parse(copy), saved: true };
    throw new Error('You are offline and this has not been loaded before');
  }
  if (!r.ok) throw new Error(await errorText(r));
  const text = await r.text();
  await remember(path, text);
  return { data: JSON.parse(text), saved: false };
}

/** Sends a change, or queues it when the server cannot be reached. */
export async function change(path: string, method: 'POST' | 'PUT' | 'PATCH' | 'DELETE', data?: unknown): Promise<'sent' | 'queued'> {
  const body = data === undefined ? undefined : JSON.stringify(data);
  const key = newKey();
  let r: Response;
  try {
    r = await send(path, method, body, key);
  } catch {
    await setQueue([...(await queue()), { id: key, path, method, body }]);
    return 'queued';
  }
  if (!r.ok) throw new Error(await errorText(r));
  return 'sent';
}

/** A request whose answer is needed now, so it is not queued when offline. */
export async function request<T = any>(path: string, data?: unknown): Promise<T> {
  const r = await send(path, 'POST', data === undefined ? undefined : JSON.stringify(data), newKey()).catch(() => null);
  if (!r) throw new Error('You are offline');
  if (!r.ok) throw new Error(await errorText(r));
  const text = await r.text();
  return (text ? JSON.parse(text) : null) as T;
}

let flushing = false;
export async function flush() {
  if (flushing) return;
  flushing = true;
  try {
    for (const c of (await queue()).filter((x) => !x.error)) {
      const r = await send(c.path, c.method, c.body, c.id).catch(() => null);
      if (!r || r.status === 425 || r.status === 401 || r.status >= 500) break;
      const error = r.ok ? undefined : await errorText(r);
      const rest = await queue();
      await setQueue(error ? rest.map((x) => (x.id === c.id ? { ...x, error } : x)) : rest.filter((x) => x.id !== c.id));
    }
  } finally {
    flushing = false;
  }
}
