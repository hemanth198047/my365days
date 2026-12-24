import { useState } from 'react';
import { View } from 'react-native';
import { Form } from '../form';
import { Button, Card, hm, Line, Screen, styles, today, useData } from '../ui';
import { confirmThen } from './Records';

interface Block { id: string; startMin: number; endMin: number; activity: string; category: string; status?: string; locked?: boolean }

export const addDays = (day: string, n: number) => {
  const d = new Date(day + 'T12:00:00');
  d.setDate(d.getDate() + n);
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, '0')}-${String(d.getDate()).padStart(2, '0')}`;
};
const toMin = (t: string) => { const m = /^(\d{1,2}):(\d{2})$/.exec(t); return m ? Number(m[1]) * 60 + Number(m[2]) : NaN; };

function DayView({ day }: { day: string }) {
  const q = useData<{ stored: boolean; blocks: Block[] }>(`/days/${day}`);
  const events = useData<any[]>(`/calendar/events?day=${day}`);
  const [adding, setAdding] = useState(false);
  const [problem, setProblem] = useState('');
  const path = `/days/${day}/blocks`;
  const move = (b: Block, by: number) => q.act(`${path}/${b.id}/move`, 'POST', { startMin: Math.max(0, Math.min(1425, b.startMin + by)) });
  return (
    <>
      {!!q.note && <Line muted>{q.note}</Line>}
      {events.data?.map((e, i) => <Card key={i}><Line muted>Calendar</Line><Line>{e.title}</Line></Card>)}
      {q.data && !q.data.stored && q.data.blocks.length > 0 && <Button label="Track or edit this day" quiet onPress={() => q.act(`/days/${day}/materialize`, 'POST')} />}
      {q.data?.blocks.length === 0 && <Line muted>Nothing scheduled.</Line>}
      {q.data?.blocks.map((b) => <Card key={b.startMin}>
        <Line muted>{hm(b.startMin)}–{hm(b.endMin)} · {b.category}{b.status ? ` · ${b.status.toLowerCase().replace('_', ' ')}` : ''}</Line>
        <Line>{b.activity}</Line>
        {q.data!.stored && !b.status && !b.locked && <View style={styles.row}>
          <Button label="Earlier" quiet onPress={() => move(b, -15)} />
          <Button label="Later" quiet onPress={() => move(b, 15)} />
          <Button label="Delete" quiet onPress={() => confirmThen('Delete this block?', () => q.act(`${path}/${b.id}`, 'DELETE'))} />
        </View>}
      </Card>)}
      <Button label={adding ? 'Close' : 'Add a block'} quiet={adding} onPress={() => setAdding(!adding)} />
      {!!problem && <Line muted>{problem}</Line>}
      {adding && <Form submit="Add" fields={[
        { name: 'start', label: 'From', kind: 'time', required: true }, { name: 'end', label: 'To', kind: 'time', required: true },
        { name: 'category', label: 'Category', kind: 'text', required: true }, { name: 'activity', label: 'Activity', kind: 'text', required: true }]}
        onSubmit={(v) => {
          const startMin = toMin(v.start), endMin = toMin(v.end);
          if (!(endMin > startMin)) return setProblem('Use HH:MM, with the end after the start');
          setProblem('');
          q.act(path, 'POST', { startMin, endMin, category: v.category, activity: v.activity });
          setAdding(false);
        }} />}
    </>
  );
}

export default function Schedule() {
  const [day, setDay] = useState(today());
  return (
    <Screen title="Schedule">
      <View style={styles.row}>
        <Button label="‹ Previous" quiet onPress={() => setDay(addDays(day, -1))} />
        <Button label="Today" quiet onPress={() => setDay(today())} />
        <Button label="Next ›" quiet onPress={() => setDay(addDays(day, 1))} />
      </View>
      <Line>{new Date(day + 'T12:00:00').toDateString()}</Line>
      <DayView key={day} day={day} />
    </Screen>
  );
}
