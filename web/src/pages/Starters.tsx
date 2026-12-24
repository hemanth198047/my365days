import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

/** Built-in starting points for common situations. Everything they add can be edited or deleted. */
export default function Starters() {
  const q = useGet<any[]>('/starters');
  const apply = useSave((id: string) => api<{ goals: number; tasks: number }>(`/starters/${id}/apply`, 'POST'));
  return (
    <details className="panel">
      <summary>Start from a template</summary>
      <div className="grid">{q.data?.map((s) => (
        <article key={s.id} className="panel">
          <strong>{s.title}</strong>
          <div className="muted">{s.audience}</div>
          <ul>{s.goals.map((g: any) => <li key={g.title}>{g.title} <span className="muted">({g.months} months, {g.tasks.length} first actions)</span></li>)}</ul>
          <button disabled={apply.isPending} onClick={() => apply.mutate(s.id)}>Add {s.title}</button>
          {apply.variables === s.id && apply.isSuccess && <p role="status">{(apply.data as any).goals ? `Added goals: ${(apply.data as any).goals}, first actions: ${(apply.data as any).tasks}.` : 'You already have these goals.'}</p>}
        </article>
      ))}</div>
      <Err e={apply.error} />
    </details>
  );
}
