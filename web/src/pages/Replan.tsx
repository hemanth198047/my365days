import { useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, hm, iso, nice, Page, State, toMin, useGet, useSave } from '../ui';

export default function Replan() {
  const history = useGet<any[]>('/replan');
  const [proposal, setProposal] = useState<any>(null);
  const propose = useSave(async (v: any) => setProposal(await api('/replan', 'POST', v)));
  const decide = useSave(async ({ id, action }: { id: string; action: string }) => {
    await api(`/replan/${id}/${action}`, 'POST');
    if (proposal?.id === id) setProposal(null);
  });
  return (
    <Page title="Replan">
      <p className="muted">Something came up? Add it here and review the new plan. Nothing changes until you approve. Sleep, fixed commitments and recorded work are never moved.</p>
      <form className="panel grid" onSubmit={(e) => {
        const f = formData(e);
        propose.mutate({ day: f.day, title: f.title, startMin: toMin(f.start), endMin: toMin(f.end) || 1440 });
      }}>
        <Field label="What happened?"><input name="title" required placeholder="Unexpected meeting" /></Field>
        <Field label="Date"><input name="day" type="date" required defaultValue={iso(new Date())} /></Field>
        <Field label="From"><input name="start" type="time" required /></Field>
        <Field label="To"><input name="end" type="time" required /></Field>
        <button className="primary" disabled={propose.isPending}>Propose a new plan</button>
      </form>
      <Err e={propose.error || decide.error} />
      {proposal && (
        <section className="panel">
          <h2 style={{ marginTop: 0 }}>Proposed changes</h2>
          <ul>{proposal.explanation.map((line: string, i: number) => <li key={i} className={line.startsWith('Conflict') || line.startsWith('No free') ? 'warn' : ''}>{line}</li>)}</ul>
          {Object.keys(proposal.after).map((day) => (
            <details key={day} open><summary>{day}</summary>
              <div className="grid" style={{ alignItems: 'start' }}>
                {['before', 'after'].map((side) => (
                  <div key={side}><h2>{nice(side.toUpperCase())}</h2>
                    <ul className="list">{proposal[side][day].map((b: any) => <li key={b.id}><span className="time">{hm(b.startMin)}–{hm(b.endMin)}</span> {b.activity}</li>)}</ul>
                  </div>
                ))}
              </div>
            </details>
          ))}
          <div className="row">
            <button className="primary" onClick={() => decide.mutate({ id: proposal.id, action: 'approve' })}>Approve</button>
            <button onClick={() => decide.mutate({ id: proposal.id, action: 'reject' })}>Reject</button>
          </div>
        </section>
      )}
      <h2>History</h2>
      <State q={history} empty="No changes yet." />
      <ul className="list">{history.data?.map((c) => (
        <li key={c.id}>
          <div className="row"><strong style={{ flex: 1 }}>{c.title}</strong><span className="muted">{new Date(c.createdAt).toLocaleString()}</span>
            <span className="tag">{nice(c.status)}</span>
            {c.status === 'APPLIED' && <button onClick={() => decide.mutate({ id: c.id, action: 'undo' })}>Undo</button>}
            {c.status === 'PROPOSED' && <button onClick={() => decide.mutate({ id: c.id, action: 'approve' })}>Approve</button>}
          </div>
          <details><summary className="muted">What changed</summary><p style={{ whiteSpace: 'pre-line' }}>{c.explanation}</p></details>
        </li>
      ))}</ul>
    </Page>
  );
}
