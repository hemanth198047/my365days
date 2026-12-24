import { useState } from 'react';
import { Link } from 'react-router-dom';
import { download } from '../api';
import { addDays, Err, Field, iso, Page, State, useGet, useSave } from '../ui';
import { Columns, Ring } from './charts';
import { money } from './Dashboard';

const hours = (min: number) => `${Math.round(min / 6) / 10} h`;

function Downloads() {
  const year = new Date().getFullYear();
  const [y, setY] = useState(year);
  const [from, setFrom] = useState(iso(new Date()));
  const get = useSave((v: { path: string; name: string }) => download(v.path, v.name));
  return (
    <section className="panel">
      <h2 style={{ marginTop: 0 }}>Download and print</h2>
      <div className="row">
        <input type="date" aria-label="Planner starting date" value={from} onChange={(e) => e.target.value && setFrom(e.target.value)} />
        {['day', 'week', 'month'].map((p) => <button key={p} onClick={() => get.mutate({ path: `/export/planner?period=${p}&from=${from}`, name: `${p}-planner.xlsx` })}>{p} planner</button>)}
        <button onClick={() => get.mutate({ path: `/export/planner?period=week&from=${from}&blank=true`, name: 'blank-week.xlsx' })}>blank week</button>
      </div>
      <div className="row" style={{ marginTop: '.5rem' }}>
        <input type="number" aria-label="Report year" value={y} min={1970} max={2200} onChange={(e) => setY(Number(e.target.value))} style={{ width: '7rem' }} />
        {['finance', 'productivity', 'family'].map((k) => <button key={k} onClick={() => get.mutate({ path: `/export/report?kind=${k}&year=${y}`, name: `${y}-${k}.xlsx` })}>{k} report</button>)}
        <button onClick={() => print()}>Print this page</button>
      </div>
      <Err e={get.error} />
    </section>
  );
}

export default function Insights() {
  const [from, setFrom] = useState(() => addDays(iso(new Date()), -83));
  const [to, setTo] = useState(() => iso(new Date()));
  const [category, setCategory] = useState('');
  const [stream, setStream] = useState('');
  const q = useGet(`/analytics/trends?from=${from}&to=${to}&category=${encodeURIComponent(category)}&stream=${encodeURIComponent(stream)}`);
  const d = q.data;
  const weeks: string[] = d?.weeks.map((w: any) => w.week) ?? [];
  const one = (name: string, key: string) => [{ name, color: 'var(--series-1)', values: (d?.weeks ?? []).map((w: any) => w[key]) }];
  return (
    <Page title="Insights">
      <div className="row no-print" style={{ marginBottom: '1rem' }}>
        <Field label="From"><input type="date" value={from} onChange={(e) => e.target.value && setFrom(e.target.value)} /></Field>
        <Field label="To"><input type="date" value={to} onChange={(e) => e.target.value && setTo(e.target.value)} /></Field>
        <Field label="Category"><select value={category} onChange={(e) => setCategory(e.target.value)}><option value="">All</option>{d?.categories.map((c: string) => <option key={c}>{c}</option>)}</select></Field>
        <Field label="Income stream or business"><select value={stream} onChange={(e) => setStream(e.target.value)}><option value="">All</option>{d?.streams.map((c: string) => <option key={c}>{c}</option>)}</select></Field>
      </div>
      <State q={q} />
      {d && <>
        <div className="panel row" style={{ gap: '1.5rem' }}>
          <Ring value={d.goals.progress ?? 0} label="Average goal progress" />
          <div><strong>Goals</strong><p>{d.goals.open} open, {d.goals.achieved} achieved. The ring is their average progress.</p></div>
        </div>
        <Columns title="Plan completed, by week" labels={weeks} series={one('Completed', 'execution')} format={(n) => `${n}%`} />
        <Columns title="Focus time, by week" labels={weeks} series={one('Focus', 'focusMin')} format={hours} />
        <Columns title="Learning and study done, by week" labels={weeks} series={one('Learning', 'learnMin')} format={hours} />
        <Columns title="Average sleep, by week" labels={weeks} series={one('Sleep', 'sleep')} format={(n) => `${n} h`} />
        <Columns title="Revenue and expenses, by month" labels={d.money.map((m: any) => m.month)} format={money} series={[
          { name: 'Revenue', color: 'var(--series-1)', values: d.money.map((m: any) => Number(m.revenue)) },
          { name: 'Expenses', color: 'var(--series-2)', values: d.money.map((m: any) => Number(m.expense)) }]} />
        <div className="grid" style={{ alignItems: 'start' }}>
          <section className="panel"><h2 style={{ marginTop: 0 }}>Due in the next 30 days</h2>
            {d.deadlines.length === 0 ? <p className="muted">Nothing is due.</p> : <ul>{d.deadlines.map((x: any, i: number) => <li key={i}>{x.day} · {x.title} <span className="muted">{x.kind}</span></li>)}</ul>}</section>
          <section className="panel"><h2 style={{ marginTop: 0 }}>Goals left alone for 30 days</h2>
            {d.neglected.length === 0 ? <p className="muted">None.</p> : <ul>{d.neglected.map((x: any) => <li key={x.title}><Link to="/goals">{x.title}</Link> <span className="muted">{x.progress}%</span></li>)}</ul>}</section>
        </div>
      </>}
      <Downloads />
    </Page>
  );
}
