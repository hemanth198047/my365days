import { useState } from 'react';
import { Link } from 'react-router-dom';
import { addDays, iso, Page, State, useGet } from '../ui';
import { defaultYear, YearPick } from './Dashboard';

export default function Calendar() {
  const [year, setYear] = useState(defaultYear);
  const heat = useGet<any[]>(`/analytics/heatmap/${year}`);
  const [month, setMonth] = useState(new Date().getFullYear() === year ? new Date().getMonth() : 0);
  const from = iso(new Date(year, month, 1)), to = iso(new Date(year, month + 1, 0));
  const load = useGet(`/analytics/load?from=${from}&to=${to}`);
  const levels = new Map(heat.data?.map((h) => [h.day, h]));
  const first = `${year}-01-01`;
  const offset = (new Date(year, 0, 1).getDay() + 6) % 7;
  const count = (new Date(year, 11, 31).getTime() - new Date(year, 0, 1).getTime()) / 86400000 + 1;
  return (
    <Page title="Calendar" actions={<YearPick year={year} set={setYear} />}>
      <State q={heat} />
      <div className="heat" role="list" aria-label={`${year} activity`}>
        {Array.from({ length: offset }, (_, i) => <i key={`pad${i}`} style={{ visibility: 'hidden' }} />)}
        {Array.from({ length: Math.round(count) }, (_, i) => {
          const day = addDays(first, i), h = levels.get(day);
          const label = `${day}${h ? h.status === 'REST' ? ', rest day' : `, level ${h.level} of 3` : ', nothing recorded'}`;
          return <Link key={day} role="listitem" to={`/plan?day=${day}`} title={label} aria-label={label}><i data-l={h?.level ?? 0} /></Link>;
        })}
      </div>
      <div className="row" style={{ marginTop: '1.5rem' }}>
        <h2 style={{ flex: 1, margin: 0 }}>Workload check</h2>
        <select aria-label="Month" value={month} onChange={(e) => setMonth(Number(e.target.value))}>
          {Array.from({ length: 12 }, (_, m) => <option key={m} value={m}>{new Date(2000, m, 1).toLocaleDateString(undefined, { month: 'long' })}</option>)}
        </select>
      </div>
      <State q={load} />
      {load.data && <>
        <p>About {load.data.workHoursPerWeek} hours of work and study a week.</p>
        {load.data.summary.length === 0 ? <p className="muted">No problems found.</p>
          : <ul>{load.data.summary.map((s: string) => <li key={s} className="warn">{s}</li>)}</ul>}
        <div className="table-wrap"><table>
          <thead><tr><th>Day</th><th>Sleep h</th><th>Work h</th><th>Warnings</th></tr></thead>
          <tbody>{load.data.days.map((d: any) => <tr key={d.day}><th><Link to={`/plan?day=${d.day}`}>{d.day}</Link></th>
            <td>{+(d.sleepMin / 60).toFixed(1)}</td><td>{+(d.workMin / 60).toFixed(1)}</td><td>{d.warnings.join('. ')}</td></tr>)}</tbody>
        </table></div>
      </>}
    </Page>
  );
}
