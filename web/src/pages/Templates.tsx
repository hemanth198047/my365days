import { api, download } from '../api';
import { Err, formData, useGet, useSave } from '../ui';

export default function Templates() {
  const q = useGet<any[]>('/templates');
  const routines = useGet<any[]>('/routines');
  const publish = useSave((v: any) => api('/templates', 'POST', v));
  const use = useSave((id: string) => api(`/templates/${id}/use`, 'POST'));
  const report = useSave((id: string) => api(`/templates/${id}/report`, 'POST'));
  const save = useSave((t: any) => download(`/templates/${t.id}/file`, `${t.title}.json`));
  const load = useSave(async (file: File) => api('/templates/import', 'POST', JSON.parse(await file.text())));
  const remove = useSave((id: string) => api(`/templates/${id}`, 'DELETE'));
  return (
    <section>
      <h2>Template library</h2>
      <p className="muted">Published templates are visible to everyone with an account on this server. Check that activity names hold nothing private.</p>
      <form className="row" onSubmit={(e) => { const form = e.currentTarget; const v = formData(e); if (confirm('Publish this routine to everyone on this server?')) publish.mutate(v, { onSuccess: () => form.reset() }); }}>
        <select name="routineName" required aria-label="Routine to publish">{[...new Set(routines.data?.map((r) => r.name))].map((n) => <option key={n}>{n}</option>)}</select>
        <input name="title" required maxLength={80} placeholder="Template title" aria-label="Title" />
        <input name="description" maxLength={500} placeholder="Who is it for?" aria-label="Description" />
        <button>Publish</button>
      </form>
      <label className="row">Add from a template file <input type="file" accept=".json,application/json" onChange={(e) => { const f = e.target.files?.[0]; if (f) load.mutate(f); e.target.value = ''; }} /></label>
      <ul className="list">{q.data?.map((t) => <li key={t.id} className="row">
        <span style={{ flex: 1 }}><strong>{t.title}</strong> <span className="muted">{t.description} · used {t.uses} times</span>
          <details><summary>Preview</summary><ul>{JSON.parse(t.preview).map((a: string, i: number) => <li key={i}>{a}</li>)}</ul></details></span>
        <button onClick={() => use.mutate(t.id)}>Add to my routines</button>
        <button className="link" onClick={() => save.mutate(t)}>Save as file</button>
        {t.mine ? <button className="link danger" onClick={() => remove.mutate(t.id)}>Remove</button>
          : <button className="link" onClick={() => confirm('Report this template as unsuitable?') && report.mutate(t.id)}>Report</button>}
      </li>)}</ul>
      <Err e={publish.error || use.error || report.error || remove.error || save.error || load.error} />
    </section>
  );
}
