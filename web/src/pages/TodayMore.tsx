import { api } from '../api';
import { Link } from 'react-router-dom';
import { Err, formData, hm, useGet, useSave } from '../ui';
import { Block } from './Day';

/** Goal work, meetings and study, habits, money and a quick note for today. */
export default function TodayMore({ day, blocks, money, daily }: { day: string; blocks: Block[]; money: any[]; daily: any }) {
  const meetings = useGet<any[]>('/modules/records/meeting');
  const homework = useGet<any[]>('/modules/records/homework');
  const habits = useGet<any[]>('/modules/records/habit');
  const tick = useSave((id: string) => api(`/modules/records/habit/${id}/check?done=true`, 'POST'));
  const note = useSave((text: string) => api(`/daily/${day}`, 'PUT', {
    ...daily, tracks: undefined, money: undefined, day: undefined,
    notes: [daily?.notes, text].filter(Boolean).join('\n').slice(0, 4000),
  }));
  const goalWork = blocks.filter((b) => b.taskId);
  const due = [...(meetings.data?.filter((m) => m.data.date === day).map((m) => `Meeting: ${m.data.name}`) ?? []),
    ...(homework.data?.filter((h) => h.data.state === 'Open' && h.data.due <= day).map((h) => `Homework: ${h.data.name}`) ?? [])];
  const open = habits.data?.filter((h) => !h.doneToday) ?? [];
  const sum = (type: string) => money.filter((m) => m.type === type).reduce((a, m) => a + Number(m.amount), 0);
  return (
    <div className="grid" style={{ alignItems: 'start' }}>
      <section className="panel"><h2 style={{ marginTop: 0 }}>Goal work today</h2>
        {goalWork.length ? <ul>{goalWork.map((b) => <li key={b.id}>{hm(b.startMin)} {b.activity}</li>)}</ul> : <p className="muted">None scheduled. <Link to="/build">Build a schedule</Link></p>}</section>
      <section className="panel"><h2 style={{ marginTop: 0 }}>Meetings and study</h2>
        {due.length ? <ul>{due.map((x) => <li key={x}>{x}</li>)}</ul> : <p className="muted">Nothing recorded for today.</p>}</section>
      <section className="panel"><h2 style={{ marginTop: 0 }}>Health habits</h2>
        {open.length ? <ul className="list">{open.map((h) => <li key={h.id} className="row"><span style={{ flex: 1 }}>{h.data.name}</span><button onClick={() => tick.mutate(h.id)}>Done</button></li>)}</ul>
          : <p className="muted">{habits.data?.length ? 'All ticked.' : 'No habits yet.'}</p>}</section>
      <section className="panel"><h2 style={{ marginTop: 0 }}>Money today</h2>
        <p>In: {sum('REVENUE')} · Out: {sum('EXPENSE')}</p><Link to="/money">Record</Link>
        <form className="row" style={{ marginTop: '.75rem' }} onSubmit={(e) => { const form = e.currentTarget; note.mutate(formData(e).text, { onSuccess: () => form.reset() }); }}>
          <input name="text" required placeholder="Quick note" aria-label="Quick note" /><button disabled={!daily}>Save</button></form>
      </section>
      <Err e={tick.error || note.error} />
    </div>
  );
}
