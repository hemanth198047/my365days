import { useState } from 'react';
import { api } from '../api';
import { Dictate, ReadAloud } from '../voice';
import { ScheduleBuilder } from './Builder';
import Commands from './Commands';
import { Err, Field, formData, Page, State, useGet, useSave } from '../ui';

const PROMPTS = ['What should I do today?', 'What should I do in the next 30 minutes?', 'Which goals am I neglecting?',
  'I am exhausted today. Help me plan a lighter day.', 'Prepare my weekly review.'];
const QUESTIONS = ['Work or study hours', 'Sleep and rest days', 'Family responsibilities', 'Business responsibilities',
  'Skills I have and want', 'Biggest productivity challenge', 'What matters most this year'];
const STYLES = ['Friendly companion', 'Professional mentor', 'Student study partner', 'Business coach', 'Calm productivity guide', 'Direct accountability partner'];

function Chat({ configured }: { configured: boolean }) {
  const q = useGet<any[]>('/ai/messages');
  const [text, setText] = useState(() => new URLSearchParams(window.location.search).get('ask') ?? '');
  const send = useSave(async (message: string) => { await api('/ai/chat', 'POST', { message }); setText(''); });
  const clear = useSave(() => api('/ai/messages', 'DELETE'));
  return (
    <section className="panel">
      <ul className="list">{q.data?.map((m) => <li key={m.id}><strong>{m.role === 'user' ? 'You' : 'Coach'}</strong><div style={{ whiteSpace: 'pre-wrap' }}>{m.content}</div>{m.role !== 'user' && <ReadAloud text={m.content} />}</li>)}</ul>
      <div className="row">{PROMPTS.map((p) => <button key={p} disabled={!configured} onClick={() => setText(p)}>{p}</button>)}</div>
      <form className="row" style={{ marginTop: '.75rem' }} onSubmit={(e) => { e.preventDefault(); if (text.trim()) send.mutate(text); }}>
        <input style={{ flex: 1 }} value={text} onChange={(e) => setText(e.target.value)} disabled={!configured} aria-label="Message to coach" />
        <Dictate onText={(t) => setText((old) => (old ? old + ' ' : '') + t)} />
        <button className="primary" disabled={!configured || send.isPending}>{send.isPending ? 'Thinking…' : 'Send'}</button>
        {!!q.data?.length && <button type="button" className="link danger" onClick={() => confirm('Delete the conversation?') && clear.mutate()}>Delete chat</button>}
      </form>
      <Err e={send.error} />
    </section>
  );
}

function Breakdown({ configured }: { configured: boolean }) {
  const goals = useGet<any[]>('/goals');
  const [proposal, setProposal] = useState<any>(null);
  const [skip, setSkip] = useState<Set<string>>(new Set());
  const make = useSave(async (v: any) => { setProposal({ ...(await api('/ai/decompose', 'POST', v)), goalId: v.goalId }); setSkip(new Set()); setAdded(''); });
  const approve = useSave(async () => {
    const p = proposal.plan;
    await api(`/ai/proposals/${proposal.id}/approve`, 'POST', { ...p, goals: p.goals.filter((_: any, i: number) => !skip.has('g' + i)), tasks: p.tasks.filter((_: any, i: number) => !skip.has('t' + i)) });
    setAdded(p.tasks.length ? proposal.goalId : '');
    setProposal(null);
  });
  const [added, setAdded] = useState('');
  const toggle = (k: string) => { const next = new Set(skip); next.has(k) ? next.delete(k) : next.add(k); setSkip(next); };
  return (
    <>
      <h2>Break a goal into a plan</h2>
      <form className="panel grid" onSubmit={(e) => {
        const f = formData(e);
        make.mutate({ goalId: f.goalId, hoursPerWeek: Number(f.hours), constraints: f.constraints, useAi: !!f.useAi });
      }}>
        <Field label="Goal"><select name="goalId" required><option value="">Choose a goal</option>{goals.data?.map((g) => <option key={g.id} value={g.id}>{g.title}</option>)}</select></Field>
        <Field label="Hours a week you can give"><input name="hours" type="number" min={0.5} max={80} step={0.5} defaultValue={5} required /></Field>
        <Field label="Constraints"><input name="constraints" placeholder="Full-time job, weekends for family" /></Field>
        <label className="row"><input type="checkbox" name="useAi" defaultChecked={configured} disabled={!configured} /> Use AI</label>
        <button className="primary" disabled={make.isPending}>Propose plan</button>
      </form>
      <Err e={make.error || approve.error} />
      {added && <><h2>Put these tasks into your days</h2><ScheduleBuilder goalId={added} /></>}
      {proposal && <section className="panel">
        <p>{proposal.plan.summary}</p>
        {[...proposal.plan.assumptions, ...proposal.plan.risks].map((r: string) => <p key={r} className="warn">{r}</p>)}
        <p className="muted">Untick anything you do not want. Nothing is added until you approve.</p>
        <ul className="list">
          {proposal.plan.goals.map((g: any, i: number) => <li key={'g' + i}><label className="row"><input type="checkbox" checked={!skip.has('g' + i)} onChange={() => toggle('g' + i)} />
            <span className="tag">{g.level.toLowerCase()}</span>{g.title} <span className="muted">{g.startDate} to {g.dueDate}</span></label></li>)}
          {proposal.plan.tasks.map((t: any, i: number) => <li key={'t' + i}><label className="row"><input type="checkbox" checked={!skip.has('t' + i)} onChange={() => toggle('t' + i)} />
            <span className="tag">task</span>{t.title} <span className="muted">{t.dueDate}</span></label></li>)}
        </ul>
        <button className="primary" onClick={() => approve.mutate()}>Approve selected</button> <button onClick={() => setProposal(null)}>Discard</button>
      </section>}
    </>
  );
}

function Memory() {
  const q = useGet<any[]>('/ai/memory');
  const add = useSave((v: any) => api('/ai/memory', 'POST', { ...v, enabled: true }));
  const put = useSave((m: any) => api(`/ai/memory/${m.id}`, 'PUT', m));
  const del = useSave((id: string) => api(`/ai/memory/${id}`, 'DELETE'));
  const answered = new Set(q.data?.map((m) => m.topic));
  const next = QUESTIONS.find((t) => !answered.has(t));
  return (
    <>
      <h2>About you</h2>
      <p className="muted">Answer one at a time, whenever you like. You can correct, switch off or delete anything here.</p>
      <form key={next} className="panel row" onSubmit={(e) => { const form = e.currentTarget; add.mutate(formData(e), { onSuccess: () => form.reset() }); }}>
        <input name="topic" defaultValue={next ?? ''} placeholder="Topic" required aria-label="Topic" />
        <input name="content" style={{ flex: 1 }} required aria-label="Your answer" placeholder="Your answer" />
        <button>Remember</button>
      </form>
      <ul className="list">{q.data?.map((m) => <li key={m.id} className="row">
        <input type="checkbox" checked={m.enabled} aria-label={`Use: ${m.topic}`} onChange={(e) => put.mutate({ ...m, enabled: e.target.checked })} />
        <strong>{m.topic}</strong>
        <input style={{ flex: 1 }} defaultValue={m.content} aria-label={m.topic} onBlur={(e) => e.target.value && e.target.value !== m.content && put.mutate({ ...m, content: e.target.value })} />
        <button className="link danger" onClick={() => del.mutate(m.id)}>Delete</button></li>)}</ul>
      <Err e={add.error || put.error || del.error} />
    </>
  );
}

export default function Coach() {
  const q = useGet('/ai');
  const save = useSave((v: any) => api('/ai/settings', 'PUT', v));
  const [preview, setPreview] = useState<string>();
  const show = useSave(async () => setPreview((await api('/ai/context')).context));
  const s = q.data;
  return (
    <Page title="Coach">
      <State q={q} />
      {s && <>
        {!s.configured && <p className="panel">AI is not set up on this server. Planning, the template breakdown and everything else work without it.
          To turn it on, set AI_PROVIDER, AI_MODEL and AI_API_KEY in the environment file.</p>}
        <Commands />
        <Chat configured={s.configured} />
        <Breakdown configured={s.configured} />
        <Memory />
        <h2>What the AI may see</h2>
        <form key={q.dataUpdatedAt} className="panel" onSubmit={(e) => {
          const data = new FormData(e.currentTarget); e.preventDefault();
          save.mutate({ shared: data.getAll('shared'), dailyRequests: Number(data.get('dailyRequests')), monthlyTokens: Number(data.get('monthlyTokens')), coachingStyle: data.get('coachingStyle') });
        }}>
          <p className="muted">Nothing is shared unless ticked. "work" covers employer-related schedule blocks; leave it off unless your employer allows it. What you type in chat is always sent.</p>
          <div className="row">{s.categories.map((c: string) => <label key={c} className="row"><input type="checkbox" name="shared" value={c} defaultChecked={s.shared.includes(c)} />{c}</label>)}</div>
          <div className="grid" style={{ marginTop: '.75rem' }}>
            <Field label="Coaching style"><select name="coachingStyle" defaultValue={s.coachingStyle}>{STYLES.map((x) => <option key={x}>{x}</option>)}</select></Field>
            <Field label="Requests a day"><input name="dailyRequests" type="number" min={0} max={1000} defaultValue={s.dailyRequests} /></Field>
            <Field label="Tokens a month"><input name="monthlyTokens" type="number" min={0} defaultValue={s.monthlyTokens} /></Field>
          </div>
          <p className="muted">Used: {s.usage.requestsToday} requests today, {s.usage.tokensThisMonth} tokens this month{s.configured && ` (${s.provider}, ${s.model})`}.{s.usage.estimatedMonthCost != null && ` Estimated cost this month: ${s.usage.estimatedMonthCost}.`}</p>
          <div className="row"><button className="primary">Save</button><button type="button" onClick={() => show.mutate()}>Show what would be sent</button></div>
          <Err e={save.error || show.error} />
          {preview && <pre style={{ whiteSpace: 'pre-wrap' }}>{preview}</pre>}
        </form>
      </>}
    </Page>
  );
}
