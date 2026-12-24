import { View } from 'react-native';
import { AddRow, Button, Card, Line, Screen, styles, useData } from '../ui';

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

export default function Family({ onSignOut }: { onSignOut: () => void }) {
  const q = useData<any>('/family');
  return (
    <Screen title={q.data?.joined ? q.data.name : 'Family'} note={q.note} busy={q.busy} onRefresh={q.reload}>
      {q.data && !q.data.joined && <Line muted>Create or join a family space in the web app.</Line>}
      {q.data?.joined && <>
        <Items kind="TASK" title="Tasks and chores" role={q.data.me.role} />
        <Items kind="SHOPPING" title="Shopping list" role={q.data.me.role} />
      </>}
      <Button label="Sign out" quiet onPress={onSignOut} />
    </Screen>
  );
}
