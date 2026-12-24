import { useState } from 'react';

export type Series = { name: string; color: string; values: (number | null)[] };

/** Columns over time with one shared axis. Hover or focus a period for its values; the table below carries the same numbers. */
export function Columns({ title, labels, series, format }: { title: string; labels: string[]; series: Series[]; format: (n: number) => string }) {
  const [at, setAt] = useState<number | null>(null);
  const max = Math.max(1, ...series.flatMap((s) => s.values.map((v) => v ?? 0)));
  if (series.every((s) => s.values.every((v) => !v))) return <figure className="panel chart"><figcaption><strong>{title}</strong></figcaption><p className="muted">Nothing recorded in this period.</p></figure>;
  const w = 600, h = 150, slot = w / labels.length, bar = Math.max(1, Math.min(24, (slot - 4) / series.length - 2));
  const read = at == null ? `Highest: ${format(max)}` : `${labels[at]}: ${series.map((s) => `${series.length > 1 ? `${s.name} ` : ''}${s.values[at] == null ? 'no data' : format(s.values[at]!)}`).join(', ')}`;
  return (
    <figure className="panel chart">
      <figcaption><strong>{title}</strong>
        {series.length > 1 && <span className="legend">{series.map((s) => <span key={s.name}><i style={{ background: s.color }} />{s.name}</span>)}</span>}
      </figcaption>
      <div className="muted" aria-live="polite">{read}</div>
      <svg viewBox={`0 0 ${w} ${h + 2}`} role="img" aria-label={`${title}. ${read}`} onMouseLeave={() => setAt(null)}>
        <line x1={0} x2={w} y1={h + 1} y2={h + 1} stroke="var(--line)" />
        {labels.map((label, i) => (
          <g key={label} tabIndex={0} onMouseEnter={() => setAt(i)} onFocus={() => setAt(i)} aria-label={label}>
            <rect x={i * slot} y={0} width={slot} height={h} fill={at === i ? 'var(--line)' : 'transparent'} opacity={0.5} />
            {series.map((s, j) => {
              const v = s.values[i] ?? 0, height = (v / max) * (h - 6), x = i * slot + (slot - series.length * (bar + 2)) / 2 + j * (bar + 2);
              if (!v) return null;
              const r = Math.min(4, bar / 2, height);
              return <path key={s.name} fill={s.color} d={`M${x},${h} v${-(height - r)} q0,${-r} ${r},${-r} h${bar - 2 * r} q${r},0 ${r},${r} v${height - r} z`} />;
            })}
          </g>
        ))}
      </svg>
      <div className="row muted" style={{ justifyContent: 'space-between' }}><small>{labels[0]}</small><small>{labels[labels.length - 1]}</small></div>
      <details><summary>Show as a table</summary>
        <div className="table-wrap"><table><thead><tr><th>Period</th>{series.map((s) => <th key={s.name}>{s.name}</th>)}</tr></thead>
          <tbody>{labels.map((l, i) => <tr key={l}><th>{l}</th>{series.map((s) => <td key={s.name}>{s.values[i] == null ? '—' : format(s.values[i]!)}</td>)}</tr>)}</tbody></table></div>
      </details>
    </figure>
  );
}

export function Ring({ value, label }: { value: number; label: string }) {
  const r = 52, c = 2 * Math.PI * r;
  return (
    <svg width={130} height={130} viewBox="0 0 130 130" role="img" aria-label={`${label}: ${value}%`}>
      <circle cx={65} cy={65} r={r} fill="none" stroke="var(--line)" strokeWidth={12} />
      {value > 0 && <circle cx={65} cy={65} r={r} fill="none" stroke="var(--accent)" strokeWidth={12} strokeDasharray={`${(c * value) / 100} ${c}`} strokeLinecap="round" transform="rotate(-90 65 65)" />}
      <text x={65} y={72} textAnchor="middle" fontSize={22} fontWeight={700} fill="var(--ink)">{value}%</text>
    </svg>
  );
}
