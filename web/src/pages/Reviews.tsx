import { useState } from 'react';
import { useMutation } from '@tanstack/react-query';
import { api } from '../api';
import { Err, Field, formData, iso, nice, Page, State, useGet, useSave } from '../ui';

const PERIODS = ['MORNING', 'DAY', 'WEEK', 'MONTH', 'QUARTER', 'HALF_YEAR', 'YEAR'];
const QUESTIONS: [string, string][] = [
  ['wentWell', 'What went well?'], ['wentBadly', 'What did not go well?'], ['blockers', 'What blocked progress?'], ['learned', 'What did you learn?'],
  ['stopDoing', 'What should you stop doing?'], ['continueDoing', 'What should you continue?'], ['changeNext', 'What should you change?'],
  ['nextAction', 'What is the next most important action?'],
];

function range(period: string, day: string): [string, string] {
  const d = new Date(day + 'T12:00'), y = d.getFullYear(), m = d.getMonth();
  const months = (from: number, n: number): [string, string] => [iso(new Date(y, from, 1)), iso(new Date(y, from + n, 0))];
  if (period === 'MONTH') return months(m, 1);
  if (period === 'QUARTER') return months(m - (m % 3), 3);
  if (period === 'HALF_YEAR') return months(m < 6 ? 0 : 6, 6);
  if (period === 'YEAR') return months(0, 12);
  if (period === 'WEEK') {
    const mon = new Date(y, m, d.getDate() - ((d.getDay() + 6) % 7));
    return [iso(mon), iso(new Date(mon.getFullYear(), mon.getMonth(), mon.getDate() + 6))];
  }
  return [day, day];
}

export default function Reviews() {
  const [period, setPeriod] = useState('DAY');
  const [day, setDay] = useState(iso(new Date()));
  const [start, end] = range(period, day);
  const q = useGet(`/reviews?period=${period}&start=${start}&end=${end}`);
  const save = useSave((v: any) => api('/reviews', 'PUT', v));
  const r = q.data?.review;
  const ai = useGet('/ai');
  const draft = useMutation({ mutationFn: async () => {
    const out = await api('/ai/summary', 'POST', q.data.evidence);
    const box = document.querySelector<HTMLTextAreaElement>('textarea[name=summary]');
    if (box) box.value = out.summary;
  } });
  return (
    <Page title="Reviews" actions={<>
      <select value={period} onChange={(e) => setPeriod(e.target.value)} aria-label="Review type">{PERIODS.map((p) => <option key={p} value={p}>{nice(p)}</option>)}</select>
      <input type="date" value={day} onChange={(e) => e.target.value && setDay(e.target.value)} aria-label="Date" />
    </>}>
      <p className="muted">{start === end ? start : `${start} to ${end}`}</p>
      <State q={q} />
      {q.data && <>
        <section className="panel"><h2 style={{ marginTop: 0 }}>From your records</h2><ul>{q.data.evidence.map((e: string) => <li key={e}>{e}</li>)}</ul>
          {ai.data?.configured && <button onClick={() => draft.mutate()} disabled={draft.isPending}>Draft summary with AI</button>}<Err e={draft.error} /></section>
        <form key={`${period}${start}${q.dataUpdatedAt}`} className="panel" onSubmit={(e) => {
          const f = formData(e);
          save.mutate({ ...f, approved: !!f.approved, period, startDate: start, endDate: end });
        }}>
          <div className="grid">{QUESTIONS.map(([k, label]) => <Field key={k} label={label}><textarea name={k} defaultValue={r?.[k] ?? ''} /></Field>)}</div>
          <Field label="Summary (starts from your records; edit as you like)">
            <textarea name="summary" rows={5} defaultValue={r?.summary ?? q.data.evidence.join('\n')} /></Field>
          <p className="row"><label className="row"><input type="checkbox" name="approved" defaultChecked={r?.approved} /> Approved</label>
            <button className="primary">Save review</button>{save.isSuccess && <span role="status">Saved</span>}</p>
          <Err e={save.error} />
        </form>
      </>}
    </Page>
  );
}
