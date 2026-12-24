import { useState } from 'react';
import { Link } from 'react-router-dom';
import { api } from '../api';
import { Err, formData, hm, toMin, useGet, useSave } from '../ui';
import { useNow } from './Today';
import { Block } from './Day';

const clock = (s: number) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`;

/** Timer, move, hand over, reason and help for the block happening now. */
export default function BlockActions({ day, block, stored }: { day: string; block: Block; stored: boolean }) {
  const base = `/days/${day}/timer/${block.startMin}`;
  const timer = useGet(base);
  const why = useGet(`/tasks/${block.taskId}/why`, !!block.taskId);
  const now = useNow(1000);
  const [panel, setPanel] = useState<'move' | 'delegate'>();
  const act = useSave((action: string) => api(`${base}/${action}`, 'POST'));
  const storedId = async () => {
    if (stored) return block.id;
    const d = await api<{ blocks: Block[] }>(`/days/${day}/materialize`, 'POST');
    return d.blocks.find((b) => b.startMin === block.startMin)!.id;
  };
  const move = useSave(async (startMin: number) => { await api(`/days/${day}/blocks/${await storedId()}/move`, 'POST', { startMin }); setPanel(undefined); });
  const delegate = useSave(async (who: string) => {
    await api('/tasks', 'POST', { title: block.activity.slice(0, 200), status: 'DELEGATED', delegatedTo: who, dueDate: day });
    await api(`/days/${day}/progress`, 'POST', { startMin: block.startMin, note: `Delegated to ${who}` });
    setPanel(undefined);
  });
  const t = timer.data;
  const seconds = t ? t.seconds + (t.running ? Math.max(0, Math.floor((now.getTime() - timer.dataUpdatedAt) / 1000)) : 0) : 0;
  const ask = `I am doing "${block.activity}" (${block.category}) until ${hm(block.endMin % 1440)}. How should I go about it?`;
  return (
    <>
      <div className="row">
        {t?.started && <span className="tag" role="timer">{clock(seconds)}{t.running ? '' : ' paused'}</span>}
        <button onClick={() => act.mutate(t?.running ? 'pause' : 'start')}>{t?.running ? 'Pause timer' : t?.started ? 'Resume timer' : 'Start timer'}</button>
        {t?.started && <button onClick={() => act.mutate('finish')}>Finish with timed minutes</button>}
        <button className="link" onClick={() => setPanel(panel === 'move' ? undefined : 'move')}>Reschedule</button>
        <button className="link" onClick={() => setPanel(panel === 'delegate' ? undefined : 'delegate')}>Delegate</button>
        <Link to={`/coach?ask=${encodeURIComponent(ask)}`}>Ask for help</Link>
      </div>
      {panel === 'move' && <form className="row" onSubmit={(e) => move.mutate(toMin(formData(e).to))}>
        <input type="time" name="to" required aria-label="New start time" /><button>Move today</button></form>}
      {panel === 'delegate' && <form className="row" onSubmit={(e) => delegate.mutate(formData(e).who)}>
        <input name="who" required maxLength={80} placeholder="Who will do it?" aria-label="Delegate to" /><button>Delegate</button></form>}
      {why.data?.goals.length > 0 && <p className="muted">Why: {why.data.goals.map((g: any) => g.title).join(' → ')}</p>}
      <Err e={act.error || move.error || delegate.error} />
    </>
  );
}
