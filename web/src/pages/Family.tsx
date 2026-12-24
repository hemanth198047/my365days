import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, hm, iso, nice, Page, State, toMin, useGet, useSave } from '../ui';
import { money } from './Dashboard';
import FamilyControls from './FamilyControls';

const ROLES = ['ADMIN', 'PARENT', 'ADULT', 'TEEN', 'CHILD'];
const KINDS = [['EVENT', 'Events'], ['TASK', 'Tasks and chores'], ['SHOPPING', 'Shopping list'], ['GOAL', 'Family goals'], ['MEETING', 'Family meetings'], ['ACTIVITY', 'Activities'], ['MILESTONE', 'Education milestones'], ['NOTE', 'Notes']];
const manages = (role: string) => ['ADMIN', 'PARENT', 'ADULT'].includes(role);

function Join() {
  const create = useSave((v: any) => api('/family', 'POST', v));
  const join = useSave((v: any) => api('/family/join', 'POST', v));
  return (
    <>
      <p className="muted">A family space holds only what members add to it. Your planner, journal, money and health stay private.</p>
      <h2>Start a family space</h2>
      <form className="panel row" onSubmit={(e) => create.mutate(formData(e))}>
        <input name="name" placeholder="Family name" required aria-label="Family name" />
        <input name="displayName" placeholder="Your name in the family" required aria-label="Your name" />
        <button className="primary">Create</button>
      </form>
      <h2>Join with an invitation code</h2>
      <form className="panel row" onSubmit={(e) => join.mutate(formData(e))}>
        <input name="code" placeholder="Code" required aria-label="Invitation code" />
        <input name="displayName" placeholder="Your name in the family" required aria-label="Your name" />
        <button>Join</button>
      </form>
      <Err e={create.error || join.error} />
    </>
  );
}

function Items({ kind, title, family }: { kind: string; title: string; family: any }) {
  const q = useGet<any[]>(`/family/items?kind=${kind}`);
  const add = useSave((v: any) => api('/family/items', 'POST', v));
  const change = useSave((v: any) => api(`/family/items/${v.id}`, 'PATCH', v));
  const del = useSave((id: string) => api(`/family/items/${id}`, 'DELETE'));
  const me = family.me;
  const canAdd = manages(me.role) || (me.role === 'TEEN' && kind !== 'GOAL');
  return (
    <>
      <h2>{title}</h2>
      {canAdd && <form className="row" onSubmit={(e) => {
        const form = e.currentTarget, v = formData(e);
        add.mutate({ kind, title: v.title, detail: v.detail || null, repeats: v.repeats || null, day: v.day || null, startMin: v.start ? toMin(v.start) : null, endMin: v.end ? toMin(v.end) : null, assignee: v.assignee }, { onSuccess: () => form.reset() });
      }}>
        <input name="title" required aria-label={title} placeholder="Add…" />
        {['EVENT', 'TASK', 'GOAL', 'MEETING', 'ACTIVITY', 'MILESTONE'].includes(kind) && <input type="date" name="day" required={kind === 'EVENT'} aria-label="Date" />}
        {(kind === 'MEETING' || kind === 'MILESTONE') && <input name="detail" placeholder={kind === 'MEETING' ? 'Agenda and decisions' : 'Details'} aria-label="Details" />}
        {(kind === 'EVENT' || kind === 'TASK' || kind === 'ACTIVITY') && <select name="repeats" aria-label="Repeats"><option value="">Once</option><option value="DAILY">Daily</option><option value="WEEKLY">Weekly</option><option value="MONTHLY">Monthly</option></select>}
        {(kind === 'EVENT' || kind === 'MEETING' || kind === 'ACTIVITY') && <><input type="time" name="start" aria-label="From" /><input type="time" name="end" aria-label="To" /></>}
        {kind === 'TASK' && <select name="assignee" aria-label="Who"><option value="">Anyone</option>
          {family.members.filter((m: any) => me.role !== 'TEEN' || m.id === me.id).map((m: any) => <option key={m.id} value={m.id}>{m.displayName}</option>)}</select>}
        <button>Add</button>
      </form>}
      <Err e={add.error || change.error || del.error} />
      <ul className="list">{q.data?.map((i) => <li key={i.id} className="row">
        {['TASK', 'SHOPPING', 'MEETING', 'ACTIVITY', 'MILESTONE', 'EVENT'].includes(kind) && (kind === 'TASK' || kind === 'SHOPPING' || manages(me.role)) && <input type="checkbox" aria-label={`Done: ${i.title}`} checked={i.done}
          disabled={!manages(me.role) && kind === 'TASK' && i.assignee !== me.id && i.createdBy !== me.id}
          onChange={(e) => change.mutate({ id: i.id, done: e.target.checked })} />}
        <span style={{ flex: 1, textDecoration: i.done ? 'line-through' : 'none' }}>{i.title}{' '}
          <span className="muted">{[i.day, i.startMin != null && hm(i.startMin) + (i.endMin != null ? '–' + hm(i.endMin) : ''), i.assigneeName, i.repeats && `repeats ${i.repeats.toLowerCase()}`, i.detail].filter(Boolean).join(' · ')}</span></span>
        {kind === 'GOAL' && <label className="row">{i.progress}%<input type="range" min={0} max={100} step={5} defaultValue={i.progress} disabled={!manages(me.role)}
          onPointerUp={(e) => change.mutate({ id: i.id, progress: Number(e.currentTarget.value) })} onKeyUp={(e) => change.mutate({ id: i.id, progress: Number(e.currentTarget.value) })} /></label>}
        {(manages(me.role) || (me.role === 'TEEN' && i.createdBy === me.id)) && <button className="link danger" onClick={() => del.mutate(i.id)}>Delete</button>}
      </li>)}</ul>
    </>
  );
}

function Availability() {
  const [day, setDay] = useState(iso(new Date()));
  const q = useGet<any[]>(`/family/availability?day=${day}`);
  return (
    <>
      <h2>Who is busy</h2>
      <input type="date" value={day} onChange={(e) => e.target.value && setDay(e.target.value)} aria-label="Day" />
      <State q={q} empty="Nobody is sharing busy times yet." />
      <ul className="list">{q.data?.map((m) => <li key={m.name}><strong>{m.name}</strong>{' '}
        {m.busy.length ? m.busy.map((b: number[]) => `${hm(b[0])}–${hm(b[1])}`).join(', ') : 'free'}</li>)}</ul>
    </>
  );
}

function Budget({ role }: { role: string }) {
  const [month, setMonth] = useState(iso(new Date()).slice(0, 7));
  const [y, m] = month.split('-').map(Number);
  const q = useGet(`/family/budget?year=${y}&month=${m}`);
  const limit = useSave((v: any) => api('/family/budget', 'PUT', v));
  const spend = useSave((v: any) => api('/family/expenses', 'POST', v));
  return (
    <>
      <h2>Family budget</h2>
      <input type="month" value={month} onChange={(e) => e.target.value && setMonth(e.target.value)} aria-label="Month" />
      <table><thead><tr><th>Category</th><th>Limit</th><th>Spent</th></tr></thead>
        <tbody>{q.data?.lines.map((l: any) => <tr key={l.category}><td>{l.category}</td><td>{l.monthlyLimit == null ? '—' : money(l.monthlyLimit)}</td>
          <td className={l.monthlyLimit != null && l.spent > l.monthlyLimit ? 'error' : ''}>{money(l.spent)}</td></tr>)}</tbody></table>
      {(role === 'ADMIN' || role === 'PARENT') && <form className="row" onSubmit={(e) => limit.mutate(formData(e))}>
        <input name="category" placeholder="Category" required aria-label="Budget category" />
        <input name="monthlyLimit" type="number" min={0} step="0.01" placeholder="Monthly limit" required aria-label="Monthly limit" />
        <button>Set limit</button></form>}
      <form className="row" onSubmit={(e) => { const form = e.currentTarget; spend.mutate(formData(e), { onSuccess: () => form.reset() }); }}>
        <input type="date" name="day" defaultValue={iso(new Date())} required aria-label="Date" />
        <input name="category" placeholder="Category" required aria-label="Expense category" />
        <input name="amount" type="number" min={0.01} step="0.01" placeholder="Amount" required aria-label="Amount" />
        <input name="note" placeholder="Note" aria-label="Note" />
        <button>Add shared expense</button></form>
      <p className="muted">A shared expense is also in your own Money page. The family sees only expenses added here.</p>
      <Err e={limit.error || spend.error} />
      <ul className="list">{q.data?.entries.map((e: any) => <li key={e.id}>{e.day} · {e.category} · {money(e.amount)} <span className="muted">{e.displayName} {e.note}</span></li>)}</ul>
    </>
  );
}

function Members({ family }: { family: any }) {
  const me = family.me;
  const [code, setCode] = useState<string>();
  const invite = useSave(async (v: any) => setCode((await api('/family/invites', 'POST', { role: v.role, guardianConsent: !!v.guardianConsent })).code));
  const role = useSave((v: any) => api(`/family/members/${v.id}/role`, 'PUT', { role: v.role }));
  const remove = useSave((id: string) => api(`/family/members/${id}`, 'DELETE'));
  const share = useSave((on: boolean) => api('/family/sharing', 'PUT', { shareAvailability: on }));
  const leave = useSave(() => api('/family/leave', 'POST'));
  const invitable = me.role === 'ADMIN' ? ROLES : me.role === 'PARENT' ? ['TEEN', 'CHILD'] : [];
  return (
    <>
      <h2>Members and sharing</h2>
      <ul className="list">{family.members.map((m: any) => <li key={m.id} className="row"><strong style={{ flex: 1 }}>{m.displayName}</strong>
        {me.role === 'ADMIN' ? <select value={m.role} aria-label={`Role of ${m.displayName}`} onChange={(e) => role.mutate({ id: m.id, role: e.target.value })}>{ROLES.map((r) => <option key={r} value={r}>{nice(r)}</option>)}</select> : <span className="tag">{nice(m.role)}</span>}
        {me.role === 'ADMIN' && m.id !== me.id && <button className="link danger" onClick={() => confirm(`Remove ${m.displayName}?`) && remove.mutate(m.id)}>Remove</button>}</li>)}</ul>
      <label className="row"><input type="checkbox" checked={!!family.members.find((m: any) => m.id === me.id)?.shareAvailability} onChange={(e) => share.mutate(e.target.checked)} />
        Let the family see when I am busy (times only)</label>
      {invitable.length > 0 && <form className="row" onSubmit={(e) => invite.mutate(formData(e))}>
        <Field label="Invite as"><select name="role" defaultValue={invitable[invitable.length - 1]}>{invitable.map((r) => <option key={r} value={r}>{nice(r)}</option>)}</select></Field>
        <label className="row"><input type="checkbox" name="guardianConsent" />For a child: I am their parent or guardian and consent to their account</label>
        <button>Create code</button></form>}
      {code && <p className="panel">Give this code to one person. It works once, for seven days: <strong>{code}</strong></p>}
      <button className="link danger" onClick={() => confirm('Leave this family space?') && leave.mutate()}>Leave family</button>
      <Err e={invite.error || role.error || remove.error || share.error || leave.error} />
    </>
  );
}

export default function Family() {
  const q = useGet('/family');
  const f = q.data;
  return (
    <Page title={f?.joined ? f.name : 'Family'}>
      <State q={q} />
      {f && !f.joined && <Join />}
      {f?.joined && <>
        {KINDS.map(([kind, title]) => <Items key={kind} kind={kind} title={title} family={f} />)}
        <Availability />
        {manages(f.me.role) && <Budget role={f.me.role} />}
        {(f.me.role === 'ADMIN' || f.me.role === 'PARENT') && <FamilyControls />}
        <Members family={f} />
      </>}
    </Page>
  );
}
