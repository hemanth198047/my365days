import { useState } from 'react';
import { Page, State, useGet } from '../ui';
import Scores, { Bars } from './Scores';

export const YearPick = ({ year, set }: { year: number; set: (y: number) => void }) => (
  <div className="row"><button onClick={() => set(year - 1)} aria-label="Previous year">‹</button><strong>{year}</strong>
    <button onClick={() => set(year + 1)} aria-label="Next year">›</button></div>
);
export const defaultYear = () => new Date().getFullYear() + (new Date().getMonth() === 11 ? 1 : 0);
export const money = (n: number) => new Intl.NumberFormat('en-IN', { maximumFractionDigits: 0 }).format(n);
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export default function Dashboard() {
  const [year, setYear] = useState(defaultYear);
  const q = useGet(`/analytics/year/${year}`);
  const d = q.data;
  const areas: string[] = d ? [...new Set<string>(d.hours.map((h: any) => h.area))] : [];
  const sum = (rows: any[], key: string) => rows.reduce((a, r) => a + Number(r[key]), 0);
  return (
    <Page title="Dashboard" actions={<YearPick year={year} set={setYear} />}>
      <State q={q} />
      <Scores />
      {d && <>
        <div className="stats">
          <div><b>{d.calendar.days}</b><span>days</span></div>
          <div><b>{money(d.calendar.hours)}</b><span>hours</span></div>
          <div><b>{sum(d.daysLogged, 'days')}</b><span>days logged</span></div>
          <div><b>{money(sum(d.money, 'revenue') - sum(d.money, 'expense'))}</b><span>recorded net, before tax</span></div>
        </div>
        <h2>Planned and actual hours</h2>
        {areas.length === 0 && <p className="empty">No hours yet. Import a planner or record a day.</p>}
        {areas.map((a) => {
          const rows = d.hours.filter((h: any) => h.area === a);
          const planned = sum(rows, 'planned'), actual = sum(rows, 'actual');
          return (
            <div key={a} style={{ marginBottom: '.75rem' }}>
              <div className="row"><strong style={{ flex: 1 }}>{a}</strong><span>{actual} of {planned} h</span></div>
              <progress max={planned || 1} value={actual} aria-label={`${a} actual against planned`} />
            </div>
          );
        })}
        <Bars title="Recorded net by month" format={money} rows={MONTHS.map((m, i) => {
          const c = d.money.filter((r: any) => r.month === i + 1);
          return { label: m, value: sum(c, 'revenue') - sum(c, 'expense') };
        })} />
        <Bars title="Planned hours by area" format={(n) => `${money(n)} h`} rows={areas.map((a) => ({ label: a, value: sum(d.hours.filter((h: any) => h.area === a), 'planned') }))} />
        <h2>Month by month</h2>
        <div className="table-wrap"><table>
          <thead><tr><th>Month</th><th>Days logged</th><th>Planned h</th><th>Actual h</th><th>Revenue</th><th>Expense</th><th>Net</th></tr></thead>
          <tbody>{MONTHS.map((m, i) => {
            const h = d.hours.filter((r: any) => r.month === i + 1), c = d.money.filter((r: any) => r.month === i + 1);
            return <tr key={m}><th>{m}</th><td>{d.daysLogged.find((r: any) => r.month === i + 1)?.days ?? 0}</td>
              <td>{sum(h, 'planned')}</td><td>{sum(h, 'actual')}</td><td>{money(sum(c, 'revenue'))}</td><td>{money(sum(c, 'expense'))}</td>
              <td>{money(sum(c, 'revenue') - sum(c, 'expense'))}</td></tr>;
          })}</tbody>
        </table></div>
      </>}
    </Page>
  );
}
