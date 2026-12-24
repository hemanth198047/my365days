import { useGet, State } from '../ui';
import { money } from './Dashboard';

export default function CashFlow({ year }: { year: number }) {
  const q = useGet(`/finance/cashflow?year=${year}`);
  const d = q.data;
  if (!d) return <State q={q} />;
  const used = d.months.filter((m: any) => Number(m.revenue) || Number(m.expense) || Number(m.tax));
  if (!used.length) return null;
  return (
    <section>
      <h2>Cash flow</h2>
      <div className="table-wrap"><table><thead><tr><th>Month</th><th>Revenue</th><th>Expenses</th><th>Taxes</th><th>Net before tax</th><th>Cash so far</th></tr></thead>
        <tbody>{used.map((m: any) => <tr key={m.month}><th>{new Date(year, m.month - 1, 1).toLocaleDateString(undefined, { month: 'short' })}</th>
          <td>{money(m.revenue)}</td><td>{money(m.expense)}</td><td>{money(m.tax)}</td><td>{money(m.net)}</td><td>{money(m.cumulativeCash)}</td></tr>)}</tbody></table></div>
      {d.scenarios.length > 0 && <div className="panel"><strong>Where the year could end</strong>
        <ul>{d.scenarios.map((s: any) => <li key={s.label}>{s.label}: {money(s.yearNet)}</li>)}</ul>
        <p className="muted">{d.assumption}</p></div>}
    </section>
  );
}
