import { State, useGet } from '../ui';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export default function Years({ from }: { from: number }) {
  const q = useGet<any[]>(`/years?from=${from}&count=5`);
  const years = [...new Set(q.data?.map((r) => r.year) ?? [])];
  return (
    <>
      <State q={q} />
      <div className="table-wrap"><table>
        <thead><tr><th>Year</th>{MONTHS.map((m) => <th key={m}>{m}</th>)}</tr></thead>
        <tbody>{years.map((y) => <tr key={y}><th>{y}</th>{q.data!.filter((r) => r.year === y).map((r) => <td key={r.month}>
          {r.savedDays > 0 && <div>{r.savedDays} days</div>}{r.done > 0 && <div>{r.done} done</div>}{r.goalsDue > 0 && <div className="warn">{r.goalsDue} goals due</div>}
          {!r.savedDays && !r.done && !r.goalsDue && <span className="muted">–</span>}</td>)}</tr>)}</tbody>
      </table></div>
    </>
  );
}
