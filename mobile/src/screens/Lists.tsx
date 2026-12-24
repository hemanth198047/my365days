import { useState } from 'react';
import { View } from 'react-native';
import { AddRow, Button, Card, Line, Screen, styles, today, useData } from '../ui';

/** Lets the server refuse a change made from a copy that is out of date. */
const seen = (row: { updatedAt?: string }) => (row.updatedAt ? `?seen=${encodeURIComponent(row.updatedAt)}` : '');

export function Tasks() {
  const q = useData<any[]>('/tasks?openOnly=true');
  const [delegating, setDelegating] = useState('');
  return (
    <Screen title="Tasks" note={q.note} busy={q.busy} onRefresh={q.reload}>
      <AddRow placeholder="New task" onAdd={(title) => q.act('/tasks', 'POST', { title, dueDate: today() })} />
      {q.data?.map((t) => <Card key={t.id}>
        <Line>{t.title}</Line>
        {!!t.dueDate && <Line muted>Due {t.dueDate}</Line>}
        {!!t.delegatedTo && <Line muted>With {t.delegatedTo}</Line>}
        <View style={styles.row}>
          <Button label="Done" onPress={() => q.act(`/tasks/${t.id}${seen(t)}`, 'PUT', { ...t, status: 'DONE' })} />
          <Button label={delegating === t.id ? 'Close' : 'Delegate'} quiet onPress={() => setDelegating(delegating === t.id ? '' : t.id)} />
        </View>
        {delegating === t.id && <AddRow placeholder="Who will do it?" onAdd={(who) => { q.act(`/tasks/${t.id}${seen(t)}`, 'PUT', { ...t, status: 'DELEGATED', delegatedTo: who }); setDelegating(''); }} />}
      </Card>)}
    </Screen>
  );
}

function Tracking({ goal }: { goal: any }) {
  const q = useData<{ keyResults: any[] }>(`/goals/${goal.id}/tracking`);
  return (
    <>
      {!!q.note && <Line muted>{q.note}</Line>}
      {q.data?.keyResults.length === 0 && <Line muted>No key results. Add them in the web app.</Line>}
      {q.data?.keyResults.map((k) => <View key={k.id} style={{ gap: 4 }}>
        <Line muted>{k.title}: {k.currentValue} of {k.targetValue}{k.unit ? ` ${k.unit}` : ''}</Line>
        <AddRow placeholder="New value" onAdd={(v) => {
          const currentValue = Number(v);
          if (Number.isFinite(currentValue)) q.act(`/goals/${goal.id}/key-results/${k.id}`, 'PUT', { title: k.title, unit: k.unit, startValue: k.startValue, targetValue: k.targetValue, currentValue });
        }} />
      </View>)}
    </>
  );
}

export function Goals() {
  const q = useData<any[]>('/goals');
  const [open, setOpen] = useState('');
  return (
    <Screen title="Goals" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data?.length === 0 && <Line muted>Add goals in the web app.</Line>}
      {q.data?.map((g) => <Card key={g.id}>
        <Line>{g.title}</Line>
        <Line muted>{g.level.toLowerCase().replace('_', ' ')} · {g.progress}%{g.dueDate ? ` · by ${g.dueDate}` : ''}</Line>
        <View style={styles.row}><Button label={open === g.id ? 'Close' : 'Key results'} quiet onPress={() => setOpen(open === g.id ? '' : g.id)} /></View>
        {open === g.id && <Tracking goal={g} />}
      </Card>)}
    </Screen>
  );
}

export function Habits() {
  const q = useData<any[]>('/modules/records/habit');
  return (
    <Screen title="Habits" note={q.note} busy={q.busy} onRefresh={q.reload}>
      <AddRow placeholder="New habit" onAdd={(name) => q.act('/modules/records/habit', 'POST', { name })} />
      {q.data?.map((h) => <Card key={h.id}>
        <Line>{h.name}</Line>
        <Line muted>Streak {h.streak} day(s)</Line>
        <View style={styles.row}>
          <Button label={h.doneToday ? 'Done today ✓ (undo)' : 'Mark done'} quiet={h.doneToday}
            onPress={() => q.act(`/modules/records/habit/${h.id}/check?done=${!h.doneToday}`, 'POST')} />
        </View>
      </Card>)}
    </Screen>
  );
}
