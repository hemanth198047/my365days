import { useState } from 'react';
import { api } from '../api';
import { Err, hm, Page, State, tone, useGet, useSave } from '../ui';

export default function Routines() {
  const q = useGet<any[]>('/routines');
  const [open, setOpen] = useState<string>();
  const blocks = useGet<any[]>(`/routines/${open}/blocks`, !!open);
  const activate = useSave((name: string) => api(`/routines/activate?name=${encodeURIComponent(name)}`, 'POST'));
  const names = [...new Set(q.data?.map((r) => r.name))];
  return (
    <Page title="Routines">
      <p className="muted">The active routine fills any day you have not edited. Changing it never alters recorded days.</p>
      <State q={q} empty="No routines." />
      <Err e={activate.error} />
      {names.map((name) => {
        const variants = q.data!.filter((r) => r.name === name);
        const active = variants.some((v) => v.active);
        return (
          <section key={name} className="panel">
            <div className="row">
              <strong style={{ flex: 1 }}>{name}</strong>
              {variants.map((v) => <button key={v.id} aria-pressed={open === v.id} onClick={() => setOpen(open === v.id ? undefined : v.id)}>{v.variant}</button>)}
              <button className={active ? '' : 'primary'} disabled={active} onClick={() => activate.mutate(name)}>{active ? 'Active' : 'Use this routine'}</button>
            </div>
            {variants.some((v) => v.id === open) && (
              <ul className="list">
                {blocks.data?.map((b) => (
                  <li key={b.id} className={`block tone-${tone(b.category)}`}>
                    <span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span><span className="bar" />
                    <span><strong>{b.category}</strong><br />{b.activity}</span>
                  </li>
                ))}
              </ul>
            )}
          </section>
        );
      })}
    </Page>
  );
}
