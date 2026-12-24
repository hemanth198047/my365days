import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

const NAMES: Record<string, string> = { blocks: 'Next block', meetings: 'Meetings', learning: 'Learning sessions', family: 'Family events', health: 'Stand-up breaks', morning: 'Morning priority', evening: 'Evening check-in' };
const TIMED = ['blocks', 'meetings', 'learning', 'family'];

export default function ReminderKinds() {
  const q = useGet<Record<string, { enabled: boolean; leadMin: number }>>('/reminders/kinds');
  const save = useSave((v: any) => api('/reminders/kinds', 'PUT', v));
  return (
    <div className="panel">
      <strong>What to remind me about</strong>
      <ul className="list">{Object.entries(q.data ?? {}).map(([kind, p]) => <li key={kind} className="row">
        <label className="row" style={{ flex: 1 }}><input type="checkbox" checked={p.enabled} onChange={(e) => save.mutate({ kind, enabled: e.target.checked, leadMin: p.leadMin })} />{NAMES[kind]}</label>
        {TIMED.includes(kind) && <label className="row">minutes before <input type="number" min={1} max={120} defaultValue={p.leadMin} style={{ width: '5rem' }}
          onBlur={(e) => { const leadMin = Number(e.target.value); if (leadMin >= 1 && leadMin <= 120 && leadMin !== p.leadMin) save.mutate({ kind, enabled: p.enabled, leadMin }); }} /></label>}
      </li>)}</ul>
      <Err e={q.error || save.error} />
    </div>
  );
}
