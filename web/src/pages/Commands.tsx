import { api } from '../api';
import { Err, useSave } from '../ui';

const COMMANDS: [string, string][] = [['today', 'My day'], ['next', 'Next 30 minutes'], ['neglected', 'Neglected goals'], ['lighter', 'A lighter day'], ['week', 'Weekly recap']];

export default function Commands() {
  const run = useSave((c: string) => api(`/coach/${c}`));
  return (
    <section className="panel">
      <strong>Quick answers from your records</strong>
      <div className="row">{COMMANDS.map(([c, label]) => <button key={c} onClick={() => run.mutate(c)}>{label}</button>)}</div>
      {run.isSuccess && <ul role="status">{(run.data as any).lines.map((l: string) => <li key={l}>{l}</li>)}</ul>}
      <Err e={run.error} />
    </section>
  );
}
