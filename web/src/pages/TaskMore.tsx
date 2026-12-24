import { api } from '../api';
import { Err, useGet, useSave, seen } from '../ui';

/** When a task is best done, what it waits for, and why it matters. */
export default function TaskMore({ task, tasks }: { task: any; tasks: any[] }) {
  const why = useGet(`/tasks/${task.id}/why`);
  const update = useSave((v: any) => api(`/tasks/${task.id}${seen(task)}`, 'PUT', { ...task, ...v }));
  const link = useSave(({ id, method }: { id: string; method: string }) => api(`/tasks/${task.id}/depends-on/${id}`, method));
  const waits: string[] = task.dependsOn ? task.dependsOn.split(',') : [];
  return (
    <div className="panel" style={{ flexBasis: '100%' }}>
      <div className="row">
        <label className="row">Best done <select value={task.preferredTime ?? ''} onChange={(e) => update.mutate({ preferredTime: e.target.value || null })}>
          <option value="">any time</option><option value="MORNING">in the morning</option><option value="AFTERNOON">in the afternoon</option><option value="EVENING">in the evening</option></select></label>
        <select aria-label="Wait for a task" value="" onChange={(e) => e.target.value && link.mutate({ id: e.target.value, method: 'POST' })}>
          <option value="">Wait for another task…</option>
          {tasks.filter((t) => t.id !== task.id && !waits.includes(t.id) && t.status !== 'DONE').map((t) => <option key={t.id} value={t.id}>{t.title}</option>)}
        </select>
      </div>
      {waits.length > 0 && <p>After {waits.map((id) => <span key={id} className="tag">{tasks.find((t) => t.id === id)?.title ?? 'another task'} <button className="link" aria-label="Stop waiting" onClick={() => link.mutate({ id, method: 'DELETE' })}>×</button></span>)}</p>}
      {why.data && (why.data.goals.length
        ? <p className="muted">Serves: {why.data.goals.map((g: any) => g.title).join(' → ')}</p>
        : <p className="muted">Not linked to a goal.</p>)}
      <Err e={update.error || link.error} />
    </div>
  );
}
