import { useEffect, useState } from 'react';
import { useQueryClient } from '@tanstack/react-query';
import { flush } from './api';
import { queue, setQueue } from './offline';

/** Shows when the app is offline, what is waiting to be sent, and anything the server refused. */
export default function Sync() {
  const [online, setOnline] = useState(navigator.onLine);
  const [changes, setChanges] = useState(queue());
  const client = useQueryClient();
  useEffect(() => {
    const send = async () => { if (await flush()) client.invalidateQueries(); };
    const update = () => setChanges(queue());
    const up = () => { setOnline(true); send(); client.invalidateQueries(); };
    const down = () => setOnline(false);
    window.addEventListener('queue', update);
    window.addEventListener('online', up);
    window.addEventListener('offline', down);
    send();
    const timer = setInterval(send, 60_000);
    return () => {
      clearInterval(timer);
      window.removeEventListener('queue', update);
      window.removeEventListener('online', up);
      window.removeEventListener('offline', down);
    };
  }, [client]);

  const waiting = changes.filter((c) => !c.error), refused = changes.filter((c) => c.error);
  if (online && !changes.length) return null;
  return (
    <section className="panel" role="status">
      {!online && <p>You are offline. Saved copies are shown.</p>}
      {waiting.length > 0 && <p>{waiting.length} change{waiting.length > 1 ? 's' : ''} waiting to be sent.</p>}
      {refused.map((c) => <p key={c.id} className="error">A change could not be saved: {c.error}{' '}
        <button className="link" onClick={() => setQueue(queue().filter((x) => x.id !== c.id))}>Discard</button></p>)}
    </section>
  );
}
