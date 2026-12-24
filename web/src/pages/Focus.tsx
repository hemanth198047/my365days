import { useEffect, useRef, useState } from 'react';
import { api } from '../api';
import { Err, Field, formData, Page, State, useGet, useSave } from '../ui';
import { useNow } from './Today';
import { playSound, Sound, stopSound } from '../sounds';

const clock = (s: number) => `${String(Math.floor(s / 60)).padStart(2, '0')}:${String(s % 60).padStart(2, '0')}`;

/** A countdown between sessions. It lives only on this screen and is not recorded as focus time. */
function Break() {
  const [end, setEnd] = useState<number>();
  const now = useNow(500);
  const left = end ? Math.max(0, Math.round((end - now.getTime()) / 1000)) : 0;
  const told = useRef<number>(undefined);
  useEffect(() => {
    if (end && left === 0 && told.current !== end) {
      told.current = end;
      if ('Notification' in window && Notification.permission === 'granted') new Notification('Break finished');
    }
  }, [end, left]);
  return (
    <section className="panel">
      <strong>Take a break</strong>
      {end && <div className="timer" role="timer">{clock(left)}</div>}
      {end && left === 0 && <p role="alert">Break is over.</p>}
      <div className="row">
        {[5, 10, 15].map((m) => <button key={m} onClick={() => setEnd(Date.now() + m * 60_000)}>{m} minutes</button>)}
        {end && <button className="link" onClick={() => setEnd(undefined)}>Stop</button>}
      </div>
    </section>
  );
}

export default function Focus() {
  const active = useGet('/focus/active');
  const steps = useGet<any[]>('/focus/steps');
  const history = useGet('/focus/history');
  const start = useSave((v: any) => api('/focus', 'POST', v));
  const act = useSave(({ path, body }: { path: string; body?: unknown }) => api(`/focus/${path}`, 'POST', body));
  const now = useNow(500);
  useEffect(() => stopSound, []);
  const s = active.data?.session;
  // Elapsed time comes from the server's timestamps, plus the time since that answer arrived.
  const elapsed = s ? s.elapsedSeconds + (s.pausedAt ? 0 : Math.max(0, Math.floor((now.getTime() - active.dataUpdatedAt) / 1000))) : 0;
  const left = s ? Math.max(0, s.plannedSeconds - elapsed) : 0;
  const alerted = useRef<string>(undefined);
  useEffect(() => {
    if (s && left === 0 && alerted.current !== s.id) {
      alerted.current = s.id;
      if ('Notification' in window && Notification.permission === 'granted') new Notification('Focus session finished', { body: s.objective });
    }
  }, [s, left]);
  const hour = elapsed % 3600;
  const step = s && steps.data?.find((x) => hour >= x.startSecond && hour < x.endSecond);
  return (
    <Page title="Focus">
      <State q={active} />
      {s ? (
        <section className="panel" style={{ textAlign: 'center' }}>
          <p>{s.objective}</p>
          <div className="timer" role="timer">{clock(left)}</div>
          {step && <p className="muted">{step.ownAction || step.routine}</p>}
          {left === 0 && <p role="alert">Time is up. Note what you finished.</p>}
          <div className="row" style={{ justifyContent: 'center' }}>
            <button onClick={() => act.mutate({ path: s.pausedAt ? 'resume' : 'pause' })}>{s.pausedAt ? 'Resume' : 'Pause'}</button>
            <button onClick={() => act.mutate({ path: 'distraction' })}>Log distraction ({s.distractions})</button>
          </div>
          <form className="row" style={{ justifyContent: 'center', marginTop: '1rem' }} onSubmit={(e) => {
            const f = formData(e);
            act.mutate({ path: 'finish', body: { completed: !!f.completed, notes: f.notes } });
          }}>
            <input name="notes" placeholder="Result or next step" aria-label="Session notes" />
            <label className="row"><input type="checkbox" name="completed" defaultChecked /> Objective met</label>
            <button className="primary">Finish</button>
          </form>
        </section>
      ) : (
        <form className="panel grid" onSubmit={(e) => {
          const f = formData(e);
          if ('Notification' in window && Notification.permission === 'default') void Notification.requestPermission();
          start.mutate({ objective: f.objective, minutes: Number(f.custom ?? f.minutes) });
        }}>
          <Field label="One outcome for this session"><input name="objective" required /></Field>
          <Field label="Length"><select name="minutes" defaultValue="25">{[15, 25, 30, 45, 60, 90].map((m) => <option key={m} value={m}>{m} minutes</option>)}</select></Field>
          <Field label="Or custom minutes"><input name="custom" type="number" min={1} max={240} /></Field>
          <button className="primary">Start</button>
        </form>
      )}
      <label className="row">Background sound <select defaultValue="" onChange={(e) => (e.target.value ? playSound(e.target.value as Sound) : stopSound())}>
        <option value="">Off</option><option value="brown">Deep (brown noise)</option><option value="pink">Soft (pink noise)</option><option value="white">Bright (white noise)</option></select></label>
      {!s && <Break />}
      <Err e={start.error || act.error} />
      {history.data && <>
        <h2>History</h2>
        <div className="stats">
          <div><b>{history.data.stats.sessions}</b><span>sessions</span></div>
          <div><b>{Math.round(history.data.stats.seconds / 60)}</b><span>focus minutes</span></div>
          <div><b>{history.data.stats.distractions}</b><span>distractions</span></div>
        </div>
        <ul className="list">{history.data.sessions.map((x: any) => (
          <li key={x.id}>{new Date(x.startedAt).toLocaleString()} · {Math.round(x.elapsedSeconds / 60)} min · {x.objective}{x.completed ? ' ✓' : ''}
            {x.notes && <div className="muted">{x.notes}</div>}</li>
        ))}</ul>
      </>}
    </Page>
  );
}
