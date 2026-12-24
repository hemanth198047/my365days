import { useState } from 'react';
import TaskMore from './TaskMore';
import { Dictate } from '../voice';
import { api } from '../api';
import { Err, formData, iso, Page, State, useGet, useSave, seen } from '../ui';

export default function Tasks() {
  const q = useGet<any[]>('/tasks');
  const goals = useGet<any[]>('/goals');
  const add = useSave((t: any) => api('/tasks', 'POST', t));
  const update = useSave((t: any) => api(`/tasks/${t.id}${seen(t)}`, 'PUT', t));
  const remove = useSave((id: string) => api(`/tasks/${id}`, 'DELETE'));
  const today = iso(new Date());
  const [more, setMore] = useState<string>();
  return (
    <Page title="Tasks">
      <form className="panel grid" onSubmit={(e) => { const form = e.currentTarget; add.mutate(formData(e), { onSuccess: () => form.reset() }); }}>
        <input name="title" required placeholder="What needs doing?" aria-label="Task title" />
        <Dictate onText={(t) => { const box = document.querySelector<HTMLInputElement>('input[name=title]'); if (box) box.value = t; }} />
        <select name="goalId" aria-label="Goal"><option value="">No goal</option>{goals.data?.map((g) => <option key={g.id} value={g.id}>{g.title}</option>)}</select>
        <input name="dueDate" type="date" aria-label="Due date" />
        <select name="priority" defaultValue="3" aria-label="Priority">{[1, 2, 3, 4, 5].map((p) => <option key={p} value={p}>Priority {p}</option>)}</select>
        <button className="primary">Add task</button>
      </form>
      <Err e={add.error || update.error || remove.error} />
      <State q={q} empty="No tasks yet." />
      <ul className="list">
        {q.data?.map((t) => (
          <li key={t.id} className="row">
            <input type="checkbox" checked={t.status === 'DONE'} aria-label={`Done: ${t.title}`}
              onChange={(e) => update.mutate({ ...t, status: e.target.checked ? 'DONE' : 'TODO' })} />
            <span style={{ flex: 1, textDecoration: t.status === 'DONE' ? 'line-through' : undefined }}>
              {t.title}{t.goalTitle && <span className="muted"> → {t.goalTitle}</span>}
            </span>
            {t.dueDate && <span className={t.dueDate < today && t.status !== 'DONE' ? 'warn' : 'muted'}>{t.dueDate}</span>}
            <span className="tag">P{t.priority}</span>
            {t.status === 'DELEGATED' && <span className="tag">with {t.delegatedTo || 'someone'}</span>}
            {t.status === 'DELEGATED'
              ? <button className="link" onClick={() => update.mutate({ ...t, status: 'TODO', delegatedTo: null })}>Take back</button>
              : t.status !== 'DONE' && <button className="link" onClick={() => {
                const who = prompt(`Who will do "${t.title}"?`)?.trim().slice(0, 80);
                if (who) update.mutate({ ...t, status: 'DELEGATED', delegatedTo: who });
              }}>Delegate</button>}
            <button className="link" aria-expanded={more === t.id} onClick={() => setMore(more === t.id ? undefined : t.id)}>More</button>
            <button className="link danger" onClick={() => remove.mutate(t.id)}>Delete</button>
            {more === t.id && <TaskMore task={t} tasks={q.data!} />}
          </li>
        ))}
      </ul>
    </Page>
  );
}
