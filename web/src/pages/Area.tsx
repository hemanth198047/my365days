import { useState } from 'react';
import { api } from '../api';
import ClassStarters from './ClassStarters';
import AreaExtras, { MaintenanceDone, Roadmap } from './AreaExtras';
import { Err, Field, formData, Page, State, useGet, useSave } from '../ui';

interface F { name: string; label: string; kind: string; required: boolean; options?: string[]; min?: number; max?: number }
interface T { id: string; area: string; label: string; fields: F[]; check: boolean }

function Input({ f, value }: { f: F; value: any }) {
  const refs = useGet<any[]>(`/modules/records/${f.options?.[0]}`, f.kind === 'REF');
  const common = { name: f.name, required: f.required, defaultValue: value ?? '' };
  if (f.kind === 'CHOICE') return <select {...common} defaultValue={value ?? f.options![0]}>{f.options!.map((o) => <option key={o}>{o}</option>)}</select>;
  if (f.kind === 'REF') return <select {...common} key={refs.data?.length}><option value="">None</option>{refs.data?.map((r) => <option key={r.id} value={r.id}>{r.name}</option>)}</select>;
  if (f.kind === 'LONG') return <textarea {...common} rows={2} />;
  const type = f.kind === 'NUMBER' ? 'number' : f.kind === 'DATE' ? 'date' : f.kind === 'TIME' ? 'time' : 'text';
  return <input {...common} type={type} min={f.min} max={f.max} step={f.kind === 'NUMBER' ? 'any' : undefined} />;
}

function Records({ type }: { type: T }) {
  const q = useGet<any[]>(`/modules/records/${type.id}`);
  const ref = type.fields.find((f) => f.kind === 'REF');
  const parents = useGet<any[]>(`/modules/records/${ref?.options?.[0]}`, !!ref);
  const [editing, setEditing] = useState<any>(null);
  const [open, setOpen] = useState(false);
  const save = useSave(async (v: any) => {
    await api(`/modules/records/${type.id}${editing ? '/' + editing.id : ''}`, editing ? 'PUT' : 'POST', v);
    setEditing(null); setOpen(false);
  });
  const del = useSave((id: string) => api(`/modules/records/${type.id}/${id}`, 'DELETE'));
  const tick = useSave((v: any) => api(`/modules/records/${type.id}/${v.id}/check?done=${v.done}`, 'POST'));
  const review = useSave((v: any) => api(`/modules/records/${type.id}/${v.id}/review?remembered=${v.ok}`, 'POST'));
  const [shown, setShown] = useState<string>();
  const parentName = (id: string) => parents.data?.find((p) => p.id === id)?.name;
  const summary = (r: any) => [parentName(r.parent), ...type.fields.filter((f) => f.name !== 'name' && f.kind !== 'REF' && f.kind !== 'LONG' && r[f.name] != null)
    .map((f) => `${f.label}: ${r[f.name]}`)].filter(Boolean).join(' · ');
  return (
    <section>
      <div className="row"><h2 style={{ flex: 1 }}>{type.label}</h2><button onClick={() => { setEditing(null); setOpen(!open); }}>{open ? 'Close' : 'Add'}</button></div>
      {open && <form key={editing?.id ?? 'new'} className="panel grid" onSubmit={(e) => save.mutate(formData(e))}>
        {type.fields.map((f) => <Field key={f.name} label={f.label}><Input f={f} value={editing?.[f.name]} /></Field>)}
        <button className="primary" disabled={save.isPending}>Save</button>
      </form>}
      <Err e={save.error || del.error || tick.error || review.error} />
      <State q={q} />
      <ul className="list">{q.data?.map((r) => <li key={r.id} className="row">
        {type.check && <input type="checkbox" aria-label={`Done today: ${r.name}`} checked={r.doneToday} onChange={(e) => tick.mutate({ id: r.id, done: e.target.checked })} />}
        <span style={{ flex: 1 }}><strong>{r.name}</strong> <span className="muted">{summary(r)}{type.check && ` · streak ${r.streak} days`}</span></span>
        {type.id === 'flashcard' && <><button onClick={() => setShown(shown === r.id ? undefined : r.id)}>{shown === r.id ? 'Hide answer' : 'Show answer'}</button>
          {shown === r.id && <span style={{ flexBasis: '100%' }}>{r.answer}</span>}</>}
        {(type.id === 'revision' || (type.id === 'flashcard' && shown === r.id)) && <><button onClick={() => review.mutate({ id: r.id, ok: true })}>Remembered</button><button onClick={() => review.mutate({ id: r.id, ok: false })}>Forgot</button></>}
        {type.id === 'maintenance' && <MaintenanceDone id={r.id} />}
        {type.id === 'skill' && <Roadmap skill={r.name} />}
        <button className="link" onClick={() => { setEditing(r); setOpen(true); }}>Edit</button>
        <button className="link danger" onClick={() => confirm('Delete this record?') && del.mutate(r.id)}>Delete</button>
      </li>)}</ul>
    </section>
  );
}

const NOTES: Record<string, string> = {
  work: 'Records here are never sent to the AI coach. Follow your employer’s rules on what you may store outside work systems.',
  wellness: 'For your own tracking only, not medical advice. The journal is private and never shared with family or the AI coach.',
};

export default function Area({ area, title }: { area: string; title: string }) {
  const types = useGet<T[]>('/modules/types');
  const insights = useGet<string[]>(`/modules/insights/${area}`);
  return (
    <Page title={title}>
      {NOTES[area] && <p className="muted">{NOTES[area]}</p>}
      <State q={types} />
      {area === 'student' && <ClassStarters />}
      <AreaExtras area={area} />
      {!!insights.data?.length && <section className="panel"><ul>{insights.data.map((i) => <li key={i}>{i}</li>)}</ul></section>}
      {types.data?.filter((t) => t.area === area).map((t) => <Records key={t.id} type={t} />)}
    </Page>
  );
}
