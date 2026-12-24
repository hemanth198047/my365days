import { PointerEvent, useState } from 'react';
import { api } from '../api';
import { Err, hm, State, tone, useGet, useSave } from '../ui';
import { Block } from './Day';

const PX = 1; // pixels per minute
const snap = (min: number) => Math.round(min / 15) * 15;
const clamp = (min: number) => Math.max(0, Math.min(1425, min));

/**
 * The day drawn to scale, minute by minute. Drag a block to move it, or its lower edge to change its length.
 * With the keyboard: arrow keys move by 15 minutes, Shift with arrows changes the length.
 */
export default function DayGrid({ day }: { day: string }) {
  const q = useGet<{ stored: boolean; blocks: Block[] }>(`/days/${day}`);
  const [drag, setDrag] = useState<{ id: string; mode: 'move' | 'size'; startY: number; delta: number } | null>(null);
  const materialize = useSave(() => api(`/days/${day}/materialize`, 'POST'));
  const move = useSave(({ b, startMin }: { b: Block; startMin: number }) => api(`/days/${day}/blocks/${b.id}/move`, 'POST', { startMin }));
  const size = useSave(({ b, endMin }: { b: Block; endMin: number }) => api(`/days/${day}/blocks/${b.id}`, 'PUT', { ...b, endMin }));
  const data = q.data;
  const fixed = (b: Block) => !data?.stored || !!b.status || !!(b as any).locked;

  const apply = (b: Block, mode: 'move' | 'size', delta: number) => {
    if (!delta) return;
    if (mode === 'move') { const startMin = clamp(b.startMin + delta); if (startMin !== b.startMin) move.mutate({ b, startMin }); }
    else size.mutate({ b, endMin: Math.max(b.startMin + 15, b.endMin + delta) });
  };
  const down = (e: PointerEvent, b: Block, mode: 'move' | 'size') => {
    if (fixed(b)) return;
    e.stopPropagation();
    e.currentTarget.setPointerCapture(e.pointerId);
    setDrag({ id: b.id, mode, startY: e.clientY, delta: 0 });
  };
  const moving = (e: PointerEvent) => drag && setDrag({ ...drag, delta: snap((e.clientY - drag.startY) / PX) });
  const up = (b: Block) => { if (drag?.id === b.id) apply(b, drag.mode, drag.delta); setDrag(null); };
  const height = Math.max(1440, ...(data?.blocks.map((b) => b.endMin) ?? []));

  return (
    <>
      <State q={q} />
      <Err e={move.error || size.error || materialize.error} />
      {data && !data.stored && <p className="row muted">This day follows your routine.<button onClick={() => materialize.mutate()}>Edit this day</button></p>}
      <div className="daygrid" style={{ height: height * PX }}>
        {Array.from({ length: Math.ceil(height / 60) }, (_, h) => <div key={h} className="hour" style={{ top: h * 60 * PX }}>{hm(h * 60)}</div>)}
        {data?.blocks.map((b) => {
          const d = drag?.id === b.id ? drag : null;
          const top = b.startMin + (d?.mode === 'move' ? d.delta : 0);
          const length = b.endMin - b.startMin + (d?.mode === 'size' ? d.delta : 0);
          return (
            <div key={b.id} className={`slot tone-${tone(b.category)}${fixed(b) ? '' : ' movable'}`} tabIndex={0}
              style={{ top: top * PX, height: Math.max(15, length) * PX - 2 }}
              aria-label={`${b.activity}, ${hm(b.startMin)} to ${hm(b.endMin)}${fixed(b) ? '' : '. Arrow keys move it'}`}
              onPointerDown={(e) => down(e, b, 'move')} onPointerMove={moving} onPointerUp={() => up(b)} onPointerCancel={() => setDrag(null)}
              onKeyDown={(e) => {
                if (fixed(b) || (e.key !== 'ArrowUp' && e.key !== 'ArrowDown')) return;
                e.preventDefault();
                apply(b, e.shiftKey ? 'size' : 'move', e.key === 'ArrowUp' ? -15 : 15);
              }}>
              <strong>{hm(top)}–{hm(top + length)}</strong> {b.activity}
              {!fixed(b) && <span className="grip" aria-hidden="true" onPointerDown={(e) => down(e, b, 'size')} />}
            </div>
          );
        })}
      </div>
    </>
  );
}
