import { api } from '../api';
import { Err, formData, nice, State, useGet, useSave } from '../ui';

const LEVEL = ['Low', 'Medium', 'High'];
const shown = (v: unknown) => (v === null || v === undefined || v === '' ? 'none' : String(v));

/** Key results, pace, risks, evidence and history of one goal. */
export default function GoalTracking({ goalId }: { goalId: string }) {
  const q = useGet(`/goals/${goalId}/tracking`);
  const run = useSave(({ path, method, body }: { path: string; method: string; body?: unknown }) => api(`/goals/${goalId}${path}`, method, body));
  const add = (path: string, body: (f: any) => unknown) => (e: React.FormEvent<HTMLFormElement>) => {
    const form = e.currentTarget;
    run.mutate({ path, method: 'POST', body: body(formData(e)) }, { onSuccess: () => form.reset() });
  };
  const t = q.data;
  if (!t) return <State q={q} />;
  const f = t.forecast;
  return (
    <div className="panel">
      <p><strong>Pace:</strong> <span className="tag">{nice(f.state)}</span> {f.projectedFinish && `Finish at this pace: ${f.projectedFinish}`}</p>
      {f.notes.map((n: string) => <p key={n} className="muted">{n}</p>)}

      <strong>Key results</strong>
      <p className="muted">With key results, the goal's progress is their average.</p>
      <ul className="list">{t.keyResults.map((k: any) => (
        <li key={k.id} className="row">
          <span style={{ flex: 1 }}>{k.title} <span className="muted">from {k.startValue} to {k.targetValue} {k.unit}</span></span>
          <input type="number" step="any" style={{ width: '7rem' }} defaultValue={k.currentValue} key={k.currentValue} aria-label={`Current value: ${k.title}`}
            onBlur={(e) => e.target.value !== '' && Number(e.target.value) !== Number(k.currentValue) && run.mutate({ path: `/key-results/${k.id}`, method: 'PUT', body: { ...k, currentValue: Number(e.target.value) } })} />
          <button className="link danger" onClick={() => run.mutate({ path: `/key-results/${k.id}`, method: 'DELETE' })}>Remove</button>
        </li>
      ))}</ul>
      <form className="row" onSubmit={add('/key-results', (v) => ({ title: v.title, unit: v.unit || null, startValue: Number(v.start ?? 0), targetValue: Number(v.target), currentValue: Number(v.start ?? 0) }))}>
        <input name="title" required placeholder="Measurable result" aria-label="Key result" />
        <input name="start" type="number" step="any" placeholder="Start (0)" aria-label="Starting value" style={{ width: '7rem' }} />
        <input name="target" type="number" step="any" required placeholder="Target" aria-label="Target value" style={{ width: '7rem' }} />
        <input name="unit" placeholder="Unit" aria-label="Unit" style={{ width: '6rem' }} />
        <button>Add</button>
      </form>

      <p><strong>Risks</strong></p>
      <ul className="list">{t.risks.map((r: any) => (
        <li key={r.id} className="row">
          <input type="checkbox" checked={r.closed} aria-label={`Closed: ${r.title}`} onChange={(e) => run.mutate({ path: `/risks/${r.id}`, method: 'PUT', body: { ...r, closed: e.target.checked } })} />
          <span style={{ flex: 1, textDecoration: r.closed ? 'line-through' : undefined }}>{r.title}{r.response && <span className="muted"> · {r.response}</span>}</span>
          <span className="tag">{LEVEL[r.likelihood - 1]} chance, {LEVEL[r.impact - 1].toLowerCase()} impact</span>
          <button className="link danger" onClick={() => run.mutate({ path: `/risks/${r.id}`, method: 'DELETE' })}>Remove</button>
        </li>
      ))}</ul>
      <form className="row" onSubmit={add('/risks', (v) => ({ title: v.title, likelihood: Number(v.likelihood), impact: Number(v.impact), response: v.response || null, closed: false }))}>
        <input name="title" required placeholder="What could stop this?" aria-label="Risk" />
        <select name="likelihood" defaultValue="2" aria-label="Chance">{LEVEL.map((l, i) => <option key={l} value={i + 1}>{l} chance</option>)}</select>
        <select name="impact" defaultValue="2" aria-label="Impact">{LEVEL.map((l, i) => <option key={l} value={i + 1}>{l} impact</option>)}</select>
        <input name="response" placeholder="What will you do?" aria-label="Response" />
        <button>Add</button>
      </form>

      <p><strong>Evidence</strong></p>
      <ul className="list">{t.evidence.map((e: any) => (
        <li key={e.id} className="row">
          <span style={{ flex: 1 }}>{e.note} {e.link && <a href={e.link} target="_blank" rel="noreferrer noopener">Open</a>}</span>
          <span className="muted">{new Date(e.at).toLocaleDateString()}</span>
          <button className="link danger" onClick={() => run.mutate({ path: `/evidence/${e.id}`, method: 'DELETE' })}>Remove</button>
        </li>
      ))}</ul>
      <form className="row" onSubmit={add('/evidence', (v) => ({ note: v.note, link: v.link || null }))}>
        <input name="note" required placeholder="What shows progress?" aria-label="Evidence" />
        <input name="link" type="url" placeholder="Link (optional)" aria-label="Evidence link" />
        <button>Add</button>
      </form>

      <details><summary>History ({t.history.length})</summary>
        <ul className="list">{t.history.map((h: any, i: number) => (
          <li key={i}><span className="muted">{new Date(h.at).toLocaleString()}</span> {Object.entries<any>(JSON.parse(h.changes)).filter(([k]) => k !== 'parent_id')
            .map(([k, [was, now]]) => `${nice(k.toUpperCase())}: ${shown(was)} → ${shown(now)}`).join('; ') || 'Moved under another goal'}</li>
        ))}</ul>
      </details>
      <Err e={run.error} />
    </div>
  );
}
