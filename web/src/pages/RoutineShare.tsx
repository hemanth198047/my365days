import { api } from '../api';
import { Err, useGet, useSave } from '../ui';

/** Share a routine as a small file. It holds only times, categories and activity names. */
export default function RoutineShare() {
  const q = useGet<any[]>('/routines');
  const names = [...new Set(q.data?.map((r) => r.name) ?? [])];
  const save = useSave(async (name: string) => {
    const variants = [];
    for (const r of q.data!.filter((x) => x.name === name)) {
      const blocks = await api<any[]>(`/routines/${r.id}/blocks`);
      variants.push({ variant: r.variant, blocks: blocks.map(({ startMin, endMin, category, activity }) => ({ startMin, endMin, category, activity })) });
    }
    const a = document.createElement('a');
    a.href = URL.createObjectURL(new Blob([JSON.stringify({ format: 'my365days-routine', name, variants }, null, 2)], { type: 'application/json' }));
    a.download = 'routine.json';
    a.click();
    setTimeout(() => URL.revokeObjectURL(a.href), 1000);
  });
  const load = useSave(async (file: File) => {
    if (file.size > 200_000) throw new Error('That file is too large');
    const data = JSON.parse(await file.text());
    if (data?.format !== 'my365days-routine' || typeof data.name !== 'string' || !Array.isArray(data.variants)) throw new Error('This is not a routine file');
    const name = `${data.name.slice(0, 68)} (shared)`;
    await api('/routines', 'POST', { name });
    const created = (await api<any[]>('/routines')).filter((r) => r.name === name);
    try {
      for (const r of created) {
        const variant = data.variants.find((v: any) => v.variant === r.variant);
        if (variant) await api(`/routines/${r.id}/blocks`, 'PUT', variant.blocks);
      }
    } catch (e) {
      await api(`/routines?name=${encodeURIComponent(name)}`, 'DELETE');
      throw e;
    }
  });
  return (
    <section>
      <h2>Share a routine</h2>
      <p className="muted">Check the activity names before you send a file to someone.</p>
      <div className="row">{names.map((n) => <button key={n} onClick={() => save.mutate(n)}>Download “{n}”</button>)}</div>
      <label className="field"><span>Add a routine from a file</span><input type="file" accept=".json,application/json" onChange={(e) => { const f = e.target.files?.[0]; if (f) load.mutate(f); e.target.value = ''; }} /></label>
      <Err e={save.error || load.error} />
    </section>
  );
}
