import { api, download } from '../api';
import { Err, nice, useGet, useSave } from '../ui';

/** Renewing plans and receipts. Paying happens on the payment provider's page. */
export default function Subscriptions() {
  const q = useGet('/billing/subscription');
  const buy = useSave(async (key: string) => { const [plan, period] = key.split(':'); location.assign((await api('/billing/subscribe', 'POST', { plan, period })).url); });
  const cancel = useSave((id: string) => api(`/billing/subscription/${id}/cancel`, 'POST'));
  const receipt = useSave((id: string) => download(`/billing/receipts/${id}`, 'receipt.txt'));
  const d = q.data;
  if (!d || (!d.offered.length && !d.active.length && !d.receipts.length)) return <Err e={q.error} />;
  return (
    <div className="panel">
      {d.offered.length > 0 && <div className="row">{d.offered.map((k: string) => <button key={k} onClick={() => buy.mutate(k)}>Subscribe: {nice(k.split(':')[0])}, every {k.split(':')[1].toLowerCase()}</button>)}</div>}
      <ul className="list">
        {d.active.map((s: any) => <li key={s.id} className="row"><span style={{ flex: 1 }}>{nice(s.plan)} subscription · {s.endsAtCycle ? 'ends with this period' : s.status}</span>
          {!s.endsAtCycle && <button className="link danger" onClick={() => confirm('Stop renewing? You keep the plan until the paid period ends.') && cancel.mutate(s.id)}>Cancel</button>}</li>)}
        {d.receipts.map((r: any) => <li key={r.id} className="row"><span style={{ flex: 1 }}>{nice(r.plan)} · {r.paidAt?.slice(0, 10)}{r.status === 'REFUNDED' && ' · refunded'}</span>
          <button className="link" onClick={() => receipt.mutate(r.id)}>Receipt</button></li>)}
      </ul>
      <p className="muted">To change to a smaller plan, cancel and subscribe to it when the current period ends.</p>
      <Err e={buy.error || cancel.error || receipt.error} />
    </div>
  );
}
