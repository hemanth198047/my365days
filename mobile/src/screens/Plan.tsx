import { useState } from 'react';
import { View } from 'react-native';
import { request } from '../api';
import { Chips } from '../form';
import { Button, Card, hm, Line, Screen, styles, today } from '../ui';

/** Asks the server to place open tasks into free time. Nothing is added until approved. Needs a connection. */
export default function Plan() {
  const [days, setDays] = useState('7');
  const [plan, setPlan] = useState<any>(null);
  const [message, setMessage] = useState('');
  const [busy, setBusy] = useState(false);
  const run = async (work: () => Promise<void>) => {
    if (busy) return;
    setBusy(true); setMessage('');
    try { await work(); } catch (e) { setMessage((e as Error).message); } finally { setBusy(false); }
  };
  const propose = () => run(async () => setPlan(await request('/planner/build', { from: today(), days: Number(days) })));
  const decide = (action: 'approve' | 'reject') => run(async () => {
    await request(`/replan/${plan.id}/${action}`);
    setPlan(null);
    setMessage(action === 'approve' ? 'Added to your schedule.' : 'Discarded.');
  });
  return (
    <Screen title="Plan my week" note={message}>
      <Chips options={[{ value: '1', label: 'Today' }, { value: '7', label: '1 week' }, { value: '14', label: '2 weeks' }]} value={days} onChange={(v) => { setDays(v); setPlan(null); }} />
      <Button label={busy ? 'Working…' : 'Propose schedule'} onPress={propose} />
      {plan && <>
        <Card>{plan.explanation.map((line: string, i: number) => <Line muted key={i}>{line}</Line>)}</Card>
        {Object.entries<any[]>(plan.after).map(([day, blocks]) => <Card key={day}>
          <Line>{new Date(day + 'T12:00:00').toDateString()}</Line>
          {blocks.filter((b) => b.source === 'PLANNER' && !plan.before[day].some((o: any) => o.id === b.id))
            .map((b) => <Line muted key={b.id}>{hm(b.startMin)}–{hm(b.endMin)} {b.activity}</Line>)}
        </Card>)}
        {plan.id && <View style={styles.row}>
          <Button label="Approve" onPress={() => decide('approve')} />
          <Button label="Discard" quiet onPress={() => decide('reject')} />
        </View>}
      </>}
    </Screen>
  );
}
