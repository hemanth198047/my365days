import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Err, formData, hm, iso, Page, State, useGet, useSave } from '../ui';
import { Block, Timeline } from './Day';

export function useNow(ms = 30_000) {
  const [now, setNow] = useState(new Date());
  useEffect(() => { const t = setInterval(() => setNow(new Date()), ms); return () => clearInterval(t); }, [ms]);
  return now;
}

export default function Today() {
  const now = useNow();
  const day = iso(now);
  const min = now.getHours() * 60 + now.getMinutes();
  const me = useGet('/auth/me');
  const q = useGet<{ stored: boolean; blocks: Block[] }>(`/days/${day}`);
  const daily = useGet(`/daily/${day}`);
  const tasks = useGet<any[]>('/tasks?openOnly=true');
  const blocks = q.data?.blocks ?? [];
  const current = blocks.find((b) => min >= b.startMin && min < b.endMin);
  const next = blocks.find((b) => b.startMin > min);

  /** Stores the day first when needed, then applies the change to the matching block. */
  const act = useSave(async (change: (b: Block) => Partial<Block>) => {
    if (!current) return;
    let block = current;
    if (!q.data!.stored) {
      const stored = await api<{ blocks: Block[] }>(`/days/${day}/materialize`, 'POST');
      block = stored.blocks.find((b) => b.startMin === current.startMin)!;
    }
    await api(`/days/${day}/blocks/${block.id}`, 'PUT', { ...block, ...change(block) });
  });

  const extend = useSave(async () => {
    if (!current) return;
    let id = current.id;
    if (!q.data!.stored) {
      const stored = await api<{ blocks: Block[] }>(`/days/${day}/materialize`, 'POST');
      id = stored.blocks.find((b) => b.startMin === current.startMin)!.id;
    }
    await api(`/days/${day}/blocks/${id}/extend?minutes=15`, 'POST');
  });

  const d = daily.data;
  const priorities = d ? [
    d.primaryPriority, d.sideAction,
    ...(d.tracks ?? []).map((t: any) => t.priorityText && `${t.area}: ${t.priorityText}`), d.familyFocus,
  ].filter(Boolean).slice(0, 3) : [];
  const due = tasks.data?.filter((t) => t.dueDate && t.dueDate <= day) ?? [];
  const greeting = now.getHours() < 12 ? 'Good morning' : now.getHours() < 17 ? 'Good afternoon' : 'Good evening';

  return (
    <Page title={`${greeting}${me.data ? ', ' + me.data.displayName : ''}`}
      actions={<span className="muted">{now.toLocaleString(undefined, { weekday: 'long', day: 'numeric', month: 'long', hour: '2-digit', minute: '2-digit' })}</span>}>
      <State q={q} />
      <section className="panel" aria-live="polite">
        {current ? <>
          <span className="tag">Now · {current.endMin - min} min left</span>
          <h2 style={{ marginTop: '.5rem' }}>{current.activity}</h2>
          <p className="muted">{current.category} · {hm(current.startMin)}–{hm(current.endMin)}</p>
          <div className="row">
            <button className="primary" onClick={() => act.mutate(() => ({ status: 'IN_PROGRESS' }))}>Start</button>
            <button onClick={() => act.mutate((b) => ({ status: 'COMPLETE', actualMin: b.endMin - b.startMin }))}>Complete</button>
            <button onClick={() => act.mutate(() => ({ status: 'SKIPPED', actualMin: 0 }))}>Skip</button>
            <button onClick={() => extend.mutate()}>Extend 15 min</button>
            <Link to="/focus">Focus on this</Link>
            {current.status && <span className="tag">{current.status.toLowerCase().replace('_', ' ')}</span>}
          </div>
          <form className="row" style={{ marginTop: '.5rem' }} onSubmit={(e) => {
            const form = e.currentTarget; const f = formData(e);
            act.mutate(() => ({ actualNote: f.note }), { onSuccess: () => form.reset() });
          }}>
            <input name="note" required placeholder="Note or evidence" aria-label="Note or evidence" />
            <button>Add note</button>
          </form>
          <Err e={act.error || extend.error} />
        </> : <p className="muted">Nothing is scheduled right now.</p>}
        {next && <p className="muted">Next at {hm(next.startMin)}: {next.activity}</p>}
      </section>
      <div className="grid" style={{ alignItems: 'start' }}>
        <section className="panel">
          <h2 style={{ marginTop: 0 }}>Top priorities</h2>
          {priorities.length ? <ol>{priorities.map((p, i) => <li key={i}>{p}</li>)}</ol>
            : <p className="muted">None set for today.</p>}
          <Link to={`/daily?day=${day}`}>Plan and record today</Link>
        </section>
        <section className="panel">
          <h2 style={{ marginTop: 0 }}>Due tasks</h2>
          {due.length ? <ul>{due.slice(0, 8).map((t) => <li key={t.id}>{t.title}</li>)}</ul> : <p className="muted">Nothing due.</p>}
          <Link to="/tasks">All tasks</Link>
        </section>
      </div>
      <h2>Timeline</h2>
      <Timeline day={day} nowMin={min} />
    </Page>
  );
}
