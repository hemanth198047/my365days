import { api } from '../api';
import { Err, nice, useGet, useSave } from '../ui';

export default function FamilyControls() {
  const q = useGet<any[]>('/family/controls');
  const set = useSave((v: any) => api(`/family/controls/${v.id}`, 'PUT', { aiAllowed: v.aiAllowed, moneyAllowed: v.moneyAllowed }));
  if (!q.data?.length) return null;
  return (
    <>
      <h2>Parental controls</h2>
      <ul className="list">{q.data.map((m) => <li key={m.id} className="row">
        <span style={{ flex: 1 }}>{m.displayName} <span className="muted">{nice(m.role)}{m.guardianConsentAt && ` · consent given ${new Date(m.guardianConsentAt).toLocaleDateString()}`}</span></span>
        <label className="row"><input type="checkbox" checked={m.aiAllowed} onChange={(e) => set.mutate({ ...m, aiAllowed: e.target.checked })} />AI coach</label>
        <label className="row"><input type="checkbox" checked={m.moneyAllowed} onChange={(e) => set.mutate({ ...m, moneyAllowed: e.target.checked })} />Money</label>
      </li>)}</ul>
      <Err e={set.error} />
    </>
  );
}
