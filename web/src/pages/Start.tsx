import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Err, Field, hm, Page, State, toMin, useGet, useSave } from '../ui';
import { Dictate } from '../voice';
import { ScheduleBuilder } from './Builder';

const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];
const ROLES = ['WORKING_PROFESSIONAL', 'SENIOR_EXECUTIVE', 'SOFTWARE_ENGINEER', 'ENTREPRENEUR', 'RETAIL_OWNER', 'FREELANCER', 'HOMEMAKER',
  'SCHOOL_STUDENT', 'CLASS_6_STUDENT', 'CLASS_12_STUDENT', 'COLLEGE_STUDENT', 'EXAM_ASPIRANT', 'TEACHER', 'RETIRED', 'CUSTOM'];
const label = (s: string) => s.charAt(0) + s.slice(1).toLowerCase().replace(/_/g, ' ');

interface Answers {
  roles: string[]; wake: number; bed: number; workDays: number; workStart: number | null; workEnd: number | null; commuteMinutes: number;
  exerciseMinutes: number; familyMinutes: number; restDays: number; peak: string; focusMinutes: number;
  goals: { title: string; hoursPerWeek: number; dueDate?: string | null }[]; challenge: string;
}
// Starting values are shown for the user to change. Nothing is saved until they approve.
const START: Answers = { roles: [], wake: 360, bed: 1350, workDays: 31, workStart: 540, workEnd: 1080, commuteMinutes: 30, exerciseMinutes: 30,
  familyMinutes: 60, restDays: 0, peak: 'MORNING', focusMinutes: 120, goals: [], challenge: '' };

const bits = (names: any, old: number) => Array.isArray(names) ? names.reduce((b: number, n: string) => b | (DAYS.indexOf(n) >= 0 ? 1 << DAYS.indexOf(n) : 0), 0) : old;

/** Copies what the conversation collected into the form, keeping only values of the right shape. */
function merge(old: Answers, got: any): Answers {
  const num = (k: keyof Answers) => (Number.isFinite(got[k]) ? Math.round(got[k]) : old[k]) as number;
  return {
    ...old,
    roles: Array.isArray(got.roles) ? got.roles.filter((r: string) => ROLES.includes(r)).slice(0, 6) : old.roles,
    wake: num('wake'), bed: num('bed'), commuteMinutes: num('commuteMinutes'), exerciseMinutes: num('exerciseMinutes'),
    familyMinutes: num('familyMinutes'), focusMinutes: num('focusMinutes'),
    workStart: num('workStart'), workEnd: num('workEnd'), workDays: bits(got.workDays, old.workDays), restDays: bits(got.restDays, old.restDays),
    peak: ['MORNING', 'AFTERNOON', 'EVENING'].includes(got.peak) ? got.peak : old.peak,
    goals: Array.isArray(got.goals) ? got.goals.filter((g: any) => typeof g?.title === 'string').slice(0, 5)
      .map((g: any) => ({ title: g.title.slice(0, 150), hoursPerWeek: Number(g.hoursPerWeek) || 3, dueDate: g.dueDate || null })) : old.goals,
    challenge: typeof got.challenge === 'string' ? got.challenge : old.challenge,
  };
}

function Conversation({ onAnswers }: { onAnswers: (a: any) => void }) {
  const [messages, setMessages] = useState<{ role: string; content: string }[]>([]);
  const [answers, setAnswers] = useState<any>({});
  const [text, setText] = useState('');
  const [ready, setReady] = useState(false);
  const send = useSave(async (content: string) => {
    const next = [...messages, { role: 'user', content }];
    const r = await api('/onboarding/chat', 'POST', { messages: next.slice(-30), answers });
    setMessages([...next, { role: 'assistant', content: r.reply }]);
    setAnswers(r.answers); setReady(r.ready); setText('');
    onAnswers(r.answers);
  });
  return (
    <section className="panel">
      <h2 style={{ marginTop: 0 }}>Talk it through</h2>
      <p className="muted">What you type here is sent to the AI provider. Leave out names, addresses, employer secrets and health details. The answers appear below for you to check.</p>
      <ul className="list">
        <li><strong>Guide</strong><div>Tell me a little about your days. What do you do, and when do you usually wake up and go to bed?</div></li>
        {messages.map((m, i) => <li key={i}><strong>{m.role === 'user' ? 'You' : 'Guide'}</strong><div style={{ whiteSpace: 'pre-wrap' }}>{m.content}</div></li>)}
      </ul>
      <form className="row" onSubmit={(e) => { e.preventDefault(); if (text.trim()) send.mutate(text.trim()); }}>
        <input style={{ flex: 1 }} value={text} onChange={(e) => setText(e.target.value)} maxLength={2000} aria-label="Your answer" />
        <Dictate onText={(t) => setText((old) => (old ? old + ' ' : '') + t)} />
        <button className="primary" disabled={send.isPending}>{send.isPending ? 'Thinking…' : 'Send'}</button>
      </form>
      {ready && <p role="status">That is enough to propose a routine. Check the answers below, then preview.</p>}
      <Err e={send.error} />
    </section>
  );
}

function DayPicker({ value, onChange }: { value: number; onChange: (v: number) => void }) {
  return <div className="row">{DAYS.map((d, i) => <label key={d} className="row"><input type="checkbox" checked={!!(value & (1 << i))} onChange={() => onChange(value ^ (1 << i))} />{d}</label>)}</div>;
}

export default function Start() {
  const status = useGet('/onboarding');
  const [a, setA] = useState<Answers>(START);
  const [step, setStep] = useState(0);
  const [preview, setPreview] = useState<any>(null);
  const [result, setResult] = useState<any>(null);
  const set = (patch: Partial<Answers>) => { setA((old) => ({ ...old, ...patch })); setPreview(null); };
  const look = useSave(async () => setPreview(await api('/onboarding/preview', 'POST', a)));
  const apply = useSave(async () => setResult(await api('/onboarding/apply', 'POST', a)));
  const time = (value: number | null, onChange: (v: number) => void) => <input type="time" value={value == null ? '' : hm(value)} onChange={(e) => e.target.value && onChange(toMin(e.target.value))} />;
  const number = (value: number, max: number, onChange: (v: number) => void) => <input type="number" min={0} max={max} value={value} onChange={(e) => onChange(Number(e.target.value))} />;
  const goal = (i: number, patch: any) => set({ goals: a.goals.map((g, j) => (j === i ? { ...g, ...patch } : g)) });

  if (result) return (
    <Page title="Your first schedule">
      <p>Created the routine "{result.routine}", {result.goals} goal(s) and {result.tasks} task(s) for the next four weeks. Now place them into your days.</p>
      <ScheduleBuilder />
      <p><Link to="/today">Go to Today</Link> · <Link to="/tasks">Rename the tasks</Link></p>
    </Page>
  );

  const steps = [
    { title: 'About you', body: <div className="row">{ROLES.map((r) => <label key={r} className="row"><input type="checkbox" checked={a.roles.includes(r)}
      onChange={() => set({ roles: a.roles.includes(r) ? a.roles.filter((x) => x !== r) : [...a.roles, r] })} />{label(r)}</label>)}</div> },
    { title: 'Sleep and concentration', body: <div className="grid">
      <Field label="Wake up">{time(a.wake, (wake) => set({ wake }))}</Field><Field label="Go to bed">{time(a.bed, (bed) => set({ bed }))}</Field>
      <Field label="You concentrate best in the"><select value={a.peak} onChange={(e) => set({ peak: e.target.value })}><option value="MORNING">Morning</option><option value="AFTERNOON">Afternoon</option><option value="EVENING">Evening</option></select></Field>
    </div> },
    { title: 'Work or school', body: <>
      <label className="row"><input type="checkbox" checked={a.workStart != null} onChange={(e) => set(e.target.checked ? { workStart: 540, workEnd: 1080, workDays: 31 } : { workStart: null, workEnd: null, workDays: 0, commuteMinutes: 0 })} />I have regular hours</label>
      {a.workStart != null && <><DayPicker value={a.workDays} onChange={(workDays) => set({ workDays })} /><div className="grid">
        <Field label="Start">{time(a.workStart, (workStart) => set({ workStart }))}</Field><Field label="End">{time(a.workEnd, (workEnd) => set({ workEnd }))}</Field>
        <Field label="Travel each way (minutes)">{number(a.commuteMinutes, 240, (commuteMinutes) => set({ commuteMinutes }))}</Field></div></>}
    </> },
    { title: 'Health, family and rest', body: <><div className="grid">
      <Field label="Exercise minutes a day">{number(a.exerciseMinutes, 180, (exerciseMinutes) => set({ exerciseMinutes }))}</Field>
      <Field label="Family minutes an evening">{number(a.familyMinutes, 240, (familyMinutes) => set({ familyMinutes }))}</Field>
      <Field label="Minutes a day for your goals">{number(a.focusMinutes, 480, (focusMinutes) => set({ focusMinutes }))}</Field></div>
      <p className="muted">Days with no goal work:</p><DayPicker value={a.restDays} onChange={(restDays) => set({ restDays })} /></> },
    { title: 'What you want to achieve', body: <>
      {a.goals.map((g, i) => <div key={i} className="row">
        <input style={{ flex: 1 }} value={g.title} maxLength={150} placeholder="Goal" aria-label={`Goal ${i + 1}`} onChange={(e) => goal(i, { title: e.target.value })} />
        <input type="number" min={0.5} max={40} step={0.5} value={g.hoursPerWeek} aria-label="Hours a week" onChange={(e) => goal(i, { hoursPerWeek: Number(e.target.value) })} /><span className="muted">h a week, by</span>
        <input type="date" value={g.dueDate ?? ''} aria-label="Finish by" onChange={(e) => goal(i, { dueDate: e.target.value || null })} />
        <button type="button" className="link danger" onClick={() => set({ goals: a.goals.filter((_, j) => j !== i) })}>Remove</button></div>)}
      {a.goals.length < 5 && <button type="button" onClick={() => set({ goals: [...a.goals, { title: '', hoursPerWeek: 3, dueDate: null }] })}>Add a goal</button>}
      <Field label="What usually gets in your way? (optional)"><input value={a.challenge} maxLength={1000} onChange={(e) => set({ challenge: e.target.value })} /></Field>
    </> },
  ];
  const incomplete = a.roles.length === 0 || a.goals.some((g) => !g.title.trim());

  return (
    <Page title="Get started">
      <State q={status} />
      {status.data?.done && <p className="panel">You have done this before. Running it again adds a new routine and any new goals; your saved days are not changed.</p>}
      {status.data?.aiAvailable && <Conversation onAnswers={(got) => { setA((old) => merge(old, got)); setPreview(null); }} />}
      <section className="panel">
        <p className="muted">Step {step + 1} of {steps.length}. Skip ahead whenever you like and change anything later.</p>
        <h2 style={{ marginTop: 0 }}>{steps[step].title}</h2>
        {steps[step].body}
        <div className="row" style={{ marginTop: '1rem' }}>
          <button type="button" disabled={step === 0} onClick={() => setStep(step - 1)}>Back</button>
          {step < steps.length - 1 && <button type="button" onClick={() => setStep(step + 1)}>Next</button>}
          <button className="primary" disabled={incomplete || look.isPending} onClick={() => look.mutate()}>Preview my routine</button>
          {a.roles.length === 0 && <span className="muted">Choose at least one role in step 1.</span>}
        </div>
      </section>
      <Err e={look.error || apply.error} />
      {preview && <section className="panel">
        {preview.warnings.map((w: string) => <p key={w} className="warn">{w}</p>)}
        <p className="muted">About {preview.openHoursPerWeek} hours a week are open for your goals.</p>
        <div className="grid" style={{ alignItems: 'start' }}>{(['weekday', 'weekend'] as const).map((k) => <div key={k}>
          <h2>{k === 'weekday' ? 'Working day' : 'Other days'}</h2>
          <ul className="list">{preview[k].map((b: any) => <li key={b.startMin}><span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span> {b.activity}</li>)}</ul></div>)}</div>
        <button className="primary" disabled={apply.isPending} onClick={() => apply.mutate()}>Looks right, create it</button>
      </section>}
    </Page>
  );
}
