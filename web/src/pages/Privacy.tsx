import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

export default function Privacy() {
  const q = useGet('/account/privacy');
  const save = useSave((days: number | null) => api('/account/privacy', 'PUT', { days }));
  return (
    <>
      <h2>Privacy</h2>
      <div className="panel">
        {q.data && <label className="row">Keep coach conversations
          <select value={q.data.retentionDays ?? ''} onChange={(e) => { if (!e.target.value || confirm('Older messages are deleted now and as they age. This cannot be undone.')) save.mutate(e.target.value ? Number(e.target.value) : null); }}>
            <option value="">until I delete them</option><option value="30">30 days</option><option value="90">90 days</option><option value="365">one year</option>
          </select></label>}
        {!!q.data?.consents.length && <details><summary>What you have allowed</summary>
          <ul>{q.data.consents.map((c: any) => <li key={c.at}>{new Date(c.at).toLocaleString()} · shared with AI: {c.detail}</li>)}</ul></details>}
        <Err e={q.error || save.error} />
      </div>
    </>
  );
}
