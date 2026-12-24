import Templates from './Templates';
import DayTypes from './DayTypes';
import RoutineShare from './RoutineShare';
import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, hm, iso, Page, State, tone, useGet, useSave } from '../ui';
import RoutineEditor from './RoutineEditor';

export default function Routines() {
  const q = useGet<any[]>('/routines');
  const [open, setOpen] = useState<string>();
  const blocks = useGet<any[]>(`/routines/${open}/blocks`, !!open);
  const activate = useSave((name: string) => api(`/routines/activate?name=${encodeURIComponent(name)}`, 'POST'));
  const [editing, setEditing] = useState<string>();
  const create = useSave((v: any) => api('/routines', 'POST', v));
  const remove = useSave((name: string) => api(`/routines?name=${encodeURIComponent(name)}`, 'DELETE'));
  const override = useSave((v: any) => api(`/routines/override/${v.day}`, 'PUT', { routineId: v.routineId }));
  const names = [...new Set(q.data?.map((r) => r.name))];
  return (
    <Page title="Routines">
      <p className="muted">The active routine fills any day you have not edited. Changing it never alters recorded days.</p>
      <State q={q} empty="No routines." />
      <Err e={activate.error || create.error || remove.error || override.error} />
      <form className="panel grid" onSubmit={(e) => { const form = e.currentTarget; create.mutate(formData(e), { onSuccess: () => form.reset() }); }}>
        <Field label="New routine"><input name="name" required placeholder="Exam days" /></Field>
        <Field label="Copy from"><select name="copyFrom"><option value="">Start empty</option>{names.map((n) => <option key={n}>{n}</option>)}</select></Field>
        <button>Create</button>
      </form>
      <form className="panel grid" onSubmit={(e) => override.mutate(formData(e))}>
        <Field label="Use a different routine on one date"><input name="day" type="date" required defaultValue={iso(new Date())} /></Field>
        <Field label="Routine"><select name="routineId"><option value="">Back to the usual routine</option>
          {q.data?.map((r) => <option key={r.id} value={r.id}>{r.name} ({r.variant})</option>)}</select></Field>
        <button>Apply</button>{override.isSuccess && <span role="status">Saved</span>}
      </form>
      <DayTypes routines={q.data ?? []} />
      {names.map((name) => {
        const variants = q.data!.filter((r) => r.name === name);
        const active = variants.some((v) => v.active);
        return (
          <section key={name} className="panel">
            <div className="row">
              <strong style={{ flex: 1 }}>{name}</strong>
              {variants.map((v) => <button key={v.id} aria-pressed={open === v.id} onClick={() => setOpen(open === v.id ? undefined : v.id)}>{v.variant}</button>)}
              <button className={active ? '' : 'primary'} disabled={active} onClick={() => activate.mutate(name)}>{active ? 'Active' : 'Use this routine'}</button>
              {!active && <button className="link danger" onClick={() => confirm(`Delete "${name}"?`) && remove.mutate(name!)}>Delete</button>}
            </div>
            {variants.some((v) => v.id === open) && editing === open && <RoutineEditor key={open} id={open!} onDone={() => setEditing(undefined)} />}
            {variants.some((v) => v.id === open) && editing !== open && <>
              <button onClick={() => setEditing(open)}>Edit blocks</button>
              <ul className="list">
                {blocks.data?.map((b) => (
                  <li key={b.id} className={`block tone-${tone(b.category)}`}>
                    <span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span><span className="bar" />
                    <span><strong>{b.category}</strong><br />{b.activity}</span>
                  </li>
                ))}
              </ul>
            </>}
          </section>
        );
      })}
      <RoutineShare />
      <Templates />
    </Page>
  );
}
