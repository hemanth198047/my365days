import { useState } from 'react';
import { api } from '../api';
import { Err, hm, toMin, useGet, useSave } from '../ui';

type Row = { key: number; startMin: number; endMin: number; category: string; activity: string };

export default function RoutineEditor({ id, onDone }: { id: string; onDone: () => void }) {
  const q = useGet<any[]>(`/routines/${id}/blocks`);
  const [rows, setRows] = useState<Row[] | null>(null);
  const list: Row[] = rows ?? q.data?.map((b, i) => ({ ...b, key: i })) ?? [];
  const save = useSave(async () => { await api(`/routines/${id}/blocks`, 'PUT', list); onDone(); });
  const set = (key: number, patch: Partial<Row>) => setRows(list.map((r) => (r.key === key ? { ...r, ...patch } : r)));
  const endMin = (start: number, t: string) => { const m = toMin(t); return m <= start ? m + 1440 : m; };
  return (
    <>
      <ul className="list">{list.map((r) => (
        <li key={r.key} className="row">
          <input type="time" aria-label="Start" value={hm(r.startMin)} onChange={(e) => set(r.key, { startMin: toMin(e.target.value) })} />
          <input type="time" aria-label="End" value={hm(r.endMin)} onChange={(e) => set(r.key, { endMin: endMin(r.startMin, e.target.value) })} />
          <input aria-label="Category" placeholder="Category" value={r.category} onChange={(e) => set(r.key, { category: e.target.value })} />
          <input aria-label="Activity" placeholder="Activity" style={{ flex: 1, minWidth: 200 }} value={r.activity} onChange={(e) => set(r.key, { activity: e.target.value })} />
          <button className="link danger" onClick={() => setRows(list.filter((x) => x.key !== r.key))}>Remove</button>
        </li>
      ))}</ul>
      <p className="row">
        <button onClick={() => {
          const last = list[list.length - 1]?.endMin ?? 360;
          setRows([...list, { key: Date.now(), startMin: last % 1440, endMin: (last % 1440) + 60, category: '', activity: '' }]);
        }}>Add block</button>
        <button className="primary" onClick={() => save.mutate()} disabled={save.isPending}>Save routine</button>
        <button onClick={onDone}>Cancel</button>
      </p>
      <Err e={save.error} />
    </>
  );
}
