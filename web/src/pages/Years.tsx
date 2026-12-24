import { api } from '../api';
import { Err, formData, State, useGet, useSave } from '../ui';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

function Prepare({ year }: { year: number }) {
  const go = useSave((goals: { title: string }[]) => api(`/years/${year}/prepare`, 'POST', { goals }));
  return (
    <form className="panel" onSubmit={(e) => {
      const goals = String(formData(e).goals).split('\n').map((t) => t.trim()).filter(Boolean).map((title) => ({ title }));
      if (goals.length) go.mutate(goals);
    }}>
      <strong>Prepare {year}</strong>
      <p className="muted">One goal per line, up to ten. Each gets a year goal and four quarterly steps. Nothing existing is changed.</p>
      <textarea name="goals" rows={4} required aria-label={`Goals for ${year}`} />
      <button className="primary">Set up the year</button>
      {go.isSuccess && <p role="status">{(go.data as any).added} goals added. Rename the quarterly steps on the Goals page.</p>}
      <Err e={go.error} />
    </form>
  );
}

export default function Years({ from }: { from: number }) {
  const q = useGet<any[]>(`/years?from=${from}&count=5`);
  const years = [...new Set(q.data?.map((r) => r.year) ?? [])];
  return (
    <>
      <State q={q} />
      <Prepare year={Math.max(from, new Date().getFullYear() + (new Date().getMonth() > 9 ? 1 : 0))} />
      <div className="table-wrap"><table>
        <thead><tr><th>Year</th>{MONTHS.map((m) => <th key={m}>{m}</th>)}</tr></thead>
        <tbody>{years.map((y) => <tr key={y}><th>{y}</th>{q.data!.filter((r) => r.year === y).map((r) => <td key={r.month}>
          {r.savedDays > 0 && <div>{r.savedDays} days</div>}{r.done > 0 && <div>{r.done} done</div>}{r.goalsDue > 0 && <div className="warn">{r.goalsDue} goals due</div>}
          {!r.savedDays && !r.done && !r.goalsDue && <span className="muted">–</span>}</td>)}</tr>)}</tbody>
      </table></div>
    </>
  );
}
