import { useState } from 'react';
import { Choice, CHOICES, choose, read } from '../appearance';
import { Field, nice } from '../ui';

const LABELS: Record<Choice, string> = { theme: 'Theme', size: 'Text size', motion: 'Movement', layout: 'Layout' };

export default function Appearance() {
  const [, redraw] = useState(0);
  return (
    <>
      <h2>Appearance</h2>
      <div className="panel grid">
        {(Object.keys(CHOICES) as Choice[]).map((k) => <Field key={k} label={LABELS[k]}>
          <select value={read(k)} onChange={(e) => { choose(k, e.target.value); redraw((n) => n + 1); }}>{CHOICES[k].map((v) => <option key={v} value={v}>{nice(v.toUpperCase())}</option>)}</select>
        </Field>)}
        <p className="muted">Minimal layout hides explanations and secondary panels. These choices stay in this browser.</p>
      </div>
    </>
  );
}
