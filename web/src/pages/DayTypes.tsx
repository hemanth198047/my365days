import { api, download } from '../api';
import { Err, Field, formData, iso, useGet, useSave } from '../ui';

const DAYS = ['Mon', 'Tue', 'Wed', 'Thu', 'Fri', 'Sat', 'Sun'];

/** Kinds of day, weekday variants, date ranges and routine files. */
export default function DayTypes({ routines }: { routines: any[] }) {
  const kinds = useGet<any[]>('/routines/kinds');
  const periods = useGet<any[]>('/routines/periods');
  const preset = useSave((v: any) => api('/routines/presets', 'POST', v));
  const variant = useSave((v: any) => api('/routines/variants', 'POST', v));
  const period = useSave((v: any) => api('/routines/periods', 'POST', v));
  const clear = useSave((v: any) => api(`/routines/periods?from=${v.from}&to=${v.to}`, 'DELETE'));
  const load = useSave(async (file: File) => api('/routines/file', 'POST', JSON.parse(await file.text())));
  const get = useSave((name: string) => download(`/routines/file?name=${encodeURIComponent(name)}`, `${name}.routine.json`));
  const names = [...new Set(routines.map((r) => r.name))];
  return (
    <details className="panel">
      <summary>Kinds of day, date ranges and files</summary>
      <form className="row" onSubmit={(e) => preset.mutate(formData(e))}>
        <select name="kind" aria-label="Kind of day">{kinds.data?.map((k) => <option key={k.id} value={k.id}>{k.label}</option>)}</select>
        <button>Add this routine</button>{preset.isSuccess && <span role="status">Added below. It is not active until you use it.</span>}
      </form>
      <form className="grid" onSubmit={(e) => period.mutate(formData(e))}>
        <Field label="Use this routine"><select name="routineId">{routines.map((r) => <option key={r.id} value={r.id}>{r.name} ({r.variant})</option>)}</select></Field>
        <Field label="From"><input type="date" name="from" defaultValue={iso(new Date())} required /></Field>
        <Field label="To"><input type="date" name="to" defaultValue={iso(new Date())} required /></Field>
        <button>Use for these dates</button>
      </form>
      {period.isSuccess && <p role="status">Applied to {(period.data as any).applied} days{(period.data as any).kept > 0 ? `; ${(period.data as any).kept} with a saved schedule were left as they were` : ''}.</p>}
      <ul className="list">{periods.data?.map((p) => <li key={p.first + p.name} className="row">
        <span style={{ flex: 1 }}>{p.first} to {p.last}: {p.name} ({p.variant})</span>
        <button className="link danger" onClick={() => clear.mutate({ from: p.first, to: p.last })}>Remove</button></li>)}</ul>
      <form className="row" onSubmit={(e) => {
        const data = new FormData(e.currentTarget); const f = formData(e);
        variant.mutate({ name: f.name, variant: f.variant, weekdays: data.getAll('d').reduce((bits: number, d) => bits | (1 << Number(d)), 0) });
      }}>
        <select name="name" aria-label="Routine">{names.map((n) => <option key={n}>{n}</option>)}</select>
        <input name="variant" required placeholder="Variant, e.g. Office days" aria-label="Variant name" />
        {DAYS.map((d, i) => <label key={d} className="row"><input type="checkbox" name="d" value={i} />{d}</label>)}
        <button>Give these weekdays their own version</button>
      </form>
      <div className="row">
        {names.map((n) => <button key={n} className="link" onClick={() => get.mutate(n)}>Download {n}</button>)}
        <label className="row">Load a routine file <input type="file" accept=".json,application/json" onChange={(e) => { const file = e.target.files?.[0]; if (file) load.mutate(file); e.target.value = ''; }} /></label>
      </div>
      <Err e={preset.error || variant.error || period.error || clear.error || load.error || get.error} />
    </details>
  );
}
