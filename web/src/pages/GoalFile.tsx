import { useState } from 'react';
import { api } from '../api';
import { Err, iso, useSave } from '../ui';

/** Starts a goal again from a saved plan file, dated from the day chosen. */
export default function GoalFile() {
  const [start, setStart] = useState(() => iso(new Date()));
  const load = useSave(async (file: File) => api(`/goals/from-template?start=${start}`, 'POST', JSON.parse(await file.text())));
  return (
    <details className="panel">
      <summary>Start from a saved plan file</summary>
      <div className="row">
        <label className="row">Starting <input type="date" value={start} onChange={(e) => e.target.value && setStart(e.target.value)} /></label>
        <input type="file" aria-label="Plan file" accept=".json,application/json" onChange={(e) => { const f = e.target.files?.[0]; if (f) load.mutate(f); e.target.value = ''; }} />
      </div>
      {load.isSuccess && <p role="status">Goal added.</p>}
      <Err e={load.error} />
    </details>
  );
}
