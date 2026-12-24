import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { addDays, Err, Field, formData, hm, iso, nice, Page, State, toMin, tone, useGet, useSave } from '../ui';

export type Block = {
  id: string; startMin: number; endMin: number; category: string; activity: string;
  status?: string | null; actualNote?: string | null; actualMin?: number | null; locked: boolean; source: string; taskId?: string | null;
};
const STATUSES = ['COMPLETE', 'PARTIAL', 'SKIPPED', 'RESCHEDULED', 'IN_PROGRESS'];

export function Timeline({ day, nowMin }: { day: string; nowMin?: number }) {
  const q = useGet<{ stored: boolean; blocks: Block[] }>(`/days/${day}`);
  const [editing, setEditing] = useState<string | null>(null);
  const materialize = useSave(() => api(`/days/${day}/materialize`, 'POST'));
  const save = useSave(async (b: Block) => { await api(`/days/${day}/blocks/${b.id}`, 'PUT', b); setEditing(null); });
  const remove = useSave(async (id: string) => { await api(`/days/${day}/blocks/${id}`, 'DELETE'); setEditing(null); });
  const data = q.data;
  return (
    <>
      <State q={q} />
      <Err e={save.error || remove.error || materialize.error} />
      {data && data.blocks.length === 0 && <p className="empty">Nothing scheduled. Turn on a routine under Routines, import a planner, or add a block.</p>}
      {data && !data.stored && data.blocks.length > 0 && (
        <p className="row muted">This day follows your routine.
          <button onClick={() => materialize.mutate()} disabled={materialize.isPending}>Track or edit this day</button></p>
      )}
      <ul className="list">
        {data?.blocks.map((b) => (
          <li key={b.id} className={`block tone-${tone(b.category)}${nowMin !== undefined && nowMin >= b.startMin && nowMin < b.endMin ? ' now' : ''}`}>
            <span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span>
            <span className="bar" />
            {editing === b.id ? (
              <BlockForm block={b} onSave={(v) => save.mutate({ ...b, ...v })} onCancel={() => setEditing(null)} />
            ) : (
              <span><strong>{b.category}</strong><br />{b.activity}
                {b.actualNote && <><br /><em className="muted">{b.actualNote}</em></>}</span>
            )}
            <span className="row">
              {data.stored && editing !== b.id && <>
                <select aria-label={`Status for ${hm(b.startMin)}`} value={b.status ?? ''} onChange={(e) => save.mutate({ ...b, status: e.target.value || null })}>
                  <option value="">Not started</option>{STATUSES.map((s) => <option key={s} value={s}>{nice(s)}</option>)}
                </select>
                <button className="link" onClick={() => setEditing(b.id)}>Edit</button>
                {!b.status && <button className="link danger" onClick={() => remove.mutate(b.id)}>Delete</button>}
              </>}
            </span>
          </li>
        ))}
      </ul>
    </>
  );
}

function BlockForm({ block, onSave, onCancel }: { block?: Block; onSave: (v: any) => void; onCancel: () => void }) {
  return (
    <form className="grid" onSubmit={(e) => {
      const f = formData(e);
      const startMin = toMin(f.start);
      let endMin = toMin(f.end);
      if (endMin <= startMin) endMin += 1440; // crosses midnight
      onSave({ startMin, endMin, category: f.category, activity: f.activity, locked: !!f.locked,
        actualNote: f.actualNote ?? null, actualMin: f.actualMin ? Number(f.actualMin) : null });
    }}>
      <Field label="Start"><input name="start" type="time" required defaultValue={block ? hm(block.startMin) : ''} /></Field>
      <Field label="End"><input name="end" type="time" required defaultValue={block ? hm(block.endMin) : ''} /></Field>
      <Field label="Category"><input name="category" required defaultValue={block?.category} /></Field>
      <Field label="Activity"><input name="activity" required defaultValue={block?.activity} /></Field>
      {block && <Field label="Actual minutes"><input name="actualMin" type="number" min={0} max={1440} defaultValue={block.actualMin ?? ''} /></Field>}
      {block && <Field label="What happened"><input name="actualNote" defaultValue={block.actualNote ?? ''} /></Field>}
      <label className="row"><input type="checkbox" name="locked" defaultChecked={block?.locked} /> Fixed commitment</label>
      <div className="row"><button className="primary">Save</button><button type="button" onClick={onCancel}>Cancel</button></div>
    </form>
  );
}

export function AddBlock({ day }: { day: string }) {
  const [open, setOpen] = useState(false);
  const add = useSave(async (v: any) => { await api(`/days/${day}/blocks`, 'POST', v); setOpen(false); });
  if (!open) return <button onClick={() => setOpen(true)}>Add block</button>;
  return <div className="panel"><BlockForm onSave={(v) => add.mutate(v)} onCancel={() => setOpen(false)} /><Err e={add.error} /></div>;
}

/** Events from an imported calendar file, shown so clashes are visible. */
function Imported({ day }: { day: string }) {
  const q = useGet<any[]>(`/calendar/events?day=${day}`);
  const time = (s: string) => new Date(s).toLocaleTimeString(undefined, { hour: '2-digit', minute: '2-digit' });
  if (!q.data?.length) return null;
  return <section className="panel"><strong>From your calendar</strong><ul>{q.data.map((e) => <li key={e.uid}>{time(e.startsAt)}–{time(e.endsAt)} {e.title}</li>)}</ul></section>;
}

export default function Day() {
  const [params, setParams] = useSearchParams();
  const day = params.get('day') ?? iso(new Date());
  const go = (d: string) => d && setParams({ day: d });
  return (
    <Page title={new Date(day + 'T12:00').toLocaleDateString(undefined, { weekday: 'long', day: 'numeric', month: 'long', year: 'numeric' })}
      actions={<>
        <button onClick={() => go(addDays(day, -1))} aria-label="Previous day">‹</button>
        <input type="date" value={day} onChange={(e) => go(e.target.value)} aria-label="Date" />
        <button onClick={() => go(addDays(day, 1))} aria-label="Next day">›</button>
      </>}>
      <Imported day={day} />
      <AddBlock day={day} />
      <Timeline day={day} />
    </Page>
  );
}
