import { View } from 'react-native';
import { AddRow, Button, Card, Line, Screen, styles, today, useData } from '../ui';

export function Tasks() {
  const q = useData<any[]>('/tasks?openOnly=true');
  return (
    <Screen title="Tasks" note={q.note} busy={q.busy} onRefresh={q.reload}>
      <AddRow placeholder="New task" onAdd={(title) => q.act('/tasks', 'POST', { title, dueDate: today() })} />
      {q.data?.map((t) => <Card key={t.id}>
        <Line>{t.title}</Line>
        {!!t.dueDate && <Line muted>Due {t.dueDate}</Line>}
        <View style={styles.row}><Button label="Done" onPress={() => q.act(`/tasks/${t.id}`, 'PUT', { ...t, status: 'DONE' })} /></View>
      </Card>)}
    </Screen>
  );
}

export function Goals() {
  const q = useData<any[]>('/goals');
  return (
    <Screen title="Goals" note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data?.length === 0 && <Line muted>Add goals in the web app.</Line>}
      {q.data?.map((g) => <Card key={g.id}>
        <Line>{g.title}</Line>
        <Line muted>{g.level.toLowerCase().replace('_', ' ')} · {g.progress}%{g.dueDate ? ` · by ${g.dueDate}` : ''}</Line>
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
