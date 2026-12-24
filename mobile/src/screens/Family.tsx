import { View } from 'react-native';
import { Form } from '../form';
import { AddRow, Button, Card, hm, Line, Screen, styles, useData } from '../ui';

function Items({ kind, title, role }: { kind: 'TASK' | 'SHOPPING'; title: string; role: string }) {
  const q = useData<any[]>(`/family/items?kind=${kind}`);
  return (
    <>
      <Line>{title}</Line>
      {!!q.note && <Line muted>{q.note}</Line>}
      {role !== 'CHILD' && <AddRow placeholder="Add…" onAdd={(text) => q.act('/family/items', 'POST', { kind, title: text })} />}
      {q.data?.map((i) => <Card key={i.id}>
        <Line>{i.done ? '✓ ' : ''}{i.title}</Line>
        {!!i.assigneeName && <Line muted>{i.assigneeName}</Line>}
        <View style={styles.row}><Button label={i.done ? 'Reopen' : 'Done'} quiet={i.done} onPress={() => q.act(`/family/items/${i.id}`, 'PATCH', { done: !i.done })} /></View>
      </Card>)}
    </>
  );
}

function Events({ role }: { role: string }) {
  const q = useData<any[]>('/family/items?kind=EVENT');
  return (
    <>
      <Line>Events</Line>
      {!!q.note && <Line muted>{q.note}</Line>}
      {role !== 'CHILD' && <Form submit="Add event" fields={[{ name: 'title', label: 'Event', kind: 'text', required: true }, { name: 'day', label: 'Date', kind: 'date', required: true }]}
        onSubmit={(v) => q.act('/family/items', 'POST', { kind: 'EVENT', ...v })} />}
      {q.data?.map((i) => <Card key={i.id}><Line>{i.title}</Line><Line muted>{i.day}{i.startMin != null ? ` · ${hm(i.startMin)}` : ''}</Line></Card>)}
    </>
  );
}

export default function Family() {
  const q = useData<any>('/family');
  return (
    <Screen title={q.data?.joined ? q.data.name : 'Family'} note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && !q.data.joined && <Line muted>Create or join a family space in the web app.</Line>}
      {q.data?.joined && <>
        <Events role={q.data.me.role} />
        <Items kind="TASK" title="Tasks and chores" role={q.data.me.role} />
        <Items kind="SHOPPING" title="Shopping list" role={q.data.me.role} />
      </>}
    </Screen>
  );
}
