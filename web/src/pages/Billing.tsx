import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

export default function Billing() {
  const q = useGet('/billing');
  const buy = useSave(async (p: any) => { location.assign((await api('/billing/checkout', 'POST', { plan: p.plan, period: p.period })).url); });
  const plan = useGet('/plan');
  const b = q.data;
  if (!b) return null;
  const price = (amount: number, currency: string) => new Intl.NumberFormat(undefined, { style: 'currency', currency }).format(amount / 100);
  return (
    <>
      {plan.data?.planUntil && new Date(plan.data.planUntil) > new Date() && <p>Your {plan.data.plan.toLowerCase()} plan ends on {new Date(plan.data.planUntil).toLocaleDateString()}.</p>}
      {!b.configured && <p className="muted">Online payment is not set up on this server. Your data can always be read and exported.</p>}
      {b.configured && <>
        <p className="muted">One payment buys one month or one year. Nothing renews by itself. Buying a different plan replaces the current one.</p>
        <div className="row">{b.prices.map((p: any) => <button key={p.plan + p.period} disabled={buy.isPending} onClick={() => buy.mutate(p)}>
          {p.plan.toLowerCase()}, one {p.period.toLowerCase()}: {price(p.amount, b.currency)}</button>)}</div>
      </>}
      {b.history.length > 0 && <ul className="list">{b.history.map((h: any) => <li key={h.createdAt}>{new Date(h.paidAt).toLocaleDateString()} · {h.plan.toLowerCase()} · {price(h.amount, h.currency)}</li>)}</ul>}
      <Err e={buy.error} />
    </>
  );
}
