import { useState } from 'react';
import { api, download, raw } from '../api';
import { Err, Field, formData, useGet, useSave } from '../ui';

/** Fit check, quarters and months, coming sessions, budget, skills and files of one goal. */
export default function GoalPlan({ goal }: { goal: any }) {
  const base = `/goals/${goal.id}`;
  const q = useGet(`${base}/plan`);
  const [fit, setFit] = useState<any>(null);
  const [steps, setSteps] = useState<any[] | null>(null);
  const [said, setSaid] = useState('');
  const check = useSave(async (hours: string) => setFit(await api(`${base}/feasibility${hours ? `?totalHours=${Number(hours)}` : ''}`)));
  const preview = useSave(async () => setSteps(await api(`${base}/breakdown`)));
  const apply = useSave(async () => { const r = await api(`${base}/breakdown`, 'POST'); setSteps(null); setSaid(`Added ${r.added} steps under this goal.`); });
  const sessions = useSave(async (v: any) => { const r = await api(`${base}/sessions`, 'POST', v); setSaid(`Added ${r.added} sessions. Place them under Build schedule.`); });
  const save = useSave((v: any) => api(`${base}/resources`, 'PUT', v));
  const upload = useSave((file: File) => { const body = new FormData(); body.append('file', file); return raw(`${base}/files`, { method: 'POST', body }); });
  const remove = useSave((id: string) => api(`${base}/files/${id}`, 'DELETE'));
  const get = useSave((f: any) => download(`${base}/files/${f.id}`, f.name));
  const template = useSave(() => download(`${base}/template`, `${goal.title}.json`));
  const p = q.data;
  return (
    <details className="panel">
      <summary>Plan, budget and files</summary>
      <button className="link" onClick={() => template.mutate()}>Save this goal's plan as a reusable file</button>
      <Err e={template.error} />
      <form className="row" onSubmit={(e) => check.mutate(formData(e).hours ?? '')}>
        <input name="hours" type="number" min={1} step="any" placeholder="Total hours (optional)" aria-label="Total hours" />
        <button>Does it fit?</button>
      </form>
      {fit && <div role="status">
        <p className={fit.fits ? '' : 'warn'}>{fit.neededHours} hours over {fit.weeks} weeks is {fit.hoursPerWeek} a week. About {fit.openHoursPerWeek} are open. {fit.fits ? 'It fits.' : 'It does not fit.'}</p>
        <ul>{fit.options.map((o: string) => <li key={o}>{o}</li>)}</ul>
        <p className="muted">{fit.assumption}</p>
      </div>}

      <div className="row">
        <button onClick={() => preview.mutate()}>Preview quarters and months</button>
        {steps && <><button className="primary" onClick={() => apply.mutate()}>Add them</button><button onClick={() => setSteps(null)}>Discard</button></>}
      </div>
      {steps && <ul>{steps.map((s) => <li key={s.title}>{s.title}{s.criteria && <span className="muted"> · {s.criteria}</span>}
        <ul>{s.steps.map((m: any) => <li key={m.title}>{m.title}{m.criteria && <span className="muted"> · {m.criteria}</span>}</li>)}</ul></li>)}</ul>}

      <form className="row" onSubmit={(e) => { const f = formData(e); sessions.mutate({ hoursPerWeek: Number(f.hoursPerWeek), weeks: Number(f.weeks) }); }}>
        <input name="hoursPerWeek" type="number" min={0.5} max={60} step={0.5} required placeholder="Hours a week" aria-label="Hours a week" />
        <select name="weeks" defaultValue="4" aria-label="Weeks"><option value="4">next 4 weeks</option><option value="8">next 8 weeks</option><option value="12">next 12 weeks</option></select>
        <button>Add working sessions</button>
      </form>
      {said && <p role="status">{said}</p>}

      {p && <form key={q.dataUpdatedAt} className="grid" onSubmit={(e) => { const f = formData(e); save.mutate({ budget: f.budget ? Number(f.budget) : null, resources: f.resources || null, skills: f.skills || null }); }}>
        <Field label={`Budget (spent ${p.spent})`}><input name="budget" type="number" min={0} step="0.01" defaultValue={p.budget ?? ''} /></Field>
        <Field label="Resources needed"><textarea name="resources" defaultValue={p.resources ?? ''} /></Field>
        <Field label="Skills needed"><textarea name="skills" defaultValue={p.skills ?? ''} /></Field>
        <button>Save</button>
      </form>}

      <p><strong>Files</strong> <span className="muted">up to 2 MB each</span></p>
      <ul className="list">{p?.files.map((f: any) => <li key={f.id} className="row">
        <span style={{ flex: 1 }}>{f.name}</span><span className="muted">{Math.ceil(f.size / 1024)} KB</span>
        <button className="link" onClick={() => get.mutate(f)}>Download</button>
        <button className="link danger" onClick={() => remove.mutate(f.id)}>Remove</button></li>)}</ul>
      <input type="file" aria-label="Attach a file" onChange={(e) => { const f = e.target.files?.[0]; if (f) upload.mutate(f); e.target.value = ''; }} />
      <Err e={q.error || check.error || preview.error || apply.error || sessions.error || save.error || upload.error || remove.error || get.error} />
    </details>
  );
}
