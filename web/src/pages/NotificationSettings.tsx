import ReminderKinds from './ReminderKinds';
import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

const bytes = (key: string) => Uint8Array.from(atob(key.replace(/-/g, '+').replace(/_/g, '/')), (c) => c.charCodeAt(0));

export default function NotificationSettings() {
  const q = useGet('/notifications');
  const verify = useSave(() => api('/notifications/verify-email', 'POST'));
  const prefer = useSave((emailReminders: boolean) => api('/notifications', 'PUT', { emailReminders }));
  const push = useSave(async (on: boolean) => {
    if (!('serviceWorker' in navigator) || !('PushManager' in window)) throw new Error('This browser does not support push notifications');
    const worker = await navigator.serviceWorker.getRegistration();
    if (!worker) throw new Error('Push works in the installed or production web app, not in development');
    if (on) {
      if ((await Notification.requestPermission()) !== 'granted') throw new Error('Notifications are blocked for this site');
      const sub = await worker.pushManager.subscribe({ userVisibleOnly: true, applicationServerKey: bytes(q.data.publicKey) });
      await api('/notifications/targets', 'POST', { kind: 'WEB', address: sub.endpoint });
    } else {
      const sub = await worker.pushManager.getSubscription();
      if (!sub) return;
      await api('/notifications/targets/remove', 'POST', { kind: 'WEB', address: sub.endpoint });
      await sub.unsubscribe();
    }
  });
  const s = q.data;
  if (!s) return null;
  return (
    <>
      <h2>Notifications</h2>
      <ReminderKinds />
      {!s.email && <p className="muted">Email is not set up on this server.</p>}
      {s.email && !s.verified && <div className="row"><span>Your email address is not confirmed.</span><button onClick={() => verify.mutate()}>Send confirmation link</button>{verify.isSuccess && <span role="status">Sent.</span>}</div>}
      {s.email && <label className="row"><input type="checkbox" checked={s.emailReminders} disabled={!s.verified} onChange={(e) => prefer.mutate(e.target.checked)} /> Email me reminders</label>}
      {s.webPush ? <div className="row"><button onClick={() => push.mutate(true)}>Turn on push for this browser</button><button onClick={() => push.mutate(false)}>Turn off</button>{push.isSuccess && <span role="status">Done.</span>}</div>
        : <p className="muted">Push notifications are not set up on this server.</p>}
      <Err e={verify.error || prefer.error || push.error} />
    </>
  );
}
