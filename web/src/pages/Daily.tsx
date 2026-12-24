import { useState } from 'react';
import { useSearchParams } from 'react-router-dom';
import { api } from '../api';
import { addDays, Err, Field, formData, iso, nice, Page, State, useGet, useSave } from '../ui';

const num = (v: any) => (v === null || v === '' || v === undefined ? null : Number(v));

export default function Daily() {
  const [params, setParams] = useSearchParams();
  const day = params.get('day') ?? iso(new Date());
  const q = useGet(`/daily/${day}`);
  const [extra, setExtra] = useState<string[]>([]);
  const save = useSave((b: any) => api(`/daily/${day}`, 'PUT', b));
  const d = q.data;
  const tracks: any[] = d ? [...d.tracks, ...extra.filter((a) => !d.tracks.some((t: any) => t.area === a)).map((area) => ({ area }))] : [];
  return (
    <Page title="Daily plan and actuals" actions={<>
      <button onClick={() => setParams({ day: addDays(day, -1) })} aria-label="Previous day">‹</button>
      <input type="date" value={day} onChange={(e) => e.target.value && setParams({ day: e.target.value })} aria-label="Date" />
      <button onClick={() => setParams({ day: addDays(day, 1) })} aria-label="Next day">›</button>
    </>}>
      <State q={q} />
      {d && (
        <form key={day + q.dataUpdatedAt} onSubmit={(e) => {
          const f = formData(e);
          save.mutate({
            weeklyFocus: f.weeklyFocus, primaryPriority: f.primaryPriority, sideAction: f.sideAction, familyFocus: f.familyFocus,
            status: f.status, sleepHours: num(f.sleepHours), movementMin: num(f.movementMin), customerTalks: num(f.customerTalks),
            notes: f.notes, reflection: f.reflection,
            tracks: tracks.map((t, i) => ({ area: t.area, priorityText: f[`p${i}`], plannedHours: num(f[`h${i}`]), actualHours: num(f[`a${i}`]) })),
          });
        }}>
          <section className="panel grid">
            <Field label="Weekly focus"><input name="weeklyFocus" defaultValue={d.weeklyFocus ?? ''} /></Field>
            <Field label="Work or study priority"><textarea name="primaryPriority" defaultValue={d.primaryPriority ?? ''} /></Field>
            <Field label="Second income or personal action"><textarea name="sideAction" defaultValue={d.sideAction ?? ''} /></Field>
            <Field label="Family or personal focus"><textarea name="familyFocus" defaultValue={d.familyFocus ?? ''} /></Field>
          </section>
          <section className="panel">
            {tracks.map((t, i) => (
              <div className="grid" key={t.area} style={{ marginBottom: '.75rem' }}>
                <Field label={`${t.area}: priority`}><input name={`p${i}`} defaultValue={t.priorityText ?? ''} /></Field>
                <Field label="Planned hours"><input name={`h${i}`} type="number" step="0.25" min={0} max={24} defaultValue={t.plannedHours ?? ''} /></Field>
                <Field label="Actual hours"><input name={`a${i}`} type="number" step="0.25" min={0} max={24} defaultValue={t.actualHours ?? ''} /></Field>
              </div>
            ))}
            <button type="button" onClick={() => { const a = prompt('Name of the area, for example Learning')?.trim(); if (a) setExtra([...extra, a]); }}>Add an area</button>
          </section>
          <section className="panel grid">
            <Field label="Day status"><select name="status" defaultValue={d.status ?? ''}><option value="">Not started</option>
              {['COMPLETE', 'PARTIAL', 'SKIPPED', 'REST'].map((s) => <option key={s} value={s}>{s === 'REST' ? 'Rest / leave' : nice(s)}</option>)}</select></Field>
            <Field label="Actual sleep hours"><input name="sleepHours" type="number" step="0.25" min={0} max={24} defaultValue={d.sleepHours ?? ''} /></Field>
            <Field label="Movement minutes"><input name="movementMin" type="number" min={0} max={1440} defaultValue={d.movementMin ?? ''} /></Field>
            <Field label="Customer conversations"><input name="customerTalks" type="number" min={0} defaultValue={d.customerTalks ?? ''} /></Field>
            <Field label="Notes and next action"><textarea name="notes" defaultValue={d.notes ?? ''} /></Field>
            <Field label="End-of-day reflection"><textarea name="reflection" defaultValue={d.reflection ?? ''} /></Field>
          </section>
          <p className="muted">Leave a value empty if you did not record it. Empty is not counted as zero.</p>
          <div className="row"><button className="primary" disabled={save.isPending}>Save day</button>{save.isSuccess && <span role="status">Saved</span>}</div>
          <Err e={save.error} />
        </form>
      )}
    </Page>
  );
}
