import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, hm, iso, Page, toMin, useGet, useSave } from '../ui';

const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

function Preferences() {
  const q = useGet('/planner/preferences');
  const save = useSave((v: any) => api('/planner/preferences', 'PUT', v));
  const p = q.data;
  if (!p) return <Err e={q.error} />;
  return (
    <details className="panel">
      <summary>Planning limits: {p.maxMinutes} minutes a day, sessions of {p.sessionMinutes}</summary>
      <form key={q.dataUpdatedAt} className="grid" onSubmit={(e) => {
        const data = new FormData(e.currentTarget);
        const f = formData(e);
        save.mutate({ dayStart: toMin(f.dayStart), dayEnd: toMin(f.dayEnd) || 1440, maxMinutes: Number(f.maxMinutes), sessionMinutes: Number(f.sessionMinutes),
          breakMinutes: Number(f.breakMinutes), peak: f.peak, restDays: data.getAll('rest').reduce((bits: number, d) => bits | (1 << Number(d)), 0) });
      }}>
        <Field label="Plan from"><input type="time" name="dayStart" defaultValue={hm(p.dayStart)} required /></Field>
        <Field label="Plan until"><input type="time" name="dayEnd" defaultValue={hm(p.dayEnd % 1440)} required /></Field>
        <Field label="Task minutes a day, at most"><input type="number" name="maxMinutes" min={15} max={720} defaultValue={p.maxMinutes} required /></Field>
        <Field label="Session length"><input type="number" name="sessionMinutes" min={15} max={180} defaultValue={p.sessionMinutes} required /></Field>
        <Field label="Break between sessions"><input type="number" name="breakMinutes" min={0} max={60} defaultValue={p.breakMinutes} required /></Field>
        <Field label="Best concentration"><select name="peak" defaultValue={p.peak}><option value="MORNING">Morning</option><option value="AFTERNOON">Afternoon</option><option value="EVENING">Evening</option></select></Field>
        <div className="row"><span className="muted">Rest days:</span>{DAYS.map((d, i) => <label key={d} className="row"><input type="checkbox" name="rest" value={i} defaultChecked={!!(p.restDays & (1 << i))} />{d}</label>)}</div>
        <button>Save limits</button>
      </form>
      <Err e={save.error} />
    </details>
  );
}

/** Proposes blocks for open tasks. Nothing is added until approved. */
export function ScheduleBuilder({ goalId }: { goalId?: string }) {
  const [plan, setPlan] = useState<any>(null);
  const [done, setDone] = useState('');
  const [skip, setSkip] = useState<string[]>([]);
  const build = useSave(async (v: any) => { setDone(''); setSkip([]); setPlan(await api('/planner/build', 'POST', v)); });
  const decide = useSave(async (action: string) => {
    await api(`/replan/${plan.id}/${action}`, 'POST', action === 'approve' && skip.length ? { leaveOut: skip } : undefined);
    setDone(action === 'approve' ? 'Added to your schedule. You can undo this under Replan.' : 'Discarded. Nothing changed.');
    setPlan(null);
  });
  const goals = useGet<any[]>('/goals');
  return (
    <>
      <form className="panel row" onSubmit={(e) => { const f = formData(e); build.mutate({ from: f.from, days: Number(f.days), goalId: f.goalId || null }); }}>
        <Field label="From"><input type="date" name="from" defaultValue={iso(new Date())} required /></Field>
        <Field label="For"><select name="days" defaultValue="7"><option value="1">1 day</option><option value="7">1 week</option><option value="14">2 weeks</option><option value="28">4 weeks</option></select></Field>
        <Field label="Tasks"><select name="goalId" key={goals.data?.length} defaultValue={goalId ?? ''}><option value="">All open tasks</option>{goals.data?.map((g) => <option key={g.id} value={g.id}>{g.title}</option>)}</select></Field>
        <button className="primary" disabled={build.isPending}>{build.isPending ? 'Working…' : 'Propose schedule'}</button>
      </form>
      <Err e={build.error || decide.error} />
      {done && <p role="status">{done}</p>}
      {plan && <section className="panel">
        <p><strong>{plan.placedMinutes} minutes placed</strong>{plan.unplacedMinutes > 0 && <span className="warn">, {plan.unplacedMinutes} do not fit</span>}</p>
        <ul>{plan.explanation.map((line: string, i: number) => <li key={i} className={line.startsWith('No room') || line.startsWith('To fit') || line.startsWith('Overdue') ? 'warn' : ''}>{line}</li>)}</ul>
        {Object.entries<any[]>(plan.after).map(([day, blocks]) => <details key={day} open>
          <summary>{new Date(day + 'T12:00:00').toDateString()}</summary>
          <ul className="list">{blocks.filter((b) => b.source === 'PLANNER' && !plan.before[day].some((o: any) => o.id === b.id)).map((b) =>
            <li key={b.id}><label className="row"><input type="checkbox" checked={!skip.includes(b.id)} onChange={(e) => setSkip(e.target.checked ? skip.filter((x) => x !== b.id) : [...skip, b.id])} />
              <span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span> {b.activity} <span className="muted">{b.category}</span></label></li>)}</ul>
        </details>)}
        {plan.id && <div className="row"><button className="primary" disabled={decide.isPending} onClick={() => decide.mutate('approve')}>Approve</button>
          <button onClick={() => decide.mutate('reject')}>Discard</button></div>}
      </section>}
    </>
  );
}

export default function Builder() {
  return (
    <Page title="Build schedule">
      <p className="muted">Puts your open tasks into free time around your routine and calendar. Sleep, fixed and recorded blocks stay put.</p>
      <Preferences />
      <ScheduleBuilder />
    </Page>
  );
}
