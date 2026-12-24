import { Link } from 'react-router-dom';
import { State, useGet } from '../ui';

/** A quarter or a half year, month by month: goals running, goals and tasks due, and what was done. */
export default function Periods({ day, months }: { day: string; months: 3 | 6 }) {
  const year = Number(day.slice(0, 4));
  const first = Math.floor((Number(day.slice(5, 7)) - 1) / months) * months + 1;
  const q = useGet<any[]>(`/years?from=${year}&count=1`);
  const goals = useGet<any[]>('/goals');
  const tasks = useGet<any[]>('/tasks');
  return (
    <>
      <h2>{months === 3 ? `Quarter ${(first - 1) / 3 + 1}` : `Half ${(first - 1) / 6 + 1}`} of {year}</h2>
      <State q={q} />
      <div className="grid" style={{ alignItems: 'start' }}>{Array.from({ length: months }, (_, i) => first + i).map((m) => {
        const key = `${year}-${String(m).padStart(2, '0')}`;
        const row = q.data?.find((r) => r.month === m);
        const open = goals.data?.filter((g) => g.status !== 'CANCELLED' && g.startDate && g.dueDate && g.startDate.slice(0, 7) <= key && g.dueDate.slice(0, 7) > key) ?? [];
        const due = goals.data?.filter((g) => g.dueDate?.startsWith(key)) ?? [];
        const work = tasks.data?.filter((t) => t.dueDate?.startsWith(key)) ?? [];
        return (
          <section key={m} className="panel">
            <h2 style={{ marginTop: 0 }}>{new Date(year, m - 1, 1).toLocaleDateString(undefined, { month: 'long' })}</h2>
            <p className="muted">{row ? `${row.savedDays} saved days · ${row.done} blocks done` : ''}</p>
            <p><strong>Due</strong></p>
            {due.length ? <ul>{due.map((g) => <li key={g.id}><Link to="/goals">{g.title}</Link> <span className="muted">{g.progress}%</span></li>)}</ul> : <p className="muted">No goals due.</p>}
            {open.length > 0 && <p className="muted">Also running: {open.map((g) => g.title).join(', ')}</p>}
            <p className="muted">{work.length} tasks due, {work.filter((t) => t.status === 'DONE').length} done</p>
          </section>
        );
      })}</div>
    </>
  );
}
