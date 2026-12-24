import DayGrid from './DayGrid';
import Years from './Years';
import Periods from './Periods';
import ListView from './ListView';
import { useState } from 'react';
import { Link } from 'react-router-dom';
import { addDays, hm, iso, Page, State, tone, useGet } from '../ui';

const mondayOf = (day: string) => addDays(day, -((new Date(day + 'T12:00').getDay() + 6) % 7));
const label = (day: string) => new Date(day + 'T12:00').toLocaleDateString(undefined, { weekday: 'short', day: 'numeric', month: 'short' });
const mark: Record<string, string> = { COMPLETE: '✓ ', PARTIAL: '◐ ', SKIPPED: '✕ ', IN_PROGRESS: '▶ ' };
const asleep = (b: any) => b.category.toLowerCase().startsWith('sleep');

type View = 'day' | 'week' | 'month' | 'agenda' | 'list' | 'quarter' | 'half' | 'years';

export default function Schedule() {
  const [view, setView] = useState<View>('week');
  const [day, setDay] = useState(iso(new Date()));
  const d = new Date(day + 'T12:00');
  const monthStart = iso(new Date(d.getFullYear(), d.getMonth(), 1));
  const from = view === 'week' ? mondayOf(day) : view === 'month' ? mondayOf(monthStart) : day;
  const to = view === 'day' || view === 'years' || view === 'quarter' || view === 'half' ? from : view === 'week' ? addDays(from, 6) : view === 'month' ? addDays(from, 41) : addDays(from, 13);
  const q = useGet<any[]>(`/schedule?from=${from}&to=${to}`);
  const months = view === 'month' ? 1 : view === 'quarter' ? 3 : view === 'half' ? 6 : view === 'years' ? 12 : 0;
  const step = (n: number) => setDay(months ? iso(new Date(d.getFullYear(), d.getMonth() + n * months, 1)) : addDays(day, n * (view === 'week' ? 7 : 14)));
  return (
    <Page title="Schedule" actions={<>
      {(['day', 'week', 'month', 'agenda', 'list', 'quarter', 'half', 'years'] as View[]).map((v) => <button key={v} className={v === view ? 'primary' : ''} aria-pressed={v === view} onClick={() => setView(v)}>{v}</button>)}
      <button onClick={() => step(-1)} aria-label="Earlier">‹</button>
      <input type="date" value={day} onChange={(e) => e.target.value && setDay(e.target.value)} aria-label="Date" />
      <button onClick={() => step(1)} aria-label="Later">›</button>
    </>}>
      <State q={q} />
      {view === 'day' && <DayGrid day={day} />}
      {(view === 'quarter' || view === 'half') && <Periods day={day} months={view === 'quarter' ? 3 : 6} />}
      {view === 'list' && <ListView days={q.data ?? []} />}
      {view === 'years' && <Years from={d.getFullYear()} />}
      {view === 'week' && <div className="week">{q.data?.map((x) => <section key={x.day}>
        <Link to={`/plan?day=${x.day}`}><strong>{label(x.day)}</strong></Link>
        {x.blocks.filter((b: any) => !asleep(b)).map((b: any) => <div key={b.id} className={`chip ${tone(b.category)}`} title={b.category}>
          <span className="muted">{hm(b.startMin)}</span> {mark[b.status] ?? ''}{b.activity}</div>)}
      </section>)}</div>}
      {view === 'month' && <div className="month">{q.data?.map((x) => {
        const recorded = x.blocks.filter((b: any) => b.status), done = recorded.filter((b: any) => b.status === 'COMPLETE').length;
        return <Link key={x.day} to={`/plan?day=${x.day}`} className={x.day.slice(0, 7) === monthStart.slice(0, 7) ? '' : 'outside'} aria-label={label(x.day)}>
          <strong>{Number(x.day.slice(8))}</strong>
          <span className="muted">{recorded.length ? `${done}/${recorded.length} done` : ''}</span></Link>;
      })}</div>}
      {view === 'agenda' && q.data?.map((x) => <section key={x.day}>
        <h2><Link to={`/plan?day=${x.day}`}>{label(x.day)}</Link></h2>
        <ul className="list">{x.blocks.filter((b: any) => !asleep(b)).map((b: any) => <li key={b.id}>{hm(b.startMin)}–{hm(b.endMin)} {mark[b.status] ?? ''}{b.activity} <span className="muted">{b.category}</span></li>)}</ul>
      </section>)}
    </Page>
  );
}
