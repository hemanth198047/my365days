import { useState } from 'react';
import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

const NAMES: Record<string, { name: string; brings: string; backup?: string }> = {
  GOOGLE: { name: 'Google', brings: 'Calendar events and Tasks', backup: 'Back up to Drive' },
  MICROSOFT: { name: 'Microsoft', brings: 'Outlook calendar and To Do', backup: 'Back up to OneDrive' },
  TODOIST: { name: 'Todoist', brings: 'Open tasks' },
  NOTION: { name: 'Notion', brings: 'Titles of the pages you share, as tasks' },
};

export default function Services() {
  const q = useGet<any[]>('/connections');
  const [message, setMessage] = useState('');
  const connect = useSave(async (id: string) => { location.assign((await api(`/connections/${id}/start`, 'POST')).url); });
  const pull = useSave(async (id: string) => {
    const r = await api(`/connections/${id}/import`, 'POST');
    setMessage(`${r.events} events and ${r.tasks} new tasks imported.`);
  });
  const backup = useSave(async (id: string) => { await api(`/connections/${id}/backup`, 'POST'); setMessage('Backup saved.'); });
  const push = useSave(async (id: string) => { const r = await api(`/connections/${id}/push`, 'POST'); setMessage(`${r.added} blocks of the next 7 days added to your calendar.`); });
  const drop = useSave((id: string) => api(`/connections/${id}`, 'DELETE'));
  return (
    <>
      <h2>Other services</h2>
      <p className="muted">Imports only read from the service; your calendar changes only when you press Send plan. Apple Calendar has no direct connection: use the subscription address or .ics files.</p>
      <ul className="list">{q.data?.map((c) => <li key={c.id} className="row">
        <span style={{ flex: 1 }}><strong>{NAMES[c.id].name}</strong> <span className="muted">{NAMES[c.id].brings}</span></span>
        {!c.available && <span className="tag">not set up on this server</span>}
        {c.available && !c.connected && <button onClick={() => connect.mutate(c.id)}>Connect</button>}
        {c.available && c.connected && <>
          <button onClick={() => pull.mutate(c.id)} disabled={pull.isPending}>Import now</button>
          {NAMES[c.id].backup && <button onClick={() => push.mutate(c.id)} disabled={push.isPending}>Send plan to calendar</button>}
          {NAMES[c.id].backup && <button onClick={() => backup.mutate(c.id)}>{NAMES[c.id].backup}</button>}
        </>}
        {c.connected && <button className="link danger" onClick={() => confirm('Disconnect and remove imported events?') && drop.mutate(c.id)}>Disconnect</button>}
      </li>)}</ul>
      {message && <p role="status">{message}</p>}
      <Err e={q.error || connect.error || pull.error || backup.error || push.error || drop.error} />
    </>
  );
}
