import { useState } from 'react';
import { api } from '../api';
import { Err, nice, Page, State, useGet, useSave, seen } from '../ui';

const COLUMNS = ['TODO', 'IN_PROGRESS', 'DELEGATED', 'DONE', 'SKIPPED'];

/** Drag a card to another column, or use its menu (for touch screens and keyboards). */
export default function Board() {
  const q = useGet<any[]>('/tasks');
  const [dragged, setDragged] = useState<any>(null);
  const move = useSave(({ task, status }: { task: any; status: string }) => api(`/tasks/${task.id}${seen(task)}`, 'PUT', { ...task, status }));
  return (
    <Page title="Board">
      <State q={q} empty="Add tasks on the Tasks page." />
      <Err e={move.error} />
      <div className="board">{COLUMNS.map((c) => <section key={c} aria-label={nice(c)}
        onDragOver={(e) => e.preventDefault()}
        onDrop={(e) => { e.preventDefault(); if (dragged && dragged.status !== c) move.mutate({ task: dragged, status: c }); setDragged(null); }}>
        <h2>{nice(c)}</h2>
        {q.data?.filter((t) => t.status === c).map((t) => <article key={t.id} className="panel" draggable onDragStart={(e) => { e.dataTransfer.setData('text/plain', t.id); setDragged(t); }}>
          <div>{t.title}</div>
          {t.dueDate && <div className="muted">{t.dueDate}</div>}
          <select aria-label={`Status of ${t.title}`} value={t.status} onChange={(e) => move.mutate({ task: t, status: e.target.value })}>
            {COLUMNS.map((s) => <option key={s} value={s}>{nice(s)}</option>)}</select>
        </article>)}
      </section>)}</div>
    </Page>
  );
}
