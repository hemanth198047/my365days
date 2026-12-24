import { useGet } from '../ui';

export default function Scores() {
  const q = useGet<any[]>('/scores');
  return (
    <>
      <h2>Last 28 days</h2>
      <div className="stats">{q.data?.map((s) => <div key={s.name} title={s.basis}>
        <b>{s.value == null ? '—' : `${s.value}%`}</b><span>{s.name}</span>
        <small className="muted">{s.value == null ? 'Nothing recorded yet' : s.basis}</small></div>)}</div>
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
