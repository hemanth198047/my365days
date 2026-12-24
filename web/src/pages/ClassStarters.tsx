import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

export default function ClassStarters() {
  const q = useGet<any[]>('/study/classes');
  const apply = useSave((id: string) => api(`/study/classes/${id}`, 'POST'));
  return (
    <details className="panel">
      <summary>Start with a class timetable</summary>
      <p className="muted">Example subjects and times to edit. They are not any school board's official timetable.</p>
      <div className="row">{q.data?.map((c) => <button key={c.id} disabled={apply.isPending} onClick={() => apply.mutate(c.id)}>{c.label}</button>)}</div>
      {apply.isSuccess && <p role="status">Subjects and timetable added below.</p>}
      <Err e={apply.error} />
    </details>
  );
}
