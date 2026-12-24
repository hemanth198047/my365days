import { useState } from 'react';
import { api, download, raw } from '../api';
import { Err, iso, Page, useGet, useSave } from '../ui';
import { money } from './Dashboard';

const OTHERS = ['Google Calendar', 'Outlook', 'Apple Calendar', 'Google Tasks', 'Microsoft To Do', 'Todoist', 'Notion', 'Google Drive', 'OneDrive'];

export default function Connect() {
  const year = new Date().getFullYear();
  const [month, setMonth] = useState(iso(new Date()).slice(0, 7));
  const [y, m] = month.split('-').map(Number);
  const report = useGet(`/reports/month?year=${y}&month=${m}`);
  const plan = useGet('/plan');
  const [feed, setFeed] = useState('');
  const [result, setResult] = useState('');
  const makeFeed = useSave(async () => setFeed(location.origin + (await api('/calendar/feed', 'POST')).path));
  const stopFeed = useSave(async () => { await api('/calendar/feed', 'DELETE'); setFeed(''); setResult('The subscription address no longer works.'); });
  const upload = useSave(async ({ path, file }: { path: string; file: File }) => {
    const body = new FormData();
    body.append('file', file);
    const out = await (await raw(path, { method: 'POST', body })).json();
    setResult(out.imported !== undefined ? `${out.imported} events imported, ${out.skipped} skipped (all-day or repeating).` : `${out.added} tasks added. ${out.problems.join('. ')}`);
  });
  const clear = useSave(() => api('/calendar/events', 'DELETE'));
  const get = useSave(({ path, name }: { path: string; name: string }) => download(path, name));
  const pick = (path: string, label: string, accept: string) => (
    <label className="field"><span>{label}</span><input type="file" accept={accept} onChange={(e) => { const file = e.target.files?.[0]; if (file) upload.mutate({ path, file }); e.target.value = ''; }} /></label>);
  const r = report.data, p = plan.data;
  return (
    <Page title="Connect and reports">
      <section className="no-print">
        <h2>Calendar</h2>
        <div className="row">
          <button onClick={() => get.mutate({ path: `/calendar/export?from=${year}-01-01&to=${year}-12-31`, name: 'my365days.ics' })}>Download {year} as .ics</button>
          <button onClick={() => makeFeed.mutate()}>New subscription address</button>
          <button className="link danger" onClick={() => stopFeed.mutate()}>Stop subscription</button>
        </div>
        {feed && <p className="panel">Add this address in your calendar app. Anyone who has it can read your plan, and it is shown only now:<br /><code>{feed}</code></p>}
        <div className="row">{pick('/calendar/import', 'Import an .ics file', '.ics,text/calendar')}
          <button className="link danger" onClick={() => confirm('Remove all imported events?') && clear.mutate()}>Remove imported events</button></div>
        <h2>CSV</h2>
        <div className="row">{['tasks', 'money', 'schedule'].map((w) => <button key={w} onClick={() => get.mutate({ path: `/csv/${w}`, name: `${w}.csv` })}>Export {w}</button>)}
          {pick('/csv/tasks', 'Import tasks (title, dueDate, priority, category, notes)', '.csv,text/csv')}</div>
        {result && <p role="status">{result}</p>}
        <Err e={upload.error || makeFeed.error || stopFeed.error || get.error || clear.error} />
        <h2>Other services</h2>
        <p className="muted">Direct connections are not set up. Use .ics or CSV files to move data.</p>
        <ul className="list">{OTHERS.map((o) => <li key={o} className="row"><span style={{ flex: 1 }}>{o}</span><span className="tag">not connected</span></li>)}</ul>
        {p && <><h2>Your plan</h2>
          <p>{p.enforced ? <>{p.effective.toLowerCase()} {p.trialEnds && new Date(p.trialEnds) > new Date() && `(trial until ${new Date(p.trialEnds).toLocaleDateString()})`}</> : 'Every feature is open on this server.'}</p>
          {p.enforced && <p className="muted">Online payment is not available yet. Your data can always be read and exported.</p>}</>}
      </section>
      <h2>Monthly report</h2>
      <div className="row no-print"><input type="month" value={month} onChange={(e) => e.target.value && setMonth(e.target.value)} aria-label="Month" />
        <button onClick={() => window.print()}>Print or save as PDF</button></div>
      {r && <section>
        <p>{month}: {r.storedDays} days with a saved plan, {r.tasksDone} tasks completed.</p>
        <table><thead><tr><th>Category</th><th>Planned hours</th><th>Recorded done</th></tr></thead>
          <tbody>{r.categories.map((c: any) => <tr key={c.category}><td>{c.category}</td><td>{c.planned}</td><td>{c.done}</td></tr>)}</tbody></table>
        {r.money.length > 0 && <table><thead><tr><th>Stream</th><th>Type</th><th>Total</th></tr></thead>
          <tbody>{r.money.map((x: any) => <tr key={x.stream + x.type}><td>{x.stream}</td><td>{x.type.toLowerCase()}</td><td>{money(x.total)}</td></tr>)}</tbody></table>}
      </section>}
    </Page>
  );
}
