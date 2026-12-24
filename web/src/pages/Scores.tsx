import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

export default function Scores() {
  const q = useGet<any[]>('/scores');
  const save = useSave((s: any) => api('/scores', 'PUT', { name: s.name, shown: s.shown, target: s.target }));
  return (
    <>
      <h2>Last 28 days</h2>
      <div className="stats">{q.data?.filter((s) => s.shown).map((s) => <div key={s.name} title={s.basis}>
        <b>{s.value == null ? '—' : `${s.value}%`}</b><span>{s.name}</span>
        <small className="muted">{s.value == null ? 'Nothing recorded yet' : s.basis}{s.target && ` · your target ${s.target}%`}</small></div>)}</div>
      <details className="panel"><summary>Choose measures and targets</summary>
        <ul className="list">{q.data?.map((s) => <li key={s.name} className="row">
          <label className="row" style={{ flex: 1 }}><input type="checkbox" checked={s.shown} onChange={(e) => save.mutate({ ...s, shown: e.target.checked })} />{s.name}</label>
          <input type="number" min={1} max={100} placeholder="Target %" aria-label={`Target for ${s.name}`} defaultValue={s.target ?? ''} style={{ width: '7rem' }}
            onBlur={(e) => { const target = e.target.value ? Number(e.target.value) : null; if (target !== s.target) save.mutate({ ...s, target }); }} />
        </li>)}</ul>
        <Err e={save.error} />
      </details>
    </>
  );
}

/** Simple bars with a text value on each, so the chart reads without colour or hover. */
export function Bars({ title, rows, format }: { title: string; rows: { label: string; value: number }[]; format: (n: number) => string }) {
  const max = Math.max(1, ...rows.map((r) => Math.abs(r.value)));
  if (rows.every((r) => !r.value)) return null;
  return (
    <figure className="bars">
      <figcaption><strong>{title}</strong></figcaption>
      {rows.map((r) => <div key={r.label}><span>{r.label}</span>
        <span className="track"><i className={r.value < 0 ? 'negative' : ''} style={{ width: `${(100 * Math.abs(r.value)) / max}%` }} /></span>
        <span>{format(r.value)}</span></div>)}
    </figure>
  );
}
