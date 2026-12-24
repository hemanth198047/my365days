import { nice, Page, State, useGet } from '../ui';

/** Dated goals on one time line. Pace compares progress with the share of time already used. */
export default function Roadmap() {
  const q = useGet<any[]>('/goals');
  const dated = (q.data ?? []).filter((g) => g.startDate && g.dueDate && g.status !== 'CANCELLED');
  const time = (s: string) => new Date(s + 'T12:00').getTime();
  const min = Math.min(...dated.map((g) => time(g.startDate))), max = Math.max(...dated.map((g) => time(g.dueDate)));
  const span = max - min || 1, now = Date.now();
  const pace = (g: any) => {
    if (g.status === 'ACHIEVED') return 'achieved';
    if (now < time(g.startDate)) return 'not started yet';
    if (now > time(g.dueDate)) return 'past due date';
    const used = 100 * (now - time(g.startDate)) / (time(g.dueDate) - time(g.startDate) || 1);
    return g.progress + 10 >= used ? 'on pace' : `behind: ${Math.round(used)}% of the time used`;
  };
  return (
    <Page title="Roadmap">
      <State q={q} />
      {q.data && !dated.length && <p className="empty">Give goals a start and due date to see them here.</p>}
      <ul className="list">{dated.map((g) => <li key={g.id}>
        <div><strong>{g.title}</strong> <span className="muted">{nice(g.level)} · {g.startDate} to {g.dueDate} · {g.progress}% · {pace(g)}</span></div>
        <div className="track" aria-hidden="true"><div style={{ marginLeft: `${100 * (time(g.startDate) - min) / span}%`, width: `${Math.max(1, 100 * (time(g.dueDate) - time(g.startDate)) / span)}%` }}>
          <i style={{ width: `${g.progress}%` }} /></div></div>
      </li>)}</ul>
    </Page>
  );
}
