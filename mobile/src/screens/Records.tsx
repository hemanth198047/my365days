import { useState } from 'react';
import { Alert, View } from 'react-native';
import { Chips, FieldDef, Form } from '../form';
import { Button, Card, Line, Screen, styles, today, useData } from '../ui';

interface F { name: string; label: string; kind: string; required: boolean; options?: string[] }
interface T { id: string; area: string; label: string; fields: F[]; check: boolean }

export const confirmThen = (title: string, run: () => void) =>
  Alert.alert(title, undefined, [{ text: 'Cancel', style: 'cancel' }, { text: 'Yes', style: 'destructive', onPress: run }]);

function toDef(f: F, parents: any[]): FieldDef {
  const base = { name: f.name, label: f.label, required: f.required };
  if (f.kind === 'REF') return { ...base, kind: 'choice', options: parents.map((p) => ({ value: p.id, label: p.name })) };
  if (f.kind === 'CHOICE') return { ...base, kind: 'choice', options: f.options!.map((o) => ({ value: o, label: o })) };
  return { ...base, kind: f.kind.toLowerCase() as FieldDef['kind'] };
}

function List({ type }: { type: T }) {
  const q = useData<any[]>(`/modules/records/${type.id}`);
  const ref = type.fields.find((f) => f.kind === 'REF');
  const parents = useData<any[]>(`/modules/records/${ref?.options?.[0] ?? type.id}`);
  const [editing, setEditing] = useState<any>(null);
  const [adding, setAdding] = useState(false);
  const fields = type.fields.map((f) => toDef(f, parents.data ?? []));
  const path = `/modules/records/${type.id}`;
  const summary = (r: any) => type.fields.filter((f) => f.name !== 'name' && f.kind !== 'REF' && f.kind !== 'LONG' && r[f.name] != null)
    .map((f) => `${f.label}: ${r[f.name]}`).join(' · ');
  return (
    <>
      {!!q.note && <Line muted>{q.note}</Line>}
      <Button label={adding ? 'Close' : 'Add'} quiet={adding} onPress={() => { setAdding(!adding); setEditing(null); }} />
      {adding && <Form fields={fields} initial={type.fields.some((f) => f.name === 'date') ? { date: today() } : undefined} submit="Save"
        onSubmit={(v) => { q.act(path, 'POST', v); setAdding(false); }} />}
      {q.data?.map((r) => editing?.id === r.id
        ? <View key={r.id}><Form fields={fields} initial={r} submit="Save changes" onSubmit={(v) => { q.act(`${path}/${r.id}`, 'PUT', v); setEditing(null); }} />
            <Button label="Cancel" quiet onPress={() => setEditing(null)} /></View>
        : <Card key={r.id}>
            <Line>{r.name}</Line>
            {!!summary(r) && <Line muted>{summary(r)}</Line>}
            {type.check && <Line muted>Streak {r.streak} day(s)</Line>}
            <View style={styles.row}>
              {type.check && <Button label={r.doneToday ? 'Done today ✓ (undo)' : 'Mark done'} quiet={r.doneToday} onPress={() => q.act(`${path}/${r.id}/check?done=${!r.doneToday}`, 'POST')} />}
              {type.id === 'maintenance' && <Button label="Done today" onPress={() => q.act(`${path}/${r.id}/done`, 'POST')} />}
              {(type.id === 'revision' || type.id === 'flashcard') && <>
                <Button label="Remembered" onPress={() => q.act(`${path}/${r.id}/review?remembered=true`, 'POST')} />
                <Button label="Forgot" quiet onPress={() => q.act(`${path}/${r.id}/review?remembered=false`, 'POST')} />
              </>}
              <Button label="Edit" quiet onPress={() => { setEditing(r); setAdding(false); }} />
              <Button label="Delete" quiet onPress={() => confirmThen('Delete this record?', () => q.act(`${path}/${r.id}`, 'DELETE'))} />
            </View>
          </Card>)}
    </>
  );
}

const NOTES: Record<string, string> = {
  work: 'These records are never sent to the AI coach. Follow your employer’s rules on what you may store outside work systems.',
  wellness: 'For your own tracking only, not medical advice. The journal is never shared with family or the AI coach.',
};

export default function Records({ area, title }: { area: string; title: string }) {
  const types = useData<T[]>('/modules/types');
  const insights = useData<string[]>(`/modules/insights/${area}`);
  const mine = types.data?.filter((t) => t.area === area) ?? [];
  const [id, setId] = useState('');
  const type = mine.find((t) => t.id === id) ?? mine[0];
  return (
    <Screen title={title} note={types.note} busy={types.busy} onRefresh={types.reload}>
      {NOTES[area] && <Line muted>{NOTES[area]}</Line>}
      {insights.data?.map((i) => <Line muted key={i}>{i}</Line>)}
      <Chips options={mine.map((t) => ({ value: t.id, label: t.label }))} value={type?.id ?? ''} onChange={setId} />
      {type && <List key={type.id} type={type} />}
    </Screen>
  );
}
