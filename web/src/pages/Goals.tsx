import { useState } from 'react';
import { api } from '../api';
import GoalTracking from './GoalTracking';
import Starters from './Starters';
import GoalFile from './GoalFile';
import GoalPlan from './GoalPlan';
import GoalGraph from './GoalGraph';
import { Err, Field, formData, nice, Page, State, useGet, useSave } from '../ui';

const LEVELS = ['LIFETIME', 'YEARS_25', 'YEARS_10', 'YEARS_5', 'YEARS_3', 'YEAR', 'HALF_YEAR', 'QUARTER', 'MONTH', 'WEEK'];
const STATUSES = ['NOT_STARTED', 'IN_PROGRESS', 'ACHIEVED', 'POSTPONED', 'CANCELLED'];

function Extras({ goal, goals }: { goal: any; goals: any[] }) {
  const q = useGet(`/goals/${goal.id}/extras`);
  const run = useSave(({ path, method, body }: { path: string; method: string; body?: unknown }) => api(`/goals/${goal.id}${path}`, method, body));
  return (
    <div className="panel">
      <strong>Milestones</strong>
      <ul className="list">{q.data?.milestones.map((m: any) => (
        <li key={m.id} className="row">
          <input type="checkbox" checked={m.done} aria-label={`Done: ${m.title}`} onChange={(e) => run.mutate({ path: `/milestones/${m.id}`, method: 'PUT', body: { ...m, done: e.target.checked } })} />
          <span style={{ flex: 1 }}>{m.title}</span><span className="muted">{m.dueDate}</span>
          <button className="link danger" onClick={() => run.mutate({ path: `/milestones/${m.id}`, method: 'DELETE' })}>Remove</button>
        </li>
      ))}</ul>
      <form className="row" onSubmit={(e) => { const form = e.currentTarget; run.mutate({ path: '/milestones', method: 'POST', body: { ...formData(e), done: false } }, { onSuccess: () => form.reset() }); }}>
        <input name="title" required placeholder="New milestone" aria-label="Milestone" /><input name="dueDate" type="date" aria-label="Milestone due" /><button>Add</button>
      </form>
      <p><strong>Depends on</strong> {q.data?.dependsOn.map((d: any) => (
        <span key={d.id} className="tag">{d.title} <button className="link" aria-label={`Remove dependency ${d.title}`} onClick={() => run.mutate({ path: `/depends-on/${d.id}`, method: 'DELETE' })}>×</button></span>
      ))}</p>
      <select aria-label="Add dependency" value="" onChange={(e) => e.target.value && run.mutate({ path: `/depends-on/${e.target.value}`, method: 'POST' })}>
        <option value="">Add a goal this depends on…</option>
        {goals.filter((g) => g.id !== goal.id).map((g) => <option key={g.id} value={g.id}>{g.title}</option>)}
      </select>
      <Err e={run.error} />
    </div>
  );
}

export default function Goals() {
  const q = useGet<any[]>('/goals');
  const [edit, setEdit] = useState<any | null>(null);
  const [open, setOpen] = useState<string>();
  const [graph, setGraph] = useState(false);
  const save = useSave(async (g: any) => {
    await api(g.id ? `/goals/${g.id}` : '/goals', g.id ? 'PUT' : 'POST', g);
    setEdit(null);
  });
  const remove = useSave(async (id: string) => { await api(`/goals/${id}`, 'DELETE'); setEdit(null); });
  const goals = q.data ?? [];
  const ids = new Set(goals.map((g) => g.id));

  const tree = (parent: string | null) => {
    const kids = goals.filter((g) => (ids.has(g.parentId) ? g.parentId : null) === parent);
    if (!kids.length) return null;
    return (
      <ul className="list" style={parent ? { marginLeft: '1.25rem' } : undefined}>
        {kids.map((g) => (
          <li key={g.id}>
            <div className="row">
              <span className="tag">{nice(g.level)}</span><strong>{g.title}</strong>
              <span className="tag">{nice(g.status)}</span>
              {g.dueDate && <span className="muted">due {g.dueDate}</span>}
              <button className="link" onClick={() => setEdit(g)}>Edit</button>
              <button className="link" aria-expanded={open === g.id} onClick={() => setOpen(open === g.id ? undefined : g.id)}>Track</button>
              <button className="link" onClick={() => setEdit({ parentId: g.id, level: LEVELS[Math.min(LEVELS.indexOf(g.level) + 1, 9)] })}>Add sub-goal</button>
            </div>
            <progress max={100} value={g.progress} aria-label={`${g.title} progress`} />
            <div className="muted">{g.progress}%{g.taskCount > 0 && ` · ${g.taskDone} of ${g.taskCount} tasks done`}{g.successCriteria && ` · Success: ${g.successCriteria}`}</div>
            {open === g.id && <><GoalTracking goalId={g.id} /><GoalPlan goal={g} /><Extras goal={g} goals={goals} /></>}
            {tree(g.id)}
          </li>
        ))}
      </ul>
    );
  };

  return (
    <Page title="Goals" actions={<><button aria-pressed={graph} onClick={() => setGraph(!graph)}>{graph ? 'List' : 'Graph'}</button><button className="primary" onClick={() => setEdit({ level: 'YEAR' })}>New goal</button></>}>
      {edit && (
        <form key={edit.id ?? edit.parentId ?? 'new'} className="panel grid" onSubmit={(e) => {
          const f = formData(e);
          save.mutate({ ...edit, ...f, priority: Number(f.priority ?? 3), progress: Number(f.progress ?? 0) });
        }}>
          <Field label="Title"><input name="title" required defaultValue={edit.title} /></Field>
          <Field label="Level"><select name="level" defaultValue={edit.level}>{LEVELS.map((l) => <option key={l} value={l}>{nice(l)}</option>)}</select></Field>
          <Field label="Status"><select name="status" defaultValue={edit.status ?? 'NOT_STARTED'}>{STATUSES.map((s) => <option key={s} value={s}>{nice(s)}</option>)}</select></Field>
          <Field label="Priority (1 is highest)"><input name="priority" type="number" min={1} max={5} defaultValue={edit.priority ?? 3} /></Field>
          <Field label="Progress %"><input name="progress" type="number" min={0} max={100} defaultValue={edit.progress ?? 0} /></Field>
          <Field label="Start"><input name="startDate" type="date" defaultValue={edit.startDate ?? ''} /></Field>
          <Field label="Due"><input name="dueDate" type="date" defaultValue={edit.dueDate ?? ''} /></Field>
          <Field label="Category"><input name="category" defaultValue={edit.category ?? ''} /></Field>
          <Field label="Key work"><textarea name="description" defaultValue={edit.description ?? ''} /></Field>
          <Field label="Success evidence"><textarea name="successCriteria" defaultValue={edit.successCriteria ?? ''} /></Field>
          <Field label="Constraint or risk"><textarea name="constraintNote" defaultValue={edit.constraintNote ?? ''} /></Field>
          <Field label="Actual outcome"><textarea name="actualOutcome" defaultValue={edit.actualOutcome ?? ''} /></Field>
          <div className="row">
            <button className="primary">Save</button><button type="button" onClick={() => setEdit(null)}>Cancel</button>
            {edit.id && <button type="button" className="danger" onClick={() => confirm('Delete this goal? Sub-goals are kept.') && remove.mutate(edit.id)}>Delete</button>}
          </div>
          <Err e={save.error || remove.error} />
        </form>
      )}
      <Starters />
      <GoalFile />
      <State q={q} empty="No goals yet. Start with one goal for the year." />
      {graph ? <GoalGraph goals={goals} /> : tree(null)}
    </Page>
  );
}
