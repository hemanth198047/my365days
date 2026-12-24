import { useEffect } from 'react';
import { api } from './api';
import { useGet, useSave } from './ui';
import { useNow } from './pages/Today';

/** Shows due reminders and, while the app is open, raises browser notifications within the daily limit. */
export default function Reminders() {
  const q = useGet('/reminders');
  const snooze = useSave((key: string) => api('/reminders/snooze', 'POST', { key, minutes: 60 }));
  const tick = useNow(60_000);
  useEffect(() => { void q.refetch(); }, [tick]);
  useEffect(() => {
    const d = q.data;
    if (!d || d.quiet || !('Notification' in window) || Notification.permission !== 'granted') return;
    try {
      const day = new Date().toDateString();
      const saved = JSON.parse(localStorage.getItem('my365.notified') ?? '{}');
      const sent: string[] = saved.day === day ? saved.keys : [];
      for (const item of d.items) {
        if (sent.includes(item.key) || sent.length >= d.maxPerDay) continue;
        new Notification('My365Days', { body: item.text, tag: item.key });
        sent.push(item.key);
      }
      localStorage.setItem('my365.notified', JSON.stringify({ day, keys: sent }));
    } catch { /* notifications are a convenience */ }
  }, [q.data]);
  if (!q.data?.items.length) return null;
  return (
    <details className="panel">
      <summary>{q.data.items.length} reminder{q.data.items.length > 1 ? 's' : ''}</summary>
      <ul className="list">{q.data.items.map((i: any) => (
        <li key={i.key} className="row"><span style={{ flex: 1 }}>{i.text}</span><button className="link" onClick={() => snooze.mutate(i.key)}>Snooze 1 hour</button></li>
      ))}</ul>
    </details>
  );
}
