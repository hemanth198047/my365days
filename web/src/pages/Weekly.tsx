import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, iso, Page, State, useGet, useSave } from '../ui';
import { defaultYear, money, YearPick } from './Dashboard';

export default function Weekly() {
  const [year, setYear] = useState(defaultYear);
  const q = useGet<any[]>(`/weeks/${year}`);
  const [picked, setPicked] = useState<string>();
  const save = useSave((v: any) => api(`/weeks/review/${picked ?? week.start}`, 'PUT', v));
  const today = iso(new Date());
  const week = q.data?.find((w) => (picked ? w.start === picked : today >= w.start && today <= w.end)) ?? q.data?.[0];
  return (
    <Page title="Weekly review" actions={<YearPick year={year} set={(y) => { setYear(y); setPicked(undefined); }} />}>
      <State q={q} />
      {week && <>
        <select aria-label="Week" value={week.start} onChange={(e) => setPicked(e.target.value)}>
          {q.data!.map((w, i) => <option key={w.start} value={w.start}>Week {i + 1}: {w.start} to {w.end}</option>)}
        </select>
        <div className="stats" style={{ marginTop: '1rem' }}>
          {week.hours.map((h: any) => <div key={h.area}><b>{h.actual}/{h.planned}</b><span>{h.area} hours</span></div>)}
          <div><b>{money(week.revenue)}</b><span>revenue</span></div>
        </div>
        <form key={week.start + q.dataUpdatedAt} className="panel grid" onSubmit={(e) => save.mutate(formData(e))}>
          <Field label="Priority"><textarea name="priority" defaultValue={week.priority ?? ''} /></Field>
          <Field label="What to finish"><textarea name="toFinish" defaultValue={week.toFinish ?? ''} /></Field>
          <Field label="What actually happened"><textarea name="happened" defaultValue={week.happened ?? ''} /></Field>
          <Field label="Next adjustment"><textarea name="adjustment" defaultValue={week.adjustment ?? ''} /></Field>
          <button className="primary">Save review</button>
          <Err e={save.error} />
        </form>
      </>}
    </Page>
  );
}
