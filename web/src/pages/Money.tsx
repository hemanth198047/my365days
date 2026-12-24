import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, iso, nice, Page, State, useGet, useSave } from '../ui';
import { defaultYear, money, YearPick } from './Dashboard';
import CashFlow from './CashFlow';

const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

export default function Money() {
  const [year, setYear] = useState(defaultYear);
  const targets = useGet<any[]>(`/finance/targets/${year}`);
  const entries = useGet<any[]>(`/finance/entries?year=${year}`);
  const goals = useGet<any[]>('/goals');
  const add = useSave((v: any) => api('/finance/entries', 'POST', v));
  const remove = useSave((id: string) => api(`/finance/entries/${id}`, 'DELETE'));
  const setTarget = useSave((v: any) => api(`/finance/targets/${year}`, 'PUT', v));
  const streams = [...new Set([...(targets.data?.map((t) => t.stream) ?? []), ...(entries.data?.map((e) => e.stream) ?? []), 'Employment', 'Software', 'Freelancing', 'Retail'])];
  return (
    <Page title="Money" actions={<YearPick year={year} set={setYear} />}>
      <datalist id="streams">{streams.map((s) => <option key={s} value={s} />)}</datalist>
      <State q={targets} />
      {targets.data?.map((t) => (
        <section key={t.stream} className="panel">
          <h2 style={{ marginTop: 0 }}>{t.stream} target</h2>
          <div className="stats">
            <div><b>{money(t.annualAmount)}</b><span>annual net target</span></div>
            <div><b>{money(t.recordedNet)}</b><span>recorded net ({t.percent}%)</span></div>
            <div><b>{money(t.remaining)}</b><span>remaining</span></div>
            {t.requiredPerMonth !== null && <div><b>{money(t.requiredPerMonth)}</b><span>average needed per month left</span></div>}
          </div>
          <div className="table-wrap"><table>
            <thead><tr><th>Month</th><th>Share</th><th>Target</th><th>Recorded</th><th>Cumulative target</th><th>Cumulative recorded</th></tr></thead>
            <tbody>{t.months.map((m: any) => <tr key={m.month}><th>{MONTHS[m.month - 1]}</th><td>{+(m.share * 100).toFixed(1)}%</td>
              <td>{money(m.target)}</td><td>{money(m.net)}</td><td>{money(m.cumulativeTarget)}</td><td>{money(m.cumulativeNet)}</td></tr>)}</tbody>
          </table></div>
          <p className="muted">A target is an aspiration, not a forecast. Net is revenue minus expenses, before tax.</p>
        </section>
      ))}
      <CashFlow year={year} />
      <h2>Set a target</h2>
      <form className="panel" onSubmit={(e) => {
        const f = formData(e);
        setTarget.mutate({ stream: f.stream, annualAmount: Number(f.amount), shares: MONTHS.map((_, i) => Number((Number(f[`m${i}`]) / 100).toFixed(6))) });
      }}>
        <div className="grid">
          <Field label="Income stream"><input name="stream" list="streams" required /></Field>
          <Field label="Annual net target"><input name="amount" type="number" min={0} step="1" required /></Field>
        </div>
        <details><summary>Monthly shares in percent (must total 100)</summary>
          <div className="grid">{MONTHS.map((m, i) => <Field key={m} label={m}><input name={`m${i}`} type="number" step="0.01" min={0} max={100} defaultValue={i < 8 ? 8.33 : 8.34} required /></Field>)}</div>
        </details>
        <p><button>Save target</button></p><Err e={setTarget.error} />
      </form>
      <h2>Record income or cost</h2>
      <form className="panel grid" onSubmit={(e) => { const form = e.currentTarget; const f = formData(e); add.mutate({ ...f, amount: Number(f.amount), goalId: f.goalId || null, currency: f.currency?.toUpperCase() || null, rate: f.rate ? Number(f.rate) : null }, { onSuccess: () => form.reset() }); }}>
        <Field label="Date"><input name="day" type="date" required defaultValue={iso(new Date())} /></Field>
        <Field label="Stream"><input name="stream" list="streams" required /></Field>
        <Field label="Type"><select name="type">{['REVENUE', 'EXPENSE', 'TAX'].map((x) => <option key={x} value={x}>{nice(x)}</option>)}</select></Field>
        <Field label="Amount"><input name="amount" type="number" min={0} step="0.01" required /></Field>
        <Field label="Note"><input name="note" /></Field>
        <Field label="Goal"><select name="goalId"><option value="">None</option>{goals.data?.map((g) => <option key={g.id} value={g.id}>{g.title}</option>)}</select></Field>
        <Field label="Other currency (code)"><input name="currency" maxLength={3} pattern="[A-Za-z]{3}" placeholder="USD" /></Field>
        <Field label="Rate to your currency"><input name="rate" type="number" min={0} step="any" /></Field>
        <button className="primary">Add</button>
        <Err e={add.error || remove.error} />
      </form>
      <State q={entries} empty="No income or costs recorded for this year." />
      <ul className="list">{entries.data?.map((x) => (
        <li key={x.id} className="row"><span className="time">{x.day}</span><span style={{ flex: 1 }}>{x.stream} · {nice(x.type)}{x.note && ` · ${x.note}`}</span>
          {x.currency && <span className="muted">{x.originalAmount} {x.currency} at {Number(x.rate)}</span>}<strong>{money(x.amount)}</strong><button className="link danger" onClick={() => confirm('Delete this entry?') && remove.mutate(x.id)}>Delete</button></li>
      ))}</ul>
    </Page>
  );
}
