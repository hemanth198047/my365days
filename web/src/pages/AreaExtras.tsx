import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api, raw } from '../api';
import { Err, useGet, useSave } from '../ui';

function Upload({ label, accept, path, describe }: { label: string; accept: string; path: string; describe: (r: any) => string }) {
  const [said, setSaid] = useState('');
  const send = useSave(async (file: File) => {
    const body = new FormData();
    body.append('file', file);
    setSaid(describe(await (await raw(path, { method: 'POST', body })).json()));
  });
  return (
    <div className="panel">
      <label className="row">{label} <input type="file" accept={accept} onChange={(e) => { const f = e.target.files?.[0]; if (f) send.mutate(f); e.target.value = ''; }} /></label>
      {said && <p role="status">{said}</p>}
      <Err e={send.error} />
    </div>
  );
}

/** What only one area needs: what is coming, and files to bring in. */
export default function AreaExtras({ area }: { area: string }) {
  const coming = useGet<any[]>(`/modules/calendar/${area}`, area === 'business' || area === 'work');
  const [stream, setStream] = useState('Retail');
  return (
    <>
      {!!coming.data?.length && <section className="panel"><h2 style={{ marginTop: 0 }}>Coming up</h2>
        <ul>{coming.data.map((c, i) => <li key={i}>{c.day} · {c.name} <span className="muted">{c.type}</span></li>)}</ul></section>}
      {area === 'business' && <>
        <label className="row">Sales income stream <input value={stream} onChange={(e) => setStream(e.target.value)} maxLength={80} /></label>
        <Upload label="Import sales from your billing system (CSV: date, amount, reference)" accept=".csv,text/csv" path={`/imports/sales?stream=${encodeURIComponent(stream)}`}
          describe={(r) => `${r.added} sales added, ${r.alreadyThere} already there. ${r.problems.join('. ')}`} />
      </>}
      {area === 'wellness' && <Upload label="Import health data (CSV, or Apple Health export.xml)" accept=".csv,.xml" path="/imports/health"
        describe={(r) => `${r.added} days added, ${r.completed} existing days filled in.`} />}
      {area === 'learning' && <p className="muted">To get a study plan for a skill, create a goal for it and use <Link to="/coach">Coach</Link> to break it down, with or without AI.</p>}
    </>
  );
}

export function MaintenanceDone({ id }: { id: string }) {
  const done = useSave(() => api(`/modules/records/maintenance/${id}/done`, 'POST'));
  return <button onClick={() => done.mutate()}>Done today</button>;
}

export function Roadmap({ skill }: { skill: string }) {
  const make = useSave(async () => {
    await api('/goals', 'POST', { title: `Learn ${skill}`.slice(0, 200), level: 'QUARTER', startDate: new Date().toISOString().slice(0, 10),
      dueDate: new Date(Date.now() + 90 * 86400000).toISOString().slice(0, 10) });
  });
  return make.isSuccess ? <Link to="/coach">Goal created: plan it with the coach</Link> : <><button onClick={() => make.mutate()}>Make a learning plan</button><Err e={make.error} /></>;
}
