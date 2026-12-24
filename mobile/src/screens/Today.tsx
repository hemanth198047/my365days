import { useState } from 'react';
import { View } from 'react-native';
import { remindToday } from '../reminders';
import { Button, Card, hm, Line, Screen, styles, today, useData } from '../ui';

interface Block { startMin: number; endMin: number; activity: string; category: string; status?: string }

/** The server keeps the running time, so it survives closing the app. Needs a connection. */
function Timer({ day, startMin, changed }: { day: string; startMin: number; changed: () => void }) {
  const q = useData<{ running: boolean; seconds: number; started: boolean }>(`/days/${day}/timer/${startMin}`);
  const act = async (what: string) => { await q.act(`/days/${day}/timer/${startMin}/${what}`, 'POST'); changed(); };
  return (
    <View style={styles.row}>
      {q.data?.started && <Line muted>{Math.floor(q.data.seconds / 60)} min timed</Line>}
      <Button label={q.data?.running ? 'Pause timer' : 'Start timer'} quiet onPress={() => act(q.data?.running ? 'pause' : 'start')} />
      {q.data?.started && <Button label="Finish" onPress={() => act('finish')} />}
    </View>
  );
}

export default function Today() {
  const day = today();
  const q = useData<{ blocks: Block[] }>(`/days/${day}`);
  const [message, setMessage] = useState('');
  const now = new Date();
  const min = now.getHours() * 60 + now.getMinutes();
  const blocks = q.data?.blocks ?? [];
  const current = blocks.find((b) => min >= b.startMin && min < b.endMin);
  const set = (b: Block, status: string, actualMin?: number) => q.act(`/days/${day}/progress`, 'POST', { startMin: b.startMin, status, actualMin });
  return (
    <Screen title="Today" note={q.note} busy={q.busy} onRefresh={q.reload}>
      <Card>
        {current ? <>
          <Line muted>Now · {current.endMin - min} min left</Line>
          <Line>{current.activity}</Line>
          <Line muted>{current.category} · {hm(current.startMin)}–{hm(current.endMin)}{current.status ? ` · ${current.status.toLowerCase().replace('_', ' ')}` : ''}</Line>
          <View style={styles.row}>
            <Button label="Start" onPress={() => set(current, 'IN_PROGRESS')} />
            <Button label="Complete" onPress={() => set(current, 'COMPLETE', current.endMin - current.startMin)} />
            <Button label="Partly" quiet onPress={() => set(current, 'PARTIAL')} />
            <Button label="Skip" quiet onPress={() => set(current, 'SKIPPED', 0)} />
          </View>
          <Timer key={current.startMin} day={day} startMin={current.startMin} changed={q.reload} />
        </> : <Line muted>Nothing is scheduled right now.</Line>}
      </Card>
      <Button label="Remind me about today's blocks" quiet onPress={() => remindToday(blocks)
        .then((n) => setMessage(`${n} reminder(s) set for later today.`), (e) => setMessage(e.message))} />
      {!!message && <Line muted>{message}</Line>}
      {blocks.map((b) => <Card key={b.startMin}>
        <Line muted>{hm(b.startMin)}–{hm(b.endMin)} · {b.category}{b.status ? ` · ${b.status.toLowerCase().replace('_', ' ')}` : ''}</Line>
        <Line>{b.activity}</Line>
      </Card>)}
    </Screen>
  );
}
