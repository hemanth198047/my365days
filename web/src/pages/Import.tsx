import { useState } from 'react';
import { useMutation, useQueryClient } from '@tanstack/react-query';
import { download, raw } from '../api';
import { Err, hm, Page } from '../ui';

export default function Import() {
  const [file, setFile] = useState<File | null>(null);
  const [year, setYear] = useState(new Date().getMonth() === 11 ? new Date().getFullYear() + 1 : new Date().getFullYear());
  const client = useQueryClient();
  const send = async (step: string) => {
    const body = new FormData();
    body.append('file', file!);
    return (await raw(`/import/${step}`, { method: 'POST', body })).json();
  };
  const preview = useMutation({ mutationFn: () => send('preview') });
  const commit = useMutation({ mutationFn: () => send('commit'), onSuccess: () => client.invalidateQueries() });
  const exp = useMutation({ mutationFn: (blank: boolean) => download(`/export/workbook?year=${year}&blank=${blank}`, 'planner.xlsx') });
  const p = preview.data;
  return (
    <Page title="Import and export">
      <section className="panel">
        <h2 style={{ marginTop: 0 }}>Import a planner workbook</h2>
        <p className="muted">Nothing is saved until you confirm. Records you already have are not overwritten.</p>
        <div className="row">
          <input type="file" accept=".xlsx" aria-label="Workbook" onChange={(e) => { setFile(e.target.files?.[0] ?? null); preview.reset(); commit.reset(); }} />
          <button className="primary" disabled={!file || preview.isPending} onClick={() => preview.mutate()}>{preview.isPending ? 'Reading…' : 'Preview'}</button>
        </div>
        <Err e={preview.error || commit.error} />
        {p && <>
          <h2>{p.year}{p.name ? ` · ${p.name}` : ''}</h2>
          <table><tbody>{Object.entries(p.counts).map(([k, v]) => <tr key={k}><th>{k.replace(/([A-Z])/g, ' $1').toLowerCase()}</th><td>{v as number}</td></tr>)}</tbody></table>
          {p.areas.length > 0 && <p>Tracked areas: {p.areas.join(', ')}</p>}
          {p.warnings.map((w: string) => <p key={w} className="warn">{w}</p>)}
          {p.sample.length > 0 && <details><summary>First day's schedule</summary>
            <ul>{p.sample.map((h: any) => <li key={h.startMin}>{hm(h.startMin)} {h.category}: {h.activity}</li>)}</ul></details>}
          <p><button className="primary" disabled={commit.isPending || commit.isSuccess} onClick={() => commit.mutate()}>{commit.isPending ? 'Importing…' : 'Confirm import'}</button></p>
        </>}
        {commit.data && <div role="status">
          <h2>Import report</h2>
          <ul>{Object.entries(commit.data.added).map(([k, v]) => <li key={k}>{v as number} new {k.replace(/([A-Z])/g, ' $1').toLowerCase()}</li>)}</ul>
          {commit.data.notes.map((n: string) => <p key={n} className="warn">{n}</p>)}
          <p className="muted">To use an imported routine for other years or edited days, activate it under Routines.</p>
        </div>}
      </section>
      <section className="panel">
        <h2 style={{ marginTop: 0 }}>Export to Excel</h2>
        <div className="row">
          <input type="number" value={year} min={1900} max={2200} onChange={(e) => setYear(Number(e.target.value))} aria-label="Year" />
          <button onClick={() => exp.mutate(false)} disabled={exp.isPending}>My planner</button>
          <button onClick={() => exp.mutate(true)} disabled={exp.isPending}>Blank planner</button>
        </div>
        <Err e={exp.error} />
      </section>
    </Page>
  );
}
